package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

import de.codemorra.sheeper.world.arena.ValleySamples.Sample;

class LightningRainbowTest {
    private static final int[][] STEPS = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
    /** Highest block above a tree's ground that its crown may reach. */
    private static final int CROWN_REACH = 24;

    /**
     * Moving from the arrival through every column without barrier blocks, at any height, as by climbing or
     * pillaring, never leads off the floor, the cut and the cave: the barrier closes the ring of plateaus without a
     * gap. The cave's rock is solid.
     */
    @Test
    void theBarrierKeepsVisitorsOffThePlateausAndTheWall() {
        for (Sample sample : ValleySamples.RAINBOWS) {
            LavaArenaLayout layout = sample.layout();
            int width = layout.width();
            boolean[][] visited = new boolean[width][width];
            ArrayDeque<int[]> queue = new ArrayDeque<>();
            queue.add(new int[] { layout.arrivalX(), layout.arrivalZ() });
            visited[layout.arrivalX()][layout.arrivalZ()] = true;
            int floor = 0;
            while (!queue.isEmpty()) {
                int[] at = queue.removeFirst();
                String where = " at " + at[0] + "," + at[1] + ": " + sample.description();
                boolean cave = layout.entranceAt(at[0], at[1]) == LavaArenaEntrance.CAVE;
                assertTrue(cave || layout.isRingReached(at[0], at[1]), "Walked off the floor" + where);
                floor += layout.isInterior(at[0], at[1]) ? 1 : 0;
                for (int[] step : STEPS) {
                    int nx = at[0] + step[0];
                    int nz = at[1] + step[1];
                    if (nx >= 0 && nz >= 0 && nx < width && nz < width && !visited[nx][nz]
                            && layout.shape().contains(nx, nz) && !layout.isRingBarrier(nx, nz)
                            && layout.entranceAt(nx, nz) != LavaArenaEntrance.CAVE_ROCK) {
                        visited[nx][nz] = true;
                        queue.add(new int[] { nx, nz });
                    }
                }
            }
            assertTrue(floor > 0, "The arrival reaches no floor: " + sample.description());
        }
    }

    /** A tree keeps its crown on its trunk's side: over the floor, or off it behind the barrier. */
    @Test
    void everyCrownStaysOnItsTrunksSideOfTheBarrier() {
        int plateauTrees = 0;
        for (Sample sample : ValleySamples.RAINBOWS) {
            LavaArenaLayout layout = sample.layout();
            ValleyForest forest = sample.forest();
            int width = layout.width();
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    if (forest.isTrunk(x, z) && !layout.isRingReached(x, z)) {
                        plateauTrees++;
                    }
                    int ground = layout.groundAt(x, z);
                    for (int y = ground + 1; y <= ground + CROWN_REACH; y++) {
                        int trunk = forest.leavesTrunk(x, y, z);
                        if (trunk < 0) {
                            continue;
                        }
                        assertEquals(layout.isRingReached(trunk / width, trunk % width), layout.isRingReached(x, z),
                                "Leaves at " + x + "," + y + "," + z + " across the barrier from their trunk at "
                                        + trunk / width + "," + trunk % width + ": " + sample.description());
                    }
                }
            }
        }
        assertTrue(plateauTrees > 0, "No tree on any plateau, so the check proves nothing");
    }

    /** The floor follows the forest's three levels, one block apart; large arenas use all three. */
    @Test
    void theFloorLiesOnThreeLevelsOneBlockApart() {
        for (Sample sample : ValleySamples.RAINBOWS) {
            LavaArenaLayout layout = sample.layout();
            Set<Integer> heights = new TreeSet<>();
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (layout.isInterior(x, z) && layout.isRingReached(x, z) && layout.mountainDepth(x, z) <= 0
                            && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN && !layout.isCaveHill(x, z)
                            && !layout.valleyWater().isWater(x, z) && !layout.valleyWater().isDeck(x, z)) {
                        heights.add(layout.groundAt(x, z));
                    }
                }
            }
            assertFalse(heights.isEmpty(), "No floor: " + sample.description());
            int lowest = heights.iterator().next();
            assertTrue(Set.of(lowest, lowest + 1, lowest + 2).containsAll(heights),
                    "Floor heights " + heights + ": " + sample.description());
            if (layout.shape().area() >= ArenaSizeLimits.MAX_AREA / 2) {
                assertEquals(3, heights.size(), "Floor heights " + heights + ": " + sample.description());
            }
        }
    }

    @Test
    void onlyTheRainbowLayoutHasARingOfPlateaus() {
        for (LightningArenaVariant variant : LightningArenaVariant.values()) {
            assertEquals(variant == LightningArenaVariant.RAINBOW, variant.features().plateauRing(),
                    variant.toString());
        }
    }
}
