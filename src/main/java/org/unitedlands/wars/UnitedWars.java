package org.unitedlands.wars;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import org.unitedlands.utils.United;
import org.unitedlands.classes.database.BaseDbService;
import org.unitedlands.wars.integrations.LuckPermsIntegration;
import org.unitedlands.wars.listeners.PlayerDeathListener;
import org.unitedlands.wars.listeners.WarLockListener;
import org.unitedlands.wars.listeners.ServerEventListener;
import org.unitedlands.wars.listeners.WarEventsListener;
import org.unitedlands.wars.listeners.UnitedLands.UnitedLandsCountryListener;
import org.unitedlands.wars.listeners.UnitedLands.UnitedLandsSettlementListener;
import org.unitedlands.wars.listeners.UnitedLands.UnitedLandsPermissableListener;
import org.unitedlands.wars.listeners.UnitedLands.UnitedLandsInfoscreenListener;
import org.unitedlands.wars.listeners.UnitedLands.UnitedLandsMovementListener;
import org.unitedlands.wars.listeners.UnitedLands.UnitedLandsDataListener;
import org.unitedlands.wars.managers.DatabaseManager;
import org.unitedlands.wars.managers.PlayerWarStatsManager;
import org.unitedlands.wars.managers.SiegeChunkDisplayManager;
import org.unitedlands.wars.managers.SiegeManager;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarMetaDataManager;
import org.unitedlands.wars.schedulers.WarScheduler;

import org.unitedlands.libs.ormlite.logger.LoggerFactory;
import org.unitedlands.libs.ormlite.logger.NullLogBackend;

public class UnitedWars extends JavaPlugin {

    private static UnitedWars instance;
    private DatabaseManager databaseManager;
    private LuckPermsIntegration luckPermsIntegration;
    private boolean dataLoaded = false;

    @Override
    public void onEnable() {

        LoggerFactory.setLogBackendFactory(new NullLogBackend.NullLogBackendFactory());

        instance = this;

        saveDefaultConfig();

        try {
            createManagers();
        } catch (RuntimeException ex) {
            United.logger().error("Could not initialize UnitedWars, disabling plugin: " + ex.getMessage(), "UnitedWars");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        registerListeners();

        loadIntegrations();

        getLogger().info("UnitedWars initialized.");
    }

    @Override
    public void onDisable() {

        if (WarScheduler.instance() != null)
            WarScheduler.instance().shutdown();

        if (databaseManager == null)
            return;

        if (dataLoaded) {
            try {
                if (WarManager.instance() != null)
                    WarManager.instance().saveChangedData();
                if (SiegeManager.instance() != null)
                    SiegeManager.instance().saveChangedSiegeChunks();
                if (PlayerWarStatsManager.instance() != null)
                    PlayerWarStatsManager.instance().saveChangedStats();
            } catch (Exception ex) {
                United.logger().error("Could not flush war data on shutdown: " + ex.getMessage(), "UnitedWars");
            }
        }

        if (databaseManager.getConnectionSource() != null)
            BaseDbService.shutdownWriter(databaseManager.getConnectionSource(), 30);

        databaseManager.close();
    }

    private void createManagers() {
        databaseManager = new DatabaseManager();
        databaseManager.initialize();

        new WarManager(databaseManager);
        new SiegeManager(databaseManager);
        new PlayerWarStatsManager(databaseManager);
        new SiegeChunkDisplayManager();
        new WarMetaDataManager();
        new WarScheduler();
    }

    private void registerListeners() {
        getServer().getPluginManager().registerEvents(new ServerEventListener(), this);
        getServer().getPluginManager().registerEvents(new WarEventsListener(), this);
        getServer().getPluginManager().registerEvents(new UnitedLandsMovementListener(), this);
        getServer().getPluginManager().registerEvents(new UnitedLandsCountryListener(), this);
        getServer().getPluginManager().registerEvents(new UnitedLandsSettlementListener(), this);
        getServer().getPluginManager().registerEvents(new UnitedLandsPermissableListener(), this);
        getServer().getPluginManager().registerEvents(new UnitedLandsDataListener(), this);
        getServer().getPluginManager().registerEvents(new UnitedLandsInfoscreenListener(), this);
        getServer().getPluginManager().registerEvents(new PlayerDeathListener(), this);
        getServer().getPluginManager().registerEvents(new WarLockListener(), this);
    }

    private void loadIntegrations() {
        Plugin mythicMobs = Bukkit.getPluginManager().getPlugin("LuckPerms");
        if (mythicMobs != null && mythicMobs.isEnabled()) {
            United.logger().info("LuckPerms found, enabling perm-based features.", "UnitedWars");
            luckPermsIntegration = new LuckPermsIntegration();
        } else {
            United.logger().info("LuckPerms not found, perm-based features will be disabled", "UnitedWars");
        }
    }

    public static UnitedWars instance() {
        return instance;
    }

    public void markDataLoaded() {
        dataLoaded = true;
    }

    public LuckPermsIntegration getLuckPermsIntegration() {
        return luckPermsIntegration;
    }

}
