package org.unitedlands.wars.classes.warzone;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.unitedlands.unitedlands.classes.Coordinates;
import org.unitedlands.unitedlands.integrations.Pl3xMap.Pl3xMapRenderer;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.UnitedWars;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;

public class WarZoneRegion extends WarZone {

    public static final int HALF_SIZE = 2;

    public WarZoneRegion() {
        this.type = "region";
    }

    @Override 
    public String getName() {
        return UnitedLandsDataManager.instance().getRegion(this.geopolObjectId).getCleanName();
    }

    @Override
    public void generateAreas() {

        if (getGeopolObjectId() == null) {
            United.logger().error("No GeopolObject id found, cannot generate war zone area for " + getUuid());
            return;
        }

        var region = UnitedLandsDataManager.instance().getRegion(getGeopolObjectId());
        if (region == null) {
            United.logger().error("Could not find region with id " + getGeopolObjectId() + " for war zone " + getUuid(),
                    "UnitedLands");
            return;
        }

        var homeChunk = region.getHomeChunkCoordinates();
        Coordinates anchor;
        if (anchorX == null || anchorZ == null) {
            United.logger().warning("War zone " + getUuid() + " has no anchor, falling back to the home chunk of region " + region.getName(), "UnitedWars");
            anchor = homeChunk;
        } else {
            anchor = new Coordinates(anchorX, anchorZ, homeChunk.getWorldName());
        }

        this.captureArea.add(new CaptureZoneChunk(anchor, "region-home", true));

        for (var x = anchor.getX() - HALF_SIZE; x <= anchor.getX() + HALF_SIZE; x++) {
            for (var z = anchor.getZ() - HALF_SIZE; z <= anchor.getZ() + HALF_SIZE; z++) {
                this.area.add(new Coordinates(x, z, anchor.getWorldName()));
            }
        }

    }

    @Override 
    public void renderMarkers() {

        if (!UnitedWarsConfig.get().siegeSettings().captureMarkers().use())
            return;

        var layerKey = UnitedWarsConfig.get().siegeSettings().captureMarkers().layerKey();
        var layerName = UnitedWarsConfig.get().siegeSettings().captureMarkers().layerName();
        var markers = UnitedWarsConfig.get().siegeSettings().captureMarkers().markers();

        Bukkit.getScheduler().runTaskAsynchronously(UnitedWars.instance(), () -> {
            for (var chunk : captureArea) {
                var marker = markers.forChunkType(chunk.type());
                var location = new Location(chunk.coords().getWorld(), chunk.coords().getX() * 16 + 8, 0, chunk.coords().getZ() * 16 + 8);
                Pl3xMapRenderer.instance().renderMarker(location.getWorld().getName(), location, marker, getMarkerKey(chunk.coords()), layerKey, layerName);
            }
        });
    }

    @Override 
    public void removeMarkers() {

        var layerKey = UnitedWarsConfig.get().siegeSettings().captureMarkers().layerKey();
        var layerName = UnitedWarsConfig.get().siegeSettings().captureMarkers().layerName();

        Bukkit.getScheduler().runTaskAsynchronously(UnitedWars.instance(), () -> {
            for (var chunk : captureArea) {
                Pl3xMapRenderer.instance().removeMarker(chunk.coords().getWorld().getName(), getMarkerKey(chunk.coords()), layerKey, layerName);
            }
        });
    }

}
