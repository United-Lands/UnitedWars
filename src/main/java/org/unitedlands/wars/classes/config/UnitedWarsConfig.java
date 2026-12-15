package org.unitedlands.wars.classes.config;

import java.util.List;

import org.unitedlands.annotations.UnitedConfig;
import org.unitedlands.annotations.UnitedSection;
import org.unitedlands.annotations.UnitedSetting;
import org.unitedlands.registrars.config.UnitedConfigHandler;
import org.unitedlands.registrars.config.UnitedConfigs;
import org.unitedlands.registrars.config.UnitedDynamicSection;

@UnitedConfig(file = "config.yml") 
public interface UnitedWarsConfig extends UnitedConfigHandler  {

    static UnitedWarsConfig get() { return UnitedConfigs.get(UnitedWarsConfig.class); } // Pflicht

    @UnitedSection(key = "mysql")
    MysqlSettings mysql();

    record MysqlSettings(
            @UnitedSetting(key = "host",     def = "localhost")     String host,
            @UnitedSetting(key = "port",     def = "3306")          int    port,
            @UnitedSetting(key = "username", def = "unitedlands")   String username,
            @UnitedSetting(key = "password", def = "unitedlands")   String password,
            @UnitedSetting(key = "database", def = "unitedlands")   String database,
            @UnitedSetting(key = "use-ssl", def = "true")           boolean useSsl,
            @UnitedSetting(key = "reset-database-on-start", def = "false") boolean resetDatabaseOnStart
    ) {}

    @UnitedSetting(key = "warscheduler-check-interval", def = "15")
    long warSchedulerCheckInterval();

    @UnitedSection(key = "geopol-attribute-defaults")
    UnitedDynamicSection<org.unitedlands.unitedlands.classes.configs.UnitedLandsConfig.GeopolAttributeDefaults> geopolAttributeDefaults();
    
    @UnitedSetting(key = "world-blacklist")
    List<String> worldBlacklist();

    @UnitedSetting(key = "allow-invites-during-war", def = "false")
    boolean allowInvitesDuringWar();



    @UnitedSetting(key = "war-immunity-duration", def = "10080")
    long warImmunityDuration();

    @UnitedSection(key = "war-goal-settings")
    UnitedDynamicSection<WarGoalSetting> warGoalSettings();

    record WarGoalSetting(
        @UnitedSetting(key = "required-rank", def = "")       String requiredRank,
        @UnitedSetting(key = "warmup-time",   def = "86400")  long   warmupTime,
        @UnitedSetting(key = "duration",      def = "259200") long   duration,
        @UnitedSetting(key = "cost",          def = "30")     int    cost,
        @UnitedSetting(key = "war-lives",     def = "5")      int    warLives,
        @UnitedSection(key = "scorecaps")                     UnitedDynamicSection<GeneralIntValueSetting> scoreCaps
    ) { }

    @UnitedSection (key = "military-ranks")
    UnitedDynamicSection<MilitaryRankSetting> militaryRanks();

    record MilitaryRankSetting(
        @UnitedSetting(key = "score-multiplier", def = "1.0")   double  scoreMultiplier,
        @UnitedSetting(key = "unique",           def = "false") boolean unique
    ) { }

    @UnitedSection (key = "siege-settings")
    SiegeSettings siegeSettings();

    record SiegeSettings(
        @UnitedSection(key = "capture-markers")                                 CaptureMarkerSettings   captureMarkers,
        @UnitedSetting(key = "warcamp-templates",               def = "5")      int                     warcampTemplates,
        @UnitedSetting(key = "override-activity-requirement",   def = "false")  boolean                 overrideActivityRequirement,
        @UnitedSetting(key = "require-siege-from-border",       def = "true")   boolean                 requireSiegeFromBorder,
        @UnitedSetting(key = "use-superiority-multiplier",      def = "true")   boolean                 useSuperiorityMultiplier,
        @UnitedSetting(key = "health-decay-rate",               def = "1")      int                     healthDecayRate,
        @UnitedSetting(key = "health-restore-rate",             def = "1")      int                     healthRestoreRate,
        @UnitedSetting(key = "capture-health-reset-percent",    def = "25")     int                     captureHealthResetPercent,
        @UnitedSetting(key = "region-zone-search-radius",       def = "32")     int                     regionZoneSearchRadius,
        @UnitedSection(key = "chunk-max-health")                                UnitedDynamicSection<GeneralIntValueSetting> chunkMaxHealth
    ) { }

