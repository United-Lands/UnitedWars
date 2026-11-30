package org.unitedlands.wars.classes.db;

import java.sql.SQLException;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.unitedlands.classes.database.BaseDbService;
import org.unitedlands.libs.ormlite.dao.Dao;
import org.unitedlands.wars.classes.stats.PlayerWarStats;


public class PlayerWarStatsService extends BaseDbService<PlayerWarStats> {

    public PlayerWarStatsService(Dao<PlayerWarStats, UUID> dao) {
        super(dao);
    }

    
    public PlayerWarStats getWarStatsForPlayer(UUID id) {
        try {
            return dao.queryForFirst(dao.queryBuilder()
                    .where()
                    .eq("player_id", id)
                    .prepare());
        } catch (SQLException e) {
            e.printStackTrace();
            return null;
        }
    }


    public CompletableFuture<PlayerWarStats> getWarStatsForPlayerAsync(UUID id) {
        return readAsync("Query of war stats for " + id, () -> {
            return dao.queryForFirst(
                dao.queryBuilder()
                .where()
                .eq("player_id", id)
                .prepare());
        }, null);
    }

}
