package org.unitedlands.wars.classes.wargoal;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.classes.Region;
import org.unitedlands.unitedlands.classes.Settlement;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.classes.war.WarFactionRole;
import org.unitedlands.wars.classes.warcondition.WarConditionOwnAllWarZones;
import org.unitedlands.wars.classes.warcondition.WarConditionOwnNoWarZones;
import org.unitedlands.wars.classes.warcondition.WarConditionReachScore;
import org.unitedlands.wars.classes.warzone.WarZone;
import org.unitedlands.wars.classes.warzone.WarZoneRegion;
import org.unitedlands.wars.events.WarGoalValidationEvent;
import org.unitedlands.wars.managers.MercenaryManager;
import org.unitedlands.wars.managers.MilitaryRankManager;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarValidator;
import org.unitedlands.wars.managers.WarMetaDataManager;
import org.unitedlands.wars.utils.RegionZoneSearch;

public class WarGoalRevolt extends WarGoal {

    public static final String ID = "revolt";

    public WarGoalRevolt() {
        super(ID);
    }

    @Override
    public ValidationResult validate(GeopolObject declarer, GeopolObject target) {

        if ((declarer instanceof Settlement settlement) && (target instanceof Region region)) {

            if (!settlement.hasCountry()) {
                return new ValidationResult(false, United.messenger().get("war-goals.revolt.validation.settlement-no-country"));
            }
            if (!settlement.hasRegion()) {
                return new ValidationResult(false, United.messenger().get("war-goals.revolt.validation.settlement-no-region"));
            }
            if (!settlement.getRegion().equals(region)) {
                return new ValidationResult(false, United.messenger().get("war-goals.revolt.validation.wrong-region"));
            }
            if (!region.hasCountry()) {
                return new ValidationResult(false, United.messenger().get("war-goals.revolt.validation.region-unowned"));
            }
            if (!region.getCountry().equals(settlement.getCountry())) {
                return new ValidationResult(false, United.messenger().get("war-goals.revolt.validation.region-other-country"));
            }
            if (settlement.equals(settlement.getCountry().getCapital())) {
                return new ValidationResult(false, United.messenger().get("war-goals.revolt.validation.capital"));
            }

             // Trigger external validation (e.g. in UnitedPolitics)
            var externalValidationEvent = new WarGoalValidationEvent(this, settlement, region.getCountry());
            externalValidationEvent.callEvent();
            if (!externalValidationEvent.isValid()) {
                return new ValidationResult(false, externalValidationEvent.getValidationMessage());
            }

        } else {
            return new ValidationResult(false, United.messenger().get("errors.invalid-war-goal-targets"));
        }
        return new ValidationResult(true, null);
    }

    @Override
    public Set<WarFaction> createFactions(GeopolObject declarer, GeopolObject target, War war) {
        Set<WarFaction> factions = new HashSet<>();

        var declaringSettlement = (Settlement) declarer;

        var declarerScoreCap = getScoreCap("attacker");

        WarFaction declarerFaction = createFaction(war, WarFactionRole.ATTACKER, "Rebels", PRIMARY_FACTION_COLOR, declaringSettlement);
        declarerFaction.addWinCondition(WarConditionReachScore.ID, declarerScoreCap);
        declarerFaction.addWinCondition(WarConditionOwnAllWarZones.ID);
        declarerFaction.addLoseCondition(WarConditionOwnNoWarZones.ID);

        factions.add(declarerFaction);

        var targetRegion = (Region) target;

        var targetCountry = targetRegion.getCountry();
        if (targetCountry == null) {
            United.logger().error("Unable to create revolt factions, missing target country.");
            return null;
        }

        var targetScoreCap = getScoreCap("defender");

        WarFaction targetFaction = createFaction(war, WarFactionRole.DEFENDER, "Loyalist", SECONDARY_FACTION_COLOR, targetCountry);
        targetFaction.addWinCondition(WarConditionReachScore.ID, targetScoreCap);
        targetFaction.addWinCondition(WarConditionOwnAllWarZones.ID);

        factions.add(targetFaction);

        return factions;
    }

