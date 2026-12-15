package org.unitedlands.wars.classes.wargoal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.bukkit.util.Vector;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.classes.Region;
import org.unitedlands.unitedlands.classes.Settlement;
import org.unitedlands.unitedlands.managers.TitleManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.classes.config.UnitedWarsConfig.WarGoalSetting;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.classes.war.WarFactionRole;
import org.unitedlands.wars.classes.warzone.WarZoneRegion;
import org.unitedlands.wars.classes.warzone.WarZoneSettlement;
import org.unitedlands.wars.classes.warzone.WarZoneWarcamp;
import org.unitedlands.wars.classes.warzone.WarZone;
import org.unitedlands.wars.events.WarInviteEvent;
import org.unitedlands.wars.events.WarJoinEvent;
import org.unitedlands.wars.managers.MercenaryManager;
import org.unitedlands.wars.managers.WarImmunityManager;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarRegistry;
import org.unitedlands.wars.utils.RegionZoneSearch;

public abstract class WarGoal {

    protected static final int PRIMARY_FACTION_COLOR = 0xFFFF0000;
    protected static final int SECONDARY_FACTION_COLOR = 0xFF0000FF;

    private final String id;

    public static record ValidationResult(boolean valid, String message) {
    }

    public WarGoal(String id) {
        this.id = id;
    }

    public abstract ValidationResult validate(GeopolObject declarer, GeopolObject target);

    public abstract Set<WarFaction> createFactions(GeopolObject declarer, GeopolObject target, War war);

    public abstract Set<WarZone> createWarZones(GeopolObject declarer, GeopolObject target, War war);

    public abstract ValidationResult validateInvite(WarFaction inviter, GeopolObject receiver);

    public final void joinWar(GeopolObject joiner, WarFaction faction) {
        if (!addJoiner(joiner, faction))
            return;
        new WarJoinEvent(faction.getWar(), joiner, faction).callEvent();
    }

    protected boolean addJoiner(GeopolObject joiner, WarFaction faction) {
        if (joiner instanceof Country country)
            faction.addCountry(country);
        else if (joiner instanceof Settlement settlement)
            faction.addSettlement(settlement);
        else
            return false;

        WarManager.instance().getDatabaseManager().getWarFactionService().save(faction);
        MercenaryManager.instance().removeConflictingMercenaries(faction.getWar());
        faction.getWar().refreshOnlinePlayerFactions();
        return true;
    }

    protected ValidationResult validateExternally(WarFaction inviter, GeopolObject receiver) {
        var warInviteEvent = new WarInviteEvent(inviter.getWar(), inviter, receiver);
        warInviteEvent.callEvent();

        if (warInviteEvent.isCancelled())
            return new ValidationResult(false, warInviteEvent.getCancelMessage());

        return new ValidationResult(true, null);
    }

    protected ValidationResult validateWarImmunity(GeopolObject target) {
        if (!WarImmunityManager.instance().hasImmunity(target))
            return new ValidationResult(true, null);

        var remaining = WarImmunityManager.instance().getImmunityExpiry(target) - System.currentTimeMillis();
        return new ValidationResult(false, United.messenger().get("errors.target-war-immune", target.getCleanName(), United.formatter().formatDuration(remaining)));
    }

    public abstract void resolve(War war);

    public ValidationResult validateStart(War war) {
        return new ValidationResult(true, null);
    }

    protected ValidationResult startInvalid(String key) {
        return new ValidationResult(false, United.messenger().get("war-goals." + id + ".start-validation." + key));
    }

    public void onWarRegistered(War war) {
    }

    public void onSettlementRemoved(War war, Settlement settlement) {
    }

    protected WarFaction createFaction(War war, WarFactionRole role, String name, int color, Country leader) {
        var faction = new WarFaction(war, role, name, color);
        faction.setFactionLeaderId(leader.getUuid());
        faction.addCountry(leader);
        return faction;
    }

    protected WarFaction createFaction(War war, WarFactionRole role, String name, int color, Settlement leader) {
        var faction = new WarFaction(war, role, name, color);
        faction.setFactionLeaderId(leader.getUuid());
        faction.addSettlement(leader);
        return faction;
    }

    public WarGoalSetting getSettings() {
        var settings = UnitedWarsConfig.get().warGoalSettings();
        if (settings == null || !settings.has(id)) {
            United.logger().error("Missing config section for war goal " + id, "UnitedWars");
            return null;
        }
        return settings.get(id);
    }

    protected Integer getScoreCap(String side) {
        var settings = getSettings();
        if (settings == null)
            return null;
        var scoreCaps = settings.scoreCaps();
        if (scoreCaps == null || !scoreCaps.has(side)) {
            United.logger().error("Missing score cap '" + side + "' for war goal " + id + ", score win condition will never trigger.", "UnitedWars");
            return null;
        }
        return scoreCaps.get(side).val();
    }

    public WarZone createSettlementZone(War war, WarFaction owningFaction, Settlement settlement) {
        var settlementZone = new WarZoneSettlement();
        settlementZone.setUuid(UUID.randomUUID());
        settlementZone.setWar(war);
        if (owningFaction != null) {
            settlementZone.setFaction(owningFaction);
            settlementZone.setOccupier(owningFaction);
        }
        settlementZone.setGeopolObjectId(settlement.getUuid());
        settlementZone.generateAreas();
        return settlementZone;
    }

