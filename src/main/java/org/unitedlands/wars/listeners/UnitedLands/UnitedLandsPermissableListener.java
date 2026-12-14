package org.unitedlands.wars.listeners.UnitedLands;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.unitedlands.classes.events.base.PermissablePlayerActionEvent;
import org.unitedlands.unitedlands.classes.events.base.PermissablePlayerDamageEvent;
import org.unitedlands.unitedlands.classes.events.base.PermissablePlayerDamageEvent.DamageType;
import org.unitedlands.unitedlands.utils.CoordinateUtils;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedListener
public class UnitedLandsPermissableListener implements Listener {

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPermissablePlayerAction(PermissablePlayerActionEvent event) {

        if (!WarRegistry.instance().isLocationInActivePlayerWarzone(event.getPlayer(), event.getLocation()))
            return;

        switch (event.getPermissionType()) {
        case PLACE:
        case BREAK:
            handleWarzoneBlocks(event);
            break;
        case SWITCH:
            handleWarzoneSwitch(event);
        default:
            return;
        }

    }

    private void handleWarzoneBlocks(PermissablePlayerActionEvent event) {
        var material = event.getMaterial();
        if (material == null)
            return;
        if (UnitedWarsConfig.get().warzonePvp().allowedBlocks().contains(material.toString())) {
            event.setCancelled(false);
        }
    }

    private void handleWarzoneSwitch(PermissablePlayerActionEvent event) {
        if (UnitedWarsConfig.get().warzonePvp().allowSwitching())
            event.setCancelled(false);
    }

    @EventHandler
    public void onPermissablePlayerDamage(PermissablePlayerDamageEvent event) {

        if (event.getDamageType() != DamageType.PVP)
            return;
        if (!(event.getTarget() instanceof Player victim))
            return;
        if (!WarRegistry.instance().anyWarsActive())
            return;

        var coords = CoordinateUtils.locationToChunkCoordinates(event.getLocation());

        for (var war : WarRegistry.instance().getActiveWars()) {
            if (!war.hasChunkInWarZone(coords))
                continue;

            if (war.getPlayerFaction(event.getPlayer()) != null && war.getPlayerFaction(victim) != null) {
                event.setCancelled(false);
                return;
            }
        }
    }

}
