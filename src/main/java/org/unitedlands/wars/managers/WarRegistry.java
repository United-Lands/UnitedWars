package org.unitedlands.wars.managers;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.unitedlands.unitedlands.classes.Citizen;
import org.unitedlands.unitedlands.classes.Coordinates;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.utils.CoordinateUtils;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.classes.warcondition.WarCondition;
import org.unitedlands.wars.classes.warcondition.WarConditionLastFactionAlive;
import org.unitedlands.wars.classes.warcondition.WarConditionOwnAllWarZones;
import org.unitedlands.wars.classes.warcondition.WarConditionOwnMinimumWarZones;
import org.unitedlands.wars.classes.warcondition.WarConditionOwnNoWarZones;
import org.unitedlands.wars.classes.warcondition.WarConditionReachScore;
import org.unitedlands.wars.classes.wargoal.WarGoal;
import org.unitedlands.wars.classes.wargoal.WarGoalClaimDispute;
import org.unitedlands.wars.classes.wargoal.WarGoalConquest;
import org.unitedlands.wars.classes.wargoal.WarGoalRevolt;
import org.unitedlands.wars.classes.wargoal.WarGoalSkirmish;
import org.unitedlands.wars.classes.wargoal.WarGoalSubjugation;
import org.unitedlands.wars.classes.warzone.WarZone;

public class WarRegistry {

    private static WarRegistry instance;

    public static final String DRAW = "DRAW";
    private static final Pattern FACTION_NAME_PATTERN = Pattern.compile("[A-Za-z0-9_]{3,24}");
    private static final Pattern WAR_TITLE_PATTERN = Pattern.compile("[A-Za-z0-9_'\\-]{3,40}");

    public static WarRegistry instance() {
        return instance;
    }

    private final Map<String, WarGoal> warGoals = new HashMap<>();
    private final Map<String, WarCondition> warConditions = new HashMap<>();

    private final Map<UUID, War> pendingWars = new HashMap<>();
    private final Map<UUID, War> activeWars = new HashMap<>();
    private final Map<UUID, WarFaction> warFactions = new HashMap<>();
    private final Map<UUID, WarZone> warZones = new HashMap<>();

    public WarRegistry() {
        instance = this;

        for (var warGoal : List.of(new WarGoalSkirmish(), new WarGoalRevolt(), new WarGoalClaimDispute(), new WarGoalConquest(),
                new WarGoalSubjugation())) {
            warGoals.put(warGoal.getId(), warGoal);
        }
        for (var warCondition : List.of(new WarConditionReachScore(), new WarConditionOwnNoWarZones(), new WarConditionOwnMinimumWarZones(),
                new WarConditionOwnAllWarZones(), new WarConditionLastFactionAlive())) {
            warConditions.put(warCondition.getId(), warCondition);
        }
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

    public boolean addWar(War war) {
        var renamed = ensureUniqueWarTitle(war);
        if (Boolean.TRUE.equals(war.isActive()))
            activeWars.put(war.getUuid(), war);
        else
            pendingWars.put(war.getUuid(), war);
        return renamed;
    }

    public void activateWar(War war) {
        pendingWars.remove(war.getUuid());
        activeWars.put(war.getUuid(), war);
    }

    public void removeWar(War war) {
        pendingWars.remove(war.getUuid());
        activeWars.remove(war.getUuid());
    }

    public Collection<War> getWars() {
        var allWars = new ArrayList<>(activeWars.values());
        allWars.addAll(pendingWars.values());
        return allWars;
    }

    public Collection<War> getActiveWars() {
        return activeWars.values();
    }

    public Collection<War> getPendingWars() {
        return pendingWars.values();
    }

    public boolean anyWarsPending() {
        return !pendingWars.isEmpty();
    }

    public boolean anyWarsActive() {
        return !activeWars.isEmpty();
    }

    public War getWar(UUID id) {
        if (pendingWars.containsKey(id))
            return pendingWars.get(id);
        if (activeWars.containsKey(id))
            return activeWars.get(id);
        return null;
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

    public boolean isInWar(GeopolObject geopolObject) {
        if (geopolObject == null)
            return false;
        return getWars().stream().anyMatch(w -> !Boolean.TRUE.equals(w.hasEnded()) && w.isParticipant(geopolObject));
    }

    public boolean isWarTarget(UUID geopolObjectId) {
        return getWars().stream().anyMatch(w -> !Boolean.TRUE.equals(w.hasEnded()) && geopolObjectId.equals(w.getWarTargetId()));
    }

    public boolean isCitizenInActiveWar(Citizen citizen) {
        return activeWars.values().stream().anyMatch(w -> w.isCitizenParticipant(citizen));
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

    public void removeWarFaction(WarFaction faction) {
        warFactions.remove(faction.getUuid());
    }

    public Collection<WarFaction> getWarFactions() {
        return warFactions.values();
    }

    public WarFaction getWarFaction(UUID id) {
        return warFactions.get(id);
    }

    public WarFaction getWarFaction(String name) {
        return warFactions.values().stream().filter(f -> name.equalsIgnoreCase(f.getName())).findFirst().orElse(null);
    }

    public List<String> getWarFactionNames() {
        return warFactions.values().stream().map(WarFaction::getName).toList();
    }

    public List<String> getLedFactionNames(CommandSender sender) {
        if (!(sender instanceof Player player))
            return null;
        return warFactions.values().stream()
                .filter(f -> f.isFactionLeader(player.getUniqueId()))
                .map(WarFaction::getName)
                .toList();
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

    public void addWarZone(WarZone warZone) {
        warZones.put(warZone.getUuid(), warZone);
    }

    public void removeWarZone(WarZone warZone) {
        warZones.remove(warZone.getUuid());
    }

    public Collection<WarZone> getWarZones() {
        return warZones.values();
    }

    public WarZone getWarZone(UUID id) {
        return warZones.get(id);
    }

    public WarZone getWarZone(Coordinates coords) {
        return warZones.values().stream().filter(z -> z.isInArea(coords)).findAny().orElse(null);
    }

    public WarZone getWarZoneOf(UUID geopolObjectId, UUID ownWarId) {
        return warZones.values().stream()
                .filter(z -> geopolObjectId.equals(z.getGeopolObjectId()))
                .filter(z -> ownWarId == null || !ownWarId.equals(z.getWarId()))
                .findFirst().orElse(null);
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

}
