package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.BiPredicate;

/**
 * The trees of a valley arena or an island in its data stage: single trees spread evenly over the floor and the
 * mountains' foot, leaving wide open ground to move and fight on. Spruces are shaped like vanilla spruces, a straight
 * trunk under a cone of leaves that grows in steps down to a widest layer of at least two blocks per side; the broadleaf
 * trees of an island, oaks and birches, carry a round crown like vanilla ones, two layers of one block per side over
 * two of two blocks, birches on a taller trunk; round trees carry the same crowns among fallen logs. In a valley
 * ringed by plateaus trees grow on the floor and on the plateaus, each crown on its trunk's side of the barrier.
 * The leaves of different trees never touch, so the forest can always be crossed, and the leaves keep
 * {@link #HEAD_ROOM} blocks free above the ground of every column they cover, so visitors walk under them. No tree
 * stands on the clearing, in the water, on or beside a bridge, around the portal cave or on its rock, on a waterfall's
 * way or on a floor stone. Among spruces a few fallen logs lie on the floor under the same rules, clear of trunks and
 * each other.
 */
final class ValleyForest {
    /** The kinds of trees a forest grows. */
    enum Kind {
        SPRUCE, BROADLEAF,
        /** Broadleaf crowns with the spruces' fallen logs among them. */
        ROUND
    }

    /** Side of the cells that hold at most one trunk each (test value). */
    private static final int CELL = 5;
    /** Share of cells that try to hold a tree, in percent (test value). */
    private static final int TREE_PERCENT = 40;
    /** Free blocks between the widest leaves of two trees. */
    private static final int LEAF_GAP = 1;
    /** Free blocks above the ground below the lowest leaves of every column. */
    static final int HEAD_ROOM = 2;
    private static final int MIN_HEIGHT = 7;
    private static final int MAX_HEIGHT = 13;
    /** Widest leaf radius of every tree; trees from {@link #WIDE_FROM} blocks on reach {@link #MAX_RADIUS}. */
    private static final int MIN_RADIUS = 2;
    private static final int MAX_RADIUS = 3;
    private static final int WIDE_FROM = 10;
    /** Trunks keep this many blocks from the clearing, so no leaves reach over it. */
    private static final int CLEARING_GAP = MAX_RADIUS + 1;
    /** Trunks keep this many blocks from the entrance, its path and torches. */
    private static final int ENTRANCE_GAP = 8;
    /** Trunks keep this many blocks from bridges and their steps. */
    private static final int BRIDGE_GAP = 3;
    /** Side of the cells that hold at most one fallen log each, and the share of cells with one (test values). */
    private static final int LOG_CELL = 20;
    private static final int LOG_PERCENT = 35;
    private static final int LOG_MIN_LENGTH = 3;
    private static final int LOG_MAX_LENGTH = 5;
    /** Fewest free blocks between a fallen log and a trunk or another log. */
    static final int LOG_GAP = 2;
    /** Trunk heights of oaks and birches, in blocks (test values). */
    private static final int OAK_MIN_TRUNK = 5;
    private static final int OAK_MAX_TRUNK = 7;
    private static final int BIRCH_MIN_TRUNK = 6;
    private static final int BIRCH_MAX_TRUNK = 8;
    /** Share of broadleaf trees that are birches, in percent (test value). */
    private static final int BIRCH_PERCENT = 40;
    /** Leaf radius per layer of a broadleaf crown, from its top downwards. */
    private static final byte[] CROWN = { 1, 1, 2, 2 };
    /** Most trees whose leaves reach one column. */
    private static final int MAX_PER_COLUMN = 8;

    /**
     * One spruce.
     *
     * @param top the y of its tip, one leaf above the trunk
     * @param leafBottom the y of its lowest leaves, before the head room of the columns below them
     * @param radii the leaf radius per layer, from the tip downwards
     */
    private record Tree(int x, int z, int top, int leafBottom, int widest, byte[] radii, boolean birch) {
        int radiusAt(int y) {
            return y < leafBottom || y > top ? -1 : radii[top - y];
        }
    }

    private final LavaArenaLayout layout;
    private final int width;
    private final List<Tree> trees = new ArrayList<>();
    /** Per column, the y of the highest log of its trunk; 0 without one. */
    private final short[][] trunkTop;
    /** Per column, the fallen log lying on it: 0 without one, {@link #ALONG_X} or {@link #ALONG_Z}. */
    private final byte[][] log;
    private static final byte ALONG_X = 1;
    private static final byte ALONG_Z = 2;
    /** Per column, the trees whose leaves may reach it. */
    private final int[][][] reaching;
    private final byte[][] reachingCount;

