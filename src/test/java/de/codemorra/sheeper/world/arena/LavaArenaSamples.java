package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.List;

/**
 * Lava arena layouts shared by the layout stage tests, mountains and rainbow. They are built once, because every test class that keeps its
 * own layouts would multiply the memory they take.
 */
final class LavaArenaSamples {
    private static final int[] AREAS = { ArenaSizeLimits.MIN_AREA, 6500, 10000, ArenaSizeLimits.MAX_AREA };
    private static final int[] LAVA_PERCENTS = { 15, LavaArenaLimits.MAX_LAVA_PERCENT };
    private static final long[] SEEDS = { 0, 1, 7, 42, -1 };

    record Sample(LavaArenaLayout layout, int lavaPercent, String description) {
    }

    /** The rainbow layout's samples, which {@link #ALL} includes. */
    static final List<Sample> RAINBOW = rainbow();
    /**
     * All areas and lava shares from the default to the maximum, over several seeds, plus regression cases and the
     * rainbow layout's samples.
     */
    static final List<Sample> ALL = build();

    private LavaArenaSamples() {
    }

    private static List<Sample> build() {
        List<Sample> samples = new ArrayList<>();
        for (int area : AREAS) {
            for (int lavaPercent : LAVA_PERCENTS) {
                for (long seed : SEEDS) {
                    samples.add(new Sample(new LavaArenaLayout(LavaArenaVariant.MOUNTAINS, area, new LavaTerrain(20, lavaPercent, true, true, true, 250),
                            seed), lavaPercent, "area " + area + ", lava " + lavaPercent + " percent, seed " + seed));
                }
            }
        }
        // Once left one of the three lava levels unused, which sank the whole floor to the bottom.
        samples.add(new Sample(new LavaArenaLayout(LavaArenaVariant.MOUNTAINS, 10000, new LavaTerrain(5, 15, true, true, true, 250),
                8734936140201007995L), 15, "arena code 8734936140201007995@10000"));
        // Holds a ring river.
        samples.add(new Sample(ringLayout(), 30, "ring river"));
        samples.addAll(RAINBOW);
        return samples;
    }

    /** The rainbow layout, whose floor lies on terraces, over all areas, both lava shares and two seeds. */
    private static List<Sample> rainbow() {
        List<Sample> samples = new ArrayList<>();
        for (int area : AREAS) {
            for (int lavaPercent : LAVA_PERCENTS) {
                for (long seed : new long[] { 3, 42 }) {
                    samples.add(new Sample(new LavaArenaLayout(LavaArenaVariant.RAINBOW, area,
                            new LavaTerrain(20, lavaPercent, true, true, true, 250), seed), lavaPercent,
                            "rainbow, area " + area + ", lava " + lavaPercent + " percent, seed " + seed));
                }
            }
        }
        return samples;
    }

    /** Returns a layout that holds a ring river. */
    static LavaArenaLayout ringLayout() {
        return new LavaArenaLayout(LavaArenaVariant.MOUNTAINS, 8000, new LavaTerrain(10, 30, true, true, true, 250), 1);
    }
}
