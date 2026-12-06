package org.unitedlands.wars.managers;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.bukkit.entity.Player;
import org.unitedlands.unitedlands.classes.Coordinates;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.war.SiegeChunk;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.bossbar.BossBar.Color;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;

public class SiegeChunkDisplayManager {

    private static SiegeChunkDisplayManager instance;

    private Map<Coordinates, BossBar> healthBars = new HashMap<>();
    private Map<Coordinates, Set<Player>> healthBarViewers = new HashMap<>();

    public static SiegeChunkDisplayManager instance() {
        return instance;
    }

    public SiegeChunkDisplayManager() {
        instance = this;
    }

    public void updateHealthBar(SiegeChunk siegeChunk) {
        var healthBar = healthBars.get(siegeChunk.getCoordinates());
        if (healthBar == null)
            return;

        updateHealthBar(healthBar, siegeChunk);
    }

    public void updateHealthBar(BossBar healthBar, SiegeChunk siegeChunk) {

        var progress = Math.max(0f, (float) siegeChunk.getCurrentHealth() / (float) siegeChunk.getMaxHealth());

        String label = "";
        Color color = Color.GREEN;

        if (siegeChunk.isOccupied() || siegeChunk.getWarZone().isOccupied()) {
            label += United.messenger().get("siege-bar.occupied");
            color = Color.RED;
        } else if (!siegeChunk.getWarZone().isSiegeEnabled()) {
            label += United.messenger().get("siege-bar.siege-disabled");
            color = Color.WHITE;
        } else {
            var owner = siegeChunk.getOwner();
            if (owner != null) {
                label += United.messenger().get("siege-bar.owner", owner.getColoredCleanName());
            } else {
                label += United.messenger().get("siege-bar.unowned");
            }

            label += United.messenger().get("siege-bar.health", String.valueOf(siegeChunk.getCurrentHealth()), String.valueOf(siegeChunk.getMaxHealth()));

            if (progress <= 0.33f)
                color = Color.RED;
            else if (progress <= 0.66f)
                color = Color.YELLOW;
        }

        healthBar.name(MiniMessage.miniMessage().deserialize(label));
        healthBar.progress(progress);
        healthBar.color(color);

        healthBars.put(siegeChunk.getCoordinates(), healthBar);
    }

    public void addPlayerToHealthBar(SiegeChunk siegeChunk, Player player) {

        var healthBar = healthBars.get(siegeChunk.getCoordinates());
        if (healthBar == null) {
            healthBar = createHealthBar(siegeChunk);
        }
        healthBar.addViewer(player);

        var viewerList = healthBarViewers.computeIfAbsent(siegeChunk.getCoordinates(), v -> new HashSet<>());
        viewerList.add(player);
    }

    public void removePlayerFromHealthBar(SiegeChunk siegeChunk, Player player) {

        var coords = siegeChunk.getCoordinates();

        var healthBar = healthBars.get(coords);
        if (healthBar != null)
            healthBar.removeViewer(player);

        var viewerList = healthBarViewers.get(coords);
        if (viewerList != null)
            viewerList.remove(player);

        if (viewerList == null || viewerList.isEmpty()) {
            healthBars.remove(coords);
            healthBarViewers.remove(coords);
        }
    }

    private BossBar createHealthBar(SiegeChunk siegeChunk) {
        var healthBar = healthBars.get(siegeChunk.getCoordinates());
        if (healthBar == null) {
            healthBar = BossBar.bossBar(
                    Component.text(""),
                    1f,
                    BossBar.Color.GREEN,
                    BossBar.Overlay.NOTCHED_10);
            healthBars.put(siegeChunk.getCoordinates(), healthBar);
        }
        updateHealthBar(healthBar, siegeChunk);
        return healthBar;
    }

    public void removeHealthBar(SiegeChunk siegeChunk) {
        var viewers = healthBarViewers.remove(siegeChunk.getCoordinates());
        var healthBar = healthBars.remove(siegeChunk.getCoordinates());
        if (healthBar != null && viewers != null) {
            for (var viewer : viewers) {
                healthBar.removeViewer(viewer);
            }
        }
    }

}
