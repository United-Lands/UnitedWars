package org.unitedlands.wars.managers;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.unitedlands.unitedlands.classes.GeopolAttribute;
import org.unitedlands.unitedlands.classes.Citizen;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.classes.Settlement;
import org.unitedlands.utils.United;
import org.unitedlands.wars.UnitedWars;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.classes.wargoal.WarGoal;
import org.unitedlands.wars.classes.warzone.WarZone;
import org.unitedlands.wars.events.WarEndEvent;
import org.unitedlands.wars.events.WarPreRegisterEvent;
import org.unitedlands.wars.events.WarPreStartEvent;
import org.unitedlands.wars.events.WarRegisteredEvent;
import org.unitedlands.wars.events.WarStartEvent;
import org.unitedlands.wars.utils.WarcampUtils;

public class WarManager {

    private static WarManager instance;

    public static WarManager instance() {
        return instance;
    }

    private final DatabaseManager databaseManager;
    private final WarRegistry registry;

    private final Set<UUID> refreshingPlayers = new HashSet<>();

    public WarManager(DatabaseManager databaseManager, WarRegistry registry) {
        instance = this;
        this.databaseManager = databaseManager;
        this.registry = registry;
    }

    public void loadWars() {

        CompletableFuture<List<War>> warFuture = databaseManager.getWarService().getAllAsync();
        CompletableFuture<List<WarFaction>> warFactionsFuture = databaseManager.getWarFactionService().getAllAsync();
        CompletableFuture<List<WarZone>> warZonesFuture = databaseManager.getWarZoneService().getAllAsync();

        try {
            // Wait for the queries, then build the cache on the calling (main) thread
            CompletableFuture.allOf(warFuture, warFactionsFuture, warZonesFuture).get();
            buildWars(warFuture.join());
            buildWarfactions(warFactionsFuture.join());
            buildWarZones(warZonesFuture.join());

            // Markers of active wars are rendered in buildWarZones
            SiegeManager.instance().loadSiegeChunks();

        } catch (Exception ex) {
            United.logger().error("Loading failed: " + ex.getMessage(), "UnitedWars");
            throw new RuntimeException("App init failed", ex);
        }

    }

    private void buildWars(List<War> loadedWars) {
        for (var war : loadedWars) {
            if (Boolean.TRUE.equals(war.hasEnded())) {
                // No need to load ended wars into memory
                continue;
            }
            if (registry.addWar(war))
                databaseManager.getWarService().save(war);
        }
        United.logger().info("Loaded " + registry.getWars().size() + " war(s) from the database.", "UnitedWars");

    }

    private void buildWarfactions(List<WarFaction> loadedWarFactions) {
        for (var faction : loadedWarFactions) {
            var war = faction.getWar();
            if (war == null) {
                // Faction belongs to an ended war
                continue;
            }
            if (registry.addWarFaction(faction))
                databaseManager.getWarFactionService().save(faction);
        }
        United.logger().info("Loaded " + loadedWarFactions.size() + " war faction(s) from the database.", "UnitedWars");
    }

    private void buildWarZones(List<WarZone> loadedWarZones) {
        for (var zone : loadedWarZones) {
            var war = zone.getWar();
            if (war == null) {
                // Zone belongs to an ended war
                continue;
            }

            switch (zone.getType()) {
            case "settlement":
                var settlementZone = zone.asSettlementWarZone();
                settlementZone.generateAreas();
                if (war.isActive())
                    settlementZone.renderMarkers();
                registry.addWarZone(settlementZone);
                break;
            case "region":
                var regionZone = zone.asRegiontWarZone();
                regionZone.generateAreas();
                if (war.isActive())
                    regionZone.renderMarkers();
                registry.addWarZone(regionZone);
                break;
            case "warcamp":
                var warcampZone = zone.asWarcampWarZone();
                warcampZone.generateAreas();
                if (war.isActive())
                    warcampZone.renderMarkers();
                registry.addWarZone(warcampZone);
                break;
            }

            var cachedZone = registry.getWarZone(zone.getUuid());
            if (cachedZone != null)
                cachedZone.setStateChanged(false);
        }
        United.logger().info("Loaded " + loadedWarZones.size() + " war zone(s) from the database.", "UnitedWars");

    }

