package org.unitedlands.wars.listeners.UnitedLands;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.unitedlands.unitedlands.classes.Coordinates;
import org.unitedlands.unitedlands.classes.events.base.PlayerChangeChunkEvent;
import org.unitedlands.unitedlands.classes.events.player.PlayerEnterSettlementEvent;
import org.unitedlands.unitedlands.utils.CoordinateUtils;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.managers.SiegeManager;
import org.unitedlands.wars.managers.WarManager;

public class UnitedLandsMovementListener implements Listener {

    @EventHandler
    public void onEnterSettlement(PlayerEnterSettlementEvent event) {
        if (!WarManager.instance().anyWarsActive())
            return;
        var coords = CoordinateUtils.locationToChunkCoordinates(event.getLocation());

        if (WarManager.instance().isChunkInWarZone(coords)) {
            United.messenger().send(event.getPlayer(), "player.war-zone.entering");
        }
    }

    @EventHandler
    public void onChangeChunk(PlayerChangeChunkEvent event) {

        if (!WarManager.instance().anyWarsActive())
            return;

        if (WarManager.instance().isChunkInWarZone(event.getToCoordinates())) {
            handleElytra(event.getPlayer(), event.getToCoordinates());
        } else {
            if (!WarManager.instance().isChunkInWarZone(event.getFromCoordinates()))
                return;
        }

        SiegeManager.instance().updatePlayersInChunk(event.getPlayer(), event.getFromCoordinates(), event.getToCoordinates());
    }

    private void handleElytra(Player player, Coordinates coords) {

        if (UnitedWarsConfig.get().warzonePvp().disableElytra())
            return;

        ItemStack chestplate = player.getInventory().getChestplate();

        if (chestplate != null && chestplate.getType() == Material.ELYTRA) {
            player.setVelocity(new Vector());
            United.messenger().send(player, "errors.elytra");
        }
    }

}
