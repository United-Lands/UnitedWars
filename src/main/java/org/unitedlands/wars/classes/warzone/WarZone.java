package org.unitedlands.wars.classes.warzone;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;

import org.unitedlands.restoration.UnitedRestoration;
import org.unitedlands.unitedlands.classes.Coordinates;
import org.unitedlands.classes.database.Identifiable;
import org.unitedlands.wars.classes.db.TrackedEntity;
import org.unitedlands.libs.ormlite.field.DatabaseField;
import org.unitedlands.libs.ormlite.table.DatabaseTable;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.war.SiegeChunk;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.managers.SiegeManager;
import org.unitedlands.wars.managers.WarRegistry;

@DatabaseTable
public class WarZone implements Identifiable, TrackedEntity {

    public static record CaptureZoneChunk(Coordinates coords, String type, boolean occupiable) {
    };

    @DatabaseField(id = true, width = 36, canBeNull = false)
    private UUID uuid;

    @DatabaseField(canBeNull = false)
    protected String type;
    @DatabaseField(width = 36, canBeNull = true)
    protected UUID geopolObjectId;

    @DatabaseField(width = 36, canBeNull = false, columnName = "war_id")
    private UUID warId;

    private transient War war;

    @DatabaseField(columnName = "is_occupied")
    private boolean isOccupied;
    @DatabaseField(width = 36, columnName = "faction_id")
    private UUID factionId;
    @DatabaseField(width = 36, columnName = "occupier_id")
    private UUID occupierId;

    @DatabaseField(columnName = "anchor_x", canBeNull = true)
    protected Integer anchorX;
    @DatabaseField(columnName = "anchor_z", canBeNull = true)
    protected Integer anchorZ;

    private transient boolean siegeEnabled;

    private transient WarFaction faction;
    private transient WarFaction occupier;

    private boolean stateChanged;

    protected transient Set<Coordinates> area = new HashSet<>();
    protected transient Set<Coordinates> griefArea = new HashSet<>();
    protected transient Set<CaptureZoneChunk> captureArea = new HashSet<>();

    public String getName() {
        return null;
    }

    public WarZone() {

    }

    public UUID getUuid() {
        return uuid;
    }

