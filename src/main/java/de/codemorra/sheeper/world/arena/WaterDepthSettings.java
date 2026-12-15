package de.codemorra.sheeper.world.arena;

import java.util.SplittableRandom;

/**
 * The water depth settings for new water arenas, captured when a portal is activated. The depth is the distance from
 * the water surface down to the deepest point of the floor where the fight takes place.
 *
 * @param depthBlocks the fixed depth in blocks, used while the random mode is off
 * @param randomEnabled whether the depth is drawn from the random range
 * @param randomMinBlocks one inclusive bound of the random range in blocks
 * @param randomMaxBlocks the other inclusive bound of the random range in blocks
 */
public record WaterDepthSettings(int depthBlocks, boolean randomEnabled, int randomMinBlocks, int randomMaxBlocks) {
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
        if (!randomEnabled) {
            return depthBlocks;
        }
        int min = Math.min(randomMinBlocks, randomMaxBlocks);
        int max = Math.max(randomMinBlocks, randomMaxBlocks);
        return new SplittableRandom(seed ^ DEPTH_SALT).nextInt(min, max + 1);
    }
}
