package org.unitedlands.wars.classes.stats;

import java.util.UUID;

import org.unitedlands.classes.database.Identifiable;
import org.unitedlands.wars.classes.db.TrackedEntity;
import org.unitedlands.libs.ormlite.field.DatabaseField;

public class PlayerWarStats implements Identifiable, TrackedEntity {

    @DatabaseField(id = true, width = 36, canBeNull = false)
    private UUID uuid;

    @DatabaseField(unique = true, width = 36, canBeNull = false, columnName = "player_id")
    private UUID playerId;

    @DatabaseField(columnName = "player_kills")
    private int playerKills;
    @DatabaseField(columnName = "npc_kills")
    private int npcKills;
    @DatabaseField(columnName = "player_deaths")
    private int playerDeaths;
    @DatabaseField(columnName = "npc_deaths")
    private int npcDeaths;

    @DatabaseField(columnName = "chunk_captures")
    private int chunkCaptures;
    @DatabaseField(columnName = "scored_points")
    private int scoredPoints;

    private transient boolean stateChanged = false;

    public PlayerWarStats() {
    }

    private transient boolean needsInsert = false;

    @Override
    public boolean needsInsert() {
        return needsInsert;
    }

    @Override
    public void setNeedsInsert(boolean needsInsert) {
        this.needsInsert = needsInsert;
    }

    @Override
    public boolean stateChanged() {
        return stateChanged;
    }

    @Override
    public void setStateChanged(boolean stateChanged) {
        this.stateChanged = stateChanged;
    }

    public PlayerWarStats(UUID playerId) {
        this.uuid = UUID.randomUUID();
        this.playerId = playerId;
    }

    public UUID getUuid() {
        return uuid;
    }

    public void setUuid(UUID uuid) {
        this.uuid = uuid;
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public void setPlayerId(UUID playerId) {
        this.playerId = playerId;
    }

    public int getPlayerKills() {
        return playerKills;
    }

    public void setPlayerKills(int playerKills) {
        this.playerKills = playerKills;
    }

    public int getNpcKills() {
        return npcKills;
    }

    public void setNpcKills(int npcKills) {
        this.npcKills = npcKills;
    }

    public int getPlayerDeaths() {
        return playerDeaths;
    }

    public void setPlayerDeaths(int playerDeaths) {
        this.playerDeaths = playerDeaths;
    }

    public int getNpcDeaths() {
        return npcDeaths;
    }

    public void setNpcDeaths(int npcDeaths) {
        this.npcDeaths = npcDeaths;
    }

    public int getChunkCaptures() {
        return chunkCaptures;
    }

    public void setChunkCaptures(int chunkCaptures) {
        this.chunkCaptures = chunkCaptures;
    }

    public int getScoredPoints() {
        return scoredPoints;
    }

    public void setScoredPoints(int scoredPoints) {
        this.scoredPoints = scoredPoints;
    }

    public double getPlayerKDR() {
        return (double)playerKills / Math.max(1d, (double)playerDeaths);
    }

    public double getNpcKDR() {
        return (double)npcKills / Math.max(1d, (double)npcDeaths);
    }

    public double getKDR() {
        return ((double)npcKills + (double)playerKills) / Math.max(1d, (double)npcDeaths + (double)playerDeaths);
    }

    public double getWeightedKDR() {
        // Kill-weighted KDR score
        return getKDR() * Math.sqrt((double)npcKills + (double)playerKills); 
    }

    public boolean isEmpty() {
        return playerKills == 0 && playerDeaths == 0 && npcKills == 0 && npcDeaths == 0 && chunkCaptures == 0 && scoredPoints == 0;
    }

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = 1;
        result = prime * result + ((uuid == null) ? 0 : uuid.hashCode());
        return result;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj)
            return true;
        if (obj == null)
            return false;
        if (getClass() != obj.getClass())
            return false;
        PlayerWarStats other = (PlayerWarStats) obj;
        if (uuid == null) {
            if (other.uuid != null)
                return false;
        } else if (!uuid.equals(other.uuid))
            return false;
        return true;
    }

}
