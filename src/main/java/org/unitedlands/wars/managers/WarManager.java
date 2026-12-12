package org.unitedlands.wars.managers;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.unitedlands.unitedlands.classes.Citizen;
import org.unitedlands.unitedlands.classes.Coordinates;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.classes.GeopolAttribute;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.classes.Region;
import org.unitedlands.unitedlands.classes.Settlement;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.unitedlands.utils.CoordinateUtils;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.classes.war.WarFactionRole;
import org.unitedlands.wars.classes.warcondition.WarConditionLastFactionAlive;
import org.unitedlands.wars.classes.warcondition.WarConditionOwnAllWarZones;
import org.unitedlands.wars.classes.warcondition.WarConditionOwnMinimumWarZones;
import org.unitedlands.wars.classes.warcondition.WarConditionOwnNoWarZones;
import org.unitedlands.wars.classes.warcondition.WarConditionReachScore;
import org.unitedlands.wars.classes.warcondition.WarCondition;
import org.unitedlands.wars.classes.wargoal.WarGoalClaimDispute;
import org.unitedlands.wars.classes.wargoal.WarGoalConquest;
import org.unitedlands.wars.classes.wargoal.WarGoalRevolt;
import org.unitedlands.wars.classes.wargoal.WarGoalSkirmish;
import org.unitedlands.wars.classes.wargoal.WarGoalSubjugation;
import org.unitedlands.wars.classes.wargoal.WarGoal;
import org.unitedlands.wars.classes.warzone.WarZone;
import org.unitedlands.wars.events.WarEndEvent;
import org.unitedlands.wars.events.WarPreRegisterEvent;
import org.unitedlands.wars.events.WarPreStartEvent;
import org.unitedlands.wars.events.WarRegisteredEvent;
import org.unitedlands.wars.events.WarStartEvent;
import org.unitedlands.wars.utils.GeopolUtils;
import org.unitedlands.wars.utils.WarcampUtils;

public class WarManager {

    private static WarManager instance;

    public static final String DEFAULT_MILITARY_RANK = "default";
    public static final String DRAW = "DRAW";
    private static final Pattern FACTION_NAME_PATTERN = Pattern.compile("[A-Za-z0-9_]{3,24}");
    private static final Pattern WAR_TITLE_PATTERN = Pattern.compile("[A-Za-z0-9_'\\-]{3,40}");

    public static WarManager instance() {
        return instance;
    }

    private final DatabaseManager databaseManager;

    private Map<String, WarGoal> warGoals = new HashMap<>();
    private Map<String, WarCondition> warConditions = new HashMap<>();

    private Map<UUID, War> pendingWars = new HashMap<>();
    private Map<UUID, War> activeWars = new HashMap<>();
    private Map<UUID, WarFaction> warFactions = new HashMap<>();
    private Map<UUID, WarZone> warZones = new HashMap<>();

    private final Set<UUID> refreshingPlayers = new HashSet<>();

    public WarManager(DatabaseManager databaseManager) {
        instance = this;
        this.databaseManager = databaseManager;

        initializeWarGoals();
        initializeWarConditions();
    }

    private void initializeWarGoals() {
        for (var warGoal : List.of(new WarGoalSkirmish(), new WarGoalRevolt(), new WarGoalClaimDispute(), new WarGoalConquest(),
                new WarGoalSubjugation())) {
            warGoals.put(warGoal.getId(), warGoal);
        }
    }