    @Override
    public void onWarRegistered(War war) {
        var attackerFaction = war.getWarFaction(WarFactionRole.ATTACKER);
        if (attackerFaction == null) {
            United.logger().error("No attacker faction found in revolt war goal registration.");
            return;
        }

        var revoltingSettlement = UnitedLandsDataManager.instance().getSettlement(attackerFaction.getFactionLeaderId());
        if (revoltingSettlement == null) {
            United.logger().error("No declaring settlement found in revolt war goal registration.");
            return;
        }

        removeCountryRanks(revoltingSettlement);
        ensureCountryLeader(getRevoltedCountry(war));
    }

    @Override
    public Set<WarZone> createWarZones(GeopolObject declarer, GeopolObject target, War war) {

        var attackerFactions = war.getWarFactionMap().get(WarFactionRole.ATTACKER);
        var defenderFactions = war.getWarFactionMap().get(WarFactionRole.DEFENDER);
        if (attackerFactions.size() == 0 || defenderFactions.size() == 0) {
            United.logger().error("Unexpected number of factions in revolt war goal.", "UnitedWars");
            return new HashSet<>();
        }

        Set<WarZone> zones = new HashSet<>();
        zones.add(createSettlementZone(war, attackerFactions.getFirst(), (Settlement) declarer));
        var regionZone = createRegionZone(war, defenderFactions.getFirst(), (Region) target, zones);
        if (regionZone == null)
            return new HashSet<>();
        zones.add(regionZone);

        return zones;
    }

    @Override
    public ValidationResult validateStart(War war) {
        var rebelFaction = war.getWarFaction(WarFactionRole.ATTACKER);
        var revoltingSettlement = rebelFaction != null ? UnitedLandsDataManager.instance().getSettlement(rebelFaction.getFactionLeaderId()) : null;
        if (revoltingSettlement == null)
            return startInvalid("attacker-missing");

        var country = getRevoltedCountry(war);
        var region = UnitedLandsDataManager.instance().getRegion(war.getWarTargetId());
        if (country == null || region == null)
            return startInvalid("target-missing");

        if (!country.equals(revoltingSettlement.getCountry()))
            return startInvalid("settlement-left-country");

        if (!region.equals(revoltingSettlement.getRegion()))
            return startInvalid("settlement-left-region");

        if (!country.equals(region.getCountry()))
            return startInvalid("region-changed-owner");

        if (revoltingSettlement.equals(country.getCapital()))
            return startInvalid("settlement-became-capital");

        return new ValidationResult(true, null);
    }

    @Override
    public void resolve(War war) {

        var attackerFactions = war.getWarFactionMap().get(WarFactionRole.ATTACKER);
        if (attackerFactions.size() != 1) {
            United.logger().error("Unexpected number of factions in revolt war goal resolution.");
            return;
        }
        var rebelFaction = attackerFactions.getFirst();

        for (var settlement : rebelFaction.getSettlements())
            MilitaryRankManager.instance().revokeMilitaryRanks(settlement);

        // TODO Cooldowns
        if (war.getWinningFaction() == null || !war.getWinningFaction().equals(rebelFaction))
            return;

        var revoltingSettlement = UnitedLandsDataManager.instance().getSettlement(rebelFaction.getFactionLeaderId());
        if (revoltingSettlement == null || revoltingSettlement.getRegion() == null) {
            United.logger().error("No declaring settlement or region found in revolt war goal resolution.");
            return;
        }

        var country = getRevoltedCountry(war);
        if (country == null) {
            United.logger().error("No revolted country found in revolt war goal resolution.");
            return;
        }

        var capitalRegion = getCapitalRegion(country);
        if (revoltingSettlement.getRegion().equals(capitalRegion)) {
            takeOverCountry(country, revoltingSettlement);
            return;
        }

        Set<Region> breakawayRegions = new HashSet<>();
        for (var settlement : rebelFaction.getSettlements()) {
            var region = settlement.getRegion();
            if (region != null && !region.equals(capitalRegion) && country.equals(region.getCountry()))
                breakawayRegions.add(region);
        }

        for (var region : breakawayRegions) {
            for (var settlement : new ArrayList<>(region.getSettlements(country))) {
                transferSettlement(settlement, null);
            }
            transferRegion(region, null);
        }

        ensureCountryLeader(country);
        country.saveAndRender();
    }

