package org.unitedlands.wars.listeners.UnitedLands;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.unitedlands.unitedlands.classes.events.base.PermissablePlayerDamageEvent;
import org.unitedlands.unitedlands.classes.events.base.PermissablePlayerDamageEvent.DamageType;
import org.unitedlands.unitedlands.utils.CoordinateUtils;
import org.unitedlands.wars.managers.WarManager;

public class UnitedLandsDamageListener implements Listener {

    @EventHandler
    public void onPermissablePlayerDamage(PermissablePlayerDamageEvent event) {

        if (event.getDamageType() != DamageType.PVP)
            return;
        if (!(event.getTarget() instanceof Player victim))
            return;
        if (!WarManager.instance().anyWarsActive())
            return;

        var coords = CoordinateUtils.locationToChunkCoordinates(event.getLocation());

        for (var war : WarManager.instance().getActiveWars()) {
            if (!war.hasChunkInWarZone(coords))
                continue;

            if (war.getPlayerFaction(event.getPlayer()) != null && war.getPlayerFaction(victim) != null) {
                event.setCancelled(false);
                return;
            }
        }
    }

}