    public void handleWars() {

        var now = System.currentTimeMillis();
        var expiredWars = registry.getPendingWars().stream().filter(w -> w.getScheduledEndTime() < now).toList();
        for (var expiredWar : expiredWars) {
            United.logger().warning("War " + expiredWar.getTitle() + " passed its scheduled end before it could start, ending it as a draw.", "UnitedWars");
            endWarSafely(expiredWar);
        }

        Set<War> dueWars = new HashSet<>();
        for (War war : registry.getPendingWars()) {
            if (war.canBeStarted()) {
                dueWars.add(war);
            }
        }

        Set<War> startingWars = new HashSet<>();
        for (var dueWar : dueWars) {
            WarGoal.ValidationResult startResult;
            try {
                startResult = validateWarStart(dueWar);
            } catch (Exception ex) {
                logWarError("validating the start of", dueWar, ex);
                startResult = new WarGoal.ValidationResult(false, United.messenger().get("errors.generic"));
            }
            if (!startResult.valid()) {
                United.logger().warning("War " + dueWar.getTitle() + " failed its start validation, ending it as a draw: " + startResult.message(), "UnitedWars");
                United.messenger().broadcast("war-start.cancelled", dueWar.getCleanTitle(), startResult.message());
                endWarSafely(dueWar);
                continue;
            }
            startingWars.add(dueWar);
        }

        for (var startingWar : startingWars) {
            registry.activateWar(startingWar);
        }

        for (War war : startingWars) {
            try {
                startWar(war);
            } catch (Exception ex) {
                logWarError("starting", war, ex);
                United.logger().warning("War " + war.getTitle() + " could not be started, ending it as a draw.", "UnitedWars");
                war.setWinningFaction(null);
                war.setWinningCondition(null);
                endWarSafely(war);
            }
        }

        Set<War> endingWars = new HashSet<>();
        for (War war : new ArrayList<>(registry.getActiveWars())) {
            try {
                war.awardActivityScores();
                if (war.canBeEnded()) {
                    endingWars.add(war);
                }
            } catch (Exception ex) {
                logWarError("updating", war, ex);
            }
        }

        for (var endingWar : endingWars) {
            registry.removeWar(endingWar);
        }

        for (War war : endingWars) {
            endWarSafely(war);
        }

        saveChangedData();
    }

    private void endWarSafely(War war) {
        try {
            endWar(war);
        } catch (Exception ex) {
            logWarError("ending", war, ex);
            registry.removeWar(war);
        }
    }

    private void runWarStep(String description, War war, Runnable step) {
        try {
            step.run();
        } catch (Exception ex) {
            logWarError(description, war, ex);
        }
    }

    private void logWarError(String description, War war, Exception ex) {
        UnitedWars.instance().getLogger().log(Level.SEVERE, "Error while " + description + " war " + war.getTitle(), ex);
    }

    public void saveChangedData() {
        for (var war : registry.getWars())
            databaseManager.getWarService().saveIfChanged(war);
        for (var warZone : registry.getWarZones())
            databaseManager.getWarZoneService().saveIfChanged(warZone);
        for (var warFaction : registry.getWarFactions())
            databaseManager.getWarFactionService().saveIfChanged(warFaction);
    }

    public WarGoal.ValidationResult registerWar(War war) {

        var registrationResult = WarValidator.instance().validateRegistration(war);
        if (!registrationResult.valid())
            return registrationResult;

        WarPreRegisterEvent warPreRegisterEvent = new WarPreRegisterEvent(war);
        warPreRegisterEvent.callEvent();
        if (warPreRegisterEvent.isCancelled() || !warPreRegisterEvent.isValid()) {
            var message = warPreRegisterEvent.getValidationMessage();
            if (message == null)
                message = United.messenger().get("errors.war-registration-cancelled");
            return new WarGoal.ValidationResult(false, message);
        }

        registry.addWar(war);

        // Cache war factions and war zones
        for (var faction : war.getWarFactions())
            registry.addWarFaction(faction);
        for (var zone : war.getWarZones())
            registry.addWarZone(zone);

        // Create database records
        for (var faction : war.getWarFactions())
            databaseManager.getWarFactionService().insert(faction);
        for (var zone : war.getWarZones())
            databaseManager.getWarZoneService().insert(zone);
        databaseManager.getWarService().insert(war);

        war.getWarGoal().onWarRegistered(war);

        war.refreshOnlinePlayerFactions();

        WarRegisteredEvent warRegisteredEvent = new WarRegisteredEvent(war);
        warRegisteredEvent.callEvent();

        return new WarGoal.ValidationResult(true, null);
    }

