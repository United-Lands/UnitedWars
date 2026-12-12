package org.unitedlands.wars.schedulers;

import org.bukkit.scheduler.BukkitTask;
import org.unitedlands.utils.United;
import org.unitedlands.wars.UnitedWars;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.managers.PlayerWarStatsManager;
import org.unitedlands.wars.managers.SiegeManager;
import org.unitedlands.wars.managers.WarImmunityManager;
import org.unitedlands.wars.managers.WarManager;

public class WarScheduler {

    private static WarScheduler instance;

    public static WarScheduler instance() {
        return instance;
    }

    private BukkitTask warSchedulerTask;

    public WarScheduler() {
        instance = this;
    }

    public void initialize() {

        Long checkInterval = UnitedWarsConfig.get().warSchedulerCheckInterval() * 20l;
        warSchedulerTask = UnitedWars.instance().getServer().getScheduler().runTaskTimer(UnitedWars.instance(),
                this::run, checkInterval,
                checkInterval);

        United.logger().info("War scheduler set to running with interval: " + checkInterval + " ticks.");
        United.logger().info("War scheduler initialized");
    }

    public void run() {
        if (WarManager.instance().updatePlayerLists())
            SiegeManager.instance().updateSieges();
        WarManager.instance().handleWars();
        WarImmunityManager.instance().removeExpiredImmunities();
        SiegeManager.instance().handleSiegeChunks();
        PlayerWarStatsManager.instance().saveChangedStats();
    }

    public void shutdown() {
        if (warSchedulerTask != null) {
            warSchedulerTask.cancel();
            United.logger().info("War scheduler stopped.");
        } else {
            United.logger().info("War scheduler was not running.");
        }
    }
}
