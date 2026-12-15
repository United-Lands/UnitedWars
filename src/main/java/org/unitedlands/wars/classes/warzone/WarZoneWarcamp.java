package org.unitedlands.wars.classes.warzone;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.unitedlands.unitedlands.integrations.Pl3xMap.Pl3xMapRenderer;
import org.unitedlands.unitedlands.utils.CoordinateUtils;
import org.unitedlands.utils.United;
import org.unitedlands.wars.UnitedWars;
import org.unitedlands.wars.classes.war.SiegeChunk;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;

public class WarZoneWarcamp extends WarZone {

    public WarZoneWarcamp() {
        this.type = "warcamp";
    }

    @Override
    public String getName() {
        var faction = getFaction();
        return faction != null ? "Warcamp (" + faction.getCleanName() + ")" : "Warcamp";
    }

    @Override
    public boolean isObjective() {
        return false;
    }

    @Override
    public void onSiegeChunkCaptured(SiegeChunk siegeChunk) {
        if (siegeChunk.getOwner() != null)
            setOccupier(siegeChunk.getOwner());
    }

    @Override
    public void generateAreas() {

        var location = getWarCampLocation();
        if (location == null) {
            United.logger().error("No war camp location found, cannot generate war zone area for " + getUuid());
            return;
        }

        this.area.add(CoordinateUtils.locationToChunkCoordinates(location));
    }

    private Location getWarCampLocation() {
        var faction = getFaction();
        return faction != null ? faction.getWarCampLocation() : null;
    }

    @Override
    public void renderMarkers() {

        if (!UnitedWarsConfig.get().siegeSettings().captureMarkers().use())
            return;

        var campLocation = getWarCampLocation();
        if (campLocation == null)
            return;

        var layerKey = UnitedWarsConfig.get().siegeSettings().captureMarkers().layerKey();
        var layerName = UnitedWarsConfig.get().siegeSettings().captureMarkers().layerName();
        var marker = UnitedWarsConfig.get().siegeSettings().captureMarkers().markers().camp();

        var coords = CoordinateUtils.locationToChunkCoordinates(campLocation);

        Bukkit.getScheduler().runTaskAsynchronously(UnitedWars.instance(), () -> {
            var location = new Location(coords.getWorld(), coords.getX() * 16 + 8, 0, coords.getZ() * 16 + 8);
            Pl3xMapRenderer.instance().renderMarker(location.getWorld().getName(), location, marker, getMarkerKey(coords), layerKey, layerName);

        });
    }

    @Override
    public void removeMarkers() {

        var location = getWarCampLocation();
        if (location == null)
            return;

        var layerKey = UnitedWarsConfig.get().siegeSettings().captureMarkers().layerKey();
        var layerName = UnitedWarsConfig.get().siegeSettings().captureMarkers().layerName();

        var coords = CoordinateUtils.locationToChunkCoordinates(location);

        Bukkit.getScheduler().runTaskAsynchronously(UnitedWars.instance(), () -> {
            Pl3xMapRenderer.instance().removeMarker(coords.getWorldName(), getMarkerKey(coords), layerKey, layerName);
        });
    }

}
