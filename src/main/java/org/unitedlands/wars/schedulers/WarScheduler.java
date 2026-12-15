package org.unitedlands.wars.schedulers;

import java.util.logging.Level;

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
        runStep("updating player lists", () -> {
            if (WarManager.instance().updatePlayerLists())
                SiegeManager.instance().updateSieges();
        });
        runStep("handling wars", WarManager.instance()::handleWars);
        runStep("removing expired immunities", WarImmunityManager.instance()::removeExpiredImmunities);
        runStep("handling siege chunks", SiegeManager.instance()::handleSiegeChunks);
        runStep("saving player war stats", PlayerWarStatsManager.instance()::saveChangedStats);
    }

    private void runStep(String description, Runnable step) {
        try {
            step.run();
        } catch (Exception ex) {
            UnitedWars.instance().getLogger().log(Level.SEVERE, "War scheduler failed while " + description, ex);
        }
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
