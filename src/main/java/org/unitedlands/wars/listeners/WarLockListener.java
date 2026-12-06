package org.unitedlands.wars.listeners;

import java.util.Locale;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.unitedlands.classes.events.ConfirmationPreExecuteEvent;
import org.unitedlands.unitedlands.classes.events.country.CountryPreBankruptcyRemovalEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementPreBankruptcyRemovalEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementPreClaimEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementPreCreateEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementPreJoinCountryEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementPreMergeEvent;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.managers.WarManager;

@UnitedListener
public class WarLockListener implements Listener {

    public static final String BYPASS_PERMISSION = "unitedwars.bypass.warlock";

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        var player = event.getPlayer();
        if (player.hasPermission(BYPASS_PERMISSION))
            return;

        var citizen = UnitedLandsDataManager.instance().getCitizen(player);
        if (citizen == null || !citizen.hasSettlement())
            return;
        if (!WarManager.instance().isInWar(citizen.getSettlement()))
            return;

        var command = normalize(event.getMessage().startsWith("/") ? event.getMessage().substring(1) : event.getMessage());
        if (command.isEmpty())
            return;

        var whitelist = UnitedWarsConfig.get().warCommandWhitelist();
        if (whitelist != null) {
            for (var entry : whitelist) {
                var allowed = normalize(entry);
                if (!allowed.isEmpty() && (command.equals(allowed) || command.startsWith(allowed + " ")))
                    return;
            }
        }

        event.setCancelled(true);
        United.messenger().send(player, "player.war-lock.command-blocked");
    }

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

        event.setCancelMessage(United.messenger().get("war-lock.action-blocked"));
        event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSettlementPreClaim(SettlementPreClaimEvent event) {
        if (WarManager.instance().isInWar(event.getSettlement())) {
            event.setCancelMessage(United.messenger().get("war-lock.action-blocked"));
            event.setCancelled(true);
            return;
        }
        var coords = event.getChunkCoordinates();
        if (coords != null && WarManager.instance().isChunkInWarZone(coords)) {
            event.setCancelMessage(United.messenger().get("war-lock.claim-in-war-zone"));
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSettlementPreCreate(SettlementPreCreateEvent event) {
        var coords = event.getChunkCoordinates();
        if (coords == null || !WarManager.instance().isChunkInWarZone(coords))
            return;
        event.setCancelMessage(United.messenger().get("war-lock.create-in-war-zone"));
        event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSettlementPreMerge(SettlementPreMergeEvent event) {
        if (!WarManager.instance().isInWar(event.getSettlement()) && !WarManager.instance().isInWar(event.getPrevailing()))
            return;
        event.setCancelMessage(United.messenger().get("war-lock.action-blocked"));
        event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSettlementPreJoinCountry(SettlementPreJoinCountryEvent event) {
        if (!WarManager.instance().isInWar(event.getSettlement()) && !WarManager.instance().isInWar(event.getCountry()))
            return;
        event.setCancelMessage(United.messenger().get("war-lock.action-blocked"));
        event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSettlementPreBankruptcyRemoval(SettlementPreBankruptcyRemovalEvent event) {
        if (WarManager.instance().isInWar(event.getSettlement()))
            event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onCountryPreBankruptcyRemoval(CountryPreBankruptcyRemovalEvent event) {
        if (WarManager.instance().isInWar(event.getCountry()))
            event.setCancelled(true);
    }

    private boolean isPlayerLocked(UUID playerId) {
        if (playerId == null)
            return false;
        var citizen = UnitedLandsDataManager.instance().getCitizen(playerId);
        return citizen != null && citizen.hasSettlement() && WarManager.instance().isInWar(citizen.getSettlement());
    }

    private String normalize(String command) {
        var parts = command.trim().toLowerCase(Locale.ROOT).split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty())
            return "";

        var label = parts[0];
        var namespaceEnd = label.indexOf(':');
        if (namespaceEnd >= 0)
            label = label.substring(namespaceEnd + 1);

        var registered = Bukkit.getCommandMap().getCommand(label);
        if (registered != null)
            label = registered.getName().toLowerCase(Locale.ROOT);

        parts[0] = label;
        return String.join(" ", parts);
    }

}
