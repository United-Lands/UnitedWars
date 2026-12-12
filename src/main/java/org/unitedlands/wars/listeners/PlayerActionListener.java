package org.unitedlands.wars.listeners;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerRiptideEvent;
import org.bukkit.util.Vector;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.utils.United;
import org.unitedlands.wars.UnitedWars;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedListener
public class PlayerActionListener implements Listener {

    @EventHandler
    public void onProjectileShoot(ProjectileLaunchEvent event) {

        if (event.getEntity().getShooter() instanceof Player) {

            Player player = (Player) event.getEntity().getShooter();

            if (!WarRegistry.instance().isLocationInActivePlayerWarzone(player, event.getLocation()))
                return;

            var type = event.getEntityType().toString();

            var customProjectileCooldowns = UnitedWarsConfig.get().warzonePvp().cooldowns().projectiles();
            if (!customProjectileCooldowns.keys().contains(type))
                return;

            Bukkit.getScheduler().runTaskLater(UnitedWars.instance(), () -> {
                player.setCooldown(Material.getMaterial(type), UnitedWarsConfig.get().warzonePvp().cooldowns().projectiles().get(type).cooldown() * 20);
            }, 1L);

        }

    }

    @EventHandler
    public void onItemConsume(PlayerItemConsumeEvent event) {

        Player player = (Player) event.getPlayer();

        if (!WarRegistry.instance().isLocationInActivePlayerWarzone(player, player.getLocation()))
            return;

        var type = event.getItem().getType().toString();

        var customFoodCooldowns = UnitedWarsConfig.get().warzonePvp().cooldowns().foods();
        if (!customFoodCooldowns.keys().contains(type))
            return;

        Bukkit.getScheduler().runTaskLater(UnitedWars.instance(), () -> {
            player.setCooldown(Material.getMaterial(type), UnitedWarsConfig.get().warzonePvp().cooldowns().foods().get(type).cooldown() * 20);
        }, 1L);

    }

    @EventHandler
    public void onToggleGlide(EntityToggleGlideEvent event) {

        if (event.getEntity() instanceof Player) {

            var player = (Player) event.getEntity();
            if (!WarRegistry.instance().isLocationInActivePlayerWarzone(player, player.getLocation()))
                return;

            if (event.isGliding()) {
                if (UnitedWarsConfig.get().warzonePvp().disableElytra()) {
                    event.setCancelled(true);
                    United.messenger().send(player, "errors.elytra");
                }
            }
        }
    }

    @EventHandler
    public void onRipTide(PlayerRiptideEvent event) {

        var player = (Player) event.getPlayer();
        if (!WarRegistry.instance().isLocationInActivePlayerWarzone(player, player.getLocation()))
            return;

        Bukkit.getScheduler().runTaskLater(UnitedWars.instance(), () -> {
            player.setVelocity(new Vector());
            United.messenger().send(player, "errors.riptide");
        }, 2L);

    }

}
