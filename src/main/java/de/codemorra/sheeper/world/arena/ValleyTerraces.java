package de.codemorra.sheeper.world.arena;

import java.util.Arrays;

/**
 * The floor of a valley arena in its data stage: three levels {@link #STEP} blocks apart, each covering about a third of
 * the interior in patches with irregular edges. Between two levels the floor slopes in steps of one block over one to
 * a few columns, so every part is walkable. The portal cave takes the level of the floor in front of its mouth, so
 * any level may hold it, and opens onto the floor as it lies. The stone circle stands on a plateau of one level that
 * reaches {@link #PLATEAU_MARGIN} blocks beyond its stones, with an irregular outline; the floor around it slopes
 * gently to the plateau. The layout lowers the floor further along the water's banks.
 *
 * <p>Built in two stages: the levels first, which the cave needs before it is built, then {@link #shape} with the
 * crater hollow and the cave.
 */
final class ValleyTerraces {
    /** Number of floor levels. */
    static final int LEVELS = 3;
    /** Height between two neighboring levels, in blocks. */
    static final int STEP = 2;
    /** Free blocks of plateau beyond the stone circle's farthest stone. */
    static final int PLATEAU_MARGIN = 3;
    /** How far the plateau's outline reaches out beyond its least extent, in blocks (test value). */
    private static final double PLATEAU_WANDER = 4;
    /** The plateau keeps this far from the cave's columns, whose rock the layout shapes itself. */
    private static final int PLATEAU_ENTRANCE_GAP = 8;
    /**
     * Steepness of a slope between two levels, in blocks per column: the slope's width varies along a level's edge
     * between one and a few columns (test values).
     */
    private static final double MIN_SLOPE = 0.4;
    private static final double MAX_SLOPE = 1.0;
    /** Blocks the floor rises per column towards the plateau or falls away from it. */
    private static final double PLATEAU_SLOPE = 0.5;
    /** The cave takes the level this many blocks in front of its mouth. */
    private static final int CAVE_SAMPLE = 2;
    /**
     * On an island, the weight of the rise from the beaches towards the center and the cliffs against the random field,
     * so the levels climb from the beaches rather than lying anywhere (test value).
     */
    private static final double ISLAND_RISE_WEIGHT = 0.6;

    private final int width;
    /** The island's coast, or null in a valley. */
    private final IslandCoast coast;
    private final byte[][] level;
    private final short[][] height;
    private final boolean[][] plateau;
    private int plateauLevel = -1;

