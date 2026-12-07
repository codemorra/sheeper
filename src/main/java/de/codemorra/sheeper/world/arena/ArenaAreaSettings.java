package de.codemorra.sheeper.world.arena;

import java.util.SplittableRandom;

/**
 * An element's area settings for new arenas, captured when a portal is activated.
 *
 * @param targetArea    the fixed area in blocks squared, used while the random mode is off
 * @param randomEnabled whether the area is drawn from the random range
 * @param randomMinArea one inclusive bound of the random range in blocks squared
 * @param randomMaxArea the other inclusive bound of the random range in blocks squared
 */
public record ArenaAreaSettings(int targetArea, boolean randomEnabled, int randomMinArea, int randomMaxArea) {
    // Keeps the area draw independent of the other random choices made from the same seed.
    private static final long AREA_SALT = 0x5f1d3a6c2b7e9041L;

    /**
     * Chooses the area of a new arena without an area from its code.
     *
     * @param seed the arena seed, so that the same code reproduces the same area
     * @return the area in blocks squared; an inverted random range is used between its two bounds
     */
    public int areaFor(long seed) {
        if (!randomEnabled) {
            return targetArea;
        }
        int min = Math.min(randomMinArea, randomMaxArea);
        int max = Math.max(randomMinArea, randomMaxArea);
        return new SplittableRandom(seed ^ AREA_SALT).nextInt(min, max + 1);
    }
}
