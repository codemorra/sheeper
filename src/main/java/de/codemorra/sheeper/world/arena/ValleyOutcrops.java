package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.BiPredicate;

/**
 * The rock outcrops of a valley arena in its data stage: one or two small groups of rock on the valley floor, where the
 * forest, the bridges and everything else leave room. Each outcrop covers an irregular patch of three to five blocks per
 * side, highest in its middle and at most {@link #MAX_HEIGHT} blocks high, so it hides nobody; a few of its blocks lie
 * flush in the ground around it. Outcrops keep {@link #GAP} free blocks to trunks, fallen logs, floor stones, the
 * clearing, the water and the bridges, stand under no leaves, keep away from the portal cave and lie on ground that
 * varies by at most one block.
 */
final class ValleyOutcrops {
    /** Most outcrops per arena; each arena tries for one or two (test value). */
    private static final int MAX_OUTCROPS = 2;
    /** Fewest and most blocks per side of an outcrop's patch. */
    private static final int MIN_SIDE = 3;
    private static final int MAX_SIDE = 5;
    /** Highest block of an outcrop above the ground. */
    static final int MAX_HEIGHT = 3;
    /** Free blocks around an outcrop to trunks, logs, floor stones, the clearing, water and bridges. */
    static final int GAP = 2;
    /** Outcrops keep this many blocks from the portal cave and its rock, like the trees. */
    private static final int ENTRANCE_GAP = 8;
    /** Two outcrops keep at least this many blocks apart (test value). */
    private static final int SPACING = 24;
    /** Random places tried per outcrop. */
    private static final int ATTEMPTS = 80;
    /** Share of the ground around an outcrop's edge that holds a flush block, in percent (test value). */
    private static final int FLUSH_PERCENT = 15;

    private final int width;
    /** Per column, the blocks of rock above its ground; 0 without. */
    private final byte[][] height;
    /** Columns whose top block of ground is rock: under an outcrop and the flush blocks beside it. */
    private final boolean[][] rock;

