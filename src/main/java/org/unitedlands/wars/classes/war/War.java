package org.unitedlands.wars.classes.war;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.unitedlands.unitedlands.classes.Citizen;
import org.unitedlands.unitedlands.classes.Coordinates;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.classes.Settlement;
import org.unitedlands.classes.database.Identifiable;
import org.unitedlands.wars.managers.MilitaryRankManager;
import org.unitedlands.wars.classes.db.TrackedEntity;
import org.unitedlands.libs.ormlite.field.DataType;
import org.unitedlands.libs.ormlite.field.DatabaseField;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.unitedlands.utils.CoordinateUtils;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.classes.warcondition.WarConditionLastFactionAlive;
import org.unitedlands.wars.classes.wargoal.WarGoal;
import org.unitedlands.wars.classes.warzone.WarZone;
import org.unitedlands.wars.classes.warzone.WarZoneWarcamp;
import org.unitedlands.wars.events.WarScoreEvent;
import org.unitedlands.wars.managers.SiegeManager;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarRegistry;
import org.unitedlands.wars.managers.WarMetaDataManager;
import org.unitedlands.wars.utils.GeopolUtils;
import org.unitedlands.wars.utils.ReferenceSet;

import net.kyori.adventure.text.minimessage.MiniMessage;

public class War implements Identifiable, TrackedEntity {

    @DatabaseField(id = true, width = 36, canBeNull = false)
    private UUID uuid;
    @DatabaseField(canBeNull = false)
    private Long timestamp;

    @DatabaseField(canBeNull = false)
    private String title;
    @DatabaseField(width = 512, canBeNull = true)
    private String description;

    @DatabaseField(canBeNull = false, columnName = "war_goal_id")
    private String warGoalId;
    private transient WarGoal warGoal;

    @DatabaseField(width = 36, canBeNull = true, columnName = "winning_faction_id")
    private UUID winningFactionId;
    private transient WarFaction winningFaction;
    @DatabaseField(canBeNull = true, columnName = "winning_condition")
    private String winningCondition;

    @DatabaseField(canBeNull = false, columnName = "scheduled_begin_time")
    private Long scheduledBeginTime;
    @DatabaseField(canBeNull = false, columnName = "scheduled_end_time")
    private Long scheduledEndTime;
    @DatabaseField(canBeNull = true, columnName = "effective_end_time")
    private Long effectiveEndTime;

    @DatabaseField(columnName = "is_active")
    private Boolean active = false;
    @DatabaseField(columnName = "is_ended")
    private Boolean ended = false;

    @DatabaseField(width = 36, canBeNull = true, columnName = "war_target_id")
    private UUID warTargetId;

    @DatabaseField(dataType = DataType.LONG_STRING, columnName = "war_factions_serialized")
    private String warFactionsSerialized;
    private transient ReferenceSet<WarFaction> warFactions;

    @DatabaseField(dataType = DataType.LONG_STRING, columnName = "war_zones_serialized")
    private String warZonesSerialized;
    private transient ReferenceSet<WarZone> warZones;

    private transient Map<Player, WarFaction> playerFactions = new HashMap<>();
    private transient Map<WarFaction, Set<Player>> factionPlayers = new HashMap<>();

    private transient boolean stateChanged = false;

    public UUID getUuid() {
        return uuid;
    }

    public void setUuid(UUID uuid) {
        this.uuid = uuid;
    }

