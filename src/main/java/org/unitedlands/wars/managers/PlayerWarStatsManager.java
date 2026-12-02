package org.unitedlands.wars.managers;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import org.bukkit.entity.Player;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.stats.PlayerWarStats;

public class PlayerWarStatsManager {
    private static PlayerWarStatsManager instance;

    public static PlayerWarStatsManager instance() {
        return instance;
    }

    private final DatabaseManager databaseManager;
    private Map<UUID, PlayerWarStats> playerWarStats = new HashMap<>();

    public PlayerWarStatsManager(DatabaseManager databaseManager) {
        instance = this;
        this.databaseManager = databaseManager;
    }

    public static enum WarStatType {
        PLAYER_KILL,
        NPC_KILL,
        PLAYER_DEATH,
        NPC_DEATH,
        CAPTURE,
        SCORE
    }

    public void loadWarStats() {
        CompletableFuture<List<PlayerWarStats>> playerWarStatsFuture = databaseManager.getPlayerWarStatsService().getAllAsync();

        try {
            buildWarStats(playerWarStatsFuture.get());
        } catch (Exception ex) {
            United.logger().error("Loading failed: " + ex.getMessage(), "UnitedWars");
            throw new RuntimeException("App init failed", ex);
        }

    }

    private void buildWarStats(List<PlayerWarStats> stats) {
        for (var stat : stats) {
            playerWarStats.put(stat.getPlayerId(), stat);
        }
        United.logger().info("Loaded " + stats.size() + " player war stats from the database." );
    }

    public PlayerWarStats getPlayerStats(UUID uuid) {
        return playerWarStats.get(uuid);
    }

    public void updatePlayerStats(Map<WarStatType, Integer> statChanges, Player player) {

        var playerStats = getWarStats(player);

        if (playerStats == null) {
            playerStats = new PlayerWarStats(player.getUniqueId());
            createWarStats(playerStats);
        }

        for (var entry : statChanges.entrySet()) {
            switch (entry.getKey()) {
                case PLAYER_KILL:
                    playerStats.setPlayerKills(playerStats.getPlayerKills() + entry.getValue());
                    break;
                case NPC_KILL:
                    playerStats.setNpcKills(playerStats.getNpcKills() + entry.getValue());
                    break;
                case PLAYER_DEATH:
                    playerStats.setPlayerDeaths(playerStats.getPlayerDeaths() + entry.getValue());
                    break;
                case NPC_DEATH:
                    playerStats.setNpcDeaths(playerStats.getNpcDeaths() + entry.getValue());
                    break;
                case CAPTURE:
                    playerStats.setChunkCaptures(playerStats.getChunkCaptures() + entry.getValue());
                    break;
                case SCORE:
                    playerStats.setScoredPoints(playerStats.getScoredPoints() + entry.getValue());
                    break;
                default:
                    break;
            }
        }

        updateWarStats(playerStats);
    }

    public int getTotalFor(WarStatType statType) {
        return switch (statType) {
            case PLAYER_KILL -> playerWarStats.values().stream().collect(Collectors.summingInt(PlayerWarStats::getPlayerKills));
            case NPC_KILL -> playerWarStats.values().stream().collect(Collectors.summingInt(PlayerWarStats::getNpcKills));
            case PLAYER_DEATH -> playerWarStats.values().stream().collect(Collectors.summingInt(PlayerWarStats::getPlayerDeaths));
            case NPC_DEATH -> playerWarStats.values().stream().collect(Collectors.summingInt(PlayerWarStats::getNpcDeaths));
            case CAPTURE -> playerWarStats.values().stream().collect(Collectors.summingInt(PlayerWarStats::getChunkCaptures));
            case SCORE -> playerWarStats.values().stream().collect(Collectors.summingInt(PlayerWarStats::getScoredPoints));
        };
    }

    private PlayerWarStats getWarStats(Player player) {
        return playerWarStats.get(player.getUniqueId());
    }

    private void createWarStats(PlayerWarStats stats) {
        if (playerWarStats.containsKey(stats.getPlayerId()))
            return;

        playerWarStats.put(stats.getPlayerId(), stats);
        databaseManager.getPlayerWarStatsService().createAsync(stats);
    }

    private void updateWarStats(PlayerWarStats stats) {
        playerWarStats.put(stats.getPlayerId(), stats);
        databaseManager.getPlayerWarStatsService().updateAsync(stats);
    }

}
