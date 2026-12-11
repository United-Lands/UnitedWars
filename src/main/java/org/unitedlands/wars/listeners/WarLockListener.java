package org.unitedlands.wars.listeners;

import java.util.UUID;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.classes.events.UnitedLandsPreActionEvent;
import org.unitedlands.unitedlands.classes.Region;
import org.unitedlands.unitedlands.classes.events.ConfirmationPreExecuteEvent;
import org.unitedlands.unitedlands.classes.events.country.CountryPreBankruptcyRemovalEvent;
import org.unitedlands.unitedlands.classes.events.country.CountryPreCapitalChangeEvent;
import org.unitedlands.unitedlands.classes.events.country.CountryPreCreateEvent;
import org.unitedlands.unitedlands.classes.events.country.CountryPreRankChangeEvent;
import org.unitedlands.unitedlands.classes.events.country.CountryPreRemoveEvent;
import org.unitedlands.unitedlands.classes.events.country.CountryPreWithdrawEvent;
import org.unitedlands.unitedlands.classes.events.country.CountryRemovalCause;
import org.unitedlands.unitedlands.classes.events.region.RegionPreAdministratorChangeEvent;
import org.unitedlands.unitedlands.classes.events.region.RegionPreClaimEvent;
import org.unitedlands.unitedlands.classes.events.region.RegionPreUnclaimEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementPreBankruptcyRemovalEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementPreCitizenAddEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementPreCitizenRemoveEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementPreClaimEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementPreCreateEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementPreJoinCountryEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementPreLeaveCountryEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementPreMergeEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementPreRankChangeEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementPreRemoveEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementPreUnclaimEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementPreWithdrawEvent;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.managers.WarManager;

@UnitedListener
public class WarLockListener implements Listener {

    public static final String BYPASS_PERMISSION = "unitedwars.bypass.warlock";

