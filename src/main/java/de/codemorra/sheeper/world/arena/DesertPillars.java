package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.BiPredicate;

/**
 * What stands on the desert's sand in its data stage: sandstone pillars where other layouts grow trees, acacias and
 * green ground only at the oases' water, and cacti on the open sand.
 * <p>
 * The pillars are one block wide, never wider than a tree's trunk: intact ones of cut sandstone under a chiseled
 * capital, broken ones a stump with their capital fallen onto their patch. None is lower than {@link #STUMP_MIN}.
 * Each stands on an irregular patch of sandstone in the ground, the area that a strike into the pillar will hurt, so
 * they keep apart and away from the water. The oases' green lies within a few columns of the lake and rivers; acacias grow only on it, with a leaning trunk under a flat
 * crown, which keeps {@link #HEAD_ROOM} blocks free above every column it covers. Like trees, nothing stands on the
 * clearing, around the portal ruin, on or beside a bridge or near the quicksand. Cacti stand alone on level sand,
 * away from everything else, so vanilla keeps them standing.
 * <p>
 * Above the void the same stands are mixed: each spot holds a pillar or a tree, half of them each, anywhere on the open
 * ground away from the edge, without green ground or cacti. The trees there have the round crown of an oak or a birch
 * on a straight trunk of the first or second wood. The template gives them their materials.
 */
final class DesertPillars {
    /**
     * A pillar, for the strikes that will hit it.
     *
     * @param ground the y of its column's ground
     * @param top the y of its highest block
     * @param broken whether it is a stump whose capital lies on its patch
     */
    record Pillar(int x, int z, int ground, int top, boolean broken) {
    }

    /** The parts of a pillar at a block. */
    enum Part {
        NONE, SHAFT, CAPITAL
    }

    /** Where the stands grow: the desert's pillars with acacias at its oases, or the void's mix of both. */
    enum Kind {
        DESERT, VOID
    }

    /** Side of the cells that hold at most one pillar or acacia, and the share of cells that try to (test values). */
    private static final int CELL = 5;
    private static final int STAND_PERCENT = 40;
    /** Height of intact pillars and stumps above the ground, capital included; the share broken (test values). */
    private static final int PILLAR_MIN = 4;
    private static final int PILLAR_MAX = 7;
    private static final int STUMP_MIN = 3;
    private static final int STUMP_MAX = 4;
    private static final int BROKEN_PERCENT = 40;
    /** A pillar's sandstone patch reaches this far plus up to the wander, in columns (test values). */
    private static final double PATCH_RADIUS = 2;
    private static final double PATCH_WANDER = 1;
    /** Acacia trunks: their height, the straight part before they lean and how far they lean (test values). */
    private static final int ACACIA_MIN = 5;
    private static final int ACACIA_MAX = 6;
    private static final int STRAIGHT_MIN = 2;
    private static final int STRAIGHT_MAX = 3;
    private static final int LEAN_MAX = 2;
    /** The flat crown: leaf radius per layer from its top down, corners cut. */
    private static final int[] CROWN = { 1, 2 };
    /** Free blocks above the ground below the lowest leaves of every column. */
    static final int HEAD_ROOM = 2;
    /** The oases' green reaches this many columns from the water plus up to the wander (test values). */
    private static final double GREEN_REACH = 3;
    private static final double GREEN_WANDER = 2;
    /** Gaps in columns: from the clearing, the portal ruin and its way out, bridges and the quicksand. */
    private static final int CLEARING_GAP = 4;
    private static final int ENTRANCE_GAP = 8;
    private static final int BRIDGE_GAP = 3;
    private static final int SHORE_GAP = 4;
    /** Free columns between the reaches of two pillars or acacias. */
    private static final int STAND_GAP = 1;
    /** Cacti: share of eligible columns in thousandths, most blocks tall, and free columns around them (test values). */
    private static final int CACTUS_PER_MILLE = 6;
    private static final int CACTUS_MAX = 3;
    private static final int CACTUS_GAP = 2;
    /** Above the void, stands keep this many columns inside the rim (test value). */
    private static final int EDGE_GAP = 4;
    /** The void's trees: trunk heights of the oak and the taller birch form (test values). */
    private static final int OAK_MIN_TRUNK = 5;
    private static final int OAK_MAX_TRUNK = 7;
    private static final int BIRCH_MIN_TRUNK = 6;
    private static final int BIRCH_MAX_TRUNK = 8;
    /** Leaf radius per layer of a round crown, from its top downwards, like the island's oaks and birches. */
    private static final int[] ROUND_CROWN = { 1, 1, 2, 2 };

