package org.unitedlands.wars.utils;

import java.util.Collection;

import org.unitedlands.unitedlands.classes.Coordinates;
import org.unitedlands.unitedlands.classes.Region;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.wars.classes.warzone.WarZone;
import org.unitedlands.wars.classes.warzone.WarZoneRegion;

public class RegionZoneSearch {

    public static Coordinates findAnchor(Region region, Collection<WarZone> blockingZones, int maxRadius) {
        var home = region.getHomeChunkCoordinates();
        var world = home.getWorldName();
        Coordinates outsideCandidate = null;

        for (int r = 0; r <= maxRadius; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) != r && Math.abs(dz) != r)
                        continue;

                    var x = home.getX() + dx;
                    var z = home.getZ() + dz;
                    if (!isFree(x, z, world, blockingZones))
                        continue;

                    if (region.isPointInRegion((x << 4) + 8, (z << 4) + 8))
                        return new Coordinates(x, z, world);

                    if (outsideCandidate == null)
                        outsideCandidate = new Coordinates(x, z, world);
                }
            }
        }

        return outsideCandidate;
    }

    private static boolean isFree(int centerX, int centerZ, String world, Collection<WarZone> blockingZones) {
        var halfSize = WarZoneRegion.HALF_SIZE;
        var dataManager = UnitedLandsDataManager.instance();
        for (int x = centerX - halfSize; x <= centerX + halfSize; x++) {
            for (int z = centerZ - halfSize; z <= centerZ + halfSize; z++) {
                var coords = new Coordinates(x, z, world);
                if (dataManager.getSettlementChunk(coords) != null)
                    return false;
                for (var zone : blockingZones) {
                    if (zone.isInArea(coords))
                        return false;
                }
            }
        }
        return true;
    }

}
