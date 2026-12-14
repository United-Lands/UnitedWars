package org.unitedlands.wars.classes.wargoal;

import java.util.HashSet;
import java.util.Set;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.classes.Region;
import org.unitedlands.unitedlands.classes.events.region.RegionClaimedEvent;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.classes.war.WarFactionRole;
import org.unitedlands.wars.classes.warcondition.WarConditionOwnAllWarZones;
import org.unitedlands.wars.classes.warcondition.WarConditionReachScore;
import org.unitedlands.wars.classes.warzone.WarZone;
import org.unitedlands.wars.events.WarGoalValidationEvent;

public class WarGoalClaimDispute extends WarGoal {

    public static final String ID = "claim-dispute";

    public WarGoalClaimDispute() {
        super(ID);
    }

    @Override
    public ValidationResult validate(GeopolObject declarer, GeopolObject target) {

        if ((declarer instanceof Country country) && (target instanceof Region region)) {

            if (region.getClaimantCountry() == null) {
                return new ValidationResult(false, United.messenger().get("war-goals.claim-dispute.validation.not-claimed"));
            }

            if (region.getClaimantCountry().equals(country)) {
                return new ValidationResult(false, United.messenger().get("war-goals.claim-dispute.validation.already-claimant"));
            }

            // Trigger external validation (e.g. in UnitedPolitics)
            var externalValidationEvent = new WarGoalValidationEvent(this, country, region.getClaimantCountry());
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
            United.logger().error("Unable to create claim dispute factions, missing declarer or target object.");
            return null;
        }

        var claimantScoreCap = getScoreCap("claimant");

        WarFaction faction1 = createFaction(war, WarFactionRole.CLAIMANT, country.getName(), PRIMARY_FACTION_COLOR, country);
        faction1.addWinCondition(WarConditionReachScore.ID, claimantScoreCap);
        faction1.addWinCondition(WarConditionOwnAllWarZones.ID);

        factions.add(faction1);

        var targetCountry = region.getClaimantCountry();

        WarFaction faction2 = createFaction(war, WarFactionRole.CLAIMANT, targetCountry.getName(), SECONDARY_FACTION_COLOR, targetCountry);
        faction2.addWinCondition(WarConditionReachScore.ID, claimantScoreCap);
        faction2.addWinCondition(WarConditionOwnAllWarZones.ID);

        factions.add(faction2);

        return factions;
    }

    @Override
    public Set<WarZone> createWarZones(GeopolObject declarerCountry, GeopolObject targetRegion, War war) {
        Set<WarZone> zones = new HashSet<>();
        var regionZone = createRegionZone(war, null, (Region) targetRegion, zones);
        if (regionZone != null)
            zones.add(regionZone);
        return zones;
    }

    @Override
    public ValidationResult validateStart(War war) {
        var region = UnitedLandsDataManager.instance().getRegion(war.getWarTargetId());
        if (region == null)
            return startInvalid("target-missing");

        if (region.getCountry() != null)
            return startInvalid("region-claimed");

        return new ValidationResult(true, null);
    }

    @Override
    public void resolve(War war) {

        var region = UnitedLandsDataManager.instance().getRegion(war.getWarTargetId());

        // Don't transfer anything in case of a draw
        if (war.getWinningFaction() == null) {
            if (region != null)
                refundClaimPayment(region);
            return;
        }

        if (region == null) {
            United.logger().error("Could not get region for war goal claim-dispute", "UnitedWars");
            return;
        }

        // Faction leaders in claim disputes are always countries.
        var country = UnitedLandsDataManager.instance().getCountry(war.getWinningFaction().getFactionLeaderId());
        if (country == null) {
            United.logger().error("Could not get winning country for war goal claim-dispute", "UnitedWars");
            refundClaimPayment(region);
            return;
        }

        if (region.getClaimantCountry() != null) {
            region.cancelClaimTask();
            region.removeClaimantCountry();
            region.setClaimStartTime(null);
            region.setClaimEndTime(null);
        }

        if (region.getCountry() != null) {
            United.logger().error("Region " + region.getName() + " was claimed by " + region.getCountry().getName()
                    + " during the dispute, skipping transfer in war goal claim-dispute", "UnitedWars");
            refundClaimPayment(region);
            region.saveAndRender();
            return;
        }

        if (country.equals(region.getClaimPayer()))
            region.clearClaimPayment();
        else
            region.refundClaimPayment();

        region.setAdministrator(country.getLeader());
        transferRegion(region, country);
        country.saveAndRender();

        new RegionClaimedEvent(region, country).callEvent();
    }

    private void refundClaimPayment(Region region) {
        if (region.getClaimCost() <= 0)
            return;
        region.refundClaimPayment();
        region.save();
    }


    
    @Override
    public ValidationResult validateInvite(WarFaction inviter, GeopolObject receiver) {
        if (!(receiver instanceof Country)) {
            return new ValidationResult(false, United.messenger().get("errors.invite.receiver-must-be-country"));
        }
        return validateExternally(inviter, receiver);
    }

}
