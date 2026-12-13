package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class LavaArenaIslandTest {
    private static final int[] AREAS = { ArenaSizeLimits.MIN_AREA, 10000, ArenaSizeLimits.MAX_AREA };
    private static final long[] SEEDS = { 0, 7, Long.MIN_VALUE };
    private static final LavaTerrain TERRAIN = new LavaTerrain(20, 30, true, true, true, 0);

    private record Sample(LavaArenaLayout layout, int area, String description) {
    }

    /** Built once: generating the layouts takes far longer than checking them. */
    private static final List<Sample> SAMPLES = buildSamples();

    private interface Check {
        void run(LavaArenaLayout layout, String description);
    }

    private static List<Sample> buildSamples() {
        List<Sample> samples = new ArrayList<>();
        for (int area : AREAS) {
            for (long seed : SEEDS) {
                samples.add(new Sample(new LavaArenaLayout(LavaArenaVariant.ISLAND, area, TERRAIN, seed), area,
                        "area " + area + ", seed " + seed));
            }
        }
        // Once let players hide behind the end of the portal-side mountains.
        samples.add(new Sample(new LavaArenaLayout(LavaArenaVariant.ISLAND, 10000, TERRAIN, -3299391991640903837L),
                10000, "arena code -3299391991640903837@10000"));
        return samples;
    }

    private static void forEachIsland(Check check) {
        for (Sample sample : SAMPLES) {
            check.run(sample.layout(), sample.description());
        }
    }

    /** Returns whether a column's center lies within the side bound. */
    private static boolean withinBound(LavaArenaLayout layout, int x, int z, double beyond) {
        int center = layout.shape().center();
        return layout.shape().edge().contains(x - center, z - center, beyond);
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
    void theSameInputsGiveTheSameIslandAndTheLayoutMatters() {
        LavaArenaLayout first = new LavaArenaLayout(LavaArenaVariant.ISLAND, 5000, TERRAIN, 99);
        assertEquals(signature(first), signature(new LavaArenaLayout(LavaArenaVariant.ISLAND, 5000, TERRAIN, 99)));
        assertNotEquals(signature(first), signature(new LavaArenaLayout(LavaArenaVariant.ISLAND, 5000, TERRAIN, 100)));
        assertNotEquals(signature(first), signature(new LavaArenaLayout(LavaArenaVariant.MOUNTAINS, 5000, TERRAIN, 99)));
    }

    @Test
    void theInteriorMatchesTheTargetAreaAndTheFogFitsTheFootprint() {
        for (Sample sample : SAMPLES) {
            ArenaShape shape = sample.layout().shape();
            assertTrue(Math.abs(shape.area() - sample.area()) <= sample.area() / 10,
                    "Interior area " + shape.area() + " off the target: " + sample.description());
            assertTrue(shape.center() <= ArenaShape.MAX_HALF_SPAN, "Footprint too wide: " + sample.description());
            assertTrue(shape.edge().maxRadius() + ArenaEdge.SEA_BEYOND_FOG <= shape.center(),
                    "The fog and the sea must end within the footprint: " + sample.description());
        }
    }

    @Test
    void theCaveLiesWithinTheSideBoundAndAStairwayLeadsDownToTheIsland() {
        forEachIsland((layout, description) -> {
            int width = layout.width();
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    byte kind = layout.entranceAt(x, z);
                    if (kind == LavaArenaEntrance.CAVE || kind == LavaArenaEntrance.CAVE_ROCK) {
                        assertTrue(withinBound(layout, x, z, ArenaEdge.BOUND_BEYOND_FOG),
                                "The cave must lie within the side bound at " + x + "," + z + ": " + description);
                    }
                }
            }
            boolean[][] visited = new boolean[width][width];
            ArrayDeque<int[]> queue = new ArrayDeque<>();
            queue.add(new int[] { layout.arrivalX(), layout.arrivalZ() });
            visited[layout.arrivalX()][layout.arrivalZ()] = true;
            boolean floorReached = false;
            while (!queue.isEmpty() && !floorReached) {
                int[] at = queue.removeFirst();
                for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                    int nx = at[0] + step[0];
                    int nz = at[1] + step[1];
                    if (!layout.isWalkableZone(nx, nz) || visited[nx][nz]
                            || Math.abs(layout.surfaceAt(nx, nz) - layout.surfaceAt(at[0], at[1])) > 1) {
                        continue;
                    }
                    visited[nx][nz] = true;
                    floorReached |= layout.entranceAt(nx, nz) == LavaArenaEntrance.OPEN && layout.isInterior(nx, nz);
                    queue.add(new int[] { nx, nz });
                }
            }
            assertTrue(floorReached, "A walkable way must lead from the arrival to the island: " + description);
        });
    }

    @Test
    void aDeepLavaSeaSurroundsTheIslandAndItsRocksStandBeyondTheSideBound() {
        forEachIsland((layout, description) -> {
            ArenaShape shape = layout.shape();
            int seaColumns = 0;
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (!shape.contains(x, z) || shape.isInBulge(x, z) || shape.rangeDepth(x, z) >= 0
                            || layout.entranceAt(x, z) != LavaArenaEntrance.OPEN
                            || layout.mountainDepth(x, z) < layout.footWidth(x, z)) {
                        continue;
                    }
                    String at = " at " + x + "," + z + ": " + description;
                    if (layout.isLava(x, z)) {
                        seaColumns++;
                        assertEquals(LavaArenaLayout.LAVA_LEVEL, layout.lavaTopAt(x, z), "Sea surface" + at);
                        assertTrue(layout.groundAt(x, z) <= LavaArenaLayout.LAVA_LEVEL - LavaArenaLayout.SEA_DEPTH,
                                "The sea must be deep" + at);
                    } else if (layout.rocks().isBase(x, z) && withinBound(layout, x, z, ArenaEdge.BOUND_BEYOND_FOG)) {
                        // Floes and sea stacks before the bound: flush with the lava or too high to step onto.
                        int top = layout.groundAt(x, z);
                        assertTrue(top == LavaArenaLayout.LAVA_LEVEL || top >= LavaArenaLayout.LAVA_LEVEL + 2,
                                "A rock in the sea must lie flush or stand too high to step onto" + at);
                    } else {
                        assertTrue(!withinBound(layout, x, z, ArenaEdge.BOUND_BEYOND_FOG + 1),
                                "Land beyond the shore must stand behind the side bound" + at);
                    }
                }
            }
            assertTrue(seaColumns > shape.area() / 4, "Too little sea: " + description);
        });
    }

    @Test
    void nothingWithinTheSideBoundHidesBehindTheMountainWall() {
        forEachIsland((layout, description) -> {
            ArenaShape shape = layout.shape();
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (!withinBound(layout, x, z, ArenaEdge.BOUND_BEYOND_FOG) || shape.isInBulge(x, z)
                            || layout.entranceAt(x, z) != LavaArenaEntrance.OPEN
                            || shape.rangeDepth(x, z) <= layout.footWidth(x, z) + LavaArenaLayout.WALL_WIDTH) {
                        continue;
                    }
                    // A body standing on the ground there would reach through the ceiling plane.
                    assertTrue(Math.max(layout.groundAt(x, z), layout.lavaTopAt(x, z))
                            >= LavaArenaBoundary.CEILING - 1, "Room to stand behind the mountains at " + x + "," + z
                                    + ": " + description);
                }
            }
        });
    }
}
