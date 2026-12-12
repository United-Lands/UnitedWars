package org.unitedlands.wars.listeners;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerEditBookEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.unitedlands.utils.CoordinateUtils;
import org.unitedlands.utils.United;
import org.unitedlands.wars.UnitedWars;
import org.unitedlands.wars.managers.PlayerWarStatsManager;
import org.unitedlands.wars.managers.SiegeManager;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarRegistry;
import org.unitedlands.wars.schedulers.WarScheduler;
import org.unitedlands.wars.utils.WarBookUtils;

import net.kyori.adventure.text.Component;

@UnitedListener
public class ServerEventListener implements Listener {

    private static final int OFF_HAND_SLOT = 40;

    public ServerEventListener() {
    }

    @EventHandler
    public void onServerLoad(ServerLoadEvent event) {
        var plugin = UnitedWars.instance();
        try {
            WarManager.instance().loadWars();
            PlayerWarStatsManager.instance().loadWarStats();
        } catch (RuntimeException ex) {
            United.logger().error("Could not load war data, disabling UnitedWars to protect existing data: " + ex.getMessage(), "UnitedWars");
            Bukkit.getPluginManager().disablePlugin(plugin);
            return;
        }
        plugin.markDataLoaded();
        WarScheduler.instance().initialize();
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        WarManager.instance().validateMetaData(event.getPlayer());
        if (!WarRegistry.instance().anyWarsPending() && !WarRegistry.instance().anyWarsActive())
            return;
        WarManager.instance().updatePlayerLists();
        SiegeManager.instance().updateSieges();
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (!WarRegistry.instance().anyWarsPending() && !WarRegistry.instance().anyWarsActive())
            return;

        SiegeManager.instance().removePlayerFromAllSiegeChunks(event.getPlayer());

        // Delay by one tick so the quitting player is actually considered offline
        Bukkit.getScheduler().runTaskLater(UnitedWars.instance(), () -> {
            WarManager.instance().updatePlayerLists();
            SiegeManager.instance().updateSieges();
        }, 1);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (!WarRegistry.instance().anyWarsActive())
            return;
        SiegeManager.instance().removePlayerFromAllSiegeChunks(event.getEntity());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        if (!WarRegistry.instance().anyWarsActive())
            return;

        var player = event.getPlayer();

        // The player is only moved to the respawn location after this event
        Bukkit.getScheduler().runTask(UnitedWars.instance(), () -> {
            if (!player.isOnline())
                return;
            var coords = CoordinateUtils.locationToChunkCoordinates(player.getLocation());
            if (WarRegistry.instance().isChunkInWarZone(coords))
                SiegeManager.instance().updatePlayersInChunk(player, null, coords);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        if (!WarRegistry.instance().anyWarsActive())
            return;

        var player = event.getPlayer();

        Bukkit.getScheduler().runTask(UnitedWars.instance(), () -> {
            if (!player.isOnline())
                return;
            SiegeManager.instance().removePlayerFromAllSiegeChunks(player);
            var coords = CoordinateUtils.locationToChunkCoordinates(player.getLocation());
            if (WarRegistry.instance().isChunkInWarZone(coords))
                SiegeManager.instance().updatePlayersInChunk(player, null, coords);
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        for (var ingredient : event.getInventory().getMatrix()) {
            if (ingredient != null && WarBookUtils.isWarBook(ingredient)) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    // Workaround for book signing
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBookEdit(PlayerEditBookEvent event) {

        var inventory = event.getPlayer().getInventory();
        int slot;
        if (isUnsignedWarBook(inventory.getItemInMainHand()))
            slot = inventory.getHeldItemSlot();
        else if (isUnsignedWarBook(inventory.getItemInOffHand()))
            slot = OFF_HAND_SLOT;
        else
            return;
        var item = inventory.getItem(slot);

        event.setCancelled(true);

        if (event.isSigning()) {

            var newMeta = (BookMeta) event.getNewBookMeta();
            newMeta.displayName(Component.text(newMeta.getTitle()));

            var signedBook = ItemStack.of(Material.WRITTEN_BOOK, 1);
            signedBook.setItemMeta(newMeta);

            // Swap the book a tick later, otherwise Minecraft will overwrite
            // the slot with the old book.
            Bukkit.getScheduler().runTaskLater(UnitedWars.instance(), () -> {
                if (isUnsignedWarBook(inventory.getItem(slot)))
                    inventory.setItem(slot, signedBook);
            }, 1);

        } else {
            item.setItemMeta(event.getNewBookMeta());
        }
    }

    private boolean isUnsignedWarBook(ItemStack item) {
        return item != null && item.getType().equals(Material.WRITABLE_BOOK) && WarBookUtils.isWarBook(item);
    }

}
