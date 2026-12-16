package de.codemorra.sheeper.world.arena;

import java.util.SplittableRandom;
import java.util.function.BiPredicate;

/**
 * The stone circle of a valley arena and its clearing in its data stage: monoliths on a ring around the deepest point of
 * the crater hollow, the center itself left free. The clearing is the part of the hollow within a slightly wavy circle
 * a few blocks beyond the fallen stones' reach; the rest of the hollow becomes ordinary valley floor. Without room for a
 * ring the whole hollow is the clearing. Most stones stand, one or two blocks wide along the ring; some have fallen outwards and
 * lie flat along their spoke, so they never close the gaps between neighbors. Every stone block stands on the
 * hollow, and stones keep at least {@link #MIN_GAP} free blocks between each other, so visitors walk through the
 * ring anywhere between two stones; a stone that would come closer is left out.
 */
final class ValleyStoneCircle {
    /** Ring radius as a share of the clearing's inner radius, in percent (test value). */
    private static final int RING_PERCENT = 60;
    /** Most stones on the ring (test value). */
    private static final int MAX_STONES = 8;
    /** Fewest free blocks between two neighboring stones along the ring. */
    static final int MIN_GAP = 3;
    /** Widest stone along the ring. */
    private static final int MAX_WIDTH = 2;
    /** Height of standing stones, in blocks (test values). */
    private static final int MIN_HEIGHT = 3;
    private static final int MAX_HEIGHT = 5;
    /**
     * Bound on how far a stone block lies from the center beyond the ring: a fallen stone reaches its height minus one
     * block along its spoke, its width and the ring's rounding add less than two more.
     */
    static final int REACH = MAX_HEIGHT + 1;
    /** Most fallen stones as a share of the stones on the ring, in percent; at least one may fall (test value). */
    private static final int FALLEN_PERCENT = 30;
    /** Rings smaller than this radius hold no circle. */
    private static final int MIN_RING = 3;
    /** The clearing reaches this many blocks beyond the ring, wandering up to {@link #CLEARING_WANDER} in or out. */
    private static final int CLEARING_MARGIN = MAX_HEIGHT + 2;
    private static final double CLEARING_WANDER = 1.5;

    private final int width;
    /** Per column, the blocks of stone above the ground; 0 without a stone. */
    private final byte[][] height;
    private final boolean[][] clearing;
    private final int centerX;
    private final int centerZ;

