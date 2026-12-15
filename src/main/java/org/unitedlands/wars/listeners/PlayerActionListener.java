package org.unitedlands.wars.listeners;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

import org.bukkit.Bukkit;
import org.bukkit.Location;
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
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.unitedlands.UnitedLib;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.unitedlands.classes.Settlement;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.registrars.config.UnitedDynamicSection;
import org.unitedlands.utils.United;
import org.unitedlands.wars.UnitedWars;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.classes.config.UnitedWarsConfig.CooldownRecord;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedListener
public class PlayerActionListener implements Listener {

    private static final Set<TeleportCause> BLOCKED_TELEPORT_CAUSES = EnumSet.of(TeleportCause.PLUGIN, TeleportCause.COMMAND, TeleportCause.UNKNOWN);
    private static final double SHORT_TELEPORT_DISTANCE_SQUARED = 16 * 16;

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

        if (event.getItem().getType() == Material.CHORUS_FRUIT && !UnitedWarsConfig.get().warzonePvp().allowChorusFruit()) {
            event.setCancelled(true);
            United.messenger().send(player, "errors.chorus-fruit");
            return;
        }

        applyCooldown(player, event.getItem(), UnitedWarsConfig.get().warzonePvp().cooldowns().foods());

    }

    @EventHandler
    public void onChorusTeleport(PlayerTeleportEvent event) {

        if (UnitedWarsConfig.get().warzonePvp().allowChorusFruit())
            return;

        if (event.getCause() != TeleportCause.CONSUMABLE_EFFECT)
            return;

        var player = event.getPlayer();
        if (!WarRegistry.instance().isLocationInActivePlayerWarzone(player, event.getTo()))
            return;

        event.setCancelled(true);
        United.messenger().send(player, "errors.chorus-fruit");
    }

    @EventHandler(ignoreCancelled = true)
    public void onWarZoneTeleport(PlayerTeleportEvent event) {

        if (!UnitedWarsConfig.get().warzonePvp().disableTeleport())
            return;
        if (!BLOCKED_TELEPORT_CAUSES.contains(event.getCause()))
            return;

        var player = event.getPlayer();
        var from = event.getFrom();
        var to = event.getTo();

        if (from.getWorld().equals(to.getWorld()) && from.distanceSquared(to) <= SHORT_TELEPORT_DISTANCE_SQUARED)
            return;

        var registry = WarRegistry.instance();
        if (!registry.isLocationInActivePlayerWarzone(player, from) && !registry.isLocationInActivePlayerWarzone(player, to))
            return;

        if (isAllowedSettlementSpawn(player, to))
            return;

        event.setCancelled(true);
        United.messenger().send(player, "errors.teleport");
    }

    private boolean isAllowedSettlementSpawn(Player player, Location destination) {
        var allowedSettlements = new HashSet<Settlement>();

        var citizen = UnitedLandsDataManager.instance().getCitizen(player);
        if (citizen != null && citizen.getSettlement() != null)
            allowedSettlements.add(citizen.getSettlement());

        for (var war : WarRegistry.instance().getActivePlayerWars(player)) {
            var faction = war.getPlayerFaction(player);
            if (faction == null)
                continue;
            allowedSettlements.addAll(faction.getSettlements());
            for (var country : faction.getCountries())
                allowedSettlements.addAll(country.getSettlements());
        }

        for (var settlement : allowedSettlements) {
            if (isSameBlock(settlement.getSpawn(), destination) || isSameBlock(settlement.getVisitorSpawn(), destination))
                return true;
        }
        return false;
    }

    private boolean isSameBlock(Location a, Location b) {
        if (a == null || b == null || a.getWorld() == null || !a.getWorld().equals(b.getWorld()))
            return false;
        return a.getBlockX() == b.getBlockX() && a.getBlockY() == b.getBlockY() && a.getBlockZ() == b.getBlockZ();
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