    /** Lays out the levels; the heights follow with {@link #shape}. */
    ValleyTerraces(LavaArenaLayout layout) {
        ArenaShape shape = layout.shape();
        width = shape.width();
        coast = layout.coast();
        level = new byte[width][width];
        height = new short[width][width];
        plateau = new boolean[width][width];
        double[][] raw = new double[width][width];
        double[] interior = new double[width * width];
        int count = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                // A warped field of two octaves: level edges wander instead of following the noise grid.
                double warpX = x + 20 * (layout.noise(74, x / 23.0, z / 23.0) - 0.5);
                double warpZ = z + 20 * (layout.noise(75, x / 23.0, z / 23.0) - 0.5);
                raw[x][z] = 0.7 * layout.noise(70, warpX / 34.0, warpZ / 34.0)
                        + 0.3 * layout.noise(71, warpX / 13.0, warpZ / 13.0);
                if (coast != null) {
                    raw[x][z] = (1 - ISLAND_RISE_WEIGHT) * raw[x][z] + ISLAND_RISE_WEIGHT * islandRise(shape, x, z);
                }
                if (shape.contains(x, z) && shape.distanceToRim(x, z) >= 0) {
                    interior[count++] = raw[x][z];
                }
            }
        }
        // Each level covers about a third of the interior.
        double[] sorted = Arrays.copyOf(interior, count);
        Arrays.sort(sorted);
        double lower = sorted[count / LEVELS];
        double upper = sorted[count * 2 / LEVELS];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                level[x][z] = (byte) (raw[x][z] < lower ? 0 : raw[x][z] < upper ? 1 : 2);
            }
        }
    }

    /**
     * Returns how high an island's land tends to rise at a column, from 0 to 1: low at the beaches, rising evenly
     * towards the center, and high again towards the cliffs, blending across the borders between the coast's stretches.
     */
    private double islandRise(ArenaShape shape, int x, int z) {
        double fromCenter = Math.hypot(x - shape.center(), z - shape.center());
        double toRim = Math.max(0, shape.distanceToRim(x, z));
        double out = fromCenter + toRim <= 0 ? 0 : fromCenter / (fromCenter + toRim);
        double cliffs = coast.cliffShare(x, z);
        return (1 - cliffs) * (1 - out) + cliffs * Math.max(1 - out, out);
    }

    /**
     * Returns the level of the floor in front of a floor-level cave's mouth, which the cave takes; on an island the
     * lowest where the cave lies on a beach, so it opens onto the beach.
     */
    int caveLevel(ArenaShape shape) {
        int axial = LavaArenaEntrance.lowMouth(shape) - CAVE_SAMPLE;
        int x = shape.columnX(axial, 0);
        int z = shape.columnZ(axial, 0);
        return coast != null && !coast.isCliff(x, z) ? 0 : level[x][z];
    }

    /**
     * Sets the plateau around the stone circle and the floor's heights with the slopes between levels.
     *
     * @param layout the layout with its entrance; the floor is not yet shaped
     * @param crater the dry crater hollow, where the stone circle stands
     * @param entranceDistance each column's distance to the nearest entrance column
     */
    void shape(LavaArenaLayout layout, boolean[][] crater, float[][] entranceDistance) {
        plateauLevel = shapePlateau(layout, crater, entranceDistance);
        float[][][] toLevel = new float[LEVELS][][];
        for (int at = 1; at < LEVELS; at++) {
            boolean[][] mask = new boolean[width][width];
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    mask[x][z] = level[x][z] >= at;
                }
            }
            toLevel[at] = LavaArenaLayout.distanceToNearest(mask, true);
        }
        float[][] toPlateau = plateauLevel < 0 ? null : LavaArenaLayout.distanceToNearest(plateau, true);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                // A higher level's slope reaches down over the lower floor beside it.
                double slope = MIN_SLOPE + (MAX_SLOPE - MIN_SLOPE) * layout.noise(76, x / 10.0, z / 10.0);
                int floor = STEP * level[x][z];
                for (int at = level[x][z] + 1; at < LEVELS; at++) {
                    floor = Math.max(floor, STEP * at - (int) Math.ceil(slope * toLevel[at][x][z]));
                }
                if (toPlateau != null) {
                    // The plateau keeps its height; the floor around it slopes gently towards it.
                    int reach = (int) Math.floor(PLATEAU_SLOPE * toPlateau[x][z]);
                    int top = STEP * plateauLevel;
                    floor = Math.max(top - reach, Math.min(top + reach, floor));
                }
                height[x][z] = (short) (LavaArenaLayout.FLOOR + floor);
            }
        }
    }

    /** Returns the y of the floor of a level: the top block of its ground, and the surface of its water. */
    static int levelHeight(int level) {
        return LavaArenaLayout.FLOOR + STEP * level;
    }

    /**
     * Marks the plateau around the stone circle and sets its columns to the level of the circle's center.
     *
     * @return the plateau's level, -1 without room for a circle
     */
    private int shapePlateau(LavaArenaLayout layout, boolean[][] crater, float[][] entranceDistance) {
        ArenaShape shape = layout.shape();
        boolean[][] hollow = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                hollow[x][z] = crater[x][z] && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN;
            }
        }
        int[] circle = ValleyStoneCircle.place(hollow);
        if (circle[2] == 0) {
            return -1;
        }
        double least = circle[2] + ValleyStoneCircle.REACH + PLATEAU_MARGIN;
        int chosen = level[circle[0]][circle[1]];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                double reach = least + PLATEAU_WANDER * layout.noise(73, x / 7.0, z / 7.0);
                plateau[x][z] = shape.contains(x, z) && shape.distanceToRim(x, z) >= 0
                        && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN
                        && entranceDistance[x][z] >= PLATEAU_ENTRANCE_GAP
                        && Math.hypot(x - circle[0], z - circle[1]) <= reach;
                if (plateau[x][z]) {
                    level[x][z] = (byte) chosen;
                }
            }
        }
        return chosen;
    }

    /** Returns the y of a column's floor with the slopes between levels, before the water's banks. */
    int height(int x, int z) {
        return height[x][z];
    }

    /**
     * Returns the highest level whose floor a column's height reaches, slopes included: water of that level lies no
     * higher than the column's floor.
     */
    int floorLevel(int x, int z) {
        return Math.min(LEVELS - 1, (height[x][z] - LavaArenaLayout.FLOOR) / STEP);
    }

    /** Returns whether a column belongs to the level plateau around the stone circle. */
    boolean isPlateau(int x, int z) {
        return plateau[x][z];
    }
}
