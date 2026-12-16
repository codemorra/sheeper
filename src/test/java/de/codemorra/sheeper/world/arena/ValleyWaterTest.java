package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import de.codemorra.sheeper.world.arena.ValleySamples.Sample;

class ValleyWaterTest {
    private static final int[][] STEPS = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };

    @Test
    void theWaterMeetsItsShareOrReportsTheShortfall() {
        for (Sample sample : ValleySamples.LAYOUTS) {
            LavaArenaLayout layout = sample.layout();
            int free = 0;
            int water = 0;
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    free += layout.shape().contains(x, z) && layout.shape().distanceToRim(x, z) >= 0
                            && !layout.isCraterLake(x, z) ? 1 : 0;
                    water += layout.valleyWater().isWater(x, z) ? 1 : 0;
                }
            }
            double share = 100.0 * water / free;
            boolean met = Math.abs(share - sample.waterPercent()) <= LavaArenaLimits.LAVA_PERCENT_TOLERANCE;
            int shortfall = layout.valleyWater().shortfall();
            assertTrue(met ? shortfall == 0 : share < sample.waterPercent() && shortfall > 0, "Water share " + share
                    + " of " + sample.waterPercent() + " with a reported shortfall of " + shortfall + ": "
                    + sample.description());
        }
    }

    /**
     * Small arenas leave few columns for a spring, on an island or in the desert amid a wide sea or quicksand: each
     * still finds one, so no arena stays dry.
     */
    @Test
    void everySmallArenaHoldsWater() {
        int area = ArenaSizeLimits.MIN_AREA;
        for (long seed = 1; seed <= 20; seed++) {
            for (Sample sample : new Sample[] { ValleySamples.sample(area, 15, seed),
                    ValleySamples.island(area, 15, seed), ValleySamples.desert(area, 15, seed),
                    ValleySamples.voidPlateau(area, 15, seed), ValleySamples.rainbow(area, 15, seed) }) {
                LavaArenaLayout layout = sample.layout();
                int water = 0;
                for (int x = 0; x < layout.width(); x++) {
                    for (int z = 0; z < layout.width(); z++) {
                        water += layout.valleyWater().isWater(x, z) ? 1 : 0;
                    }
                }
                assertTrue(water > 0, "No water at all: " + sample.description());
            }
        }
    }

    @Test
    void theDesertsWaterKeepsTwoColumnsOfSandFromTheQuicksand() {
        for (Sample sample : ValleySamples.DESERTS) {
            LavaArenaLayout layout = sample.layout();
            int width = layout.width();
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    if (!layout.valleyWater().isWater(x, z)) {
                        continue;
                    }
                    for (int dx = -2; dx <= 2; dx++) {
                        for (int dz = -2; dz <= 2; dz++) {
                            int nx = x + dx;
                            int nz = z + dz;
                            assertFalse(Math.hypot(dx, dz) < 3 && nx >= 0 && nz >= 0 && nx < width && nz < width
                                    && layout.isSea(nx, nz), "Water at " + x + "," + z + " beside the quicksand at "
                                            + nx + "," + nz + ": " + sample.description());
                        }
                    }
                }
            }
        }
    }

    @Test
    void theCraterHollowStaysDry() {
        for (Sample sample : ValleySamples.LAYOUTS) {
            LavaArenaLayout layout = sample.layout();
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    assertFalse(layout.isCraterLake(x, z) && layout.valleyWater().isWater(x, z),
                            "Water in the crater hollow at " + x + "," + z + ": " + sample.description());
                }
            }
        }
    }

    @Test
    void everyPieceOfValleyFloorWorthABridgeIsReachableWithoutSwimming() {
        for (Sample sample : ValleySamples.LAYOUTS) {
            LavaArenaLayout layout = sample.layout();
            int width = layout.width();
            boolean[][] visited = new boolean[width][width];
            ArrayDeque<int[]> queue = new ArrayDeque<>();
            queue.add(new int[] { layout.arrivalX(), layout.arrivalZ() });
            visited[layout.arrivalX()][layout.arrivalZ()] = true;
            while (!queue.isEmpty()) {
                int[] at = queue.removeFirst();
                for (int[] step : STEPS) {
                    int nx = at[0] + step[0];
                    int nz = at[1] + step[1];
                    // Water is no walkable zone, but bridge decks are.
                    if (layout.isWalkableZone(nx, nz) && !visited[nx][nz]
                            && Math.abs(layout.surfaceAt(nx, nz) - layout.surfaceAt(at[0], at[1])) <= 1) {
                        visited[nx][nz] = true;
                        queue.add(new int[] { nx, nz });
                    }
                }
            }
            // The valley floor only: the steep slopes of the mountains' foot and the cave's rock may hold ledges that
            // are left by a drop, which the water does not cause. Pieces smaller than a pocket get no bridge.
            boolean[][] floor = new boolean[width][width];
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    floor[x][z] = layout.isInterior(x, z) && layout.isWalkableZone(x, z) && !visited[x][z]
                            && layout.mountainDepth(x, z) <= 0 && !layout.isCaveHill(x, z);
                }
            }
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    if (floor[x][z]) {
                        int size = clear(floor, x, z);
                        assertTrue(size < ValleyWater.MIN_POCKET, size + " columns of valley floor at " + x + "," + z
                                + " the arrival cannot reach on foot: " + sample.description());
                    }
                }
            }
        }
    }

    /** Clears a connected piece of marked columns and returns its size. */
    private static int clear(boolean[][] marked, int x, int z) {
        int width = marked.length;
        int size = 0;
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[] { x, z });
        marked[x][z] = false;
        while (!queue.isEmpty()) {
            int[] at = queue.removeFirst();
            size++;
            for (int[] step : STEPS) {
                int nx = at[0] + step[0];
                int nz = at[1] + step[1];
                if (nx >= 0 && nz >= 0 && nx < width && nz < width && marked[nx][nz]) {
                    marked[nx][nz] = false;
                    queue.add(new int[] { nx, nz });
                }
            }
        }
        return size;
    }

    /**
     * Frozen water that falls down a level faces open air only towards the water it falls into, a river's lower stretch,
     * its lake or an island's sea, never beside dry ground lower than itself, where it would hang in the air.
     */
    @Test
    void fallingWaterHangsOverNoDryGround() {
        for (Sample sample : ValleySamples.LAYOUTS) {
            LavaArenaLayout layout = sample.layout();
            ValleyWater water = layout.valleyWater();
            int width = layout.width();
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    if (!water.isWater(x, z)) {
                        continue;
                    }
                    for (int y = layout.lavaTopAt(x, z) + 1; y <= layout.cascadeTopAt(x, z); y++) {
                        for (int[] step : STEPS) {
                            int nx = x + step[0];
                            int nz = z + step[1];
                            boolean backed = water.isWater(nx, nz) || layout.isSea(nx, nz) || layout.groundAt(nx, nz) >= y;
                            assertTrue(backed, "Falling water at " + x + "," + y + "," + z + " open towards " + nx
                                    + "," + nz + ": " + sample.description());
                        }
                    }
                }
            }
        }
    }

    @Test
    void everyWaterSurfaceHasExitsFlushWithIt() {
        for (Sample sample : ValleySamples.LAYOUTS) {
            LavaArenaLayout layout = sample.layout();
            int width = layout.width();
            boolean[][] seen = new boolean[width][width];
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    if (seen[x][z] || !layout.valleyWater().isWater(x, z)) {
                        continue;
                    }
                    int level = layout.lavaTopAt(x, z);
                    Set<Long> exits = new HashSet<>();
                    boolean joinsSea = false;
                    int size = 0;
                    ArrayDeque<int[]> queue = new ArrayDeque<>();
                    queue.add(new int[] { x, z });
                    seen[x][z] = true;
                    while (!queue.isEmpty()) {
                        int[] at = queue.removeFirst();
                        size++;
                        for (int[] step : STEPS) {
                            int nx = at[0] + step[0];
                            int nz = at[1] + step[1];
                            if (nx < 0 || nz < 0 || nx >= width || nz >= width) {
                                continue;
                            }
                            // Water flush with an island's sea is left like the sea, over its beaches.
                            joinsSea |= layout.isSea(nx, nz) && layout.lavaTopAt(nx, nz) == level;
                            if (layout.valleyWater().isWater(nx, nz) && layout.lavaTopAt(nx, nz) == level) {
                                if (!seen[nx][nz]) {
                                    seen[nx][nz] = true;
                                    queue.add(new int[] { nx, nz });
                                }
                            } else if (layout.isWalkableZone(nx, nz) && layout.surfaceAt(nx, nz) == level) {
                                exits.add((long) nx << 32 | nz);
                            }
                        }
                    }
                    int wanted = size >= 4 ? LavaArenaLayout.MIN_EXITS : 1;
                    assertTrue(joinsSea || exits.size() >= wanted, exits.size() + " exits from the water at " + x + "," + z
                            + ": " + sample.description());
                }
            }
        }
    }
}