    public void setUuid(UUID uuid) {
        this.uuid = uuid;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public UUID getGeopolObjectId() {
        return geopolObjectId;
    }

    public void setGeopolObjectId(UUID geopolObjectId) {
        this.geopolObjectId = geopolObjectId;
    }

    public UUID getWarId() {
        return warId;
    }

    public void setWarId(UUID warId) {
        this.warId = warId;
    }

    public UUID getFactionId() {
        return factionId;
    }

    public void setFactionId(UUID factionId) {
        this.factionId = factionId;
    }

    public Integer getAnchorX() {
        return anchorX;
    }

    public Integer getAnchorZ() {
        return anchorZ;
    }

    public void setAnchor(Coordinates anchor) {
        this.anchorX = anchor != null ? anchor.getX() : null;
        this.anchorZ = anchor != null ? anchor.getZ() : null;
    }

    public WarFaction getFaction() {
        if (faction == null && factionId != null)
            faction = WarRegistry.instance().getWarFaction(factionId);
        return faction;
    }

    public void setFaction(WarFaction faction) {
        this.factionId = faction.getUuid();
        this.faction = faction;
    }

    public UUID getOccupierId() {
        return occupierId;
    }

    public void setOccupierId(UUID occupierId) {
        this.occupierId = occupierId;
        this.stateChanged = true;
    }

    public WarFaction getOccupier() {
        if (occupier == null && occupierId != null)
            occupier = WarRegistry.instance().getWarFaction(occupierId);
        return occupier;
    }

    public void setOccupier(WarFaction occupier) {
        this.occupierId = occupier != null ? occupier.getUuid() : null;
        this.occupier = occupier;
        this.stateChanged = true;
    }

    public War getWar() {
        if (war == null && warId != null)
            war = WarRegistry.instance().getWar(warId);
        return war;
    }

    public void setWar(War war) {
        this.warId = war.getUuid();
        this.war = war;
    }

    public boolean isOccupied() {
        return isOccupied;
    }

    public void setOccupied(boolean isOccupied) {
        this.isOccupied = isOccupied;
        this.stateChanged = true;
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

    public void generateAreas() {
    }

    public boolean isInArea(Coordinates coordinates) {
        return area.contains(coordinates);
    }

    public Set<Coordinates> getArea() {
        return Collections.unmodifiableSet(area);
    }

    public boolean isInGriefArea(Coordinates coordinates) {
        return griefArea.contains(coordinates);
    }

    public boolean isInCaptureArea(Coordinates coordinates) {
        return captureArea.stream().anyMatch(c -> c.coords().equals(coordinates));
    }

    public CaptureZoneChunk getCaptureAreaChunk(Coordinates coordinates) {
        return captureArea.stream().filter(c -> c.coords().equals(coordinates)).findFirst().orElse(null);
    }

    public Set<CaptureZoneChunk> getCaptureArea() {
        return captureArea;
    }

    public boolean isSiegeEnabled() {
        return siegeEnabled;
    }

    public void setSiegeEnabled(boolean siegeEnabled) {
        this.siegeEnabled = siegeEnabled;
    }

    public boolean isObjective() {
        return true;
    }

    public void onSiegeChunkCaptured(SiegeChunk siegeChunk) {
        if (siegeChunk.isOccupiable())
            checkOccupation();
    }

    public void checkOccupation() {

        if (this.isOccupied)
            return;

        if (captureArea.size() == 0)
            return;

        boolean allChunksCaptured = true;
        Map<WarFaction, Integer> occupiers = new HashMap<>();
        for (var chunk : captureArea) {
            if (!SiegeManager.instance().isSiegeChunkOccupied(chunk.coords())) {
                allChunksCaptured = false;
                break;
            }
            var owner = SiegeManager.instance().getSiegeChunkOwner(chunk.coords());
            if (owner != null) {
                occupiers.compute(owner, (factionKey, count) -> count == null ? 1 : count + 1);
            }
        }

        if (allChunksCaptured) {
            setOccupied(true);
            setOccupier(getFactionWithHighestOwnership(occupiers));
        }
    }

    private WarFaction getFactionWithHighestOwnership(Map<WarFaction, Integer> occupiers) {
        if (occupiers == null || occupiers.isEmpty()) {
            return null;
        }

        List<WarFaction> leaders = new ArrayList<>();
        int highestOwnership = Integer.MIN_VALUE;

        for (var entry : occupiers.entrySet()) {
            int ownership = entry.getValue();
            if (ownership > highestOwnership) {
                highestOwnership = ownership;
                leaders.clear();
                leaders.add(entry.getKey());
            } else if (ownership == highestOwnership) {
                leaders.add(entry.getKey());
            }
        }

        if (leaders.isEmpty()) {
            return null;
        }

        return leaders.get(ThreadLocalRandom.current().nextInt(leaders.size()));
    }

    public void renderMarkers() {

    }

    public void removeMarkers() {

    }

    public void backupGriefZone() {
        var snapshotManager = UnitedRestoration.instance().getChunkSnapshotManager();
        United.logger().info("Backing up " + griefArea.size() + " chunks for war zone " + uuid);
        for (var coords : griefArea) {
            var world = coords.getWorld();
            // Has to be checked before the request, inside the callback the chunk is always loaded
            var wasLoaded = world.isChunkLoaded(coords.getX(), coords.getZ());

            world.getChunkAtAsync(coords.getX(), coords.getZ()).thenCompose(chunk -> {
                // saveSnapshot captures the blocks synchronously, so the chunk can be
                // released right away. Only unload chunks loaded just for the backup;
                // the request is ignored if something else still needs the chunk.
                CompletableFuture<Boolean> saveFuture = snapshotManager.saveSnapshot(chunk);
                if (!wasLoaded)
                    world.unloadChunkRequest(coords.getX(), coords.getZ());
                return saveFuture;
            }).whenComplete((success, ex) -> {
                if (ex != null) {
                    United.logger().error("Error processing chunk at " + coords + ": " + ex.getMessage());
                } else if (Boolean.TRUE.equals(success)) {
                    United.logger().info("Saved chunk at " + coords);
                } else {
                    United.logger().error("Could not back up chunk at " + coords + ", it will not be restored after the war.");
                }
            });

        }
    }

    public void restoreGriefZone() {
        var snapshotManager = UnitedRestoration.instance().getChunkSnapshotManager();
        for (var coords : griefArea) {
            snapshotManager.restoreSnapshot(coords.getWorld(), coords.getX(), coords.getZ()).whenComplete((success, ex) -> {
                if (ex != null) {
                    United.logger().error("Error restoring chunk at " + coords + ": " + ex.getMessage());
                } else if (Boolean.TRUE.equals(success)) {
                    United.logger().info("Sucessfully restored chunk at " + coords + ", removing snapshop.", "UnitedWars");
                }
            });
        }
    }

    protected String getMarkerKey(Coordinates coords) {
        return "marker-" + this.uuid + "-" + coords.getX() + "-" + coords.getZ();
    }

    public WarZoneSettlement asSettlementWarZone() {

        var settlementWarZone = new WarZoneSettlement();
        settlementWarZone.setUuid(this.uuid);
        settlementWarZone.setGeopolObjectId(this.geopolObjectId);
        settlementWarZone.setWarId(this.warId);
        settlementWarZone.setFactionId(this.factionId);
        settlementWarZone.setOccupierId(this.occupierId);
        settlementWarZone.setOccupied(this.isOccupied);

        return settlementWarZone;
    }

    public WarZoneRegion asRegiontWarZone() {

        var regionWarZone = new WarZoneRegion();
        regionWarZone.setUuid(this.uuid);
        regionWarZone.setGeopolObjectId(this.geopolObjectId);
        regionWarZone.setWarId(this.warId);
        regionWarZone.setFactionId(this.factionId);
        regionWarZone.setOccupierId(this.occupierId);
        regionWarZone.setOccupied(this.isOccupied);
        regionWarZone.anchorX = this.anchorX;
        regionWarZone.anchorZ = this.anchorZ;

        return regionWarZone;
    }

    public WarZoneWarcamp asWarcampWarZone() {

        var regionWarZone = new WarZoneWarcamp();
        regionWarZone.setUuid(this.uuid);
        regionWarZone.setWarId(this.warId);
        regionWarZone.setFactionId(this.factionId);
        regionWarZone.setOccupierId(this.occupierId);
        regionWarZone.setOccupied(this.isOccupied);

        return regionWarZone;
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
        WarZone other = (WarZone) obj;
        if (uuid == null) {
            if (other.uuid != null)
                return false;
        } else if (!uuid.equals(other.uuid))
            return false;
        return true;
    }

}