    /**
     * @param layout the finished layout
     * @param floor whether a column's top block is soil that a tree grows on, as the element's materials decide
     * @param isClearing whether a column belongs to the clearing
     */
    ValleyForest(LavaArenaLayout layout, BiPredicate<Integer, Integer> floor, BiPredicate<Integer, Integer> isClearing,
            long seed) {
        this(layout, floor, isClearing, seed, Kind.SPRUCE);
    }

    /**
     * @param layout the finished layout
     * @param floor whether a column's top block is soil that a tree grows on, as the element's materials decide
     * @param isClearing whether a column belongs to the clearing
     * @param kind the trees to grow; oaks and birches alone leave no fallen logs
     */
    ValleyForest(LavaArenaLayout layout, BiPredicate<Integer, Integer> floor, BiPredicate<Integer, Integer> isClearing,
            long seed, Kind kind) {
        this.layout = layout;
        width = layout.width();
        trunkTop = new short[width][width];
        log = new byte[width][width];
        reaching = new int[width][width][];
        reachingCount = new byte[width][width];
        ValleyWater water = layout.valleyWater();
        boolean[][] clearing = new boolean[width][width];
        boolean[][] entrance = new boolean[width][width];
        boolean[][] bridge = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                clearing[x][z] = isClearing.test(x, z);
                entrance[x][z] = layout.entranceAt(x, z) != LavaArenaEntrance.OPEN;
                bridge[x][z] = water.isDeck(x, z);
            }
        }
        float[][] toClearing = LavaArenaLayout.distanceToNearest(clearing, true);
        float[][] toEntrance = LavaArenaLayout.distanceToNearest(entrance, true);
        float[][] toBridge = LavaArenaLayout.distanceToNearest(bridge, true);
        SplittableRandom random = new SplittableRandom(seed ^ 0x6c8e9cf570932bd5L);
        for (int cellX = 0; cellX * CELL < width; cellX++) {
            for (int cellZ = 0; cellZ * CELL < width; cellZ++) {
                int x = cellX * CELL + random.nextInt(CELL);
                int z = cellZ * CELL + random.nextInt(CELL);
                boolean wanted = random.nextInt(100) < TREE_PERCENT;
                int height = MIN_HEIGHT + random.nextInt(MAX_HEIGHT - MIN_HEIGHT + 1);
                int bare = HEAD_ROOM + 1 + random.nextInt(2);
                long shape = random.nextLong();
                boolean birch = kind != Kind.SPRUCE && Math.floorMod(shape >> 8, 100) < BIRCH_PERCENT;
                int widest = kind != Kind.SPRUCE ? CROWN[CROWN.length - 1]
                        : height >= WIDE_FROM ? MAX_RADIUS : MIN_RADIUS;
                if (wanted && x < width && z < width && mayGrow(x, z, floor, water, toClearing, toEntrance, toBridge)
                        && !crowded(x, z, widest) && crownStaysOnItsSide(x, z, widest)) {
                    if (kind != Kind.SPRUCE) {
                        int least = birch ? BIRCH_MIN_TRUNK : OAK_MIN_TRUNK;
                        int most = birch ? BIRCH_MAX_TRUNK : OAK_MAX_TRUNK;
                        addBroadleaf(x, z, least + (int) Math.floorMod(shape >> 16, most - least + 1), birch);
                    } else {
                        add(x, z, height, bare, widest, shape);
                    }
                }
            }
        }
        if (kind == Kind.BROADLEAF) {
            return;
        }
        // Logs draw from their own random, so they leave the trees as they are.
        SplittableRandom logRandom = new SplittableRandom(seed ^ 0x1f4a7c3e5b92d860L);
        for (int cellX = 0; cellX * LOG_CELL < width; cellX++) {
            for (int cellZ = 0; cellZ * LOG_CELL < width; cellZ++) {
                int x = cellX * LOG_CELL + logRandom.nextInt(LOG_CELL);
                int z = cellZ * LOG_CELL + logRandom.nextInt(LOG_CELL);
                boolean wanted = logRandom.nextInt(100) < LOG_PERCENT;
                int length = LOG_MIN_LENGTH + logRandom.nextInt(LOG_MAX_LENGTH - LOG_MIN_LENGTH + 1);
                boolean alongX = logRandom.nextBoolean();
                if (wanted && fitsLog(x, z, length, alongX, floor, water, toClearing, toEntrance, toBridge)) {
                    for (int i = 0; i < length; i++) {
                        log[alongX ? x + i : x][alongX ? z : z + i] = alongX ? ALONG_X : ALONG_Z;
                    }
                }
            }
        }
    }

    /**
     * Returns whether a fallen log fits: every column may hold a tree and lies at the same height, and the log keeps
     * {@link #LOG_GAP} free blocks to every trunk and log.
     */
    private boolean fitsLog(int x, int z, int length, boolean alongX, BiPredicate<Integer, Integer> floor,
            ValleyWater water, float[][] toClearing, float[][] toEntrance, float[][] toBridge) {
        for (int i = 0; i < length; i++) {
            int cx = alongX ? x + i : x;
            int cz = alongX ? z : z + i;
            if (cx >= width || cz >= width || layout.groundAt(cx, cz) != layout.groundAt(x, z)
                    || !mayGrow(cx, cz, floor, water, toClearing, toEntrance, toBridge)) {
                return false;
            }
            for (int dx = -LOG_GAP; dx <= LOG_GAP; dx++) {
                for (int dz = -LOG_GAP; dz <= LOG_GAP; dz++) {
                    int nx = cx + dx;
                    int nz = cz + dz;
                    if (nx >= 0 && nz >= 0 && nx < width && nz < width && (trunkTop[nx][nz] != 0 || log[nx][nz] != 0)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Returns whether a fallen log lies on a column. */
    boolean isLog(int x, int z) {
        return log[x][z] != 0;
    }

    /** Returns whether the fallen log on a column lies along the x axis; false along z or without one. */
    boolean isLogAlongX(int x, int z) {
        return log[x][z] == ALONG_X;
    }

    /** Returns the distance from a column to the nearest trunk whose leaves may reach it; -1 if no leaves reach it. */
    double trunkDistance(int x, int z) {
        double nearest = -1;
        for (int i = 0; i < reachingCount[x][z]; i++) {
            Tree tree = trees.get(reaching[x][z][i]);
            double distance = StrictMath.hypot(x - tree.x(), z - tree.z());
            nearest = nearest < 0 ? distance : Math.min(nearest, distance);
        }
        return nearest;
    }

    /** Returns whether a trunk stands in a column. */
    boolean isTrunk(int x, int z) {
        return trunkTop[x][z] != 0;
    }

    /** Returns the y of the highest log of a trunk column; 0 without a trunk. */
    int trunkTop(int x, int z) {
        return trunkTop[x][z];
    }

    /**
     * Returns the trunk column of the tree whose leaves a block holds, as {@code x * width + z}, or -1 without leaves.
     */
    int leavesTrunk(int x, int y, int z) {
        Tree tree = leavesTree(x, y, z);
        return tree == null ? -1 : tree.x() * width + tree.z();
    }

    /**
     * Returns whether a block holds leaves: inside a tree's crown, at least {@link #HEAD_ROOM} free blocks above the
     * walkable surface of its column, and off a waterfall.
     */
    boolean isLeaves(int x, int y, int z) {
        return leavesTree(x, y, z) != null;
    }

    /** Returns whether a block holds a birch's leaves. */
    boolean isBirchLeaves(int x, int y, int z) {
        Tree tree = leavesTree(x, y, z);
        return tree != null && tree.birch();
    }

    /** Returns whether a birch's trunk stands in a column. */
    boolean isBirchTrunk(int x, int z) {
        if (trunkTop[x][z] == 0) {
            return false;
        }
        for (int i = 0; i < reachingCount[x][z]; i++) {
            Tree tree = trees.get(reaching[x][z][i]);
            if (tree.x() == x && tree.z() == z) {
                return tree.birch();
            }
        }
        return false;
    }

    private Tree leavesTree(int x, int y, int z) {
        int count = reachingCount[x][z];
        if (count == 0 || y <= layout.surfaceAt(x, z) + HEAD_ROOM || layout.falls().isFall(x, z)) {
            return null;
        }
        for (int i = 0; i < count; i++) {
            Tree tree = trees.get(reaching[x][z][i]);
            int radius = tree.radiusAt(y);
            int dx = Math.abs(x - tree.x());
            int dz = Math.abs(z - tree.z());
            // Square layers with their corners cut, like vanilla trees.
            if (radius >= 0 && dx <= radius && dz <= radius && !(radius > 0 && dx == radius && dz == radius)) {
                return tree;
            }
        }
        return null;
    }

    private boolean mayGrow(int x, int z, BiPredicate<Integer, Integer> floor, ValleyWater water,
            float[][] toClearing, float[][] toEntrance, float[][] toBridge) {
        return layout.shape().contains(x, z) && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN
                && !layout.isLava(x, z) && !water.isDeck(x, z) && !layout.isCaveHill(x, z)
                && !layout.falls().isFall(x, z)
                && (layout.mountainDepth(x, z) < layout.footWidth(x, z) || layout.isRingReached(x, z)
                        || layout.isRingPlateau(x, z))
                && toClearing[x][z] >= CLEARING_GAP && toEntrance[x][z] >= ENTRANCE_GAP
                && toBridge[x][z] >= BRIDGE_GAP && floor.test(x, z);
    }

    /**
     * Returns whether a tree's crown stays on its trunk's side of a ring of plateaus' barrier: a tree on the floor
     * keeps all its leaves over the floor, a tree on a plateau keeps them off the floor, so they reach at most into
     * the barrier's plane. Always true without a ring.
     */
    private boolean crownStaysOnItsSide(int x, int z, int widest) {
        if (!layout.features().plateauRing()) {
            return true;
        }
        boolean onFloor = layout.isRingReached(x, z);
        for (int dx = -widest; dx <= widest; dx++) {
            for (int dz = -widest; dz <= widest; dz++) {
                if (layout.isRingReached(x + dx, z + dz) != onFloor) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Returns whether a tree with this widest radius would come closer to another tree's leaves than the gap. */
    private boolean crowded(int x, int z, int widest) {
        for (Tree tree : trees) {
            int reach = widest + tree.widest() + LEAF_GAP;
            if (Math.abs(tree.x() - x) <= reach && Math.abs(tree.z() - z) <= reach) {
                return true;
            }
        }
        return false;
    }

    /**
     * Adds a spruce unless its widest leaves would not fit: its leaf layers grow from the tip downwards by one block
     * each and fall back to one after the widest layer of each step, which widens by one per step up to the tree's
     * widest radius. The cone ends with a layer of that radius, which keeps the head room over every column it covers.
     *
     * @param bare the fewest blocks of trunk below the lowest leaves
     */
    private void add(int x, int z, int height, int bare, int widest, long shape) {
        int ground = layout.groundAt(x, z);
        int top = ground + height + 1;
        int lowest = ground + bare + 1;
        for (int dx = -widest; dx <= widest; dx++) {
            for (int dz = -widest; dz <= widest; dz++) {
                int cx = Math.max(0, Math.min(width - 1, x + dx));
                int cz = Math.max(0, Math.min(width - 1, z + dz));
                lowest = Math.max(lowest, layout.surfaceAt(cx, cz) + HEAD_ROOM + 1);
            }
        }
        if (top - lowest < 0) {
            return;
        }
        byte[] cone = new byte[top - lowest + 1];
        int radius = 0;
        int step = 1;
        int bottom = -1;
        // A tree may start its first step one layer later, so neighbors do not repeat each other.
        int offset = (int) (shape & 1);
        for (int depth = 0; depth < cone.length; depth++) {
            cone[depth] = (byte) (depth < 1 + offset ? 0 : radius);
            if (cone[depth] == widest) {
                bottom = depth;
            }
            if (depth >= 1 + offset) {
                radius++;
                if (radius > step) {
                    radius = 1;
                    step = Math.min(widest, step + 1);
                }
            }
        }
        if (bottom < 0) {
            return;
        }
        place(new Tree(x, z, top, top - bottom, widest, Arrays.copyOf(cone, bottom + 1), false));
    }

    /**
     * Adds an oak or a birch unless its crown would not keep the head room: the crown's two upper layers rise above the
     * trunk's top and its two wider layers hang around the trunk's upper blocks.
     *
     * @param trunk the trunk's height in blocks
     */
    private void addBroadleaf(int x, int z, int trunk, boolean birch) {
        int widest = CROWN[CROWN.length - 1];
        int top = layout.groundAt(x, z) + trunk + 1;
        int leafBottom = top - CROWN.length + 1;
        for (int dx = -widest; dx <= widest; dx++) {
            for (int dz = -widest; dz <= widest; dz++) {
                int cx = Math.max(0, Math.min(width - 1, x + dx));
                int cz = Math.max(0, Math.min(width - 1, z + dz));
                if (leafBottom <= layout.surfaceAt(cx, cz) + HEAD_ROOM) {
                    return;
                }
            }
        }
        place(new Tree(x, z, top, leafBottom, widest, CROWN, birch));
    }

    /** Records a tree: its trunk up to just below its top and the columns its leaves may reach. */
    private void place(Tree tree) {
        int x = tree.x();
        int z = tree.z();
        int widest = tree.widest();
        int index = trees.size();
        trees.add(tree);
        trunkTop[x][z] = (short) (tree.top() - 1);
        for (int dx = -widest; dx <= widest; dx++) {
            for (int dz = -widest; dz <= widest; dz++) {
                int cx = x + dx;
                int cz = z + dz;
                if (cx < 0 || cz < 0 || cx >= width || cz >= width || reachingCount[cx][cz] >= MAX_PER_COLUMN) {
                    continue;
                }
                if (reaching[cx][cz] == null) {
                    reaching[cx][cz] = new int[MAX_PER_COLUMN];
                }
                reaching[cx][cz][reachingCount[cx][cz]++] = index;
            }
        }
    }
}
