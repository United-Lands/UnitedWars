package org.unitedlands.wars.listeners;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.ThrowableProjectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerRiptideEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.unitedlands.UnitedLib;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.registrars.config.UnitedDynamicSection;
import org.unitedlands.utils.United;
import org.unitedlands.wars.UnitedWars;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.classes.config.UnitedWarsConfig.CooldownRecord;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedListener
public class PlayerActionListener implements Listener {

    @EventHandler
    public void onProjectileShoot(ProjectileLaunchEvent event) {

        if (event.getEntity().getShooter() instanceof Player) {

            Player player = (Player) event.getEntity().getShooter();

            if (!WarRegistry.instance().isLocationInActivePlayerWarzone(player, event.getLocation()))
                return;

            var item = getProjectileItem(event.getEntity());
            if (item != null)
                applyCooldown(player, item, UnitedWarsConfig.get().warzonePvp().cooldowns().projectiles());

        }

    }

    @EventHandler
    public void onItemConsume(PlayerItemConsumeEvent event) {

        Player player = (Player) event.getPlayer();

        if (!WarRegistry.instance().isLocationInActivePlayerWarzone(player, player.getLocation()))
            return;

        applyCooldown(player, event.getItem(), UnitedWarsConfig.get().warzonePvp().cooldowns().foods());

    }

    private void applyCooldown(Player player, ItemStack item, UnitedDynamicSection<CooldownRecord> cooldowns) {
        var key = UnitedLib.getInstance().getItemFactory().getFilterName(item);
        if (key == null || !cooldowns.has(key))
            return;

        var ticks = cooldowns.get(key).cooldown() * 20;
        Bukkit.getScheduler().runTaskLater(UnitedWars.instance(), () -> {
            if (player.isOnline())
                player.setCooldown(item, ticks);
        }, 1L);
    }

    private ItemStack getProjectileItem(Projectile projectile) {
        if (projectile instanceof ThrowableProjectile throwable)
            return throwable.getItem();
        if (projectile instanceof AbstractArrow arrow)
            return arrow.getItemStack();

        var material = Material.getMaterial(projectile.getType().name());
        return material != null && material.isItem() ? new ItemStack(material) : null;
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