    protected List<WarZone> getRegionZoneBlockers(War war, Collection<WarZone> siblingZones) {
        List<WarZone> blockingZones = new ArrayList<>(WarRegistry.instance().getWarZones());
        blockingZones.addAll(war.getWarZones());
        blockingZones.addAll(siblingZones);
        return blockingZones;
    }

    public WarZone createRegionZone(War war, WarFaction owningFaction, Region region, Collection<WarZone> siblingZones) {
        var radius = UnitedWarsConfig.get().siegeSettings().regionZoneSearchRadius();
        var anchor = RegionZoneSearch.findAnchor(region, getRegionZoneBlockers(war, siblingZones), radius);
        if (anchor == null) {
            United.logger().error("No free area found within " + radius + " chunks of region " + region.getName() + " for a region war zone.", "UnitedWars");
            return null;
        }

        var regionZone = new WarZoneRegion();
        regionZone.setUuid(UUID.randomUUID());
        regionZone.setWar(war);
        regionZone.setGeopolObjectId(region.getUuid());
        regionZone.setAnchor(anchor);
        if (owningFaction != null) {
            regionZone.setFaction(owningFaction);
            regionZone.setOccupier(owningFaction);
        }
        regionZone.generateAreas();
        return regionZone;
    }

    protected Set<WarZone> createRegionTargetZones(War war, WarFaction owningFaction, Region region, Collection<WarZone> siblingZones) {
        Set<WarZone> zones = new HashSet<>();
        var countrySettlements = region.getSettlements().stream().filter(s -> s.hasCountry()).toList();
        if (countrySettlements.isEmpty()) {
            var regionZone = createRegionZone(war, owningFaction, region, siblingZones);
            if (regionZone != null)
                zones.add(regionZone);
        } else {
            for (var settlement : countrySettlements) {
                zones.add(createSettlementZone(war, owningFaction, settlement));
            }
        }
        return zones;
    }

    protected Set<WarZone> createCounterAttackZones(War war, WarFaction owningFaction, Country country, Vector origin, Region excludedRegion,
            Collection<WarZone> siblingZones) {
        var candidateRegions = country.getRegions().stream()
                .filter(r -> !r.equals(excludedRegion))
                .sorted(Comparator.comparingDouble((Region r) -> origin.distanceSquared(new Vector(r.getHomeChunkCoordinatesX(), 0, r.getHomeChunkCoordinatesZ()))))
                .toList();

        for (var region : candidateRegions) {
            var zones = createRegionTargetZones(war, owningFaction, region, siblingZones);
            if (!zones.isEmpty() && WarRegistry.instance().findOverlappingWarZone(zones, war.getUuid()) == null)
                return zones;
        }

        Set<WarZone> zones = new HashSet<>();
        if (excludedRegion != null) {
            for (var settlement : excludedRegion.getSettlements()) {
                if (settlement.hasCountry() && country.equals(settlement.getCountry()))
                    zones.add(createSettlementZone(war, owningFaction, settlement));
            }
        }
        if (WarRegistry.instance().findOverlappingWarZone(zones, war.getUuid()) != null)
            return new HashSet<>();
        return zones;
    }

    protected void transferRegion(Region region, Country newCountry) {
        var oldCountry = region.getCountry();
        if (oldCountry != null)
            oldCountry.removeRegion(region);

        if (newCountry != null) {
            region.setCountry(newCountry);
            newCountry.addRegion(region);
        } else {
            region.removeCountry();
        }
        region.saveAndRender();

        if (oldCountry != null && !oldCountry.equals(newCountry))
            TitleManager.instance().checkTitleRequirements(oldCountry, false);
        if (newCountry != null)
            TitleManager.instance().checkTitleRequirements(newCountry, false);
    }

    protected void transferSettlement(Settlement settlement, Country newCountry) {
        var oldCountry = settlement.getCountry();
        if (oldCountry != null) {
            oldCountry.removeSettlement(settlement);
            for (var citizen : settlement.getCitizens()) {
                citizen.removeCountryRanks();
                citizen.save();
            }
        }

        if (newCountry != null) {
            settlement.setCountry(newCountry);
            newCountry.addSettlement(settlement);
        } else {
            settlement.removeCountry();
        }
        settlement.saveAndRender();
    }

    protected void ensureCountryLeader(Country country) {
        if (country == null || country.getLeader() != null)
            return;

        var capital = country.getCapital();
        var mayor = capital != null ? capital.getMayor() : null;
        if (mayor == null) {
            United.logger().warning("Country " + country.getName() + " has no leader and no capital mayor to take over.", "UnitedWars");
            return;
        }

        mayor.addCountryRank("leader");
        mayor.save();
        United.logger().info(mayor.getName() + " is now the leader of " + country.getName() + ".", "UnitedWars");
    }

    public WarZone createWarcampZone(War war, WarFaction owningFaction) {
        var warcampZone = new WarZoneWarcamp();
        warcampZone.setUuid(UUID.randomUUID());
        warcampZone.setWar(war);
        if (owningFaction != null) {
            warcampZone.setFaction(owningFaction);
            warcampZone.setOccupier(owningFaction);
        }
        warcampZone.generateAreas();
        return warcampZone;
    }

    public String getId() {
        return id;
    }

    public String getEndMessageKey(War war) {
        var winner = war.getWinningFaction();
        var outcome = winner == null ? "DRAW" : winner.getRole().toString();
        return "war-goals." + id + ".end-messages." + outcome;
    }

}