    @Override
    protected boolean addJoiner(GeopolObject joiner, WarFaction faction) {

        if (!(joiner instanceof Settlement settlement))
            return super.addJoiner(joiner, faction);

        var war = faction.getWar();

        faction.addSettlement(settlement);
        WarManager.instance().getDatabaseManager().getWarFactionService().save(faction);
        MercenaryManager.instance().removeConflictingMercenaries(war);

        if (settlement.hasCountry()) {
            var country = settlement.getCountry();
            removeCountryRanks(settlement);
            ensureCountryLeader(country);
        }

        for (var player : settlement.getOnlinePlayers()) {
            var previousFaction = war.getPlayerFaction(player);
            if (previousFaction != null && !previousFaction.equals(faction)) {
                war.removePlayer(player);
                WarMetaDataManager.instance().removeFactionPermission(player, previousFaction);
            }
        }

        addJoinZones(war, faction, settlement);

        war.refreshOnlinePlayerFactions();
        return true;
    }

    private void addJoinZones(War war, WarFaction rebelFaction, Settlement settlement) {
        List<WarZone> newZones = new ArrayList<>();

        var settlementZone = createSettlementZone(war, rebelFaction, settlement);
        WarManager.instance().addWarZoneToWar(war, settlementZone);
        newZones.add(settlementZone);

        var region = settlement.getRegion();
        if (!hasRegionZone(war, region)) {
            var regionZone = createRegionZone(war, war.getWarFaction(WarFactionRole.DEFENDER), region, List.of());
            if (regionZone != null) {
                WarManager.instance().addWarZoneToWar(war, regionZone);
                newZones.add(regionZone);
            } else {
                United.logger().error("Could not create region war zone for " + region.getName() + " when " + settlement.getName() + " joined revolt " + war.getCleanTitle(), "UnitedWars");
            }
        }

        if (Boolean.TRUE.equals(war.isActive())) {
            for (var zone : newZones) {
                zone.backupGriefZone();
                zone.renderMarkers();
            }
            war.updateSiegesInWarZones();
        }
    }

    @Override
    public void onSettlementRemoved(War war, Settlement settlement) {
        var rebelFaction = war.getWarFaction(WarFactionRole.ATTACKER);
        if (rebelFaction == null)
            return;

        Set<UUID> rebelRegionIds = new HashSet<>();
        for (var rebelSettlement : rebelFaction.getSettlements()) {
            if (rebelSettlement.getRegion() != null)
                rebelRegionIds.add(rebelSettlement.getRegion().getUuid());
        }

        var orphanedZones = war.getWarZones().stream()
                .filter(z -> z instanceof WarZoneRegion)
                .filter(z -> z.getGeopolObjectId() != null && !z.getGeopolObjectId().equals(war.getWarTargetId()))
                .filter(z -> !rebelRegionIds.contains(z.getGeopolObjectId()))
                .toList();

        for (var zone : orphanedZones)
            WarManager.instance().removeWarZoneFromWar(war, zone);
    }

    private boolean hasRegionZone(War war, Region region) {
        return war.getWarZones().stream().anyMatch(z -> z instanceof WarZoneRegion && region.getUuid().equals(z.getGeopolObjectId()));
    }

    private Country getRevoltedCountry(War war) {
        var loyalistFaction = war.getWarFaction(WarFactionRole.DEFENDER);
        if (loyalistFaction == null)
            return null;
        return UnitedLandsDataManager.instance().getCountry(loyalistFaction.getFactionLeaderId());
    }

