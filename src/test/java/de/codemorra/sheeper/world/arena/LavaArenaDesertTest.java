package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import de.codemorra.sheeper.world.arena.ValleySamples.Sample;

/** The desert's quicksand around its sand: shallow at the shore so visitors climb out, and apart from the oases. */
class LavaArenaDesertTest {
    private static final int[][] SIDES = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };

    /**
     * The first row off the shore is one block deep, and no row lies more than one block deeper than its neighbor,
     * so whoever sinks to the deepest bed climbs out over the shallower rows; three blocks is the deepest.
     */
    @Test
    void quicksandDeepensOneRowAtATimeFromTheShore() {
        for (Sample sample : ValleySamples.DESERTS) {
            LavaArenaLayout layout = sample.layout();
            int width = layout.width();
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    if (!layout.isSea(x, z)) {
                        continue;
                    }
                    String at = " at " + x + "," + z + ": " + sample.description();
                    int depth = depth(layout, x, z);
                    assertTrue(depth >= 1 && depth <= 3, "Quicksand " + depth + " blocks deep" + at);
                    for (int[] side : SIDES) {
                        int nx = x + side[0];
                        int nz = z + side[1];
                        if (nx < 0 || nz < 0 || nx >= width || nz >= width) {
                            continue;
                        }
                        if (layout.isSea(nx, nz)) {
                            int step = Math.abs(depth(layout, nx, nz) - depth);
                            assertTrue(step <= 1, "Neighboring quicksand beds " + step + " blocks apart" + at);
                        } else if (isShore(layout, nx, nz)) {
                            assertTrue(depth == 1, "Quicksand " + depth + " blocks deep at the shore" + at);
                        }
                    }
                }
            }
        }
    }

    /** The shore rises at most one block above the quicksand's bed beside it, which a visitor climbs from it. */
    @Test
    void theShoreHasNoCliffs() {
        for (Sample sample : ValleySamples.DESERTS) {
            LavaArenaLayout layout = sample.layout();
            int width = layout.width();
            for (int x = 1; x < width - 1; x++) {
                for (int z = 1; z < width - 1; z++) {
                    if (!isShore(layout, x, z)) {
                        continue;
                    }
                    for (int[] side : SIDES) {
                        int nx = x + side[0];
                        int nz = z + side[1];
                        assertFalse(layout.isSea(nx, nz) && layout.groundAt(x, z) > layout.lavaTopAt(nx, nz),
                                "Ground " + layout.groundAt(x, z) + " above the quicksand's surface "
                                        + layout.lavaTopAt(nx, nz) + " at " + x + "," + z + ": "
                                        + sample.description());
                    }
                }
            }
        }
    }

    /** The oases' water never reaches the quicksand, so no river flows into it. */
    @Test
    void theWaterStaysInland() {
        for (Sample sample : ValleySamples.DESERTS) {
            LavaArenaLayout layout = sample.layout();
            int width = layout.width();
            for (int x = 1; x < width - 1; x++) {
                for (int z = 1; z < width - 1; z++) {
                    if (!layout.valleyWater().isWater(x, z)) {
                        continue;
                    }
                    for (int[] side : SIDES) {
                        assertFalse(layout.isSea(x + side[0], z + side[1]),
                                "Water beside the quicksand at " + x + "," + z + ": " + sample.description());
                    }
                }
            }
        }
    }

    private static int depth(LavaArenaLayout layout, int x, int z) {
        return layout.lavaTopAt(x, z) - layout.groundAt(x, z);
    }

    /** Returns whether a column is the desert's open ground, where visitors walk, rather than its ruins. */
    private static boolean isShore(LavaArenaLayout layout, int x, int z) {
        return layout.shape().contains(x, z) && !layout.isSea(x, z)
                && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN && !layout.isCaveHill(x, z);
    }
}
