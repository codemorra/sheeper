package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.BiPredicate;

/**
 * The spruce forest of a valley arena in its data stage: single spruces spread evenly over the valley floor and the
 * mountains' foot, leaving wide open ground to move and fight on; the spruces are shaped like vanilla spruces, a
 * straight trunk under a cone of leaves that grows in steps down to a widest layer of at least two blocks per side.
 * The leaves of different trees never touch, so the forest can always be crossed, and the leaves keep
 * {@link #HEAD_ROOM} blocks free above the ground of every column they cover, so visitors walk under them. No tree
 * stands on the clearing, in the water, on or beside a bridge, around the portal cave or on its rock, on a waterfall's
 * way or on a floor stone.
 */
final class ValleyForest {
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
    /** Most trees whose leaves reach one column. */
    private static final int MAX_PER_COLUMN = 8;

    /**
     * One spruce.
     *
     * @param top the y of its tip, one leaf above the trunk
     * @param leafBottom the y of its lowest leaves, before the head room of the columns below them
     * @param radii the leaf radius per layer, from the tip downwards
     */
    private record Tree(int x, int z, int top, int leafBottom, int widest, byte[] radii) {
        int radiusAt(int y) {
            return y < leafBottom || y > top ? -1 : radii[top - y];
        }
    }

    private final LavaArenaLayout layout;
    private final int width;
    private final List<Tree> trees = new ArrayList<>();
    /** Per column, the y of the highest log of its trunk; 0 without one. */
    private final short[][] trunkTop;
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
        this.layout = layout;
        width = layout.width();
        trunkTop = new short[width][width];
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
                int widest = height >= WIDE_FROM ? MAX_RADIUS : MIN_RADIUS;
                if (wanted && x < width && z < width && mayGrow(x, z, floor, water, toClearing, toEntrance, toBridge)
                        && !crowded(x, z, widest)) {
                    add(x, z, height, bare, widest, shape);
                }
            }
        }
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
     * Returns whether a block holds leaves: inside a tree's cone, at least {@link #HEAD_ROOM} free blocks above the
     * walkable surface of its column, and off a waterfall.
     */
    boolean isLeaves(int x, int y, int z) {
        int count = reachingCount[x][z];
        if (count == 0 || y <= layout.surfaceAt(x, z) + HEAD_ROOM || layout.falls().isFall(x, z)) {
            return false;
        }
        for (int i = 0; i < count; i++) {
            Tree tree = trees.get(reaching[x][z][i]);
            int radius = tree.radiusAt(y);
            int dx = Math.abs(x - tree.x());
            int dz = Math.abs(z - tree.z());
            // Square layers with their corners cut, like a vanilla spruce.
            if (radius >= 0 && dx <= radius && dz <= radius && !(radius > 0 && dx == radius && dz == radius)) {
                return true;
            }
        }
        return false;
    }

    private boolean mayGrow(int x, int z, BiPredicate<Integer, Integer> floor, ValleyWater water,
            float[][] toClearing, float[][] toEntrance, float[][] toBridge) {
        return layout.shape().contains(x, z) && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN
                && !layout.isLava(x, z) && !water.isDeck(x, z) && !layout.isCaveHill(x, z)
                && !layout.falls().isFall(x, z) && layout.mountainDepth(x, z) < layout.footWidth(x, z)
                && toClearing[x][z] >= CLEARING_GAP && toEntrance[x][z] >= ENTRANCE_GAP
                && toBridge[x][z] >= BRIDGE_GAP && floor.test(x, z);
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
        byte[] radii = Arrays.copyOf(cone, bottom + 1);
        int index = trees.size();
        trees.add(new Tree(x, z, top, top - bottom, widest, radii));
        trunkTop[x][z] = (short) (top - 1);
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