    private WarGoal.ValidationResult validateWarStart(War war) {
        var goalResult = war.getWarGoal().validateStart(war);
        if (!goalResult.valid())
            return goalResult;

        var warPreStartEvent = new WarPreStartEvent(war);
        warPreStartEvent.callEvent();
        if (warPreStartEvent.isCancelled() || !warPreStartEvent.isValid()) {
            var message = warPreStartEvent.getValidationMessage();
            if (message == null)
                message = United.messenger().get("war-start.cancelled-by-listener");
            return new WarGoal.ValidationResult(false, message);
        }

        return new WarGoal.ValidationResult(true, null);
    }

    public WarGoal.ValidationResult forceStartWar(War war) {

        var startResult = validateWarStart(war);
        if (!startResult.valid())
            return startResult;

        var now = System.currentTimeMillis();
        var duration = war.getScheduledEndTime() - war.getScheduledBeginTime();
        war.setScheduledBeginTime(now);
        war.setScheduledEndTime(now + duration);

        registry.activateWar(war);
        startWar(war);
        databaseManager.getWarService().saveIfChanged(war);

        return new WarGoal.ValidationResult(true, null);
    }

    public boolean checkWarEnd(War war) {
        if (!war.canBeEnded()) {
            saveChangedData();
            return false;
        }

        endWar(war);
        return true;
    }

    public void startWar(War war) {

        // Back chunk backups for griefable areas
        United.logger().info("Starting chunk backups...");
        for (var warZone : war.getWarZones()) {
            warZone.backupGriefZone();
            warZone.renderMarkers();
        }

        war.setActive(true);
        war.refreshOnlinePlayerFactions();
        war.updateSiegesInWarZones();

        WarStartEvent warStartEvent = new WarStartEvent(war);
        warStartEvent.callEvent();
    }

    public void endWar(War war) {

        if (Boolean.TRUE.equals(war.hasEnded()))
            return;

        var wasStarted = Boolean.TRUE.equals(war.isActive());

        war.setActive(false);
        war.setEnded(true);
        war.setEffectiveEndTime(System.currentTimeMillis());

        runWarStep("resolving the war goal of", war, war::resolveWarGoal);
        runWarStep("granting immunities for", war, () -> WarImmunityManager.instance().grantImmunities(war));

        runWarStep("cleaning up siege chunks of", war, () -> SiegeManager.instance().cleanupSiegeChunks(war));
        runWarStep("removing players from", war, war::removeAllPlayers);

        // Clear cache and database for war factions and war zones
        for (var faction : war.getWarFactions()) {

            if (faction.getWarCampLocation() != null)
                runWarStep("removing a warcamp of", war, () -> WarcampUtils.removeWarcamp(faction.getWarCampLocation()));

            registry.removeWarFaction(faction);
            databaseManager.getWarFactionService().deleteAsync(faction);
        }
        for (var zone : war.getWarZones()) {
            registry.removeWarZone(zone);
            databaseManager.getWarZoneService().deleteAsync(zone);
        }

        // Restore griefable areas
        for (var warZone : war.getWarZones()) {
            runWarStep("removing markers of", war, warZone::removeMarkers);
            if (wasStarted)
                runWarStep("restoring grief zones of", war, warZone::restoreGriefZone);
        }

        registry.removeWar(war);

        databaseManager.getWarService().save(war);

        for (var onlinePlayer : Bukkit.getOnlinePlayers()) {
            runWarStep("validating metadata of " + onlinePlayer.getName() + " after", war, () -> validateMetaData(onlinePlayer));
        }

        (new WarEndEvent(war)).callEvent();
    }