    /**
     * @param layout the finished layout
     * @param hollow whether a column belongs to the crater hollow and may hold a stone
     */
    ValleyStoneCircle(LavaArenaLayout layout, BiPredicate<Integer, Integer> hollow, long seed) {
        width = layout.width();
        height = new byte[width][width];
        boolean[][] mask = new boolean[width][width];
        clearing = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                mask[x][z] = hollow.test(x, z);
                clearing[x][z] = mask[x][z];
            }
        }
        int[] placed = place(mask);
        int bestX = placed[0];
        int bestZ = placed[1];
        int ring = placed[2];
        centerX = bestX;
        centerZ = bestZ;
        if (ring == 0) {
            return;
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                double reach = ring + CLEARING_MARGIN + (layout.noise(62, x / 6.0, z / 6.0) - 0.5) * 2 * CLEARING_WANDER;
                clearing[x][z] = mask[x][z] && StrictMath.hypot(x - bestX, z - bestZ) <= reach;
            }
        }
        int count = (int) Math.min(MAX_STONES, Math.floor(2 * Math.PI * ring / (MAX_WIDTH + MIN_GAP)));
        SplittableRandom random = new SplittableRandom(seed ^ 0x3b1f6a0d94e27c51L);
        double start = random.nextDouble() * 2 * Math.PI;
        int fallable = Math.max(1, count * FALLEN_PERCENT / 100);
        for (int i = 0; i < count; i++) {
            double angle = start + 2 * Math.PI * i / count;
            int stoneWidth = 1 + random.nextInt(MAX_WIDTH);
            int stoneHeight = MIN_HEIGHT + random.nextInt(MAX_HEIGHT - MIN_HEIGHT + 1);
            boolean fallen = fallable > 0 && random.nextInt(100) < FALLEN_PERCENT;
            boolean worn = random.nextBoolean();
            int baseX = bestX + (int) Math.round(StrictMath.cos(angle) * ring);
            int baseZ = bestZ + (int) Math.round(StrictMath.sin(angle) * ring);
            // The spoke runs along the axis closer to the angle; the stone's width lies across it.
            boolean spokeOnX = Math.abs(StrictMath.cos(angle)) >= Math.abs(StrictMath.sin(angle));
            int spokeX = spokeOnX ? (int) Math.signum(StrictMath.cos(angle)) : 0;
            int spokeZ = spokeOnX ? 0 : (int) Math.signum(StrictMath.sin(angle));
            int acrossX = spokeOnX ? 0 : 1;
            int acrossZ = spokeOnX ? 1 : 0;
            if (fallen && fits(mask, baseX, baseZ, spokeX, spokeZ, acrossX, acrossZ, stoneHeight, stoneWidth)) {
                fallable--;
                for (int along = 0; along < stoneHeight; along++) {
                    for (int side = 0; side < stoneWidth; side++) {
                        height[baseX + spokeX * along + acrossX * side][baseZ + spokeZ * along + acrossZ * side] = 1;
                    }
                }
            } else if (fits(mask, baseX, baseZ, spokeX, spokeZ, acrossX, acrossZ, 1, stoneWidth)) {
                for (int side = 0; side < stoneWidth; side++) {
                    // A worn stone of two blocks has lost the top of one side.
                    int columnHeight = worn && side == 1 ? stoneHeight - 1 : stoneHeight;
                    height[baseX + acrossX * side][baseZ + acrossZ * side] = (byte) columnHeight;
                }
            }
        }
    }

    /**
     * Returns where the circle stands in a hollow: the center lies deepest inside it, and the distance to its edge
     * bounds the ring.
     *
     * @param hollow the columns that may hold a stone
     * @return the center's x and z, -1 each without a hollow, and the ring's radius, 0 without room for a ring
     */
    static int[] place(boolean[][] hollow) {
        int width = hollow.length;
        float[][] toEdge = LavaArenaLayout.distanceToNearest(hollow, false);
        int bestX = -1;
        int bestZ = -1;
        float inner = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (hollow[x][z] && toEdge[x][z] > inner) {
                    inner = toEdge[x][z];
                    bestX = x;
                    bestZ = z;
                }
            }
        }
        int ring = Math.round(inner * RING_PERCENT / 100f);
        return new int[] { bestX, bestZ, bestX < 0 || ring < MIN_RING ? 0 : ring };
    }

    /**
     * Returns whether a stone of this length along a direction and width across it lies on the clearing only and keeps
     * the gap to the stones placed before.
     */
    private boolean fits(boolean[][] mask, int x, int z, int alongX, int alongZ, int acrossX, int acrossZ, int length,
            int stoneWidth) {
        for (int along = 0; along < length; along++) {
            for (int side = 0; side < stoneWidth; side++) {
                int cx = x + alongX * along + acrossX * side;
                int cz = z + alongZ * along + acrossZ * side;
                if (cx < 0 || cz < 0 || cx >= width || cz >= width || !mask[cx][cz] || nearStone(cx, cz)) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean nearStone(int x, int z) {
        for (int dx = -MIN_GAP; dx <= MIN_GAP; dx++) {
            for (int dz = -MIN_GAP; dz <= MIN_GAP; dz++) {
                int cx = x + dx;
                int cz = z + dz;
                if (cx >= 0 && cz >= 0 && cx < width && cz < width && height[cx][cz] != 0) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Returns whether a column belongs to the clearing: open grass without trees or floor stones. */
    boolean isClearing(int x, int z) {
        return clearing[x][z] || height[x][z] != 0;
    }

    /** Returns the blocks of stone above a column's ground; 0 without a stone. */
    int heightAt(int x, int z) {
        return height[x][z];
    }

    /** Returns the x of the circle's center, or -1 without a clearing. */
    int centerX() {
        return centerX;
    }

    /** Returns the z of the circle's center, or -1 without a clearing. */
    int centerZ() {
        return centerZ;
    }
}
