package de.codemorra.sheeper.world.arena;

import java.util.Arrays;

/**
 * The floor of a valley arena in its data stage: three levels {@link #STEP} blocks apart, each covering about a third of
 * the interior in patches with irregular edges. Between two levels the floor slopes in steps of one block over one to
 * a few columns, so every part is walkable. An island's three levels lie one block apart, the lowest one block above
 * its sea and its beach, which lies flush with the sea: each covers about a third of the interior in broad areas that
 * rise from the beaches towards the center and the cliffs, with plain one-block steps between them. A valley ringed by
 * plateaus lies on the valley's patches and slopes, but with its levels one block apart, as an island's are. The
 * portal cave takes the level of the floor in front of its mouth, so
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
    /** Height between two neighboring levels of a valley, in blocks. */
    private static final int STEP = 2;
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
    private static final double ISLAND_RISE_WEIGHT = 0.65;
    /** Height between two neighboring levels of an island, in blocks. */
    private static final int ISLAND_STEP = 1;
    /**
     * Behind a beach's sand, the island's floor keeps its low level over a band of grass at least this many columns
     * wide, plus up to the span; where the band noise lies below the threshold, the band narrows to nothing and the
     * higher level's slope starts right at the sand (test values).
     */
    private static final double ISLAND_LOW_BAND = 4;
    private static final double ISLAND_LOW_BAND_SPAN = 12;
    private static final double ISLAND_DIRECT_STEP_BELOW = 0.2;
    /** Columns around the spot in front of an island's cave at a cliff that keep the level the cave opens onto. */
    private static final int ISLAND_CAVE_GROUND = 5;
    /**
     * Steepness of a slope between an island's levels, in blocks per column: mostly gentle, steep in a few places
     * (test values).
     */
    private static final double ISLAND_MIN_SLOPE = 0.25;
    private static final double ISLAND_MAX_SLOPE = 1.0;

    private final int width;
    /** The y of the lowest level's floor. */
    private final int base;
    /** Height between two neighboring levels, in blocks. */
    private final int step;
    /** The island's coast, or null in a valley. */
    private final IslandCoast coast;
    /** Whether a ring of plateaus surrounds the valley, whose levels then lie one block apart. */
    private final boolean plateauRing;
    private final byte[][] level;
    private final short[][] height;
    private final boolean[][] plateau;
    private int plateauLevel = -1;
    /** On an island, the field from which its levels are drawn once its coast is known; null in a valley. */
    private final double[][] islandField;
    /** On an island, the level whose floor the cave opens onto, or -1 where it opens onto a beach or in a valley. */
    private int caveLevel = -1;
    /** On an island, the column in front of the cave's mouth whose level the cave takes. */
    private int caveX;
    private int caveZ;

    /** Lays out the levels; the heights follow with {@link #shape}. */
    ValleyTerraces(LavaArenaLayout layout) {
        ArenaShape shape = layout.shape();
        width = shape.width();
        coast = layout.coast();
        plateauRing = layout.features().plateauRing();
        base = coast != null ? LavaArenaLayout.LAVA_LEVEL + ISLAND_STEP : LavaArenaLayout.FLOOR;
        step = coast != null || plateauRing ? ISLAND_STEP : STEP;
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
                    // Without the finer octave, so the island's levels lie in broad areas rather than many patches.
                    raw[x][z] = (1 - ISLAND_RISE_WEIGHT) * layout.noise(70, warpX / 34.0, warpZ / 34.0)
                            + ISLAND_RISE_WEIGHT * islandRise(shape, x, z);
                }
                if (shape.contains(x, z) && shape.distanceToRim(x, z) >= 0) {
                    interior[count++] = raw[x][z];
                }
            }
        }
        islandField = coast != null ? raw : null;
        double[] sorted = Arrays.copyOf(interior, count);
        Arrays.sort(sorted);
        // Each level covers about a third of the interior.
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
        double fromCenter = StrictMath.hypot(x - shape.center(), z - shape.center());
        double toRim = Math.max(0, shape.distanceToRim(x, z));
        double out = fromCenter + toRim <= 0 ? 0 : fromCenter / (fromCenter + toRim);
        double cliffs = coast.cliffShare(x, z);
        return (1 - cliffs) * (1 - out) + cliffs * Math.max(1 - out, out);
    }

    /**
     * Returns the blocks by which a floor-level cave's floor lies above the lowest level, flush with the floor in front
     * of its mouth; on an island where the cave lies on a beach, flush with the sand at the sea's level.
     */
    int caveLift(ArenaShape shape) {
        int axial = LavaArenaEntrance.lowMouth(shape, plateauRing) - CAVE_SAMPLE;
        int x = shape.columnX(axial, 0);
        int z = shape.columnZ(axial, 0);
        if (coast != null && !coast.isCliff(x, z)) {
            return LavaArenaLayout.LAVA_LEVEL - LavaArenaLayout.FLOOR;
        }
        if (coast != null) {
            caveLevel = level[x][z];
            caveX = x;
            caveZ = z;
        }
        return levelHeight(level[x][z]) - LavaArenaLayout.FLOOR;
    }

    /**
     * Sets the plateau around the stone circle and the floor's heights with the slopes between levels.
     *
     * @param layout the layout with its entrance; the floor is not yet shaped
     * @param crater the dry crater hollow, where the stone circle stands
     * @param entranceDistance each column's distance to the nearest entrance column
     * @param coastDistance on an island, each column's distance to the sea or a rock on its coast; null in a valley
     */
    void shape(LavaArenaLayout layout, boolean[][] crater, float[][] entranceDistance, float[][] coastDistance) {
        if (coast != null) {
            layIslandLevels(layout, coastDistance);
        }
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
                double slope = coast != null
                        ? ISLAND_MIN_SLOPE + (ISLAND_MAX_SLOPE - ISLAND_MIN_SLOPE)
                                * StrictMath.pow(layout.noise(76, x / 10.0, z / 10.0), 3)
                        : MIN_SLOPE + (MAX_SLOPE - MIN_SLOPE) * layout.noise(76, x / 10.0, z / 10.0);
                int floor = step * level[x][z];
                for (int at = level[x][z] + 1; at < LEVELS; at++) {
                    floor = Math.max(floor, step * at - (int) Math.ceil(slope * toLevel[at][x][z]));
                }
                if (toPlateau != null) {
                    // The plateau keeps its height; the floor around it slopes gently towards it.
                    int reach = (int) Math.floor(PLATEAU_SLOPE * toPlateau[x][z]);
                    int top = step * plateauLevel;
                    floor = Math.max(top - reach, Math.min(top + reach, floor));
                }
                height[x][z] = (short) (base + floor);
            }
        }
    }

    /**
     * Returns the y of the floor of a level: the top block of its ground, and the surface of its water. On an island
     * the level below the lowest is the sea's.
     */
    int levelHeight(int level) {
        return base + step * level;
    }

    /** Returns the y of the floor of the level that a column lies on, before {@link #shape} adds the slopes. */
    int levelFloor(int x, int z) {
        return levelHeight(level[x][z]);
    }

    /** Returns the y of the highest floor level of any valley or island. */
    static int highestLevelHeight() {
        return LavaArenaLayout.FLOOR + STEP * (LEVELS - 1);
    }

    /**
     * Lays an island's levels once its coast is known: behind a beach's sand a band of the lowest level's grass, then
     * the levels by the island's field, each covering about a third of the interior above the beach's lower sand. The
     * ground in front of a cave at a cliff keeps the level the cave opens onto.
     */
    private void layIslandLevels(LavaArenaLayout layout, float[][] coastDistance) {
        ArenaShape shape = layout.shape();
        boolean[][] band = new boolean[width][width];
        double[] rest = new double[width * width];
        int counted = 0;
        int inBand = 0;
        int restCount = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                double noise = layout.noise(78, x / 20.0, z / 20.0);
                double reach = noise < ISLAND_DIRECT_STEP_BELOW ? 0 : ISLAND_LOW_BAND + ISLAND_LOW_BAND_SPAN
                        * (noise - ISLAND_DIRECT_STEP_BELOW) / (1 - ISLAND_DIRECT_STEP_BELOW);
                band[x][z] = !coast.isCliff(x, z) && coastDistance[x][z] <= coast.sandWidth(x, z) + reach;
                boolean lowerSand = coast.isBeach(x, z, coastDistance[x][z])
                        && coast.beachHeight(x, z, coastDistance[x][z]) == LavaArenaLayout.LAVA_LEVEL;
                if (!shape.contains(x, z) || shape.distanceToRim(x, z) < 0 || lowerSand) {
                    continue;
                }
                counted++;
                if (band[x][z]) {
                    inBand++;
                } else {
                    rest[restCount++] = islandField[x][z];
                }
            }
        }
        double[] sorted = Arrays.copyOf(rest, restCount);
        Arrays.sort(sorted);
        int third = counted / LEVELS;
        int lowRest = Math.max(0, third - inBand);
        double lower = restCount == 0 ? 0 : sorted[Math.min(restCount - 1, lowRest)];
        double upper = restCount == 0 ? 0 : sorted[Math.min(restCount - 1, lowRest + third)];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                double value = islandField[x][z];
                level[x][z] = (byte) (band[x][z] || value < lower ? 0 : value < upper ? 1 : 2);
                if (caveLevel >= 0 && StrictMath.hypot(x - caveX, z - caveZ) <= ISLAND_CAVE_GROUND) {
                    level[x][z] = (byte) caveLevel;
                }
            }
        }
        // A column standing above all its neighbors where the band cuts a level off sinks to the highest of them.
        byte[][] before = new byte[width][];
        for (int x = 0; x < width; x++) {
            before[x] = level[x].clone();
        }
        for (int x = 1; x < width - 1; x++) {
            for (int z = 1; z < width - 1; z++) {
                int highest = Math.max(Math.max(before[x - 1][z], before[x + 1][z]),
                        Math.max(before[x][z - 1], before[x][z + 1]));
                if (before[x][z] > highest) {
                    level[x][z] = (byte) highest;
                }
            }
        }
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
                        && StrictMath.hypot(x - circle[0], z - circle[1]) <= reach;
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
        return Math.min(LEVELS - 1, Math.floorDiv(height[x][z] - base, step));
    }

    /** Returns whether a column belongs to the level plateau around the stone circle. */
    boolean isPlateau(int x, int z) {
        return plateau[x][z];
    }
}