    record CaptureMarkerSettings(
        @UnitedSetting(key = "use",         def = "true")       boolean use,
        @UnitedSetting(key = "layer-key",   def = "unitedwars") String  layerKey,
        @UnitedSetting(key = "layer-name",  def = "Wars")       String  layerName,
        @UnitedSection(key = "markers")                         MarkerIcons markers
    ) { }

    record MarkerIcons(
        @UnitedSetting(key = "siege",       def = "siege")      String siege,
        @UnitedSetting(key = "home",        def = "home")       String home,
        @UnitedSetting(key = "fortress",    def = "fortress")   String fortress,
        @UnitedSetting(key = "camp",        def = "camp")       String camp
    ) {
        public String forChunkType(String chunkType) {
            return switch (chunkType) {
                case "home", "region-home" -> home;
                case "fortress" -> fortress;
                case "warcamp" -> camp;
                default -> siege;
            };
        }
    }

    record GeneralIntValueSetting(
        @UnitedSetting(key = "value", def = "1") int val
    ) { }


    
    @UnitedSection (key = "score-settings")
    ScoreSettings scoreSettings();

    record ScoreSettings(
        @UnitedSetting(key = "activity",        def = "1")  int                                             activity,
        @UnitedSection(key = "pvp-kill")                    PvpKillScoreSettings                             pvpKills,
        @UnitedSection(key = "chunk-capture")               UnitedDynamicSection<GeneralIntValueSetting>    chunkCapture

    ) { }

    record PvpKillScoreSettings(
        @UnitedSetting(key = "leader-kill-bonus-multiplier", def = "1") double leaderKillMultiplier,
        @UnitedSection(key = "rank-scores")                             UnitedDynamicSection<GeneralIntValueSetting> rankScores
    ) { }

    @UnitedSection(key = "notification-settings")
    UnitedDynamicSection<ScoreNotificationSetting> notificationSettings();

    record ScoreNotificationSetting(
        @UnitedSetting(key = "silent",  def = "false")          boolean silent,
        @UnitedSetting(key = "message", def = "score-default")  String message
    ) { }

    @UnitedSection (key = "war-book")
    WarBookSettings warBook();

    record WarBookSettings(
        @UnitedSetting(key = "name",    def = "Unnamed War")        String          name,
        @UnitedSetting(key = "content", def = "(Missing content)")  String          content,
        @UnitedSetting(key = "lore",    def = "")                   List<String>    lore
    ) { }

    @UnitedSection(key = "war-graves")
    WarGravesSettings warGraves();

    record WarGravesSettings(
        @UnitedSetting(key = "enable-war-grave-control", def = "true") boolean enableWarGraveControl,
        @UnitedSetting(key = "punish-third-party-interference", def = "true") boolean punishThirdPartyInterference,
        @UnitedSetting(key = "graves-in-friendly-land", def = "true") boolean gravesInFriendlyLand,
        @UnitedSetting(key = "graves-in-hostile-land", def = "true") boolean gravesInHostileLand,
        @UnitedSetting(key = "graves-in-wild-land", def = "true") boolean gravesInWildLand
    ) { }


    
    @UnitedSection(key = "warzone-pvp")
    WarZonePvpSettings warzonePvp();

    record WarZonePvpSettings(
        @UnitedSetting(key = "disable-elytra", def = "true") boolean disableElytra,
        @UnitedSetting(key = "disable-tp", def = "true") boolean disableTeleport,
        @UnitedSetting(key = "allow-chorus-fruit", def = "false") boolean allowChorusFruit,
        @UnitedSection(key = "cooldowns") Cooldowns cooldowns,
        @UnitedSection(key = "allowed-blocks") List<String> allowedBlocks,
        @UnitedSetting(key = "allow-switching", def = "false") boolean allowSwitching
    ) {}

    record Cooldowns(
        @UnitedSection(key = "projectiles") UnitedDynamicSection<CooldownRecord> projectiles,
        @UnitedSection(key = "food") UnitedDynamicSection<CooldownRecord> foods
    ) {}

    record CooldownRecord(
        @UnitedSetting(key = "cooldown", def = "0") int cooldown
    ) {}


}
