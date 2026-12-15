package org.unitedlands.wars.managers;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.unitedlands.unitedlands.classes.Citizen;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.classes.Region;
import org.unitedlands.unitedlands.classes.Settlement;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.classes.wargoal.WarGoal;
import org.unitedlands.wars.classes.wargoal.WarGoal.ValidationResult;
import org.unitedlands.wars.utils.GeopolUtils;

public class WarValidator {

    private static WarValidator instance;

    public static WarValidator instance() {
        return instance;
    }

    public WarValidator() {
        instance = this;
    }

    public record DeclarationChecks(Citizen declaringCitizen, boolean checkSetup, boolean checkMobilisation) {

        public static DeclarationChecks forWarBook(Citizen citizen) {
            return new DeclarationChecks(citizen, true, true);
        }

        public static DeclarationChecks forDeclaration(Citizen citizen) {
            return new DeclarationChecks(citizen, false, false);
        }

        public static DeclarationChecks forClaimDispute() {
            return new DeclarationChecks(null, true, true);
        }

        public static DeclarationChecks forAdmin() {
            return new DeclarationChecks(null, false, false);
        }
    }

    public ValidationResult validateDeclaration(WarGoal warGoal, GeopolObject declarer, GeopolObject target, DeclarationChecks checks) {
        var goalSettings = warGoal.getSettings();
        if (goalSettings == null)
            return invalid(United.messenger().get("errors.war-setup-failed"));

        if (checks.declaringCitizen() != null && !canDeclareFor(checks.declaringCitizen(), declarer, goalSettings.requiredRank()))
            return invalid(United.messenger().get("errors.declare-rank-missing", declarer.getCleanName()));

        var availabilityResult = validateDeclarationAvailability(declarer, target);
        if (!availabilityResult.valid())
            return availabilityResult;

        var goalResult = warGoal.validate(declarer, target);
        if (!goalResult.valid())
            return goalResult;

        if (checks.checkSetup()) {
            var setupResult = validateSetup(warGoal, declarer, target);
            if (!setupResult.valid())
                return setupResult;
        }

        if (checks.checkMobilisation()) {
            var cost = goalSettings.cost();
            var available = WarManager.instance().getMobilisation(declarer).getCurrentValue();
            if (available < cost)
                return invalid(United.messenger().get("errors.mobilisation-too-low", String.valueOf(cost), String.valueOf(available)));
        }

        return valid();
    }

    public ValidationResult validateRegistration(War war) {
        var target = GeopolUtils.getGeopolObject(war.getWarTargetId());
        if (target != null) {
            var targetResult = validateTargetConflicts(target, war.getUuid());
            if (!targetResult.valid())
                return targetResult;
        }
        return validateZoneOverlap(war);
    }

    public ValidationResult validateInvite(WarFaction faction, GeopolObject receiver) {
        return validateInvite(faction, receiver, false);
    }

    public ValidationResult validateInvite(WarFaction faction, GeopolObject receiver, boolean ignoreActiveWar) {
        var war = faction.getWar();
        if (WarRegistry.instance().getWarFaction(faction.getUuid()) == null || war == null || Boolean.TRUE.equals(war.hasEnded()))
            return invalid(United.messenger().get("errors.invite.war-ended"));

        if (!ignoreActiveWar && Boolean.TRUE.equals(war.isActive()) && !UnitedWarsConfig.get().allowInvitesDuringWar())
            return invalid(United.messenger().get("errors.invite.war-active"));

        if (war.isDirectParticipant(receiver))
            return invalid(United.messenger().get("errors.invite.already-participant", receiver.getCleanName()));

        if (MercenaryManager.instance().hasMercenariesInWar(war, receiver))
            return invalid(United.messenger().get("errors.invite.has-mercenaries", receiver.getCleanName()));

        return war.getWarGoal().validateInvite(faction, receiver);
    }

