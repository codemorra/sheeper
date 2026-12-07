package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class LavaArenaLayoutTest {
    private static final int[] AREAS = { ArenaSizeLimits.MIN_AREA, 6500, 10000, ArenaSizeLimits.MAX_AREA };
    private static final int[] SHARES = { LavaArenaLimits.MIN_CRATER_LAKE_PERCENT, 10, 20, LavaArenaLimits.MAX_CRATER_LAKE_PERCENT };
    private static final long[] SEEDS = { 0, 1, 7, 42, -1, 123456789L, Long.MIN_VALUE, Long.MAX_VALUE, "Vulkan".hashCode(),
            "Lava Fields".hashCode() };

    private interface Check {
        void run(LavaArenaLayout layout, String description);
    }

    private static void forEachLayout(Check check) {
        for (int area : AREAS) {
            for (int share : SHARES) {
                for (long seed : SEEDS) {
                    check.run(new LavaArenaLayout(area, share, seed),
                            "area " + area + ", lava " + share + " percent, seed " + seed);
                }
            }
        }
    }

    private static long signature(LavaArenaLayout layout) {
        long signature = layout.width();
        for (int x = 0; x < layout.width(); x++) {
            for (int z = 0; z < layout.width(); z++) {
                signature = 31 * signature + layout.groundAt(x, z);
                signature = 31 * signature + layout.lavaTopAt(x, z);
            }
        }
        return signature;
    }

    @Test
    void theSameInputsGiveTheSameLayoutAndOtherSeedsDiffer() {
        LavaArenaLayout first = new LavaArenaLayout(5000, 20, 99);
        assertEquals(signature(first), signature(new LavaArenaLayout(5000, 20, 99)));
        assertNotEquals(signature(first), signature(new LavaArenaLayout(5000, 20, 100)));
        assertNotEquals(signature(first), signature(new LavaArenaLayout(5000, 25, 99)));
    }

    @Test
    void anInvalidLavaShareIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new LavaArenaLayout(5000, 4, 1));
        assertThrows(IllegalArgumentException.class, () -> new LavaArenaLayout(5000, 31, 1));
    }

    @Test
    void theInteriorMatchesTheTargetAreaAndFitsTheEnvelope() {
        forEachLayout((layout, description) -> {
            int target = Integer.parseInt(description.replaceAll("^area (\\d+).*", "$1"));
            assertTrue(Math.abs(layout.shape().area() - target) <= target / 10, "Interior area " + layout.shape().area()
                    + " off the target: " + description);
            assertTrue(layout.width() <= 2 * ArenaShape.MAX_HALF_SPAN + 1, "Footprint too wide: " + description);
        });
    }

    @Test
    void theCraterLakeCoversTheRequestedShareOfTheInterior() {
        forEachLayout((layout, description) -> {
            int wanted = Integer.parseInt(description.replaceAll(".*lava (\\d+) percent.*", "$1"));
            double share = 100.0 * layout.lavaColumns() / layout.shape().area();
            assertTrue(Math.abs(share - wanted) <= 1.0, "Lava share " + share + " instead of " + wanted + ": " + description);
            int counted = 0;
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (layout.isLava(x, z)) {
                        counted++;
                        assertTrue(layout.isInterior(x, z), "Lava outside the interior at " + x + "," + z + ": " + description);
                        assertEquals(LavaArenaLayout.LAVA_LEVEL, layout.lavaTopAt(x, z));
                    }
                }
            }
            assertEquals(layout.lavaColumns(), counted, description);
        });
    }

    @Test
    void theCraterLakeAlwaysFillsTheCenter() {
        forEachLayout((layout, description) -> {
            int center = layout.shape().center();
            assertTrue(layout.isLava(center, center), "The center must be lava: " + description);
        });
    }

    @Test
    void theLakeHasManyExitsFlushWithItsSurface() {
        forEachLayout((layout, description) -> {
            int exits = 0;
            for (int x = 1; x < layout.width() - 1; x++) {
                for (int z = 1; z < layout.width() - 1; z++) {
                    if (layout.isLava(x, z)) {
                        for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                            int nx = x + step[0];
                            int nz = z + step[1];
                            // Flush with the lava surface: the neighbor's top face is level with the lava.
                            if (!layout.isLava(nx, nz) && !layout.isMagma(nx, nz)
                                    && layout.groundAt(nx, nz) == LavaArenaLayout.LAVA_LEVEL) {
                                exits++;
                            }
                        }
                    }
                }
            }
            assertTrue(exits >= 8, "Only " + exits + " exits from the lava: " + description);
        });
    }

    @Test
    void theWalkableGroundIsOneConnectedAreaReachableFromTheArrival() {
        forEachLayout((layout, description) -> {
            int width = layout.width();
            boolean[][] visited = new boolean[width][width];
            ArrayDeque<int[]> queue = new ArrayDeque<>();
            queue.add(new int[] { layout.arrivalX(), layout.arrivalZ() });
            visited[layout.arrivalX()][layout.arrivalZ()] = true;
            int reached = 0;
            while (!queue.isEmpty()) {
                int[] at = queue.removeFirst();
                if (layout.isInterior(at[0], at[1])) {
                    reached++;
                }
                for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                    int nx = at[0] + step[0];
                    int nz = at[1] + step[1];
                    if (layout.isWalkableZone(nx, nz) && !visited[nx][nz]
                            && Math.abs(layout.groundAt(nx, nz) - layout.groundAt(at[0], at[1])) <= 1) {
                        visited[nx][nz] = true;
                        queue.add(new int[] { nx, nz });
                    }
                }
            }
            int walkable = layout.shape().area() - layout.lavaColumns();
            assertEquals(walkable, reached, "Interior ground the arrival cannot reach: " + description);
        });
    }

    @Test
    void theArrivalPlatformIsFlatAndAwayFromLavaAndMountains() {
        forEachLayout((layout, description) -> {
            for (int dx = -LavaArenaLayout.PLATFORM_RADIUS; dx <= LavaArenaLayout.PLATFORM_RADIUS; dx++) {
                for (int dz = -LavaArenaLayout.PLATFORM_RADIUS; dz <= LavaArenaLayout.PLATFORM_RADIUS; dz++) {
                    int x = layout.arrivalX() + dx;
                    int z = layout.arrivalZ() + dz;
                    assertTrue(layout.isInterior(x, z) && layout.shape().distanceToRim(x, z) >= 3,
                            "Platform too close to the mountains at " + dx + "," + dz + ": " + description);
                    assertEquals(LavaArenaLayout.PLATFORM_HEIGHT, layout.groundAt(x, z), description);
                    assertTrue(layout.shoreDistance(x, z) >= 5, "Platform too close to lava: " + description);
                }
            }
        });
    }

    @Test
    void theCrestRingIsHighEnoughEverywhere() {
        forEachLayout((layout, description) -> {
            int crestFrom = LavaArenaLayout.FOOT_WIDTH + LavaArenaLayout.WALL_WIDTH;
            int peak = 0;
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (layout.shape().contains(x, z)) {
                        peak = Math.max(peak, layout.groundAt(x, z));
                        if (layout.mountainDepth(x, z) >= crestFrom) {
                            assertTrue(layout.groundAt(x, z) >= LavaArenaLayout.CREST_MIN,
                                    "Crest too low at " + x + "," + z + ": " + description);
                        }
                    }
                }
            }
            assertTrue(peak <= LavaArenaLayout.HEIGHT - 3, "Peaks reach the roof: " + description);
        });
    }

    @Test
    void thePeaksDifferInHeight() {
        LavaArenaLayout layout = new LavaArenaLayout(10000, 20, 5);
        int[] heights = new int[LavaArenaLayout.HEIGHT];
        for (int x = 0; x < layout.width(); x++) {
            for (int z = 0; z < layout.width(); z++) {
                if (layout.shape().contains(x, z) && layout.mountainDepth(x, z) >= 20) {
                    heights[layout.groundAt(x, z)]++;
                }
            }
        }
        long distinct = Arrays.stream(heights).filter(count -> count > 0).count();
        assertTrue(distinct >= 8, "The crest has only " + distinct + " different heights");
    }

    @Test
    void theFootSlopeAndTheInteriorFormAnAscendingStaircase() {
        forEachLayout((layout, description) -> {
            for (int x = 0; x < layout.width() - 1; x++) {
                for (int z = 0; z < layout.width() - 1; z++) {
                    for (int[] step : List.of(new int[] { 1, 0 }, new int[] { 0, 1 })) {
                        int nx = x + step[0];
                        int nz = z + step[1];
                        if (layout.isWalkableZone(x, z) && layout.isWalkableZone(nx, nz)) {
                            assertTrue(Math.abs(layout.groundAt(x, z) - layout.groundAt(nx, nz)) <= 1,
                                    "Step higher than one block at " + x + "," + z + ": " + description);
                        }
                    }
                }
            }
        });
    }

    @Test
    void theWallsAboveTheFootAreSteep() {
        LavaArenaLayout layout = new LavaArenaLayout(10000, 20, 3);
        long climbable = 0;
        long wallColumns = 0;
        for (int x = 0; x < layout.width() - 1; x++) {
            for (int z = 0; z < layout.width() - 1; z++) {
                float depth = layout.mountainDepth(x, z);
                if (depth > LavaArenaLayout.FOOT_WIDTH + 2 && depth < LavaArenaLayout.FOOT_WIDTH + LavaArenaLayout.WALL_WIDTH - 2) {
                    wallColumns++;
                    if (Math.abs(layout.groundAt(x, z) - layout.groundAt(x + 1, z)) <= 1
                            && Math.abs(layout.groundAt(x, z) - layout.groundAt(x, z + 1)) <= 1) {
                        climbable++;
                    }
                }
            }
        }
        assertTrue(climbable * 10 < wallColumns, climbable + " of " + wallColumns + " wall columns are climbable");
    }

    @Test
    void magmaOnlySitsDirectlyAtTheShore() {
        forEachLayout((layout, description) -> {
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (layout.isMagma(x, z)) {
                        assertTrue(layout.shoreDistance(x, z) <= 1.5F, "Magma away from lava at " + x + "," + z
                                + ": " + description);
                    }
                }
            }
        });
    }
}
