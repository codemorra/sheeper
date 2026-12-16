package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

import de.codemorra.sheeper.world.arena.LavaArenaSamples.Sample;

class LavaArenaRainbowTest {
    /**
     * Beyond these distances the floor shows only its terraces: from the crater lake past its broken rim and the
     * transition to the terraces, and from other lava past its banks, which rise half a block per column.
     */
    private static final double FROM_CRATER = 22;
    private static final double FROM_LAVA = 2 * (LavaArenaLayout.FLOOR + 2 - LavaArenaLayout.LAVA_LEVEL) + 1;

    @Test
    void theFloorBeyondTheCraterLiesOnThreeTerracesOneBlockApart() {
        for (Sample sample : LavaArenaSamples.RAINBOW) {
            LavaArenaLayout layout = sample.layout();
            float[][] crater = craterDistance(layout);
            Set<Integer> heights = new TreeSet<>();
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (layout.isInterior(x, z) && layout.isPlainFloor(x, z) && layout.mountainDepth(x, z) <= 0
                            && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN && crater[x][z] >= FROM_CRATER
                            && layout.shoreDistance(x, z) >= FROM_LAVA) {
                        heights.add(layout.groundAt(x, z));
                    }
                }
            }
            // The smallest arenas and those with much lava may hold no floor that far from the crater lake and other
            // lava; the others must, so the check never passes empty.
            assertFalse(heights.isEmpty() && layout.shape().area() >= 6500 && sample.lavaPercent() <= 15,
                    "No terrace floor to check: " + sample.description());
            for (int height : heights) {
                assertTrue(height >= LavaArenaLayout.FLOOR && height <= LavaArenaLayout.FLOOR + 2,
                        "Terrace floor at " + height + ", " + heights + ": " + sample.description());
            }
        }
    }

    @Test
    void largeRainbowArenasUseAllThreeTerraces() {
        for (Sample sample : LavaArenaSamples.RAINBOW) {
            LavaArenaLayout layout = sample.layout();
            if (layout.shape().area() < ArenaSizeLimits.MAX_AREA / 2) {
                continue;
            }
            Set<Integer> heights = new TreeSet<>();
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (layout.isInterior(x, z) && layout.isPlainFloor(x, z) && layout.mountainDepth(x, z) <= 0) {
                        heights.add(layout.groundAt(x, z));
                    }
                }
            }
            assertTrue(heights.containsAll(Set.of(LavaArenaLayout.FLOOR, LavaArenaLayout.FLOOR + 1,
                    LavaArenaLayout.FLOOR + 2)), "Terraces " + heights + ": " + sample.description());
        }
    }

    @Test
    void onlyTheRainbowLayoutHasAFlatFloor() {
        for (LavaArenaVariant variant : LavaArenaVariant.values()) {
            assertTrue(variant.features().flatFloor() == (variant == LavaArenaVariant.RAINBOW), variant.toString());
        }
    }

    /** Returns each column's distance to the nearest crater lake column. */
    private static float[][] craterDistance(LavaArenaLayout layout) {
        int width = layout.width();
        boolean[][] crater = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                crater[x][z] = layout.isCraterLake(x, z);
            }
        }
        return LavaArenaLayout.distanceToNearest(crater, true);
    }
}
