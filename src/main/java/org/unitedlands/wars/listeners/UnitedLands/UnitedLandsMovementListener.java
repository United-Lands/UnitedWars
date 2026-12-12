package org.unitedlands.wars.listeners.UnitedLands;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.util.Vector;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.unitedlands.classes.events.base.PlayerChangeChunkEvent;
import org.unitedlands.unitedlands.classes.events.player.PlayerEnterSettlementEvent;
import org.unitedlands.unitedlands.utils.CoordinateUtils;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.managers.SiegeManager;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedListener
public class UnitedLandsMovementListener implements Listener {

    @EventHandler
    public void onEnterSettlement(PlayerEnterSettlementEvent event) {
        if (!WarRegistry.instance().anyWarsActive())
            return;
        var coords = CoordinateUtils.locationToChunkCoordinates(event.getLocation());

        if (WarRegistry.instance().isChunkInWarZone(coords)) {
            United.messenger().send(event.getPlayer(), "player.war-zone.entering");
        }
    }

    @EventHandler
    public void onChangeChunk(PlayerChangeChunkEvent event) {

        if (!WarRegistry.instance().anyWarsActive())
            return;

        if (WarRegistry.instance().isChunkInWarZone(event.getToCoordinates())) {
            handleElytra(event.getPlayer());
        } else {
            if (!WarRegistry.instance().isChunkInWarZone(event.getFromCoordinates()))
                return;
        }

        SiegeManager.instance().updatePlayersInChunk(event.getPlayer(), event.getFromCoordinates(), event.getToCoordinates());
    }

    private void handleElytra(Player player) {

        if (!UnitedWarsConfig.get().warzonePvp().disableElytra())
            return;

        if (!player.isGliding())
            return;

        player.setGliding(false);
        player.setVelocity(new Vector());
        United.messenger().send(player, "errors.elytra");
    }

}
