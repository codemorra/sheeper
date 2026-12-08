package de.codemorra.sheeper.world.arena;

/** Limits for the lava shares of a lava arena's interior, in percent. */
public final class LavaArenaLimits {
    // Even the smallest arena keeps a lake of about 125 blocks squared for the boss.
    public static final int MIN_CRATER_LAKE_PERCENT = 5;
    public static final int MAX_CRATER_LAKE_PERCENT = 30;
    /** Further lava forms cover at most half of the interior outside the crater lake. */
    public static final int MAX_LAVA_PERCENT = 50;
    /** Allowed deviation of the further lava's actual share from the requested one, in percentage points. */
    public static final int LAVA_PERCENT_TOLERANCE = 3;

    private LavaArenaLimits() {
    }

    public static boolean allowsCraterLakePercent(int percent) {
        return percent >= MIN_CRATER_LAKE_PERCENT && percent <= MAX_CRATER_LAKE_PERCENT;
    }

    public static boolean allowsLavaPercent(int percent) {
        return percent >= 0 && percent <= MAX_LAVA_PERCENT;
    }
}