    public ValidationResult validateJoinAvailability(War war, Settlement settlement) {
        var settlementResult = validateAvailability(settlement, war.getUuid());
        if (!settlementResult.valid())
            return settlementResult;

        var region = settlement.getRegion();
        if (region != null)
            return validateAvailability(region, war.getUuid());

        return valid();
    }

    private boolean canDeclareFor(Citizen citizen, GeopolObject declarer, String requiredRank) {
        if (declarer instanceof Settlement settlement)
            return settlement.equals(citizen.getSettlement()) && citizen.hasSettlementRank(requiredRank);
        if (declarer instanceof Country country)
            return country.equals(citizen.getCountry()) && citizen.hasCountryRank(requiredRank);
        return false;
    }

    private ValidationResult validateDeclarationAvailability(GeopolObject declarer, GeopolObject target) {
        if (declarer instanceof Settlement settlement && WarRegistry.instance().getWarZoneOf(settlement.getUuid(), null) != null)
            return engagedResult(settlement);

        return validateAvailability(target, null);
    }

    private ValidationResult validateAvailability(GeopolObject geopolObject, UUID ownWarId) {
        var targetResult = validateTargetConflicts(geopolObject, ownWarId);
        if (!targetResult.valid())
            return targetResult;

        var registry = WarRegistry.instance();

        if (geopolObject instanceof Settlement settlement) {
            if (registry.getWarZoneOf(settlement.getUuid(), ownWarId) != null)
                return engagedResult(settlement);
            var region = settlement.getRegion();
            if (region != null && registry.getWarZoneOf(region.getUuid(), ownWarId) != null)
                return engagedResult(region);
        }

        if (geopolObject instanceof Region region) {
            if (registry.getWarZoneOf(region.getUuid(), ownWarId) != null)
                return engagedResult(region);
            for (var settlement : region.getSettlements()) {
                if (registry.getWarZoneOf(settlement.getUuid(), ownWarId) != null)
                    return engagedResult(settlement);
            }
        }

        return valid();
    }

    private ValidationResult validateSetup(WarGoal warGoal, GeopolObject declarer, GeopolObject target) {
        var war = War.create(warGoal, declarer, target, null, null);
        if (war == null)
            return invalid(United.messenger().get("errors.war-setup-failed"));
        return validateZoneOverlap(war);
    }

    private ValidationResult validateZoneOverlap(War war) {
        var overlappingZone = WarRegistry.instance().findOverlappingWarZone(war.getWarZones(), war.getUuid());
        if (overlappingZone == null)
            return valid();

        var otherWar = overlappingZone.getWar();
        var otherTitle = otherWar != null ? otherWar.getCleanTitle() : "?";
        return invalid(United.messenger().get("errors.war-zone-overlap", otherTitle));
    }

    private ValidationResult validateTargetConflicts(GeopolObject target, UUID ownWarId) {
        Set<UUID> conflictingTargetIds = new HashSet<>();
        conflictingTargetIds.add(target.getUuid());
        if (target instanceof Settlement settlement && settlement.getRegion() != null)
            conflictingTargetIds.add(settlement.getRegion().getUuid());
        if (target instanceof Region region) {
            for (var settlement : region.getSettlements())
                conflictingTargetIds.add(settlement.getUuid());
        }

        for (var war : WarRegistry.instance().getWars()) {
            if (war.getUuid().equals(ownWarId) || Boolean.TRUE.equals(war.hasEnded()))
                continue;
            if (conflictingTargetIds.contains(war.getWarTargetId()))
                return invalid(United.messenger().get("errors.target-in-war", target.getCleanName(), war.getCleanTitle()));
        }
        return valid();
    }

    private ValidationResult engagedResult(GeopolObject geopolObject) {
        return invalid(United.messenger().get("errors.already-war-zone", geopolObject.getCleanName()));
    }

    private static ValidationResult valid() {
        return new ValidationResult(true, null);
    }

    private static ValidationResult invalid(String message) {
        return new ValidationResult(false, message);
    }

}
