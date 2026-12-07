package de.codemorra.sheeper.world.arena;

/** Limits for the share of a lava arena's interior that its central crater lake covers, in percent. */
public final class LavaArenaLimits {
    // Even the smallest arena keeps a lake of about 125 blocks squared for the boss.
    public static final int MIN_CRATER_LAKE_PERCENT = 5;
    public static final int MAX_CRATER_LAKE_PERCENT = 30;

    private LavaArenaLimits() {
    }

    public static boolean allowsCraterLakePercent(int percent) {
        return percent >= MIN_CRATER_LAKE_PERCENT && percent <= MAX_CRATER_LAKE_PERCENT;
    }
}
