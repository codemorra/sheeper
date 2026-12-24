package de.codemorra.sheeper.world.arena;

import java.util.SplittableRandom;

/**
 * The floating debris of the void layout in its data stage: rocks with a flat, jagged top that taper to a point below,
 * like the plateau's underside. Around the plateau they float at least {@link #EDGE_GAP} blocks off its edge and never
 * below its height, so no fall over the edge lands on one, up into the black fog; above the arena small ones float
 * above the boundary's ceiling. All of them are out of reach. Each column holds at most one rock, and each rock one
 * {@link #isCryingSpot spot} on its underside where a layout may show crying obsidian.
 */
final class LavaArenaDebris {
    /** Least distance of a rock around the plateau from its edge, the rock arch and the portal rock. */
    static final int EDGE_GAP = 6;
    /** How far beyond the plateau's edge rocks float at most; the footprint grows by this ring. */
    static final int REACH = 24;
    /** Rocks around the plateau keep their lowest block this high above the floor plane, their top at least this. */
    private static final int AROUND_BOTTOM = 2;
    private static final int AROUND_TOP = 5;
    /** Rocks around the plateau float up to this high above the ceiling plane, into the fog. */
    private static final int AROUND_HIGHEST = 20;
    /** Rocks above the arena float with their lowest block at least this high above the ceiling plane. */
    private static final int ABOVE_GAP = 2;
    private static final int ABOVE_SPAN = 12;
    /** One rock around the plateau per this many blocks of its edge; one above it per this much area (test values). */
    private static final int EDGE_PER_ROCK = 12;
    private static final int AREA_PER_ROCK_ABOVE = 1500;
    /** Free columns kept between two rocks. */
    private static final int GAP = 2;
    private static final int ATTEMPTS = 30;

    private final LavaArenaLayout layout;
    private final int width;
    private final SplittableRandom random;
    private final float[][] plateauDistance;
    /** Per column, the y of the rock's lowest and highest block; top 0 for none. */
    private final short[][] bottom;
    private final short[][] top;
    /** Per column, whether its rock's crying spot lies at the column's lowest block. */
    private final boolean[][] crying;

    LavaArenaDebris(LavaArenaLayout layout, long seed) {
        this.layout = layout;
        width = layout.width();
        random = new SplittableRandom(seed ^ 0x5851f42d4c957f2dL);
        bottom = new short[width][width];
        top = new short[width][width];
        crying = new boolean[width][width];
        ArenaShape shape = layout.shape();
        boolean[][] solid = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                solid[x][z] = layout.contains(x, z) && !layout.isVoidColumn(x, z);
            }
        }
        plateauDistance = LavaArenaLayout.distanceToNearest(solid, true);
        int area = shape.area();
        int around = Math.max(6, (int) (2 * Math.PI * Math.sqrt(area / Math.PI)) / EDGE_PER_ROCK);
        int above = Math.max(3, area / AREA_PER_ROCK_ABOVE);
        place(around, false);
        place(above, true);
    }

    private void place(int count, boolean aboveArena) {
        int placed = 0;
        for (int attempt = 0; attempt < count * ATTEMPTS && placed < count; attempt++) {
            placed += rock(aboveArena) ? 1 : 0;
        }
    }

    /** Places one rock at a random spot; returns whether it fits. */
    private boolean rock(boolean aboveArena) {
        int cx = 1 + random.nextInt(width - 2);
        int cz = 1 + random.nextInt(width - 2);
        double radius = aboveArena ? 1 + random.nextDouble() * 1.5 : 1 + random.nextDouble() * 3;
        int reach = (int) Math.ceil(radius * 1.3);
        int depth = (int) Math.round(radius * (1.2 + random.nextDouble()));
        int surface;
        if (aboveArena) {
            surface = ArenaBoundary.CEILING + ABOVE_GAP + depth + random.nextInt(ABOVE_SPAN);
        } else {
            int lowest = LavaArenaLayout.FLOOR + Math.max(AROUND_TOP, AROUND_BOTTOM + depth);
            surface = lowest + random.nextInt(ArenaBoundary.CEILING + AROUND_HIGHEST - lowest + 1);
        }
        double phase = random.nextDouble() * 2 * Math.PI;
        short[][] cellBottom = new short[2 * reach + 1][2 * reach + 1];
        short[][] cellTop = new short[2 * reach + 1][2 * reach + 1];
        boolean any = false;
        // The crying spot's column is drawn by hash, not from the shared random, so the rocks' placement stays as it was.
        long spotRoll = Long.MAX_VALUE;
        int spotX = 0;
        int spotZ = 0;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double outline = radius * (1 + 0.25 * StrictMath.cos(2 * StrictMath.atan2(dz, dx) + phase));
                double q = StrictMath.hypot(dx, dz) / outline;
                if (q > 1) {
                    continue;
                }
                int x = cx + dx;
                int z = cz + dz;
                if (!fits(x, z, aboveArena)) {
                    return false;
                }
                int cellUp = surface + (int) (layout.hash(x, z, 97) % 2);
                int cellDown = surface - (int) Math.round(depth * StrictMath.pow(1 - q, 0.8));
                if (aboveArena && layout.groundAt(x, z) + 2 >= cellDown) {
                    return false;
                }
                cellTop[dx + reach][dz + reach] = (short) cellUp;
                cellBottom[dx + reach][dz + reach] = (short) cellDown;
                any = true;
                long roll = layout.hash(x, z, 98);
                if (roll < spotRoll) {
                    spotRoll = roll;
                    spotX = x;
                    spotZ = z;
                }
            }
        }
        if (!any) {
            return false;
        }
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (cellTop[dx + reach][dz + reach] != 0) {
                    top[cx + dx][cz + dz] = cellTop[dx + reach][dz + reach];
                    bottom[cx + dx][cz + dz] = cellBottom[dx + reach][dz + reach];
                }
            }
        }
        crying[spotX][spotZ] = true;
        return true;
    }

    /**
     * Returns whether a rock may take a column: above the plateau away from the portal rock, or in the void around it
     * between {@link #EDGE_GAP} and {@link #REACH} blocks off its edge; free of other rocks by {@link #GAP}.
     */
    private boolean fits(int x, int z, boolean aboveArena) {
        if (x < 1 || z < 1 || x >= width - 1 || z >= width - 1) {
            return false;
        }
        ArenaShape shape = layout.shape();
        if (aboveArena ? !shape.contains(x, z) || layout.isVoidColumn(x, z) || shape.isInBulge(x, z)
                : plateauDistance[x][z] < EDGE_GAP || plateauDistance[x][z] > REACH) {
            return false;
        }
        for (int dx = -GAP; dx <= GAP; dx++) {
            for (int dz = -GAP; dz <= GAP; dz++) {
                int nx = x + dx;
                int nz = z + dz;
                if (nx >= 0 && nz >= 0 && nx < width && nz < width && top[nx][nz] != 0) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Returns whether a column holds a rock. */
    boolean isColumn(int x, int z) {
        return top[x][z] != 0;
    }

    /**
     * Returns whether a block is its rock's crying spot: the lowest block of one column, seen from below and the side,
     * so every rock can show some crying obsidian however its veins fall.
     */
    boolean isCryingSpot(int x, int y, int z) {
        return crying[x][z] && y == bottom[x][z];
    }

    /** Returns whether a block belongs to a rock. */
    boolean isRock(int x, int y, int z) {
        return top[x][z] != 0 && y >= bottom[x][z] && y <= top[x][z];
    }
}