    @EventHandler(ignoreCancelled = true)
    public void onConfirmationPreExecute(ConfirmationPreExecuteEvent event) {
        var confirmation = event.getConfirmation();

        var whitelist = UnitedWarsConfig.get().warConfirmationWhitelist();
        if (whitelist != null && whitelist.contains(confirmation.getKey()))
            return;

        var sender = confirmation.getSender();
        if (sender != null && sender.hasPermission(BYPASS_PERMISSION))
            return;

        if (!isPlayerLocked(confirmation.getSenderUuid()) && !isPlayerLocked(confirmation.getReceiverUuid()))
            return;

        event.cancel(United.messenger().get("war-lock.action-blocked"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onSettlementPreClaim(SettlementPreClaimEvent event) {
        if (WarManager.instance().isInWar(event.getSettlement())) {
            event.cancel(United.messenger().get("war-lock.action-blocked"));
            return;
        }
        var coords = event.getChunkCoordinates();
        if (coords != null && WarManager.instance().isChunkInWarZone(coords)) {
            event.cancel(United.messenger().get("war-lock.claim-in-war-zone"));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSettlementPreCreate(SettlementPreCreateEvent event) {
        var coords = event.getChunkCoordinates();
        if (coords == null || !WarManager.instance().isChunkInWarZone(coords))
            return;
        event.cancel(United.messenger().get("war-lock.create-in-war-zone"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onSettlementPreMerge(SettlementPreMergeEvent event) {
        if (!WarManager.instance().isInWar(event.getSettlement()) && !WarManager.instance().isInWar(event.getPrevailing()))
            return;
        event.cancel(United.messenger().get("war-lock.action-blocked"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onSettlementPreJoinCountry(SettlementPreJoinCountryEvent event) {
        if (!WarManager.instance().isInWar(event.getSettlement()) && !WarManager.instance().isInWar(event.getCountry()))
            return;
        event.cancel(United.messenger().get("war-lock.action-blocked"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onSettlementPreBankruptcyRemoval(SettlementPreBankruptcyRemovalEvent event) {
        if (WarManager.instance().isInWar(event.getSettlement()))
            event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSettlementPreUnclaim(SettlementPreUnclaimEvent event) {
        if (isBypassed(event))
            return;
        if (WarManager.instance().isInWar(event.getSettlement())
                || WarManager.instance().isChunkInWarZone(event.getSettlementChunk().getCoordinates()))
            event.cancel(United.messenger().get("war-lock.action-blocked"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onSettlementPreCitizenAdd(SettlementPreCitizenAddEvent event) {
        if (isBypassed(event))
            return;
        if (WarManager.instance().isInWar(event.getSettlement()))
            event.cancel(United.messenger().get("war-lock.membership-locked"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onSettlementPreCitizenRemove(SettlementPreCitizenRemoveEvent event) {
        if (isBypassed(event))
            return;
        if (WarManager.instance().isInWar(event.getSettlement()))
            event.cancel(United.messenger().get("war-lock.membership-locked"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onSettlementPreWithdraw(SettlementPreWithdrawEvent event) {
        if (isBypassed(event))
            return;
        if (WarManager.instance().isInWar(event.getSettlement()))
            event.cancel(United.messenger().get("war-lock.action-blocked"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onCountryPreWithdraw(CountryPreWithdrawEvent event) {
        if (isBypassed(event))
            return;
        if (WarManager.instance().isInWar(event.getCountry()))
            event.cancel(United.messenger().get("war-lock.action-blocked"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onSettlementPreRemove(SettlementPreRemoveEvent event) {
        if (isBypassed(event))
            return;
        if (WarManager.instance().isInWar(event.getSettlement()))
            event.cancel(United.messenger().get("war-lock.action-blocked"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onSettlementPreLeaveCountry(SettlementPreLeaveCountryEvent event) {
        if (isBypassed(event))
            return;
        if (WarManager.instance().isInWar(event.getSettlement()) || WarManager.instance().isInWar(event.getCountry()))
            event.cancel(United.messenger().get("war-lock.action-blocked"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onRegionPreClaim(RegionPreClaimEvent event) {
        if (isBypassed(event))
            return;
        if (WarManager.instance().isInWar(event.getCountry()) || isRegionInWar(event.getRegion()))
            event.cancel(United.messenger().get("war-lock.action-blocked"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onRegionPreAdministratorChange(RegionPreAdministratorChangeEvent event) {
        if (isBypassed(event))
            return;
        var country = event.getRegion().getCountry();
        if (country != null && WarManager.instance().isInWar(country))
            event.cancel(United.messenger().get("war-lock.ranks-locked"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onRegionPreUnclaim(RegionPreUnclaimEvent event) {
        if (isBypassed(event))
            return;
        if (WarManager.instance().isInWar(event.getCountry()) || WarManager.instance().isWarTarget(event.getRegion().getUuid()))
            event.cancel(United.messenger().get("war-lock.action-blocked"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onSettlementPreRankChange(SettlementPreRankChangeEvent event) {
        if (isBypassed(event))
            return;
        if (WarManager.instance().isInWar(event.getSettlement()))
            event.cancel(United.messenger().get("war-lock.ranks-locked"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onCountryPreRankChange(CountryPreRankChangeEvent event) {
        if (isBypassed(event))
            return;
        if (WarManager.instance().isInWar(event.getCountry()))
            event.cancel(United.messenger().get("war-lock.ranks-locked"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onCountryPreCreate(CountryPreCreateEvent event) {
        if (isBypassed(event))
            return;
        if (WarManager.instance().isInWar(event.getCapital()) || isRegionInWar(event.getRegion()))
            event.cancel(United.messenger().get("war-lock.create-country-in-war"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onCountryPreCapitalChange(CountryPreCapitalChangeEvent event) {
        if (isBypassed(event))
            return;
        if (WarManager.instance().isInWar(event.getCountry()))
            event.cancel(United.messenger().get("war-lock.action-blocked"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onCountryPreRemove(CountryPreRemoveEvent event) {
        if (event.getCause() == CountryRemovalCause.WAR || isBypassed(event))
            return;
        if (WarManager.instance().isInWar(event.getCountry()))
            event.cancel(United.messenger().get("war-lock.action-blocked"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onCountryPreBankruptcyRemoval(CountryPreBankruptcyRemovalEvent event) {
        if (WarManager.instance().isInWar(event.getCountry()))
            event.setCancelled(true);
    }

    private boolean isRegionInWar(Region region) {
        var regionId = region.getUuid();
        if (WarManager.instance().isWarTarget(regionId))
            return true;
        return WarManager.instance().getWarZones().stream().anyMatch(z -> regionId.equals(z.getGeopolObjectId()));
    }

    private boolean isBypassed(UnitedLandsPreActionEvent event) {
        var initiator = event.getInitiator();
        return initiator != null && initiator.hasPermission(BYPASS_PERMISSION);
    }

    private boolean isPlayerLocked(UUID playerId) {
        if (playerId == null)
            return false;
        var citizen = UnitedLandsDataManager.instance().getCitizen(playerId);
        return citizen != null && citizen.hasSettlement() && WarManager.instance().isInWar(citizen.getSettlement());
    }

}
