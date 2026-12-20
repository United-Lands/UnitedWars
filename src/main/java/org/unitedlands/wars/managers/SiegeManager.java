package org.unitedlands.wars.managers;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.unitedlands.unitedlands.classes.Coordinates;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.classes.war.SiegeChunk;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.classes.warzone.WarZone;

public class SiegeManager {

    private static SiegeManager instance;

    public static SiegeManager instance() {
        return instance;
    }

    private final DatabaseManager databaseManager;
    private Map<Coordinates, SiegeChunk> siegeChunks = new HashMap<>();
    private Set<SiegeChunk> activeSiegeChunks = new HashSet<>();

    public SiegeManager(DatabaseManager databaseManager) {
        instance = this;
        this.databaseManager = databaseManager;
    }

    public void loadSiegeChunks() {
        CompletableFuture<List<SiegeChunk>> siegeChunksFuture = databaseManager.getSiegeChunkService().getAllAsync();

        try {
            buildSiegeChunks(siegeChunksFuture.get());
        } catch (Exception ex) {
            United.logger().error("Loading failed: " + ex.getMessage(), "UnitedWars");
            throw new RuntimeException("App init failed", ex);
        }
    }

    private void buildSiegeChunks(List<SiegeChunk> loadedSiegeChunks) {
        Set<SiegeChunk> orphanedChunks = new HashSet<>();
        for (var siegeChunk : loadedSiegeChunks) {
            // Chunks of wars that are no longer loaded would block new sieges at the same coordinates.
            if (WarRegistry.instance().getWar(siegeChunk.getWarId()) == null) {
                orphanedChunks.add(siegeChunk);
                continue;
            }
            siegeChunks.put(siegeChunk.getCoordinates(), siegeChunk);
        }
        United.logger().info("Loaded " + siegeChunks.size() + " siege chunk(s) from the database.", "UnitedWars");

        if (!orphanedChunks.isEmpty()) {
            United.logger().info("Removing " + orphanedChunks.size() + " siege chunk(s) of ended wars.", "UnitedWars");
            databaseManager.getSiegeChunkService().deleteAllAsync(orphanedChunks);
        }
    }

    public void handleSiegeChunks() {
        for (var siegeChunk : new ArrayList<>(activeSiegeChunks)) {
            siegeChunk.updateHealth();
            SiegeChunkDisplayManager.instance().updateHealthBar(siegeChunk);
        }
        saveChangedSiegeChunks();
    }

    public void saveChangedSiegeChunks() {
        for (var siegeChunk : siegeChunks.values()) {
            databaseManager.getSiegeChunkService().saveIfChanged(siegeChunk);
        }
    }

    public void removePlayerFromAllSiegeChunks(Player player) {
        for (var siegeChunk : new ArrayList<>(activeSiegeChunks)) {
            siegeChunk.removePlayer(player);
            if (!siegeChunk.hasPlayersInChunk())
                activeSiegeChunks.remove(siegeChunk);
            SiegeChunkDisplayManager.instance().removePlayerFromHealthBar(siegeChunk, player);
        }
    }

    public void removePlayerFromSiegeChunks(Player player, War war) {
        for (var siegeChunk : new ArrayList<>(activeSiegeChunks)) {
            if (!war.getUuid().equals(siegeChunk.getWarId()))
                continue;
            siegeChunk.removePlayer(player);
            if (!siegeChunk.hasPlayersInChunk())
                activeSiegeChunks.remove(siegeChunk);
        }
    }

    public void updateSieges() {
        for (var war : WarRegistry.instance().getActiveWars()) {
            war.updateSiegesInWarZones();
        }
    }

    public SiegeChunk getSiegeChunk(Coordinates coords) {
        return siegeChunks.get(coords);
    }

    public void updatePlayersInChunk(Player player, Coordinates fromCoordinates, Coordinates toCoordinates) {

        if (fromCoordinates != null && siegeChunks.containsKey(fromCoordinates)) {
            removePlayerFromSiegeChunk(player, fromCoordinates);
        }

        if (player.getGameMode() != GameMode.SURVIVAL) {
            reportSkippedParticipant(player, toCoordinates, "siege-bar.blocked-game-mode", "game mode is " + player.getGameMode());
            return;
        }
        if (player.hasPotionEffect(PotionEffectType.INVISIBILITY)) {
            reportSkippedParticipant(player, toCoordinates, "siege-bar.blocked-invisible", "has the invisibility effect");
            return;
        }
        if (player.isInvisible()) {
            reportSkippedParticipant(player, toCoordinates, "siege-bar.blocked-invisible", "is flagged invisible without the invisibility effect");
            return;
        }

        if (toCoordinates != null) {
            if (!siegeChunks.containsKey(toCoordinates)) {
                if (createSiegeChunk(player, toCoordinates))
                    addPlayerToSiegeChunk(player, toCoordinates);
            } else {
                addPlayerToSiegeChunk(player, toCoordinates);
            }
        }

    }

