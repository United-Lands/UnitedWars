package org.unitedlands.wars.classes.wargoal;

import java.util.HashSet;
import java.util.Set;

import org.bukkit.util.Vector;
import org.unitedlands.unitedlands.classes.BankRecordTransactionType;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.classes.Region;
import org.unitedlands.unitedlands.classes.events.country.CountryRemovalCause;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.unitedlands.managers.UnitedLandsEconomyManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.classes.war.WarFactionRole;
import org.unitedlands.wars.classes.warcondition.WarConditionOwnAllWarZones;
import org.unitedlands.wars.classes.warcondition.WarConditionOwnNoWarZones;
import org.unitedlands.wars.classes.warcondition.WarConditionReachScore;
import org.unitedlands.wars.classes.warzone.WarZone;
import org.unitedlands.wars.events.WarGoalValidationEvent;

public class WarGoalConquest extends WarGoal {

    public static final String ID = "conquest";

    public WarGoalConquest() {
        super(ID);
    }

    @Override
    public ValidationResult validate(GeopolObject declarer, GeopolObject target) {

        if ((declarer instanceof Country country) && (target instanceof Region region)) {

            if (!region.hasCountry()) {
                return new ValidationResult(false, United.messenger().get("war-goals.conquest.validation.region-unowned"));
            }
            if (region.getCountry().equals(country)) {
                return new ValidationResult(false, United.messenger().get("war-goals.conquest.validation.region-owned-by-declarer"));
            }

            var immunityResult = validateWarImmunity(region.getCountry());
            if (!immunityResult.valid())
                return immunityResult;

            // Trigger external validation (e.g. in UnitedPolitics)
            var externalValidationEvent = new WarGoalValidationEvent(this, country, region.getCountry());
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

        var country = (Country) declarer;
        var region = (Region) target;
        if (country == null || region == null) {
            United.logger().error("Unable to create conquest factions, missing declarer or target object.");
            return null;
        }

        WarFaction attackerFaction = createFaction(war, WarFactionRole.ATTACKER, country.getName(), PRIMARY_FACTION_COLOR, country);

        var attackerScoreCap = getScoreCap("attacker");
        attackerFaction.addWinCondition(WarConditionReachScore.ID, attackerScoreCap);
        attackerFaction.addWinCondition(WarConditionOwnAllWarZones.ID);
        attackerFaction.addLoseCondition(WarConditionOwnNoWarZones.ID);

        factions.add(attackerFaction);

        var targetCountry = region.getCountry();

        WarFaction defenderFaction = createFaction(war, WarFactionRole.DEFENDER, targetCountry.getName(), SECONDARY_FACTION_COLOR, targetCountry);

        var defenderScoreCap = getScoreCap("defender");
        defenderFaction.addWinCondition(WarConditionReachScore.ID, defenderScoreCap);
        defenderFaction.addWinCondition(WarConditionOwnAllWarZones.ID);
        defenderFaction.addLoseCondition(WarConditionOwnNoWarZones.ID);

        factions.add(defenderFaction);

        return factions;
    }

    @Override
    public Set<WarZone> createWarZones(GeopolObject declarer, GeopolObject target, War war) {
        Set<WarZone> zones = new HashSet<>();

        var attackerFactions = war.getWarFactionMap().get(WarFactionRole.ATTACKER);
        var defenderFactions = war.getWarFactionMap().get(WarFactionRole.DEFENDER);
        if (attackerFactions.size() != 1 || defenderFactions.size() != 1) {
            United.logger().error("Unexpected number of factions in conquest war goal.", "UnitedWars");
            return new HashSet<>();
        }

        var targetRegion = (Region) target;

        // If the target region has one or more nation towns, those will be the target
        // of the conquest. Otherwise the region center will be the war zone.
        zones.addAll(createRegionTargetZones(war, defenderFactions.getFirst(), targetRegion, zones));
        if (zones.isEmpty()) {
            United.logger().error("No target zones could be created for war goal conquest.", "UnitedWars");
            return new HashSet<>();
        }

        // To allow counter attacks for the defenders, find the attacker region that is
        // closest to the target region and also make it a war zone according to the
        // same rules as above.
        var attackerCountry = (UnitedLandsDataManager.instance().getCountry(attackerFactions.getFirst().getFactionLeaderId()));
        if (attackerCountry == null) {
            United.logger().error("Mising attacking country in war goal conquest.", "UnitedWars");
            return new HashSet<>();
        }

        var targetRegionHome = new Vector(targetRegion.getHomeChunkCoordinatesX(), 0, targetRegion.getHomeChunkCoordinatesZ());

        var counterAttackZones = createCounterAttackZones(war, attackerFactions.getFirst(), attackerCountry, targetRegionHome, null, zones);
        if (counterAttackZones.isEmpty()) {
            United.logger().error("No counter attack zones found for attacking country in war goal conquest.", "UnitedWars");
            return new HashSet<>();
        }
        zones.addAll(counterAttackZones);

        return zones;
    }

    @Override
    public ValidationResult validateStart(War war) {
        var region = UnitedLandsDataManager.instance().getRegion(war.getWarTargetId());
        if (region == null)
            return startInvalid("target-missing");

        var attackerFaction = war.getWarFaction(WarFactionRole.ATTACKER);
        if (attackerFaction == null || UnitedLandsDataManager.instance().getCountry(attackerFaction.getFactionLeaderId()) == null)
            return startInvalid("attacker-missing");

        var defenderFaction = war.getWarFaction(WarFactionRole.DEFENDER);
        var owner = region.getCountry();
        if (owner == null || defenderFaction == null || !owner.getUuid().equals(defenderFaction.getFactionLeaderId()))
            return startInvalid("region-changed-owner");

        return new ValidationResult(true, null);
    }

    @Override
    public void resolve(War war) {

        // Don't do anything in case of a draw
        if (war.getWinningFaction() == null)
            return;

        // Don't do anything if the attackers didn't win
        if (war.getWinningFaction().getRole() != WarFactionRole.ATTACKER)
            return;

        var conqueredRegion = UnitedLandsDataManager.instance().getRegion(war.getWarTargetId());
        if (conqueredRegion == null) {
            United.logger().error("Could not get region for war goal conquest", "UnitedWars");
            return;
        }

        // Faction leaders in conquest wars are always countries.
        var winningCountry = UnitedLandsDataManager.instance().getCountry(war.getWinningFaction().getFactionLeaderId());
        if (winningCountry == null) {
            United.logger().error("Could not get winning country for war goal conquest", "UnitedWars");
            return;
        }

        var losingCountry = conqueredRegion.getCountry();
        var defenderFaction = war.getWarFaction(WarFactionRole.DEFENDER);
        if (losingCountry == null || defenderFaction == null || !losingCountry.getUuid().equals(defenderFaction.getFactionLeaderId())) {
            United.logger().error("Conquered region " + conqueredRegion.getName() + " no longer belongs to the defending country, skipping transfer in war goal conquest", "UnitedWars");
            return;
        }

        transferRegion(conqueredRegion, winningCountry);
        for (var settlement : conqueredRegion.getSettlements(losingCountry)) {
            transferSettlement(settlement, winningCountry);
        }
        winningCountry.saveAndRender();

        if (losingCountry.getRegionCount() == 0) {
            United.logger().debug("Country " + losingCountry.getName() + " has lost its last region, removing.");
            removeCountry(winningCountry, losingCountry);
            return;
        }

        var capital = losingCountry.getCapital();
        if (capital == null || conqueredRegion.equals(capital.getRegion())) {
            var newCapital = losingCountry.getSettlements().stream().findAny().orElse(null);
            if (newCapital == null) {
                United.logger().debug("Country " + losingCountry.getName() + " has lost its last settlement, removing.");
                removeCountry(winningCountry, losingCountry);
                return;
            }
            losingCountry.setCapital(newCapital);
        }
        ensureCountryLeader(losingCountry);
        losingCountry.saveAndRender();
    }

    private void removeCountry(Country winningCountry, Country losingCountry) {

        var remainingBalance = UnitedLandsEconomyManager.instance().getBalance(losingCountry.getUuid());

        if (!UnitedLandsDataManager.instance().removeCountry(losingCountry, CountryRemovalCause.WAR, null)) {
            United.logger().error("Removal of conquered country " + losingCountry.getName() + " was cancelled by another plugin", "UnitedWars");
            return;
        }

        // Remaining money will go to the winning country
        UnitedLandsEconomyManager.instance().deposit(winningCountry.getUuid(), remainingBalance,
               BankRecordTransactionType.WAR, "Dismanteled " + losingCountry.getCleanName());
    }

    @Override
    public ValidationResult validateInvite(WarFaction inviter, GeopolObject receiver) {

        // Conquests only allow inviting other countries
        if (!(receiver instanceof Country)) {
            return new ValidationResult(false, United.messenger().get("errors.invite.receiver-must-be-country"));
        }
        return validateExternally(inviter, receiver);
    }

}
