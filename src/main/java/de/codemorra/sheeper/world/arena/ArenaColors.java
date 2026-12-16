package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;

/**
 * The colours of the rainbow layouts, from positions alone, so a layout colours each block the same in every pass:
 * large patches with irregular borders for floors and walls, and stacked bands by height for the forms standing on
 * them.
 */
final class ArenaColors {
    /** The rainbow's colours in order; white, black, the greys and brown are left to the layouts' own uses. */
    static final DyeColor[] RAINBOW = { DyeColor.RED, DyeColor.ORANGE, DyeColor.YELLOW, DyeColor.LIME,
            DyeColor.GREEN, DyeColor.CYAN, DyeColor.LIGHT_BLUE, DyeColor.BLUE, DyeColor.PURPLE, DyeColor.MAGENTA,
            DyeColor.PINK };
    /** Blocks per patch, before its borders are warped (test value). */
    private static final double PATCH_SIZE = 9;
    /** Blocks per lattice cell of the noise that warps the patches' borders, and how far it shifts them at most. */
    private static final double WARP_SIZE = 6;
    private static final double WARP_BLOCKS = 6;
    /** Where the spot noise starts to show colour on a white ground: about a quarter of the blocks (test value). */
    private static final double SPOT_THRESHOLD = 0.6;
    private static final long PATCH_SALT = 0x5bd1e9955bd1e995L;
    private static final long WARP_SALT = 0x4cf5ad432745937fL;
    private static final long SPOT_SALT = 0x27d4eb2f165667c5L;

    private ArenaColors() {
    }

    /**
     * Returns the colour of a floor or wall block: patches of one random rainbow colour each, with irregular borders.
     *
     * @param seed the layout's colour seed
     * @param x the block's x in the layout's coordinates
     * @param y the block's height
     * @param z the block's z in the layout's coordinates
     * @return one of {@link #RAINBOW}
     */
    static DyeColor patch(long seed, int x, int y, int z) {
        long warp = seed ^ WARP_SALT;
        double wx = x + warp(warp, x, y, z);
        double wy = y + warp(warp + 1, x, y, z);
        double wz = z + warp(warp + 2, x, y, z);
        long cell = mix(mix(mix(seed ^ PATCH_SALT) + (long) Math.floor(wx / PATCH_SIZE) * 0x9e3779b97f4a7c15L)
                + (long) Math.floor(wy / PATCH_SIZE) * 0xc2b2ae3d27d4eb4fL
                + (long) Math.floor(wz / PATCH_SIZE) * 0x165667b19e3779f9L);
        return RAINBOW[(int) Math.floorMod(cell, (long) RAINBOW.length)];
    }

    /**
     * Returns the colour of a white ground with coloured spots in the patches' colours.
     *
     * @param seed the layout's colour seed
     * @param x the block's x in the layout's coordinates
     * @param y the block's height
     * @param z the block's z in the layout's coordinates
     * @return white, or the block's {@link #patch} colour inside a spot
     */
    static DyeColor spotted(long seed, int x, int y, int z) {
        double value = noise(seed ^ SPOT_SALT, x / (PATCH_SIZE / 2), y / (PATCH_SIZE / 2), z / (PATCH_SIZE / 2));
        return value < SPOT_THRESHOLD ? DyeColor.WHITE : patch(seed, x, y, z);
    }

    /**
     * Returns the colour of a band in a stack of rainbow bands, red at the bottom.
     *
     * @param height the block's height above the stack's base; the rainbow repeats above its last colour
     * @param bandHeight the blocks per band, at least 1
     * @return one of {@link #RAINBOW}
     */
    static DyeColor band(int height, int bandHeight) {
        return RAINBOW[Math.floorMod(Math.floorDiv(height, bandHeight), RAINBOW.length)];
    }

    /** Returns the arena wool of a colour; only once the blocks are registered. */
    static Block wool(DyeColor color) {
        return ModBlocks.getArenaWool(color);
    }

    /** Returns how far the patches' borders shift at a block along one axis, given by the seed. */
    private static double warp(long seed, int x, int y, int z) {
        return (noise(seed, x / WARP_SIZE, y / WARP_SIZE, z / WARP_SIZE) * 2 - 1) * WARP_BLOCKS;
    }

    /** Smooth three-dimensional value noise in [0, 1) with a feature size of one lattice cell. */
    private static double noise(long seed, double x, double y, double z) {
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        int z0 = (int) Math.floor(z);
        double fx = smooth(x - x0);
        double fy = smooth(y - y0);
        double fz = smooth(z - z0);
        double bottom = lerp(lerp(corner(seed, x0, y0, z0), corner(seed, x0 + 1, y0, z0), fx),
                lerp(corner(seed, x0, y0, z0 + 1), corner(seed, x0 + 1, y0, z0 + 1), fx), fz);
        double top = lerp(lerp(corner(seed, x0, y0 + 1, z0), corner(seed, x0 + 1, y0 + 1, z0), fx),
                lerp(corner(seed, x0, y0 + 1, z0 + 1), corner(seed, x0 + 1, y0 + 1, z0 + 1), fx), fz);
        return lerp(bottom, top, fy);
    }

    private static double corner(long seed, int x, int y, int z) {
        long value = mix(mix(seed + x * 0x9e3779b97f4a7c15L) + y * 0xc2b2ae3d27d4eb4fL + z * 0x165667b19e3779f9L);
        return (value >>> 11) * 0x1.0p-53;
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }
}