    /**
     * @param layout the finished layout
     * @param forest the forest, which stands first
     * @param taken whether a column is taken by something the outcrops leave room to: the clearing or a floor stone
     */
    ValleyOutcrops(LavaArenaLayout layout, ValleyForest forest, BiPredicate<Integer, Integer> taken, long seed) {
        width = layout.width();
        height = new byte[width][width];
        rock = new boolean[width][width];
        boolean[][] entrance = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                entrance[x][z] = layout.entranceAt(x, z) != LavaArenaEntrance.OPEN || layout.isCaveHill(x, z);
            }
        }
        float[][] toEntrance = LavaArenaLayout.distanceToNearest(entrance, true);
        SplittableRandom random = new SplittableRandom(seed ^ 0x47d1a93be62f0c85L);
        int wanted = 1 + random.nextInt(MAX_OUTCROPS);
        List<int[]> placed = new ArrayList<>();
        for (int attempt = 0; attempt < ATTEMPTS * wanted && placed.size() < wanted; attempt++) {
            int sideX = MIN_SIDE + random.nextInt(MAX_SIDE - MIN_SIDE + 1);
            int sideZ = MIN_SIDE + random.nextInt(MAX_SIDE - MIN_SIDE + 1);
            int x = random.nextInt(width - sideX);
            int z = random.nextInt(width - sideZ);
            long shape = random.nextLong();
            boolean[][] patch = patch(sideX, sideZ, shape);
            if (farFrom(placed, x + sideX / 2, z + sideZ / 2)
                    && fits(layout, forest, taken, toEntrance, patch, x, z)) {
                raise(layout, patch, x, z, shape);
                placed.add(new int[] { x + sideX / 2, z + sideZ / 2 });
            }
        }
    }

    /**
     * Returns an irregular patch within a rectangle: the rectangle with some of its corners cut, so no two outcrops
     * look alike and none is a plain block.
     */
    private static boolean[][] patch(int sideX, int sideZ, long shape) {
        boolean[][] patch = new boolean[sideX][sideZ];
        for (int dx = 0; dx < sideX; dx++) {
            for (int dz = 0; dz < sideZ; dz++) {
                patch[dx][dz] = true;
            }
        }
        SplittableRandom random = new SplittableRandom(shape);
        int[][] corners = { { 0, 0 }, { sideX - 1, 0 }, { 0, sideZ - 1 }, { sideX - 1, sideZ - 1 } };
        for (int[] corner : corners) {
            if (random.nextInt(100) < 65) {
                patch[corner[0]][corner[1]] = false;
            }
        }
        // Larger patches lose a further edge block, so their outline frays.
        if (sideX * sideZ >= 16) {
            boolean alongX = random.nextBoolean();
            int at = 1 + random.nextInt((alongX ? sideX : sideZ) - 2);
            int edge = random.nextBoolean() ? 0 : (alongX ? sideZ : sideX) - 1;
            patch[alongX ? at : edge][alongX ? edge : at] = false;
        }
        return patch;
    }

    private static boolean farFrom(List<int[]> placed, int x, int z) {
        for (int[] other : placed) {
            if (StrictMath.hypot(other[0] - x, other[1] - z) < SPACING) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns whether a patch fits at a position: every column and every column within {@link #GAP} blocks of it is
     * open valley floor, free of water, bridges, waterfalls, trunks, logs, leaves and everything taken, far enough
     * from the cave, and the patch's ground varies by at most one block.
     */
    private boolean fits(LavaArenaLayout layout, ValleyForest forest, BiPredicate<Integer, Integer> taken,
            float[][] toEntrance, boolean[][] patch, int x, int z) {
        ValleyWater water = layout.valleyWater();
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int dx = 0; dx < patch.length; dx++) {
            for (int dz = 0; dz < patch[0].length; dz++) {
                if (!patch[dx][dz]) {
                    continue;
                }
                int ground = layout.groundAt(x + dx, z + dz);
                lowest = Math.min(lowest, ground);
                highest = Math.max(highest, ground);
            }
        }
        if (highest - lowest > 1) {
            return false;
        }
        for (int cx = x - GAP; cx < x + patch.length + GAP; cx++) {
            for (int cz = z - GAP; cz < z + patch[0].length + GAP; cz++) {
                if (cx < 0 || cz < 0 || cx >= width || cz >= width || !layout.shape().contains(cx, cz)
                        || layout.mountainDepth(cx, cz) > 0 || layout.entranceAt(cx, cz) != LavaArenaEntrance.OPEN
                        || toEntrance[cx][cz] < ENTRANCE_GAP || layout.isLava(cx, cz) || water.isDeck(cx, cz)
                        || layout.falls().isFall(cx, cz) || forest.isTrunk(cx, cz) || forest.isLog(cx, cz)
                        || forest.trunkDistance(cx, cz) >= 0 || taken.test(cx, cz)) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Raises an outcrop on a patch: highest in the middle, lower towards the edge, each column drawn on its own; a few
     * blocks of ground beside the edge turn to rock, flush with the floor.
     */
    private void raise(LavaArenaLayout layout, boolean[][] patch, int x, int z, long shape) {
        SplittableRandom random = new SplittableRandom(shape ^ 0x2b7e151628aed2a6L);
        double middleX = (patch.length - 1) / 2.0;
        double middleZ = (patch[0].length - 1) / 2.0;
        double reach = Math.max(middleX, middleZ) + 0.5;
        for (int dx = 0; dx < patch.length; dx++) {
            for (int dz = 0; dz < patch[0].length; dz++) {
                if (!patch[dx][dz]) {
                    continue;
                }
                // From the full height in the middle down to one block at the edge, give or take one.
                double inner = 1 - Math.max(Math.abs(dx - middleX), Math.abs(dz - middleZ)) / reach;
                int top = 1 + (int) Math.round(inner * (MAX_HEIGHT - 1)) + random.nextInt(3) - 1;
                height[x + dx][z + dz] = (byte) Math.max(1, Math.min(MAX_HEIGHT, top));
                rock[x + dx][z + dz] = true;
            }
        }
        for (int dx = -1; dx <= patch.length; dx++) {
            for (int dz = -1; dz <= patch[0].length; dz++) {
                int cx = x + dx;
                int cz = z + dz;
                if (height[cx][cz] == 0 && touches(cx, cz) && random.nextInt(100) < FLUSH_PERCENT) {
                    rock[cx][cz] = true;
                }
            }
        }
    }

    /** Returns whether a column lies beside an outcrop's raised column. */
    private boolean touches(int x, int z) {
        for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
            int nx = x + step[0];
            int nz = z + step[1];
            if (nx >= 0 && nz >= 0 && nx < width && nz < width && height[nx][nz] != 0) {
                return true;
            }
        }
        return false;
    }

    /** Returns the blocks of rock above a column's ground; 0 without an outcrop. */
    int heightAt(int x, int z) {
        return height[x][z];
    }

    /** Returns whether a column's top block of ground is rock: under an outcrop or flush beside it. */
    boolean isRock(int x, int z) {
        return rock[x][z];
    }
}