    private Region getCapitalRegion(Country country) {
        var capital = country.getCapital();
        return capital != null ? capital.getRegion() : null;
    }

    private void removeCountryRanks(Settlement settlement) {
        for (var citizen : settlement.getCitizens()) {
            citizen.removeCountryRanks();
            citizen.save();
        }
    }

    private void takeOverCountry(Country country, Settlement revoltingSettlement) {
        country.setCapital(revoltingSettlement);

        for (var citizen : country.getCitizens()) {
            citizen.removeCountryRanks();
            citizen.save();
        }

        var newLeader = revoltingSettlement.getMayor();
        if (newLeader != null) {
            newLeader.addCountryRank("leader");
            newLeader.save();
        } else {
            United.logger().warning("Revolting settlement " + revoltingSettlement.getName() + " has no mayor, country " + country.getName() + " is left without a leader.");
        }

        country.saveAndRender();
    }

    @Override
    public String getEndMessageKey(War war) {
        var winner = war.getWinningFaction();
        if (winner != null && winner.getRole() == WarFactionRole.ATTACKER) {
            var revoltingSettlement = UnitedLandsDataManager.instance().getSettlement(winner.getFactionLeaderId());
            if (revoltingSettlement != null && revoltingSettlement.isCapital())
                return "war-goals." + getId() + ".end-messages.TAKEOVER";
        }
        return super.getEndMessageKey(war);
    }

    @Override
    public ValidationResult validateInvite(WarFaction inviter, GeopolObject receiver) {

        var war = inviter.getWar();

        if (inviter.getRole() == WarFactionRole.DEFENDER) {
            if (!(receiver instanceof Country))
                return new ValidationResult(false, United.messenger().get("errors.invite.receiver-must-be-country"));
            return validateExternally(inviter, receiver);
        }

        if (inviter.getRole() != WarFactionRole.ATTACKER)
            return new ValidationResult(false, United.messenger().get("errors.invite.invite-not-supported"));

        var revoltingSettlement = UnitedLandsDataManager.instance().getSettlement(inviter.getFactionLeaderId());
        var revoltedCountry = getRevoltedCountry(war);
        if (revoltingSettlement == null || revoltingSettlement.getRegion() == null || revoltedCountry == null)
            return new ValidationResult(false, United.messenger().get("errors.invite.invalid-receiver"));

        if (receiver instanceof Settlement settlement) {
            var region = settlement.getRegion();
            if (region == null)
                return new ValidationResult(false, United.messenger().get("errors.invite.invalid-receiver"));

            if (region.equals(getCapitalRegion(revoltedCountry)))
                return new ValidationResult(false, United.messenger().get("errors.invite.capital-region"));

            if (settlement.hasCountry()) {
                if (!revoltedCountry.equals(settlement.getCountry()))
                    return new ValidationResult(false, United.messenger().get("errors.invite.settlement-other-country"));
            } else if (!region.equals(revoltingSettlement.getRegion())) {
                return new ValidationResult(false, United.messenger().get("errors.invite.receiver-must-be-in-same-region"));
            }

            var availabilityResult = WarValidator.instance().validateJoinAvailability(war, settlement);
            if (!availabilityResult.valid())
                return availabilityResult;

            if (!hasRegionZone(war, region)) {
                var radius = UnitedWarsConfig.get().siegeSettings().regionZoneSearchRadius();
                if (RegionZoneSearch.findAnchor(region, getRegionZoneBlockers(war, List.of()), radius) == null)
                    return new ValidationResult(false, United.messenger().get("errors.invite.no-zone-space"));
            }

        } else if (receiver instanceof Country country) {
            if (revoltedCountry.equals(country))
                return new ValidationResult(false, United.messenger().get("errors.invite.invalid-receiver"));
        } else {
            return new ValidationResult(false, United.messenger().get("errors.invite.invalid-receiver"));
        }

        return validateExternally(inviter, receiver);
    }

}