    private void initializeWarConditions() {
        for (var warCondition : List.of(new WarConditionReachScore(), new WarConditionOwnNoWarZones(), new WarConditionOwnMinimumWarZones(),
                new WarConditionOwnAllWarZones(), new WarConditionLastFactionAlive())) {
            warConditions.put(warCondition.getId(), warCondition);
        }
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
            var renamed = ensureUniqueWarTitle(war);
            if (war.isActive()) {
                activeWars.put(war.getUuid(), war);
            } else {
                pendingWars.put(war.getUuid(), war);
            }
            if (renamed)
                databaseManager.getWarService().save(war);
        }
        United.logger().info("Loaded " + getWars().size() + " war(s) from the database.", "UnitedWars");

    }

    private void buildWarfactions(List<WarFaction> loadedWarFactions) {
        for (var faction : loadedWarFactions) {
            var war = faction.getWar();
            if (war == null) {
                // Faction belongs to an ended war
                continue;
            }
            if (addWarFaction(faction))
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
                addWarZone(settlementZone);
                break;
            case "region":
                var regionZone = zone.asRegiontWarZone();
                regionZone.generateAreas();
                if (war.isActive())
                    regionZone.renderMarkers();
                addWarZone(regionZone);
                break;
            case "warcamp":
                var warcampZone = zone.asWarcampWarZone();
                warcampZone.generateAreas();
                if (war.isActive())
                    warcampZone.renderMarkers();
                addWarZone(warcampZone);
                break;
            }

            var cachedZone = getWarZone(zone.getUuid());
            if (cachedZone != null)
                cachedZone.setStateChanged(false);
        }
        United.logger().info("Loaded " + loadedWarZones.size() + " war zone(s) from the database.", "UnitedWars");

    }

    public void handleWars() {

        var now = System.currentTimeMillis();
        var expiredWars = pendingWars.values().stream().filter(w -> w.getScheduledEndTime() < now).toList();
        for (var expiredWar : expiredWars) {
            United.logger().warning("War " + expiredWar.getTitle() + " passed its scheduled end before it could start, ending it as a draw.", "UnitedWars");
            endWar(expiredWar);
        }

        Set<War> dueWars = new HashSet<>();
        for (War war : pendingWars.values()) {
            if (war.canBeStarted()) {
                dueWars.add(war);
            }
        }

        Set<War> startingWars = new HashSet<>();
        for (var dueWar : dueWars) {
            var startResult = validateWarStart(dueWar);
            if (!startResult.valid()) {
                United.logger().warning("War " + dueWar.getTitle() + " failed its start validation, ending it as a draw: " + startResult.message(), "UnitedWars");
                United.messenger().broadcast("war-start.cancelled", dueWar.getCleanTitle(), startResult.message());
                endWar(dueWar);
                continue;
            }
            startingWars.add(dueWar);
        }

        for (var startingWar : startingWars) {
            pendingWars.remove(startingWar.getUuid());
            activeWars.put(startingWar.getUuid(), startingWar);
        }

        for (War war : startingWars) {
            startWar(war);
        }

        Set<War> endingWars = new HashSet<>();
        for (War war : activeWars.values()) {
            war.awardActivityScores();
            if (war.canBeEnded()) {
                endingWars.add(war);
            }
        }

        for (var endingWar : endingWars) {
            activeWars.remove(endingWar.getUuid());
        }

        for (War war : endingWars) {
            endWar(war);
        }

        saveChangedData();
    }

    public void saveChangedData() {
        for (var war : getWars())
            databaseManager.getWarService().saveIfChanged(war);
        for (var warZone : warZones.values())
            databaseManager.getWarZoneService().saveIfChanged(warZone);
        for (var warFaction : warFactions.values())
            databaseManager.getWarFactionService().saveIfChanged(warFaction);
    }

    public void updateTownImmunities() {
        var dataManager = UnitedLandsDataManager.instance();
        List<GeopolObject> geopolObjects = new ArrayList<>(dataManager.getCountries());
        geopolObjects.addAll(dataManager.getSettlements());

        for (var geopolObject : geopolObjects) {
            if (WarMetaDataManager.instance().removeExpiredWarImmunity(geopolObject))
                United.messenger().broadcast("war-immunity-expired", geopolObject.getCleanName());
        }
    }

    private void grantWarImmunities(War war) {
        var winner = war.getWinningFaction();
        if (winner == null)
            return;

        var expiresAt = System.currentTimeMillis() + UnitedWarsConfig.get().warImmunityDuration() * 60_000L;
        var dataManager = UnitedLandsDataManager.instance();

        for (var faction : war.getWarFactions()) {
            if (faction.equals(winner) || faction.getRole() != WarFactionRole.DEFENDER)
                continue;
            for (var country : faction.getCountries()) {
                if (dataManager.getCountry(country.getUuid()) != null)
                    WarMetaDataManager.instance().grantWarImmunity(country, expiresAt);
            }
            for (var settlement : faction.getSettlements()) {
                if (dataManager.getSettlement(settlement.getUuid()) != null)
                    WarMetaDataManager.instance().grantWarImmunity(settlement, expiresAt);
            }
        }
    }

    public WarGoal.ValidationResult registerWar(War war) {

        var target = GeopolUtils.getGeopolObject(war.getWarTargetId());
        if (target != null) {
            var targetResult = validateTargetConflicts(target, war.getUuid());
            if (!targetResult.valid())
                return targetResult;
        }

        var overlapResult = validateZoneOverlap(war);
        if (!overlapResult.valid())
            return overlapResult;

        WarPreRegisterEvent warPreRegisterEvent = new WarPreRegisterEvent(war);
        warPreRegisterEvent.callEvent();
        if (warPreRegisterEvent.isCancelled() || !warPreRegisterEvent.isValid()) {
            var message = warPreRegisterEvent.getValidationMessage();
            if (message == null)
                message = United.messenger().get("errors.war-registration-cancelled");
            return new WarGoal.ValidationResult(false, message);
        }

        pendingWars.put(war.getUuid(), war);

        // Cache war factions and war zones
        for (var faction : war.getWarFactions())
            addWarFaction(faction);
        for (var zone : war.getWarZones())
            addWarZone(zone);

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

        war.resolveWarGoal();
        grantWarImmunities(war);

        SiegeManager.instance().cleanupSiegeChunks(war);

        // Clear cache and database for war factions and war zones
        for (var faction : war.getWarFactions()) {

            if (faction.getWarCampLocation() != null)
                WarcampUtils.removeWarcamp(faction.getWarCampLocation());

            warFactions.remove(faction.getUuid());
            databaseManager.getWarFactionService().deleteAsync(faction);
        }
        for (var zone : war.getWarZones()) {
            warZones.remove(zone.getUuid());
            databaseManager.getWarZoneService().deleteAsync(zone);
        }

        // Restore griefable areas
        for (var warZone : war.getWarZones()) {
            warZone.removeMarkers();
            if (wasStarted)
                warZone.restoreGriefZone();
        }

        activeWars.remove(war.getUuid());
        pendingWars.remove(war.getUuid());

        databaseManager.getWarService().save(war);

        for (var onlinePlayer : Bukkit.getOnlinePlayers()) {
            validateMetaData(onlinePlayer);
        }

        (new WarEndEvent(war)).callEvent();
    }

    public boolean anyWarsPending() {
        return pendingWars.size() > 0;
    }

    public boolean anyWarsActive() {
        return activeWars.size() > 0;
    }

    public void validateMetaData(Player player) {
        WarMetaDataManager.instance().validateWarLivesMetaData(player);
        WarMetaDataManager.instance().validateFactionPermissions(player);
        WarMetaDataManager.instance().validateMilitaryRankMetaData(player);
    }

    public boolean updatePlayerLists() {
        boolean changed = false;
        for (var war : getWars()) {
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
            for (var war : getWars()) {
                if (war.refreshPlayer(player))
                    changed = true;
            }
            return changed;
        } finally {
            refreshingPlayers.remove(player.getUniqueId());
        }
    }

    public List<String> getLedFactionNames(CommandSender sender) {
        if (!(sender instanceof Player player))
            return null;
        return warFactions.values().stream()
                .filter(f -> f.isFactionLeader(player.getUniqueId()))
                .map(WarFaction::getName)
                .toList();
    }

    public boolean isCitizenInActiveWar(Citizen citizen) {
        return activeWars.values().stream().anyMatch(w -> w.isCitizenParticipant(citizen));
    }

    public GeopolAttribute getMobilisation(GeopolObject geopolObject) {
        return geopolObject.getAttribute("MOBILIZATION");
    }

    public boolean isWarTarget(UUID geopolObjectId) {
        return getWars().stream().anyMatch(w -> !Boolean.TRUE.equals(w.hasEnded()) && geopolObjectId.equals(w.getWarTargetId()));
    }

    public boolean canDeclareFor(Citizen citizen, GeopolObject declarer, String requiredRank) {
        if (declarer instanceof Settlement settlement)
            return settlement.equals(citizen.getSettlement()) && citizen.hasSettlementRank(requiredRank);
        if (declarer instanceof Country country)
            return country.equals(citizen.getCountry()) && citizen.hasCountryRank(requiredRank);
        return false;
    }

    public String validateMercenary(WarFaction faction, Citizen citizen, Player player) {
        if (getWarFaction(faction.getUuid()) == null)
            return "faction-gone";
        if (faction.getMercenaries().contains(citizen))
            return "already-mercenary";
        if (faction.getMercenaryCount() >= faction.getMaxMercenaries())
            return "limit-reached";
        if (citizen.hasSettlement() && faction.getWar().isParticipant(citizen.getSettlement()))
            return "participant";
        if (!getPlayerWars(player).isEmpty())
            return "player-in-war";
        if (!citizenHasMilitaryRank(citizen))
            return "no-military-rank";
        return null;
    }

    public WarGoal.ValidationResult validateInvite(WarFaction faction, GeopolObject receiver) {
        var war = faction.getWar();
        if (getWarFaction(faction.getUuid()) == null || war == null || Boolean.TRUE.equals(war.hasEnded()))
            return new WarGoal.ValidationResult(false, United.messenger().get("errors.invite.war-ended"));

        if (Boolean.TRUE.equals(war.isActive()) && !UnitedWarsConfig.get().allowInvitesDuringWar())
            return new WarGoal.ValidationResult(false, United.messenger().get("errors.invite.war-active"));

        if (war.isDirectParticipant(receiver))
            return new WarGoal.ValidationResult(false, United.messenger().get("errors.invite.already-participant", receiver.getCleanName()));

        if (hasMercenariesInWar(war, receiver))
            return new WarGoal.ValidationResult(false, United.messenger().get("errors.invite.has-mercenaries", receiver.getCleanName()));

        return war.getWarGoal().validateInvite(faction, receiver);
    }

    private boolean hasMercenariesInWar(War war, GeopolObject receiver) {
        for (var warFaction : war.getWarFactions()) {
            for (var mercenary : warFaction.getMercenaries()) {
                var settlement = mercenary.getSettlement();
                if (settlement == null)
                    continue;
                if (receiver.equals(settlement) || receiver.equals(settlement.getCountry()))
                    return true;
            }
        }
        return false;
    }

    public void addMercenary(WarFaction faction, Citizen citizen) {
        faction.addMercenary(citizen);
        databaseManager.getWarFactionService().save(faction);
        faction.getWar().refreshOnlinePlayerFactions();
    }

    public void removeMercenary(WarFaction faction, Citizen citizen) {
        faction.removeMercenary(citizen);
        databaseManager.getWarFactionService().save(faction);

        var player = Bukkit.getPlayer(citizen.getUuid());
        if (player == null)
            return;

        var war = faction.getWar();
        if (faction.equals(war.getPlayerFaction(player))) {
            war.removePlayer(player);
            WarMetaDataManager.instance().removeFactionPermission(player, faction);
        }
        war.refreshOnlinePlayerFactions();
    }

    public void removeConflictingMercenaries(War war) {
        for (var faction : war.getWarFactions()) {
            for (var mercenary : new ArrayList<>(faction.getMercenaries())) {
                if (!mercenary.hasSettlement() || !war.isParticipant(mercenary.getSettlement()))
                    continue;

                removeMercenary(faction, mercenary);
                United.logger().info("Removed mercenary " + mercenary.getName() + " from faction " + faction.getName()
                        + " because their settlement or country joined the war " + war.getTitle(), "UnitedWars");

                var player = Bukkit.getPlayer(mercenary.getUuid());
                if (player != null)
                    United.messenger().send(player, "player.mercenary.remove.home-joined", faction.getCleanName(), war.getCleanTitle());
            }
        }
    }

    public boolean citizenHasMilitaryRank(Citizen citizen) {
        return !getCitizenMilitaryRank(citizen).equals(DEFAULT_MILITARY_RANK);
    }

    public String getCitizenMilitaryRank(Citizen citizen) {
        var rank = WarMetaDataManager.instance().getMilitaryRank(citizen);
        if (rank == null || !UnitedWarsConfig.get().militaryRanks().has(rank))
            return DEFAULT_MILITARY_RANK;
        return rank;
    }

    public List<String> getAssignableMilitaryRanks() {
        return UnitedWarsConfig.get().militaryRanks().keys().stream()
                .filter(rank -> !rank.equals(DEFAULT_MILITARY_RANK))
                .collect(Collectors.toList());
    }

    public boolean isAssignableMilitaryRank(String rank) {
        return !rank.equals(DEFAULT_MILITARY_RANK) && UnitedWarsConfig.get().militaryRanks().has(rank);
    }

    public Set<Citizen> getMilitaryRankScopeMembers(Citizen citizen) {
        var country = citizen.getCountry();
        if (country != null)
            return country.getCitizens();
        var settlement = citizen.getSettlement();
        return settlement != null ? settlement.getCitizens() : Set.of();
    }

    public boolean shareMilitaryRankScope(Citizen citizen, Citizen other) {
        var country = citizen.getCountry();
        if (country != null)
            return country.equals(other.getCountry());
        var settlement = citizen.getSettlement();
        return settlement != null && settlement.equals(other.getSettlement());
    }

    public Citizen getUniqueMilitaryRankHolder(Citizen target, String rank) {
        var rankSettings = UnitedWarsConfig.get().militaryRanks().get(rank);
        if (rankSettings == null || !rankSettings.unique())
            return null;
        for (var citizen : getMilitaryRankScopeMembers(target)) {
            if (!citizen.equals(target) && getCitizenMilitaryRank(citizen).equals(rank))
                return citizen;
        }
        return null;
    }

    public List<String> getWarGoalIds() {
        return warGoals.keySet().stream().collect(Collectors.toList());
    }

    public WarGoal getWarGoal(String id) {
        return warGoals.get(id);
    }

    public WarCondition getWarCondition(String id) {
        return warConditions.get(id);
    }

    public Collection<War> getWars() {
        var allWars = new ArrayList<>(activeWars.values());
        allWars.addAll(pendingWars.values());
        return allWars;
    }

    public boolean isInWar(GeopolObject geopolObject) {
        if (geopolObject == null)
            return false;
        return getWars().stream().anyMatch(w -> !Boolean.TRUE.equals(w.hasEnded()) && w.isParticipant(geopolObject));
    }

    public Collection<War> getActiveWars() {
        return activeWars.values();
    }

    public Collection<War> getPendingWars() {
        return pendingWars.values();
    }

    public War getWar(UUID id) {
        if (pendingWars.containsKey(id))
            return pendingWars.get(id);
        if (activeWars.containsKey(id))
            return activeWars.get(id);
        return null;
    }

    public boolean isValidWarTitle(String title) {
        return title != null && WAR_TITLE_PATTERN.matcher(title).matches();
    }

    public boolean isWarTitleAvailable(String title, War except) {
        return getWars().stream().noneMatch(w -> w != except && title.equalsIgnoreCase(w.getTitle()));
    }

    private boolean ensureUniqueWarTitle(War war) {
        var base = war.getTitle();
        if (base == null || isWarTitleAvailable(base, war))
            return false;

        var suffix = 2;
        while (!isWarTitleAvailable(base + "_" + suffix, war))
            suffix++;

        United.logger().info("War title " + base + " is already in use, renaming to " + base + "_" + suffix, "UnitedWars");
        war.setTitle(base + "_" + suffix);
        return true;
    }

    public War getWar(String title) {
        var pending = pendingWars.values().stream().filter(w -> title.equalsIgnoreCase(w.getTitle())).findFirst().orElse(null);
        if (pending != null)
            return pending;
        var active = activeWars.values().stream().filter(w -> title.equalsIgnoreCase(w.getTitle())).findFirst().orElse(null);
        if (active != null)
            return active;
        return null;
    }

    public List<String> getPendingWarTitles() {
        return pendingWars.values().stream().map(War::getTitle).collect(Collectors.toList());
    }

    public List<String> getActiveWarTitles() {
        return activeWars.values().stream().map(War::getTitle).collect(Collectors.toList());
    }

    public List<String> getWarTitles() {
        var titles = getPendingWarTitles();
        titles.addAll(getActiveWarTitles());
        return titles;
    }

    public boolean addWarFaction(WarFaction faction) {
        var renamed = ensureUniqueFactionName(faction);
        warFactions.put(faction.getUuid(), faction);
        return renamed;
    }

    public boolean isValidFactionName(String name) {
        return name != null && FACTION_NAME_PATTERN.matcher(name).matches();
    }

    public boolean isFactionNameAvailable(String name, WarFaction except) {
        if (name.equalsIgnoreCase(DRAW))
            return false;
        return warFactions.values().stream().noneMatch(f -> f != except && name.equalsIgnoreCase(f.getName()));
    }

    private boolean ensureUniqueFactionName(WarFaction faction) {
        var base = faction.getName();
        if (isFactionNameAvailable(base, faction))
            return false;

        var suffix = 2;
        while (!isFactionNameAvailable(base + "_" + suffix, faction))
            suffix++;

        United.logger().info("Faction name " + base + " is already in use, renaming to " + base + "_" + suffix, "UnitedWars");
        faction.setName(base + "_" + suffix);
        return true;
    }

    public void removeWarFaction(WarFaction faction) {
        warFactions.remove(faction.getUuid());
    }

    public List<String> getWarFactionNames() {
        return warFactions.values().stream().map(WarFaction::getName).toList();
    }

    public WarFaction getWarFaction(UUID id) {
        return warFactions.get(id);
    }

    public WarFaction getWarFaction(String name) {
        return warFactions.values().stream().filter(f -> name.equalsIgnoreCase(f.getName())).findFirst().orElse(null);
    }

    public void addWarZone(WarZone warZone) {
        warZones.put(warZone.getUuid(), warZone);
    }

    public Collection<WarZone> getWarZones() {
        return warZones.values();
    }

    public WarZone findOverlappingWarZone(Collection<WarZone> zones, UUID ownWarId) {
        for (var existing : warZones.values()) {
            if (ownWarId.equals(existing.getWarId()))
                continue;
            for (var zone : zones) {
                if (zone.getArea().stream().anyMatch(existing::isInArea))
                    return existing;
            }
        }
        return null;
    }

    public WarGoal.ValidationResult validateWarSetup(WarGoal warGoal, GeopolObject declarer, GeopolObject target) {
        var war = War.create(warGoal, declarer, target, null, null);
        if (war == null)
            return new WarGoal.ValidationResult(false, United.messenger().get("errors.war-setup-failed"));
        return validateZoneOverlap(war);
    }

    private WarGoal.ValidationResult validateZoneOverlap(War war) {
        var overlappingZone = findOverlappingWarZone(war.getWarZones(), war.getUuid());
        if (overlappingZone == null)
            return new WarGoal.ValidationResult(true, null);

        var otherWar = overlappingZone.getWar();
        var otherTitle = otherWar != null ? otherWar.getCleanTitle() : "?";
        return new WarGoal.ValidationResult(false, United.messenger().get("errors.war-zone-overlap", otherTitle));
    }

    private WarGoal.ValidationResult validateTargetConflicts(GeopolObject target, UUID ownWarId) {
        Set<UUID> conflictingTargetIds = new HashSet<>();
        conflictingTargetIds.add(target.getUuid());
        if (target instanceof Settlement settlement && settlement.getRegion() != null)
            conflictingTargetIds.add(settlement.getRegion().getUuid());
        if (target instanceof Region region) {
            for (var settlement : region.getSettlements())
                conflictingTargetIds.add(settlement.getUuid());
        }

        for (var war : getWars()) {
            if (war.getUuid().equals(ownWarId) || Boolean.TRUE.equals(war.hasEnded()))
                continue;
            if (conflictingTargetIds.contains(war.getWarTargetId()))
                return new WarGoal.ValidationResult(false, United.messenger().get("errors.target-in-war", target.getCleanName(), war.getCleanTitle()));
        }
        return new WarGoal.ValidationResult(true, null);
    }

    public WarGoal.ValidationResult validateWarZoneAvailability(GeopolObject declarer, GeopolObject target) {
        if (declarer instanceof Settlement settlement && getWarZoneOf(settlement.getUuid(), null) != null)
            return engagedResult(settlement);

        return validateAvailability(target, null);
    }

    public WarGoal.ValidationResult validateJoinAvailability(War war, Settlement settlement) {
        var settlementResult = validateAvailability(settlement, war.getUuid());
        if (!settlementResult.valid())
            return settlementResult;

        var region = settlement.getRegion();
        if (region != null)
            return validateAvailability(region, war.getUuid());

        return new WarGoal.ValidationResult(true, null);
    }

    private WarGoal.ValidationResult validateAvailability(GeopolObject geopolObject, UUID ownWarId) {
        var targetResult = validateTargetConflicts(geopolObject, ownWarId);
        if (!targetResult.valid())
            return targetResult;

        if (geopolObject instanceof Settlement settlement) {
            if (getWarZoneOf(settlement.getUuid(), ownWarId) != null)
                return engagedResult(settlement);
            var region = settlement.getRegion();
            if (region != null && getWarZoneOf(region.getUuid(), ownWarId) != null)
                return engagedResult(region);
        }

        if (geopolObject instanceof Region region) {
            if (getWarZoneOf(region.getUuid(), ownWarId) != null)
                return engagedResult(region);
            for (var settlement : region.getSettlements()) {
                if (getWarZoneOf(settlement.getUuid(), ownWarId) != null)
                    return engagedResult(settlement);
            }
        }

        return new WarGoal.ValidationResult(true, null);
    }

    private WarZone getWarZoneOf(UUID geopolObjectId, UUID ownWarId) {
        return warZones.values().stream()
                .filter(z -> geopolObjectId.equals(z.getGeopolObjectId()))
                .filter(z -> ownWarId == null || !ownWarId.equals(z.getWarId()))
                .findFirst().orElse(null);
    }

    private WarGoal.ValidationResult engagedResult(GeopolObject geopolObject) {
        return new WarGoal.ValidationResult(false, United.messenger().get("errors.already-war-zone", geopolObject.getCleanName()));
    }

    public void addWarZoneToWar(War war, WarZone warZone) {
        war.addWarZone(warZone);
        addWarZone(warZone);

        databaseManager.getWarZoneService().insert(warZone);
        databaseManager.getWarService().save(war);
    }

    public void removeWarZone(WarZone warZone) {
        warZones.remove(warZone.getUuid());
    }

    public void removeWarZoneFromWar(War war, WarZone warZone) {
        SiegeManager.instance().cleanupSiegeChunks(warZone);
        warZone.removeMarkers();
        if (Boolean.TRUE.equals(war.isActive()))
            warZone.restoreGriefZone();

        war.removeWarZone(warZone);
        removeWarZone(warZone);
        databaseManager.getWarZoneService().deleteAsync(warZone);
    }

    public WarZone getWarZone(UUID id) {
        return warZones.get(id);
    }

    public WarZone getWarZone(Coordinates coords) {
        return warZones.values().stream().filter(z -> z.isInArea(coords)).findAny().orElse(null);
    }

    public boolean isLocationInWarZone(Location location) {
        var coords = CoordinateUtils.locationToChunkCoordinates(location);
        return isChunkInWarZone(coords);
    }

    public boolean isChunkInWarZone(Coordinates coords) {
        return warZones.values().stream().anyMatch(z -> z.isInArea(coords));
    }

    public boolean isLocationInActivePlayerWarzone(Player player, Location location) {
        if (!anyWarsActive())
            return false;

        var coords = CoordinateUtils.locationToChunkCoordinates(location);
        for (var war : activeWars.values()) {
            if (war.isPlayerInWar(player) && war.hasChunkInWarZone(coords))
                return true;
        }
        return false;
    }

    public Set<War> getPendingPlayerWars(Player player) {
        return pendingWars.values().stream().filter(w -> w.isPlayerInWar(player)).collect(Collectors.toSet());
    }

    public Set<War> getActivePlayerWars(Player player) {
        return activeWars.values().stream().filter(w -> w.isPlayerInWar(player)).collect(Collectors.toSet());
    }

    public Set<War> getPlayerWars(Player player) {
        var wars = getPendingPlayerWars(player);
        wars.addAll(getActivePlayerWars(player));
        return wars;
    }

    public WarZone getActivePlayerWarZone(Player player, Coordinates coords) {
        var warZone = getWarZone(coords);
        if (warZone != null) {
            if (getActivePlayerWars(player).stream().anyMatch(w -> w.hasChunkInWarZone(coords)))
                return warZone;
        }
        return null;
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

}