    private final LavaArenaLayout layout;
    private final int width;
    private final List<Pillar> pillars = new ArrayList<>();
    /** Centers and reaches of the pillars and acacias placed so far, for the gaps between them. */
    private final List<double[]> stands = new ArrayList<>();
    private final boolean[][] green;
    private final boolean[][] patch;
    /** Per column, the y of a pillar's highest block; 0 without one. */
    private final short[][] pillarTop;
    /** Per column, whether a broken pillar's fallen capital lies on it. */
    private final boolean[][] fallen;
    /** Per column, the lowest and highest y of an acacia's log; 0 without one. */
    private final short[][] logBottom;
    private final short[][] logTop;
    /** Per column, whether an acacia's log is of the second wood. */
    private final boolean[][] secondWood;
    /** Per column, the lowest and highest y of acacia leaves; 0 without them. */
    private final short[][] leafBottom;
    private final short[][] leafTop;
    private final byte[][] cactus;

    /**
     * Places the desert's stands.
     *
     * @param layout the finished layout
     * @param isClearing whether a column belongs to the clearing around the stone circle
     * @param isRuin whether a column belongs to the portal ruin or a remnant
     */
    DesertPillars(LavaArenaLayout layout, BiPredicate<Integer, Integer> isClearing,
            BiPredicate<Integer, Integer> isRuin, long seed) {
        this(layout, isClearing, isRuin, seed, Kind.DESERT);
    }

