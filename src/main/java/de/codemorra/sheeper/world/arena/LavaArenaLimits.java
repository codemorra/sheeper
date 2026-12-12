package de.codemorra.sheeper.world.arena;

/** Limits for the lava shares of a lava arena's interior, in percent, and for its geyser density. */
public final class LavaArenaLimits {
    // Even the smallest arena keeps a lake of about 125 blocks squared for the boss.
    public static final int MIN_CRATER_LAKE_PERCENT = 5;
    public static final int MAX_CRATER_LAKE_PERCENT = 30;
    /** Further lava forms cover at most half of the interior outside the crater lake. */
    public static final int MAX_LAVA_PERCENT = 50;
    /** Allowed deviation of the further lava's actual share from the requested one, in percentage points. */
    public static final int LAVA_PERCENT_TOLERANCE = 3;
    /** Densest and sparsest geyser spacing, in blocks squared of interior area per geyser. */
    public static final int MIN_AREA_PER_GEYSER = 250;
    public static final int MAX_AREA_PER_GEYSER = 10000;

    private LavaArenaLimits() {
    }

    public static boolean allowsCraterLakePercent(int percent) {
        return percent >= MIN_CRATER_LAKE_PERCENT && percent <= MAX_CRATER_LAKE_PERCENT;
    }

    public static boolean allowsLavaPercent(int percent) {
        return percent >= 0 && percent <= MAX_LAVA_PERCENT;
    }

    /** Returns whether an area per geyser is allowed: 0 for no geysers, or within the density limits. */
    public static boolean allowsAreaPerGeyser(int area) {
        return area == 0 || area >= MIN_AREA_PER_GEYSER && area <= MAX_AREA_PER_GEYSER;
    }
}
