package org.unitedlands.wars;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import org.unitedlands.utils.United;
import org.unitedlands.classes.database.BaseDbService;
import org.unitedlands.unitedlands.classes.GeopolAttributeScope;
import org.unitedlands.unitedlands.managers.GeopolAttributeManager;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.integrations.LuckPermsIntegration;
import org.unitedlands.wars.managers.DatabaseManager;
import org.unitedlands.wars.managers.MercenaryManager;
import org.unitedlands.wars.managers.MilitaryRankManager;
import org.unitedlands.wars.managers.PlayerWarStatsManager;
import org.unitedlands.wars.managers.SiegeChunkDisplayManager;
import org.unitedlands.wars.managers.SiegeManager;
import org.unitedlands.wars.managers.WarImmunityManager;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarRegistry;
import org.unitedlands.wars.managers.WarMetaDataManager;
import org.unitedlands.wars.managers.WarValidator;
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

        registerGeopolAttributes();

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

        var warRegistry = new WarRegistry();
        new WarManager(databaseManager, warRegistry);
        new MercenaryManager(databaseManager);
        new SiegeManager(databaseManager);
        new PlayerWarStatsManager(databaseManager);
        new SiegeChunkDisplayManager();
        new WarMetaDataManager();
        new MilitaryRankManager();
        new WarImmunityManager();
        new WarValidator();
        new WarScheduler();
    }

    public void registerGeopolAttributes() {
        var manager = GeopolAttributeManager.instance();
        var section = UnitedWarsConfig.get().geopolAttributeDefaults();
        manager.unregisterAll(this);
        manager.register(this, GeopolAttributeScope.SETTLEMENT, section);
        manager.register(this, GeopolAttributeScope.COUNTRY, section);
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