    private boolean createSiegeChunk(Player player, Coordinates toCoordinates) {

        for (var war : WarRegistry.instance().getActiveWars()) {

            if (!war.isPlayerInWar(player))
                continue;

            var zone = war.getWarZoneForChunk(toCoordinates);
            if (zone != null) {

                var siegeChunk = SiegeChunk.create(zone, toCoordinates);
                if (siegeChunk == null) {
                    United.logger().error("Could not create siege chunk at " + toCoordinates, "UnitedWars");
                    return false;
                }

                siegeChunks.put(toCoordinates, siegeChunk);
                siegeChunk.setStateChanged(false);
                databaseManager.getSiegeChunkService().insert(siegeChunk);

                return true;
            }
        }

        return false;
    }

    private void addPlayerToSiegeChunk(Player player, Coordinates toCoordinates) {

        var siegeChunk = siegeChunks.get(toCoordinates);
        if (siegeChunk == null)
            return;

        var war = siegeChunk.getWar();
        if (war != null && war.isPlayerInWar(player)) {
            if (WarMetaDataManager.instance().getWarLives(player, war) <= 0) {
                reportSkippedParticipant(player, toCoordinates, "siege-bar.blocked-no-lives", "has no war lives left");
                return;
            }
            siegeChunk.addPlayer(player);
            activeSiegeChunks.add(siegeChunk);
            sendUnreachableHint(player, siegeChunk);
        }

        SiegeChunkDisplayManager.instance().addPlayerToHealthBar(siegeChunk, player);
    }

    private void reportSkippedParticipant(Player player, Coordinates coordinates, String messageKey, String reason) {
        if (coordinates == null)
            return;

        for (var war : WarRegistry.instance().getActiveWars()) {
            if (!war.isPlayerInWar(player) || !war.hasChunkInWarZone(coordinates))
                continue;

            United.logger().info("Not registering " + player.getName() + " for sieges at " + coordinates + " in war " + war.getTitle() + ": " + reason, "UnitedWars");
            player.sendActionBar(United.miniMessage().get().deserialize(United.messenger().get(player, messageKey)));
            return;
        }
    }

    private void sendUnreachableHint(Player player, SiegeChunk siegeChunk) {
        if (!UnitedWarsConfig.get().siegeSettings().requireSiegeFromBorder())
            return;
        if (siegeChunk.isOccupied() || !siegeChunk.getWarZone().isSiegeEnabled())
            return;

        var playerFaction = siegeChunk.getWar().getPlayerFaction(player);
        if (playerFaction == null || playerFaction.equals(siegeChunk.getOwner()))
            return;
        if (siegeChunk.isReachableBy(playerFaction))
            return;

        player.sendActionBar(United.miniMessage().get().deserialize(United.messenger().get(player, "siege-bar.not-reachable")));
    }

    private void removePlayerFromSiegeChunk(Player player, Coordinates fromCoordinates) {

        var siegeChunk = siegeChunks.get(fromCoordinates);
        if (siegeChunk == null)
            return;
        siegeChunk.removePlayer(player);
        if (!siegeChunk.hasPlayersInChunk())
            activeSiegeChunks.remove(siegeChunk);
        SiegeChunkDisplayManager.instance().removePlayerFromHealthBar(siegeChunk, player);
    }

    public boolean isSiegeChunkOccupied(Coordinates coords) {
        if (!siegeChunks.containsKey(coords))
            return false;
        return siegeChunks.get(coords).isOccupied();
    }

    public WarFaction getSiegeChunkOwner(Coordinates coords) {
        if (!siegeChunks.containsKey(coords))
            return null;
        return siegeChunks.get(coords).getOwner();
    }

    public void cleanupSiegeChunks(War war) {

        removeSiegeChunks(siegeChunks.values().stream()
                .filter(c -> war.getUuid().equals(c.getWarId()))
                .collect(Collectors.toSet()));
    }

    public void cleanupSiegeChunks(WarZone warZone) {
        removeSiegeChunks(siegeChunks.values().stream()
                .filter(c -> warZone.getUuid().equals(c.getWarZoneId()))
                .collect(Collectors.toSet()));
    }

    private void removeSiegeChunks(Set<SiegeChunk> chunksToRemove) {
        if (chunksToRemove.isEmpty())
            return;

        for (var siegeChunk : chunksToRemove) {
            activeSiegeChunks.remove(siegeChunk);
            siegeChunks.remove(siegeChunk.getCoordinates());
            SiegeChunkDisplayManager.instance().removeHealthBar(siegeChunk);
        }

        databaseManager.getSiegeChunkService().deleteAllAsync(chunksToRemove);
    }

}