    public boolean removeParticipant(War war, GeopolObject participant) {

        if (Boolean.TRUE.equals(war.hasEnded()))
            return false;

        var participantId = participant.getUuid();
        boolean affected = false;
        String endReason = null;
        WarFaction endFaction = null;

        for (var faction : war.getWarFactions()) {
            if (participantId.equals(faction.getFactionLeaderId())) {
                endReason = "war-ended-by-removal.leader-removed";
                endFaction = faction;
            } else if (removeMember(faction, participant)) {
                affected = true;
                if (endReason == null && faction.getCountries().isEmpty() && faction.getSettlements().isEmpty()) {
                    endReason = "war-ended-by-removal.faction-empty";
                    endFaction = faction;
                }
            }
        }

        if (endReason == null) {
            var objectIds = getParticipantObjectIds(participant);
            var removedZones = war.getWarZones().stream().filter(z -> objectIds.contains(z.getGeopolObjectId())).toList();
            for (var zone : removedZones) {
                var owningFaction = zone.getFaction();
                removeWarZoneFromWar(war, zone);
                affected = true;

                if (owningFaction != null && war.getObjectiveWarZones().stream().noneMatch(z -> owningFaction.equals(z.getFaction()))) {
                    United.logger().info("Faction " + owningFaction.getName() + " lost its last war zone with the removal of "
                            + participant.getName() + " from war " + war.getTitle(), "UnitedWars");
                    endReason = "war-ended-by-removal.last-zone";
                    endFaction = owningFaction;
                    break;
                }
            }
        }

        if (endReason != null) {
            United.logger().info("Ending war " + war.getTitle() + " as a draw after removal of " + participant.getName(), "UnitedWars");
            United.messenger().broadcast(endReason, war.getCleanTitle(), participant.getCleanName(), endFaction.getCleanName());
            war.setWinningFaction(null);
            war.setWinningCondition(null);
            endWar(war);
            return true;
        }

        if (!affected)
            return false;

        if (participant instanceof Settlement settlement)
            war.getWarGoal().onSettlementRemoved(war, settlement);

        var players = getOnlinePlayers(participant);
        for (var player : players)
            war.removePlayer(player);
        war.refreshOnlinePlayerFactions();

        for (var player : players)
            validateMetaData(player);

        saveChangedData();
        return false;
    }

    private boolean removeMember(WarFaction faction, GeopolObject participant) {
        if (participant instanceof Country country && faction.hasCountry(country)) {
            faction.removeCountry(country);
            return true;
        }
        if (participant instanceof Settlement settlement && faction.hasSettlement(settlement)) {
            faction.removeSettlement(settlement);
            return true;
        }
        return false;
    }

    private Set<UUID> getParticipantObjectIds(GeopolObject participant) {
        Set<UUID> ids = new HashSet<>();
        ids.add(participant.getUuid());
        if (participant instanceof Country country) {
            for (var settlement : country.getSettlements())
                ids.add(settlement.getUuid());
        }
        return ids;
    }

    private Set<Player> getOnlinePlayers(GeopolObject participant) {
        List<Citizen> citizens = new ArrayList<>();
        if (participant instanceof Country country)
            citizens.addAll(country.getCitizens());
        else if (participant instanceof Settlement settlement)
            citizens.addAll(settlement.getCitizens());

        Set<Player> players = new LinkedHashSet<>();
        for (var citizen : citizens) {
            var player = Bukkit.getPlayer(citizen.getUuid());
            if (player != null)
                players.add(player);
        }
        return players;
    }

    public void validateMetaData(Player player) {
        WarMetaDataManager.instance().validateWarLivesMetaData(player);
        MilitaryRankManager.instance().validateMilitaryRank(player);
    }

    public boolean updatePlayerLists() {
        boolean changed = false;
        for (var war : registry.getWars()) {
            if (war.refreshOnlinePlayerFactions())
                changed = true;
        }
        return changed;
    }

    public boolean refreshPlayer(Player player) {
        if (!refreshingPlayers.add(player.getUniqueId()))
            return false;
        try {
            boolean changed = false;
            for (var war : registry.getWars()) {
                if (war.refreshPlayer(player))
                    changed = true;
            }
            return changed;
        } finally {
            refreshingPlayers.remove(player.getUniqueId());
        }
    }

    public GeopolAttribute getMobilisation(GeopolObject geopolObject) {
        return geopolObject.getAttribute("MOBILIZATION");
    }

    public void addWarZoneToWar(War war, WarZone warZone) {
        war.addWarZone(warZone);
        registry.addWarZone(warZone);

        databaseManager.getWarZoneService().insert(warZone);
        databaseManager.getWarService().save(war);
    }

    public void removeWarZoneFromWar(War war, WarZone warZone) {
        SiegeManager.instance().cleanupSiegeChunks(warZone);
        warZone.removeMarkers();
        if (Boolean.TRUE.equals(war.isActive()))
            warZone.restoreGriefZone();

        war.removeWarZone(warZone);
        registry.removeWarZone(warZone);
        databaseManager.getWarZoneService().deleteAsync(warZone);
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

}
