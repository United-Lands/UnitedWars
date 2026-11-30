package org.unitedlands.wars.listeners.UnitedLands;

import java.util.LinkedHashSet;
import java.util.Set;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.classes.Region;
import org.unitedlands.unitedlands.classes.events.country.CountryPreRemoveEvent;
import org.unitedlands.unitedlands.classes.events.region.RegionClaimStartEvent;
import org.unitedlands.unitedlands.classes.events.region.RegionDoubleClaimEvent;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.wargoal.WarGoal;
import org.unitedlands.wars.classes.wargoal.WarGoalClaimDispute;
import org.unitedlands.wars.managers.WarManager;

public class UnitedLandsCountryListener implements Listener {

    @EventHandler(ignoreCancelled = false)
    public void onDoubleClaim(RegionDoubleClaimEvent event) {
        var validationResult = validateClaimDispute(event.getCountry(), event.getRegion());
        if (!validationResult.valid()) {
            United.messenger().send(event.getPlayer(), "player.war.claim-dispute.validation-error", validationResult.message());
            return;
        }

        event.setConfirmationMessage(United.messenger().get("player.war.claim-dispute.confirm"));
        event.setCancelled(false);
    }

    @EventHandler(ignoreCancelled = false)
    public void onClaimStart(RegionClaimStartEvent event) {

        var region = event.getRegion();

        if (!event.isDoubleClaim()) {
            if (WarManager.instance().isWarTarget(region.getUuid())) {
                event.setCancelled(true);
                United.messenger().send(event.getPlayer(), "player.war.claim-dispute.region-contested", region.getCleanName());
            }
            return;
        }

        event.setCancelled(true);

        var attackingCountry = event.getCountry();
        var targetCountry = region.getClaimantCountry();

        if (targetCountry == null) {
            United.logger().warning("No claimant country for double claim event.");
            return;
        }

        var validationResult = validateClaimDispute(attackingCountry, region);
        if (!validationResult.valid()) {
            United.messenger().send(event.getPlayer(), "player.war.claim-dispute.validation-error", validationResult.message());
            return;
        }

        var warGoal = WarManager.instance().getWarGoal(WarGoalClaimDispute.ID);

        var title = "Claim_Dispute_" + region.getDefaultName();
        var description = attackingCountry.getCleanName() + " is fighting " + targetCountry.getCleanName() + " over control of " + region.getCleanName()
                + ".";

        War war = War.create(warGoal, attackingCountry, region, title, description);
        if (war == null) {
            United.messenger().send(event.getPlayer(), "player.war.claim-dispute.validation-error", United.messenger().get("errors.war-setup-failed"));
            return;
        }

        var registrationResult = WarManager.instance().registerWar(war);
        if (!registrationResult.valid()) {
            United.messenger().send(event.getPlayer(), "player.war.claim-dispute.validation-error", registrationResult.message());
            return;
        }

        var mobilisation = WarManager.instance().getMobilisation(attackingCountry);
        mobilisation.setCurrentValue(mobilisation.getCurrentValue() - warGoal.getSettings().cost());
        attackingCountry.addAttribute("MOBILIZATION", mobilisation);
        attackingCountry.save();

        region.setClaimEndTime(null);
        region.setClaimStartTime(null);
        region.removeClaimantCountry();
        region.cancelClaimTask();
        region.saveAndRender();
    }

    private WarGoal.ValidationResult validateClaimDispute(Country country, Region region) {
        var warGoal = WarManager.instance().getWarGoal(WarGoalClaimDispute.ID);
        var goalSettings = warGoal.getSettings();
        if (goalSettings == null)
            return new WarGoal.ValidationResult(false, United.messenger().get("errors.war-setup-failed"));

        var validationResult = warGoal.validate(country, region);
        if (!validationResult.valid())
            return validationResult;

        var setupResult = WarManager.instance().validateWarSetup(warGoal, country, region);
        if (!setupResult.valid())
            return setupResult;

        var cost = goalSettings.cost();
        var available = WarManager.instance().getMobilisation(country).getCurrentValue();
        if (available < cost)
            return new WarGoal.ValidationResult(false, United.messenger().get("errors.mobilisation-too-low", String.valueOf(cost), String.valueOf(available)));

        return new WarGoal.ValidationResult(true, null);
    }

    @EventHandler
    public void onCountryPreRemove(CountryPreRemoveEvent event) {

        var country = event.getCountry();

        // If a country gets removed by UnitedLands (e.g. by manual deletion, upkeep,
        // lost wars etc.), iterate all wars to see if the country is part of it, and
        // act accordingly

        Set<War> warsToEnd = new LinkedHashSet<>();
        for (var war : WarManager.instance().getWars()) {

            // The event might have been caused by a war that has just ended. Ignore.
            if (war.hasEnded())
                continue;

            for (var faction : war.getWarFactions()) {
                if (faction.getFactionLeaderId().equals(country.getUuid())) {
                    // Loss of the faction leader means immediate end of the war
                    warsToEnd.add(war);
                } else {
                    // Remove country from faction
                    if (faction.hasCountry(country)) {
                        faction.removeCountry(country);
                    }
                    // If no other faction members remain, end the war
                    if (faction.getCountries().size() == 0 && faction.getSettlements().size() == 0) {
                        warsToEnd.add(war);
                    }
                }
            }
        }

        for (var warToEnd : warsToEnd) {
            WarManager.instance().endWar(warToEnd);
        }
    }

}