    /**
     * @param layout the finished layout
     * @param isClearing whether a column belongs to the clearing around the stone circle
     * @param isRuin whether a column belongs to the portal ruin or a remnant
     * @param kind whether the stands grow as in the desert or as above the void
     */
    DesertPillars(LavaArenaLayout layout, BiPredicate<Integer, Integer> isClearing,
            BiPredicate<Integer, Integer> isRuin, long seed, Kind kind) {
        this.layout = layout;
        width = layout.width();
        green = new boolean[width][width];
        patch = new boolean[width][width];
        pillarTop = new short[width][width];
        fallen = new boolean[width][width];
        logBottom = new short[width][width];
        logTop = new short[width][width];
        secondWood = new boolean[width][width];
        leafBottom = new short[width][width];
        leafTop = new short[width][width];
        cactus = new byte[width][width];
        ValleyWater water = layout.valleyWater();
        boolean[][] wet = new boolean[width][width];
        boolean[][] clearing = new boolean[width][width];
        boolean[][] entrance = new boolean[width][width];
        boolean[][] bridge = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                wet[x][z] = water.isWater(x, z);
                clearing[x][z] = isClearing.test(x, z);
                entrance[x][z] = layout.entranceAt(x, z) != LavaArenaEntrance.OPEN || isRuin.test(x, z);
                bridge[x][z] = water.isDeck(x, z);
            }
        }
        float[][] toWater = LavaArenaLayout.distanceToNearest(wet, true);
        float[][] toClearing = LavaArenaLayout.distanceToNearest(clearing, true);
        float[][] toEntrance = LavaArenaLayout.distanceToNearest(entrance, true);
        float[][] toBridge = LavaArenaLayout.distanceToNearest(bridge, true);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                green[x][z] = kind == Kind.DESERT && isOpenGround(x, z) && !clearing[x][z]
                        && toWater[x][z] <= GREEN_REACH + GREEN_WANDER * layout.noise(49, x / 5.0, z / 5.0);
            }
        }
        SplittableRandom random = new SplittableRandom(seed ^ 0x2b7e151628aed2a6L);
        for (int cellX = 0; cellX * CELL < width; cellX++) {
            for (int cellZ = 0; cellZ * CELL < width; cellZ++) {
                int x = cellX * CELL + random.nextInt(CELL);
                int z = cellZ * CELL + random.nextInt(CELL);
                boolean wanted = random.nextInt(100) < STAND_PERCENT;
                long shape = random.nextLong();
                if (!wanted || x >= width || z >= width || !isOpenGround(x, z) || toClearing[x][z] < CLEARING_GAP
                        || toEntrance[x][z] < ENTRANCE_GAP || toBridge[x][z] < BRIDGE_GAP
                        || (kind == Kind.VOID ? layout.shape().distanceToRim(x, z) < EDGE_GAP
                                : layout.seaDistance(x, z) < SHORE_GAP)) {
                    continue;
                }
                if (kind == Kind.VOID) {
                    // Half pillars, half trees, drawn from bits the shapes leave unused.
                    if ((shape >>> 40 & 1) == 0) {
                        addRoundTree(x, z, shape);
                    } else {
                        addPillar(x, z, shape, toClearing);
                    }
                } else if (green[x][z]) {
                    addAcacia(x, z, shape);
                } else if (toWater[x][z] > GREEN_REACH + GREEN_WANDER + PATCH_RADIUS + PATCH_WANDER + 1) {
                    addPillar(x, z, shape, toClearing);
                }
            }
        }
        if (kind == Kind.DESERT) {
            placeCacti(toWater, toClearing, toEntrance, toBridge);
        }
    }

    /** Returns whether a column is open ground of the desert: no water, quicksand, bridge or ruin. */
    private boolean isOpenGround(int x, int z) {
        return layout.shape().contains(x, z) && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN
                && !layout.isLava(x, z) && !layout.isCaveHill(x, z) && !layout.valleyWater().isDeck(x, z);
    }

    /** Returns whether a stand of this reach at a column keeps its gap to every other. */
    private boolean crowded(int x, int z, double reach) {
        for (double[] other : stands) {
            if (StrictMath.hypot(x - other[0], z - other[1]) < reach + other[2] + STAND_GAP + 1) {
                return true;
            }
        }
        return false;
    }

    private void addPillar(int x, int z, long shape, float[][] toClearing) {
        double reach = PATCH_RADIUS + PATCH_WANDER;
        if (crowded(x, z, reach) || toClearing[x][z] < CLEARING_GAP + reach) {
            return;
        }
        int ground = layout.groundAt(x, z);
        boolean broken = Math.floorMod(shape, 100) < BROKEN_PERCENT;
        int height = broken ? STUMP_MIN + (int) Math.floorMod(shape >> 8, STUMP_MAX - STUMP_MIN + 1)
                : PILLAR_MIN + (int) Math.floorMod(shape >> 8, PILLAR_MAX - PILLAR_MIN + 1);
        stands.add(new double[] { x, z, reach });
        pillarTop[x][z] = (short) (ground + height);
        pillars.add(new Pillar(x, z, ground, ground + height, broken));
        int span = (int) Math.ceil(reach);
        List<int[]> level = new ArrayList<>();
        for (int dx = -span; dx <= span; dx++) {
            for (int dz = -span; dz <= span; dz++) {
                int px = x + dx;
                int pz = z + dz;
                double edge = PATCH_RADIUS + PATCH_WANDER * layout.noise(50, px / 2.0, pz / 2.0);
                if (StrictMath.hypot(dx, dz) <= edge && isOpenGround(px, pz) && !green[px][pz]) {
                    patch[px][pz] = true;
                    if ((dx != 0 || dz != 0) && layout.groundAt(px, pz) == ground) {
                        level.add(new int[] { px, pz });
                    }
                }
            }
        }
        // A broken pillar's capital lies on a level column of its patch, never on the shaft's.
        if (broken && !level.isEmpty()) {
            int[] spot = level.get((int) Math.floorMod(shape >> 16, level.size()));
            fallen[spot[0]][spot[1]] = true;
        }
    }

    /**
     * Grows an acacia with a straight trunk that leans one or two columns to a side before its flat crown, if its
     * crown keeps the head room and its gap to the others.
     */
    private void addAcacia(int x, int z, long shape) {
        int[][] directions = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 }, { 1, 1 }, { 1, -1 }, { -1, 1 }, { -1, -1 } };
        int[] lean = directions[(int) Math.floorMod(shape, directions.length)];
        int leanSteps = 1 + (int) Math.floorMod(shape >> 8, LEAN_MAX);
        int straight = STRAIGHT_MIN + (int) Math.floorMod(shape >> 16, STRAIGHT_MAX - STRAIGHT_MIN + 1);
        int ground = layout.groundAt(x, z);
        int top = ground + ACACIA_MIN + (int) Math.floorMod(shape >> 24, ACACIA_MAX - ACACIA_MIN + 1);
        int crownX = x + lean[0] * leanSteps;
        int crownZ = z + lean[1] * leanSteps;
        double reach = CROWN[CROWN.length - 1] + leanSteps;
        if (crowded(x, z, reach)) {
            return;
        }
        int radius = CROWN[CROWN.length - 1];
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int cx = crownX + dx;
                int cz = crownZ + dz;
                // The crown's lowest leaves lie at the trunk's top.
                if (cx < 0 || cz < 0 || cx >= width || cz >= width || !layout.shape().contains(cx, cz)
                        || layout.isVoidColumn(cx, cz)
                        || layout.entranceAt(cx, cz) != LavaArenaEntrance.OPEN || layout.isCaveHill(cx, cz)
                        || layout.groundAt(cx, cz) + HEAD_ROOM >= top) {
                    return;
                }
            }
        }
        stands.add(new double[] { x, z, reach });
        boolean second = (shape >>> 41 & 1) == 1;
        // The trunk: straight up, then one column aside per block while it leans, then straight to the crown.
        int cx = x;
        int cz = z;
        for (int y = ground + 1; y <= top; y++) {
            int risen = y - ground;
            if (risen > straight && risen <= straight + leanSteps) {
                cx += lean[0];
                cz += lean[1];
            }
            logBottom[cx][cz] = logBottom[cx][cz] == 0 ? (short) y : logBottom[cx][cz];
            logTop[cx][cz] = (short) y;
            secondWood[cx][cz] = second;
        }
        for (int layer = 0; layer < CROWN.length; layer++) {
            int y = top + 1 - layer;
            int r = CROWN[layer];
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) == r && Math.abs(dz) == r) {
                        continue;
                    }
                    int lx = crownX + dx;
                    int lz = crownZ + dz;
                    leafBottom[lx][lz] = leafBottom[lx][lz] == 0 ? (short) y : (short) Math.min(leafBottom[lx][lz], y);
                    leafTop[lx][lz] = (short) Math.max(leafTop[lx][lz], y);
                }
            }
        }
    }

    /**
     * Grows a tree with the round crown of an oak or a birch on a straight trunk, if its crown keeps the head room, stays
     * off the void and keeps its gap to the others: two layers of one block per side over two of two blocks, corners
     * cut, the wider ones hanging around the trunk's upper blocks.
     */
    private void addRoundTree(int x, int z, long shape) {
        boolean birch = (shape >>> 42 & 1) == 1;
        int least = birch ? BIRCH_MIN_TRUNK : OAK_MIN_TRUNK;
        int most = birch ? BIRCH_MAX_TRUNK : OAK_MAX_TRUNK;
        int ground = layout.groundAt(x, z);
        int top = ground + least + (int) Math.floorMod(shape >> 24, most - least + 1) + 1;
        int lowest = top - ROUND_CROWN.length + 1;
        int radius = ROUND_CROWN[ROUND_CROWN.length - 1];
        if (crowded(x, z, radius)) {
            return;
        }
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int cx = x + dx;
                int cz = z + dz;
                if (cx < 0 || cz < 0 || cx >= width || cz >= width || !layout.shape().contains(cx, cz)
                        || layout.isVoidColumn(cx, cz) || layout.entranceAt(cx, cz) != LavaArenaEntrance.OPEN
                        || layout.isCaveHill(cx, cz) || layout.surfaceAt(cx, cz) + HEAD_ROOM >= lowest) {
                    return;
                }
            }
        }
        stands.add(new double[] { x, z, radius });
        boolean second = (shape >>> 41 & 1) == 1;
        logBottom[x][z] = (short) (ground + 1);
        logTop[x][z] = (short) (top - 1);
        secondWood[x][z] = second;
        for (int layer = 0; layer < ROUND_CROWN.length; layer++) {
            int y = top - layer;
            int r = ROUND_CROWN[layer];
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) == r && Math.abs(dz) == r) {
                        continue;
                    }
                    int lx = x + dx;
                    int lz = z + dz;
                    leafBottom[lx][lz] = leafBottom[lx][lz] == 0 ? (short) y : (short) Math.min(leafBottom[lx][lz], y);
                    leafTop[lx][lz] = (short) Math.max(leafTop[lx][lz], y);
                }
            }
        }
    }

    /**
     * Places single cacti on level sand away from the water, the clearing, the ruin, bridges, the quicksand and every
     * pillar and acacia, with no block beside them, so they stand and nothing walks into them unseen.
     */
    private void placeCacti(float[][] toWater, float[][] toClearing, float[][] toEntrance, float[][] toBridge) {
        boolean[][] taken = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                taken[x][z] = patch[x][z] || green[x][z] || logTop[x][z] != 0 || leafTop[x][z] != 0
                        || pillarTop[x][z] != 0 || fallen[x][z];
            }
        }
        float[][] toTaken = LavaArenaLayout.distanceToNearest(taken, true);
        for (int x = 1; x < width - 1; x++) {
            for (int z = 1; z < width - 1; z++) {
                if (Math.floorMod(layout.hash(x, z, 51), 1000) >= CACTUS_PER_MILLE || !isOpenGround(x, z)
                        || green[x][z] || toTaken[x][z] <= CACTUS_GAP || toWater[x][z] <= GREEN_REACH + GREEN_WANDER
                        || toClearing[x][z] < CLEARING_GAP || toEntrance[x][z] < ENTRANCE_GAP
                        || toBridge[x][z] < BRIDGE_GAP || layout.seaDistance(x, z) < SHORE_GAP
                        || !levelAround(x, z) || nearCactus(x, z)) {
                    continue;
                }
                cactus[x][z] = (byte) (1 + Math.floorMod(layout.hash(x, z, 52), CACTUS_MAX));
            }
        }
    }

    /** Returns whether all neighbors of a column, diagonal ones too, are open ground of its height. */
    private boolean levelAround(int x, int z) {
        int ground = layout.groundAt(x, z);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!isOpenGround(x + dx, z + dz) || layout.groundAt(x + dx, z + dz) != ground) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean nearCactus(int x, int z) {
        for (int dx = -CACTUS_GAP; dx <= CACTUS_GAP; dx++) {
            for (int dz = -CACTUS_GAP; dz <= CACTUS_GAP; dz++) {
                int nx = x + dx;
                int nz = z + dz;
                if (nx >= 0 && nz >= 0 && nx < width && nz < width && cactus[nx][nz] != 0) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Returns the pillars, for the strikes that will hit them and their patches. */
    List<Pillar> pillars() {
        return Collections.unmodifiableList(pillars);
    }

    /** Returns whether a column lies on the oases' green near the water. */
    boolean isGreen(int x, int z) {
        return green[x][z];
    }

    /** Returns whether a column's ground is part of a pillar's sandstone patch. */
    boolean isPatch(int x, int z) {
        return patch[x][z];
    }

    /** Returns the part of a pillar at a block above its column's ground. */
    Part pillarAt(int x, int y, int z) {
        int top = pillarTop[x][z];
        if (top == 0 || y > top) {
            return Part.NONE;
        }
        return y == top && !isBroken(x, z) ? Part.CAPITAL : Part.SHAFT;
    }

    private boolean isBroken(int x, int z) {
        for (Pillar pillar : pillars) {
            if (pillar.x() == x && pillar.z() == z) {
                return pillar.broken();
            }
        }
        return false;
    }

    /** Returns whether a broken pillar's fallen capital lies on a column's ground. */
    boolean isFallenCapital(int x, int z) {
        return fallen[x][z];
    }

    /** Returns whether a block holds a tree's log: an acacia's, or above the void a round tree's. */
    boolean isLog(int x, int y, int z) {
        return logTop[x][z] != 0 && y >= logBottom[x][z] && y <= logTop[x][z];
    }

    /** Returns whether a column's log is of the second wood; above the void half the trunks are. */
    boolean isSecondWood(int x, int z) {
        return secondWood[x][z];
    }

    /** Returns whether a block holds a tree's leaves. */
    boolean isLeaves(int x, int y, int z) {
        return leafTop[x][z] != 0 && y >= leafBottom[x][z] && y <= leafTop[x][z] && !isLog(x, y, z);
    }

    /** Returns how many blocks tall the cactus on a column is; 0 without one. */
    int cactusHeight(int x, int z) {
        return cactus[x][z];
    }
}
