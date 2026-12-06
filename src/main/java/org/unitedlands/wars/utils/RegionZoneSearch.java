package org.unitedlands.wars.utils;

import java.util.Collection;
import java.util.Objects;

import org.unitedlands.unitedlands.classes.Coordinates;
import org.unitedlands.unitedlands.classes.Region;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.wars.classes.warzone.WarZone;
import org.unitedlands.wars.classes.warzone.WarZoneRegion;

public class RegionZoneSearch {

    public static Coordinates findAnchor(Region region, Collection<WarZone> blockingZones, int maxRadius) {
        if (maxRadius < 0)
            return null;

        var home = region.getHomeChunkCoordinates();
        var world = home.getWorldName();
        var halfSize = WarZoneRegion.HALF_SIZE;

        var minX = home.getX() - maxRadius - halfSize;
        var minZ = home.getZ() - maxRadius - halfSize;
        var size = 2 * (maxRadius + halfSize) + 1;

        var blockedCounts = buildBlockedCounts(blockingZones, world, minX, minZ, size);
        Coordinates outsideCandidate = null;

        for (int r = 0; r <= maxRadius; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) != r && Math.abs(dz) != r)
                        continue;

                    var x = home.getX() + dx;
                    var z = home.getZ() + dz;
                    if (countBlocked(blockedCounts, x - minX - halfSize, z - minZ - halfSize, x - minX + halfSize, z - minZ + halfSize) > 0)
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

    private static int[][] buildBlockedCounts(Collection<WarZone> blockingZones, String world, int minX, int minZ, int size) {
        var blocked = new boolean[size][size];

        for (var zone : blockingZones) {
            for (var coords : zone.getArea()) {
                if (!Objects.equals(world, coords.getWorldName()))
                    continue;
                var i = coords.getX() - minX;
                var j = coords.getZ() - minZ;
                if (i >= 0 && i < size && j >= 0 && j < size)
                    blocked[i][j] = true;
            }
        }

        var dataManager = UnitedLandsDataManager.instance();
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++) {
                if (!blocked[i][j] && dataManager.getSettlementChunk(new Coordinates(minX + i, minZ + j, world)) != null)
                    blocked[i][j] = true;
            }
        }

        var counts = new int[size + 1][size + 1];
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++) {
                counts[i + 1][j + 1] = (blocked[i][j] ? 1 : 0) + counts[i][j + 1] + counts[i + 1][j] - counts[i][j];
            }
        }
        return counts;
    }

    private static int countBlocked(int[][] counts, int i0, int j0, int i1, int j1) {
        return counts[i1 + 1][j1 + 1] - counts[i0][j1 + 1] - counts[i1 + 1][j0] + counts[i0][j0];
    }

}
