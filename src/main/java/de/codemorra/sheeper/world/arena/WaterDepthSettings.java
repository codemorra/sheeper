package de.codemorra.sheeper.world.arena;

import java.util.SplittableRandom;

/**
 * The water depth range for new water arenas, captured when a portal is activated. The depth is the distance from
 * the water surface down to the deepest point of the floor where the fight takes place.
 *
 * @param randomMinBlocks one inclusive bound of the range in blocks
 * @param randomMaxBlocks the other inclusive bound of the range in blocks; equal bounds give a fixed depth
 */
public record WaterDepthSettings(int randomMinBlocks, int randomMaxBlocks) {
    public static final int MIN_DEPTH = 20;
    public static final int MAX_DEPTH = 32;
    // Keeps the depth draw independent of the area draw and the other random choices made from the same seed.
    private static final long DEPTH_SALT = 0x46b2e8d1c3a5f907L;

    /** Returns whether a depth lies within the allowed bounds. */
    public static boolean allows(long depth) {
        return depth >= MIN_DEPTH && depth <= MAX_DEPTH;
    }

    /**
     * Chooses the depth of a new arena without a depth from its code.
     *
     * @param seed the arena seed, so that the same code reproduces the same depth
     * @return the depth in blocks; an inverted random range is used between its two bounds
     */
    public int depthFor(long seed) {
        int min = Math.min(randomMinBlocks, randomMaxBlocks);
        int max = Math.max(randomMinBlocks, randomMaxBlocks);
        return new SplittableRandom(seed ^ DEPTH_SALT).nextInt(min, max + 1);
    }
}
