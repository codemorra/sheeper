package de.codemorra.sheeper.world.arena;

/** Shared horizontal area limits for new arena selections in blocks squared. */
public final class ArenaSizeLimits {
    public static final int MIN_AREA = 2500;
    public static final int MAX_AREA = 20000;

    private ArenaSizeLimits() {
    }

    public static boolean allows(int area) {
        return area >= MIN_AREA && area <= MAX_AREA;
    }
}