    public Long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Long timestamp) {
        this.timestamp = timestamp;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCleanTitle() {
        if (title == null)
            return null;
        return MiniMessage.miniMessage().escapeTags(title.replace("_", " "));
    }

    public String getSafeTitle() {
        if (title == null)
            return null;
        return MiniMessage.miniMessage().escapeTags(title);
    }

    public String getSafeDescription() {
        if (description == null)
            return "";
        return MiniMessage.miniMessage().escapeTags(description);
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public WarGoal getWarGoal() {
        if (warGoal == null && warGoalId != null)
            warGoal = WarRegistry.instance().getWarGoal(warGoalId);
        return warGoal;
    }

    public void setWarGoal(WarGoal warGoal) {
        this.warGoalId = warGoal.getId();
        this.warGoal = warGoal;
    }

    public WarFaction getWinningFaction() {
        if (winningFaction == null && winningFactionId != null)
            winningFaction = WarRegistry.instance().getWarFaction(winningFactionId);
        return winningFaction;
    }

    public void setWinningFaction(WarFaction faction) {
        if (faction == null) {
            this.winningFaction = null;
            this.winningFactionId = null;
            this.stateChanged = true;
            return;
        }
        this.winningFactionId = faction.getUuid();
        this.winningFaction = faction;
        this.stateChanged = true;
    }

    public String getWinningCondition() {
        return winningCondition;
    }

    public void setWinningCondition(String winningCondition) {
        this.winningCondition = winningCondition;
        this.stateChanged = true;
    }

    public Long getScheduledBeginTime() {
        return scheduledBeginTime;
    }

    public void setScheduledBeginTime(Long scheduledBeginTime) {
        this.scheduledBeginTime = scheduledBeginTime;
        this.stateChanged = true;
    }

    public Long getScheduledEndTime() {
        return scheduledEndTime;
    }

    public void setScheduledEndTime(Long scheduledEndTime) {
        this.scheduledEndTime = scheduledEndTime;
        this.stateChanged = true;
    }

    public Long getEffectiveEndTime() {
        return effectiveEndTime;
    }

    public void setEffectiveEndTime(Long effectiveEndTime) {
        this.effectiveEndTime = effectiveEndTime;
        this.stateChanged = true;
    }

    private transient boolean needsInsert = false;

    @Override
    public boolean needsInsert() {
        return needsInsert;
    }

    @Override
    public void setNeedsInsert(boolean needsInsert) {
        this.needsInsert = needsInsert;
    }

    @Override
    public boolean stateChanged() {
        return stateChanged;
    }

    @Override
    public void setStateChanged(boolean stateChanged) {
        this.stateChanged = stateChanged;
    }

    public Boolean isActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
        this.stateChanged = true;
    }

    public Boolean hasEnded() {
        return ended;
    }

    public void setEnded(Boolean ended) {
        this.ended = ended;
        this.stateChanged = true;
    }

    public UUID getWarTargetId() {
        return warTargetId;
    }

    public void setWarTargetId(UUID warTargetId) {
        this.warTargetId = warTargetId;
    }

    public boolean hasWarFaction(WarFaction warFaction) {
        return getWarFactions().contains(warFaction);
    }

    public void addWarFaction(WarFaction warFaction) {
        var c = new HashSet<>(getWarFactions());
        c.add(warFaction);
        setWarFactions(c);
    }

    public void removeWarFaction(WarFaction warFaction) {
        var c = new HashSet<>(getWarFactions());
        c.remove(warFaction);
        warFactionsRefs().forget(warFaction.getUuid());
        setWarFactions(c);
    }

    private ReferenceSet<WarFaction> warFactionsRefs() {
        if (this.warFactions == null)
            this.warFactions = new ReferenceSet<>(warFactionsSerialized, WarRegistry.instance()::getWarFaction, "war factions of war " + uuid);
        return this.warFactions;
    }

    public Set<WarFaction> getWarFactions() {
        return warFactionsRefs().get();
    }

    public Map<WarFactionRole, List<WarFaction>> getWarFactionMap() {
        return getWarFactions().stream().collect(Collectors.groupingBy(WarFaction::getRole));
    }

    public WarFaction getWarFaction(WarFactionRole role) {
        return getWarFactions().stream().filter(f -> f.getRole() == role).findFirst().orElse(null);
    }

    public void setWarFactions(Set<WarFaction> warFactions) {
        this.warFactionsSerialized = warFactionsRefs().replace(warFactions);
        this.stateChanged = true;
    }

    public boolean hasWarZone(WarZone warZone) {
        return getWarZones().contains(warZone);
    }

    public void addWarZone(WarZone warZone) {
        var c = new HashSet<>(getWarZones());
        c.add(warZone);
        setWarZones(c);
    }

    public void removeWarZone(WarZone warZone) {
        var c = new HashSet<>(getWarZones());
        c.remove(warZone);
        warZonesRefs().forget(warZone.getUuid());
        setWarZones(c);
    }

    private ReferenceSet<WarZone> warZonesRefs() {
        if (this.warZones == null)
            this.warZones = new ReferenceSet<>(warZonesSerialized, WarRegistry.instance()::getWarZone, "war zones of war " + uuid);
        return this.warZones;
    }

    public Set<WarZone> getWarZones() {
        return warZonesRefs().get();
    }

    public Set<WarZone> getObjectiveWarZones() {
        return getWarZones().stream().filter(WarZone::isObjective).collect(Collectors.toSet());
    }

    public void setWarZones(Set<WarZone> warZones) {
        this.warZonesSerialized = warZonesRefs().replace(warZones);
        this.stateChanged = true;
    }

    public static War create(WarGoal warGoal, GeopolObject declarer, GeopolObject target, String title, String description) {

        War war = new War();
        war.setUuid(UUID.randomUUID());
        war.setTitle(title);
        war.setDescription(description);
        war.setWarGoal(warGoal);
        war.setWarTargetId(target.getUuid());

        var goalSettings = warGoal.getSettings();
        if (goalSettings == null)
            return null;

        long warmup = goalSettings.warmupTime();
        long duration = goalSettings.duration();

        war.setTimestamp(System.currentTimeMillis());
        war.setScheduledBeginTime(System.currentTimeMillis() + (warmup * 1000));
        war.setScheduledEndTime(System.currentTimeMillis() + (warmup * 1000) + (duration * 1000));

        var factions = warGoal.createFactions(declarer, target, war);
        if (factions == null) {
            United.logger().error("Could not create war factions, cancelling war creation.");
            return null;
        }
        war.setWarFactions(factions);

        var warZones = warGoal.createWarZones(declarer, target, war);
        if (warZones == null || warZones.isEmpty()) {
            United.logger().error("Could not create war zones, cancelling war creation.");
            return null;
        }
        war.setWarZones(warZones);

        return war;
    }

    public WarZone createWarcamp(WarFaction faction) {
        var warcampZone = getWarGoal().createWarcampZone(this, faction);
        WarManager.instance().addWarZoneToWar(this, warcampZone);

        return warcampZone;
    }

    public WarZone getWarcamp(WarFaction faction) {
        return getWarZones().stream().filter(z -> z instanceof WarZoneWarcamp && z.getFaction().equals(faction)).findAny().orElse(null);
    }

    public void removeWarcamp(WarZone zone) {
        removeWarZone(zone);
    }

    public boolean canBeStarted() {
        var currentTime = System.currentTimeMillis();
        if (scheduledBeginTime <= currentTime && scheduledEndTime >= currentTime && !active) {
            return true;
        }
        return false;
    }

    public boolean canBeEnded() {

        if (Boolean.TRUE.equals(ended))
            return false;

        for (var faction : getWarFactions()) {
            if (!active || faction.hasLost())
                continue;

            for (var entry : faction.getLoseConditions().entrySet()) {

                var condition = WarRegistry.instance().getWarCondition(entry.getKey());
                if (condition == null) {
                    United.logger().error("Unknown condition: " + entry.getKey());
                    continue;
                }
                if (condition.evaluate(faction, entry.getValue())) {
                    faction.setLost(true);
                    break;
                }
            }
        }

        var remainingFactions = getWarFactions().stream().filter(f -> !f.hasLost()).toList();

        if (remainingFactions.isEmpty()) {
            setWinningFaction(null);
            return true;
        }

        if (remainingFactions.size() == 1) {
            var winner = remainingFactions.getFirst();
            var metCondition = active ? findMetWinCondition(winner) : null;
            setWinningFaction(winner);
            setWinningCondition(metCondition != null ? metCondition : WarConditionLastFactionAlive.ID);
            return true;
        }

        if (!active)
            return false;

        List<WarFaction> winners = new ArrayList<>();
        List<String> winningConditions = new ArrayList<>();

        for (var faction : remainingFactions) {
            var metCondition = findMetWinCondition(faction);
            if (metCondition != null) {
                winners.add(faction);
                winningConditions.add(metCondition);
            }
        }

        if (winners.size() == 1) {
            // Exactly one faction won
            setWinningFaction(winners.get(0));
            // Set winning condition, if one was met. If there is none, they won by highest
            // score.
            if (winningConditions.size() != 0) {
                setWinningCondition(winningConditions.get(0));
            }
            return true;
        } else if (winners.size() > 1) {
            setWinningFaction(null);
            return true;
        }

        if (scheduledEndTime <= System.currentTimeMillis()) {
            WarFaction winner = null;
            int highestScore = Integer.MIN_VALUE;
            for (var faction : remainingFactions) {
                if (faction.getScore() == highestScore) {
                    winner = null;
                } else if (faction.getScore() > highestScore) {
                    highestScore = faction.getScore();
                    winner = faction;
                }
            }
            setWinningFaction(winner);
            return true;
        }

        return false;
    }

    private String findMetWinCondition(WarFaction faction) {
        for (var entry : faction.getWinConditions().entrySet()) {
            var condition = WarRegistry.instance().getWarCondition(entry.getKey());
            if (condition == null) {
                United.logger().error("Unknown condition: " + entry.getKey());
                continue;
            }
            if (condition.evaluate(faction, entry.getValue()))
                return entry.getKey();
        }
        return null;
    }

    public void resolveWarGoal() {
        getWarGoal().resolve(this);
    }

    public boolean refreshOnlinePlayerFactions() {

        boolean changed = playerFactions.keySet().removeIf(p -> !p.isOnline());
        if (changed) {
            for (var factionPlayerList : factionPlayers.values())
                factionPlayerList.removeIf(p -> !p.isOnline());
        }

        for (var player : Bukkit.getServer().getOnlinePlayers()) {
            if (refreshPlayer(player))
                changed = true;
        }

        return changed;
    }

    public boolean refreshPlayer(Player player) {

        var current = playerFactions.get(player);
        var expected = player.isOnline() ? getEligibleFaction(player) : null;
        if (Objects.equals(current, expected))
            return false;

        if (current != null)
            removePlayer(player);

        if (expected != null) {
            playerFactions.put(player, expected);
            factionPlayers.computeIfAbsent(expected, v -> new HashSet<>()).add(player);

            WarMetaDataManager.instance().addWarLives(player, this);
            WarMetaDataManager.instance().addFactionPermission(player, expected);
        }

        return true;
    }

    private WarFaction getEligibleFaction(Player player) {
        var citizen = UnitedLandsDataManager.instance().getCitizen(player);
        if (citizen == null)
            return null;
        if (!MilitaryRankManager.instance().hasMilitaryRank(citizen))
            return null;
        return getFaction(citizen);
    }

    public void awardActivityScores() {

        var activityPoints = UnitedWarsConfig.get().scoreSettings().activity();
        if (activityPoints == 0)
            return;

        for (var player : new ArrayList<>(playerFactions.keySet())) {

            var faction = playerFactions.get(player);
            if (faction == null || !player.isOnline())
                continue;

            var playerChunkCoords = CoordinateUtils.locationToChunkCoordinates(player.getLocation());
            var warZone = getWarZoneForChunk(playerChunkCoords);

            // Only award activity points if a player is in a war zone and that war zone
            // does NOT belong to the player's faction
            if (warZone == null)
                continue;
            if (faction.equals(warZone.getOccupier()))
                continue;
            if (WarMetaDataManager.instance().getWarLives(player, this) <= 0)
                continue;

            var activityScoreEvent = new WarScoreEvent(this, player, faction, WarScoreType.ACTIVITY, activityPoints);
            activityScoreEvent.callEvent();
        }

    }

    public void updateSiegesInWarZones() {

        var overrideActivityRequirement = UnitedWarsConfig.get().siegeSettings().overrideActivityRequirement();

        for (var warZone : getWarZones()) {
            warZone.checkOccupation();
            if (warZone.isOccupied())
                continue;
            if (overrideActivityRequirement || warZone.getFaction() == null) {
                warZone.setSiegeEnabled(true);
            } else {
                var toggle = getFactionPlayers(warZone.getFaction()).size() > 0;
                United.logger().info("Toggling sieges for faction " + warZone.getFaction().getName() + " in zone " + warZone.getUuid() + " to " + toggle);
                warZone.setSiegeEnabled(toggle);
            }
        }

    }

    private WarFaction getFaction(Citizen citizen) {
        var settlement = citizen.getSettlement();
        if (settlement != null) {
            for (var faction : getWarFactions()) {
                if (faction.getSettlements().contains(settlement))
                    return faction;
            }
            if (settlement.hasCountry()) {
                var country = settlement.getCountry();
                for (var faction : getWarFactions()) {
                    if (faction.getCountries().contains(country))
                        return faction;
                }
            }
        }
        for (var faction : getWarFactions()) {
            if (faction.getMercenaries().contains(citizen))
                return faction;
        }
        return null;
    }

    public Set<Player> getFactionPlayers(WarFaction faction) {
        if (faction == null)
            return new HashSet<>();
        return factionPlayers.computeIfAbsent(faction, v -> new HashSet<>());
    }

    public boolean isPlayerInWar(Player player) {
        return playerFactions.containsKey(player);
    }

    public WarFaction getPlayerFaction(Player player) {
        return playerFactions.get(player);
    }

    public String getWorldName() {
        var target = GeopolUtils.getGeopolObject(warTargetId);
        return target != null ? target.getWorldName() : null;
    }

    public boolean isParticipant(GeopolObject geopolObject) {
        for (var faction : getWarFactions()) {
            if (geopolObject instanceof Country country) {
                if (faction.getCountries().contains(country))
                    return true;
                if (faction.getSettlements().stream().anyMatch(s -> country.equals(s.getCountry())))
                    return true;
            } else if (geopolObject instanceof Settlement settlement) {
                if (faction.getSettlements().contains(settlement))
                    return true;
                if (settlement.getCountry() != null && faction.getCountries().contains(settlement.getCountry()))
                    return true;
            }
        }
        return false;
    }

    public boolean isDirectParticipant(GeopolObject geopolObject) {
        if (geopolObject instanceof Settlement settlement)
            return getWarFactions().stream().anyMatch(f -> f.getSettlements().contains(settlement));
        return isParticipant(geopolObject);
    }

    public boolean isCitizenParticipant(Citizen citizen) {
        var settlement = citizen.getSettlement();
        if (settlement != null && isParticipant(settlement))
            return true;
        return getWarFactions().stream().anyMatch(f -> f.getMercenaries().contains(citizen));
    }

    public void removePlayer(Player player) {
        var faction = playerFactions.remove(player);
        if (faction == null)
            return;
        var factionPlayerList = factionPlayers.get(faction);
        if (factionPlayerList != null)
            factionPlayerList.remove(player);
        SiegeManager.instance().removePlayerFromSiegeChunks(player, this);
        if (player.isOnline())
            WarMetaDataManager.instance().removeFactionPermission(player, faction);
    }

    public void removeAllPlayers() {
        for (var player : new ArrayList<>(playerFactions.keySet()))
            removePlayer(player);
    }

    public boolean hasChunkInWarZone(Coordinates coords) {
        return getWarZoneForChunk(coords) != null;
    }

    public WarZone getWarZoneForChunk(Coordinates coords) {
        for (var zone : getWarZones()) {
            if (zone.isInArea(coords))
                return zone;
        }
        return null;
    }

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = 1;
        result = prime * result + ((uuid == null) ? 0 : uuid.hashCode());
        return result;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj)
            return true;
        if (obj == null)
            return false;
        if (getClass() != obj.getClass())
            return false;
        War other = (War) obj;
        if (uuid == null) {
            if (other.uuid != null)
                return false;
        } else if (!uuid.equals(other.uuid))
            return false;
        return true;
    }

}
