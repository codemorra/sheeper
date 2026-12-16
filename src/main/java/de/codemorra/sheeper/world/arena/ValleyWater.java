package de.codemorra.sheeper.world.arena;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

/**
 * The water of a valley arena in its data stage, in place of the lava forms: rivers that run through the valley and
 * at most one large lake. A river rises as a waterfall from the mountains or as a spring in the valley, meanders and
 * may loop, and ends in the valley, in the lake or at the mountains; further rivers may fork from it. The lake lies
 * preferably against the mountains, where it covers their foot so they rise straight from the water. Each stretch of
 * water lies on one of the floor's {@link ValleyTerraces levels}: the lake on the lowest level of its columns, a river
 * on the lowest level it has passed since its source, so it flows down where the floor falls and cuts into higher
 * floor. Where a river's level drops, it does so along a straight row across the river, whose water falls from the
 * higher level, its banks rising to that level beside it; a river that ends in other water takes that water's level
 * before its end, so the drop lies in the river rather than along the shore. Ground that the water cuts off and no
 * bridge reaches is flooded at the level that most of the water around it has. Wherever else higher water touches
 * lower water, the higher water's whole stretch sinks to the lower level, so water only ever falls along such rows
 * and never stands open beside lower water. Wooden bridges
 * lead across the rivers wherever ground would otherwise be cut off or the way around a river would be long, if both
 * banks offer open ground away from the rim and the water below lies on one level: a level deck of upper slabs one
 * block above the banks, with the water running on below it unchanged. On each bank a plank post
 * with a torch stands on either side of two stairs up to the deck; upside-down stairs edge the deck next to the banks,
 * and a fence runs from post to post. The bridges are old and worn: a stair, a slab, a stretch of fence or a torch
 * may be missing, each bridge differently, but the deck can always be crossed. The layout lays all water flush with
 * the floor; this class only decides where it lies.
 *
 * <p>On an island alone in the sea there are no mountains: rivers rise as springs or fork, and the lake lies inland.
 * Each island draws whether its rivers stay inland or some flow into the sea: across a beach the river's last stretch
 * lies at the sea's level, a little below the floor, and over a cliff it falls down to the sea in a notch close to the
 * edge. Inside this class the sea counts as water of a level below the lowest, {@link #SEA_LEVEL}, so cut-off ground,
 * bridges and the settling of levels treat it like the rest of the water; {@link #isWater} leaves it out.
 *
 * <p>On a plateau above the void there are no mountains either: the lake and the rivers lie inland, as the lava does in
 * the lava void, so no water falls over the edge. A valley ringed by plateaus keeps its water inland the same way, so
 * no water reaches the plateaus.
 */
final class ValleyWater {
    /** The block of a bridge column at its {@link #deck(int, int) deck}. */
    enum Part {
        /** Missing: the bridge is worn there. */
        NONE,
        /** A plank post on the bank, carrying the fence and maybe a torch. */
        POST,
        /** A stair on the bank, ascending towards the deck. */
        STEP,
        /** An upside-down stair edging the deck next to the bank, its back towards the bank. */
        EDGE,
        /** An upper slab of the deck. */
        SLAB
    }

    /** Chance in percent that one of the two stairs at a bridge's end is missing. */
    private static final int MISSING_STEP_CHANCE = 25;
    /** Chance in percent that a row of the deck lacks one slab. */
    private static final int MISSING_SLAB_CHANCE = 12;
    /** Chance in percent that a fence is missing, and that the gap goes on to the next one. */
    private static final int MISSING_FENCE_CHANCE = 12;
    private static final int WIDER_GAP_CHANCE = 40;
    /** Chance in percent that a post still carries its torch. */
    private static final int TORCH_CHANCE = 50;
    /** Water keeps this many blocks away from the portal cave, its path and the mountain around them. */
    private static final int ENTRANCE_GAP = 6;
    /** Water keeps this many blocks away from the clearing. */
    private static final int CLEARING_GAP = 5;
    /** Fewest water columns for which a lake may form. */
    private static final int MIN_LAKE = 300;
    /** The level of an island's sea, below the floor's lowest: its surface lies at the layout's lava level. */
    static final int SEA_LEVEL = -1;
    /** A river that ends in no other water. */
    private static final int NO_JOIN = Integer.MIN_VALUE;
    /** Chance in percent that an island's rivers may flow into the sea rather than all staying inland (test value). */
    private static final int SEA_RIVERS_CHANCE = 50;
    /** An island's lake keeps this many blocks inside the rim, away from the beach (test value). */
    private static final int ISLAND_LAKE_RIM = 4;
    /**
     * A lake's gaps to the clearing and an island's rim widen by up to this many blocks along its shore, so no gap
     * draws a long straight edge; a lake without room for that and its rounding keeps the plain gaps (test value).
     */
    private static final double LAKE_GAP_WANDER = 3;
    /** Radius of the disk that rounds a lake's corners off and drops its strays and thin necks (test value). */
    private static final int LAKE_ROUNDING = 3;
    /** Chance in percent that an arena with enough water has a lake. */
    private static final int LAKE_CHANCE = 65;
    /** Chance in percent that the lake lies against the mountains rather than freely in the valley. */
    private static final int RIM_LAKE_CHANCE = 75;
    /** Chance in percent that a new river rises as a waterfall from the mountains rather than as a spring. */
    private static final int FALL_CHANCE = 55;
    /** Chance in percent that a further river forks from an earlier one rather than rising on its own. */
    private static final int FORK_CHANCE = 60;
    /** Water and river sources keep at least this angle away from the entrance axis, in radians. */
    private static final double ENTRANCE_ANGLE = Math.toRadians(60);
    /**
     * A new river rises at least this many blocks away from the lake and other rivers, so rivers spread over the
     * valley; an island's sea does not count.
     */
    private static final int SOURCE_GAP = 25;
    /** A river rises at least this many blocks inside the rim, so it starts in the valley rather than at its edge. */
    private static final int SPRING_RIM = 12;
    /** Columns of sand that keep the desert's rivers and lake from its quicksand, at least, on every side. */
    private static final int QUICKSAND_GAP = 2;
    /** Fewest columns a river is started for. */
    private static final int MIN_RIVER = 40;
    /** Most attempts to start a river, as one may end early. */
    private static final int MAX_RIVERS = 8;
    /** Length of one step along a river's course, in blocks. */
    private static final double STEP = 0.5;
    /** A river ends at the mountains or in the lake only after this many blocks. */
    private static final double MIN_RIVER_LENGTH = 30;
    /** How far ahead a river looks for obstacles to steer around, in blocks. */
    private static final double LOOK_AHEAD = 6;
    /** A river that does not end at the mountains turns away from them within this many blocks of the rim. */
    private static final int RIM_KEEP = 14;
    /** The turns a river tries, in radians, to steer around an obstacle ahead. */
    private static final double[] TURNS = { 0.25, 0.5, 0.8, 1.2, 1.6 };
    /** Bridges keep about this many blocks apart. */
    private static final double BRIDGE_SPACING = 45;
    /** A bridge is laid where the way on foot between its ends would be more than this many blocks longer. */
    private static final int MAX_DETOUR = 40;
    /**
     * On an island, whose land is small, a bridge is laid only where the way on foot would be this many blocks longer:
     * around a very long lake or river, beside bridges to otherwise cut-off ground.
     */
    private static final int ISLAND_MAX_DETOUR = 120;
    /** Cut-off ground of at least this many columns gets a bridge; smaller pockets are flooded (test value). */
    static final int MIN_POCKET = 150;
    /** A bridge reaches at most this many columns from its middle to either bank. */
    private static final int MAX_BRIDGE_REACH = 12;
    /** How far a waterfall's way reaches over the foot from its river, and how far to each side it is blocked. */
    private static final int FALL_REACH = 12;
    private static final double FALL_HALF_WIDTH = 2.5;
    /** Dry columns that a bridge's bank needs beyond each end, on every lane. */
    private static final int BANK_ROOM = 3;
    /** A bridge's ends keep at least this many blocks from the rim. */
    private static final int RIM_ROOM = 6;
    /** A bridge's lanes across the river, relative to its middle: two walkable lanes between two railings. */
    private static final int FIRST_LANE = -1;
    private static final int LAST_LANE = 2;

    /** A river's course as points x, z and heading, and the level of its water at each point. */
    private record River(List<double[]> course, int[] levels) {
    }

    /** A bridge along the x or z axis, across the lanes, from one bank to the other. */
    private record Bridge(boolean alongX, int middleX, int middleZ, int from, int to) {
        int x(int along, int lane) {
            return alongX ? middleX + along : middleX + lane;
        }

        int z(int along, int lane) {
            return alongX ? middleZ + lane : middleZ + along;
        }
    }

    private final LavaArenaLayout layout;
    private final ValleyTerraces terraces;
    private final ArenaShape shape;
    private final int width;
    private final float[][] footWidth;
    private final float[][] entranceDistance;
    private final float[][] clearingDistance;
    /** Each column's distance to the desert's quicksand; null in other layouts. */
    private final float[][] quicksandDistance;
    private final boolean[][] water;
    private final boolean[][] lake;
    /** The level of each water column. */
    private final byte[][] level;
    /** Per water column in a river's drop row, the level its water falls from plus one; 0 elsewhere. */
    private final byte[][] fall;
    private final boolean[][] deck;
    /** The y of each bridge column's deck: one block above its water. */
    private final short[][] deckY;
    private final boolean[][] rail;
    private final Part[][] part;
    /** For a step: the x and z steps towards the deck; for an edge: towards its bank. */
    private final byte[][] facingX;
    private final byte[][] facingZ;
    private final boolean[][] torch;
    /** Foot columns that a waterfall will cut, which bridges cannot count on to lead around a river. */
    private final boolean[][] fallWay;
    /** Per water column, the river that laid it (from 1) and its step there; 0 for the lake. */
    private final int[][] owner;
    private final int[][] ownerStep;
    private final List<River> rivers = new ArrayList<>();
    private final List<int[]> bridgeMiddles = new ArrayList<>();
    private final List<Bridge> bridges = new ArrayList<>();
    private final List<double[]> fallAnchors = new ArrayList<>();
    /** An island's sea, which the layout lays around it; null in a valley. */
    private final boolean[][] sea;
    /** The rocks on an island's coast, the portal rock among them, which stay dry; null in a valley. */
    private final boolean[][] seaRock;
    /** Whether some of an island's rivers flow into the sea. */
    private boolean seaRivers;
    /**
     * Whether lakes and rivers keep inland: on an island or the void, which have no mountains around them, and in a
     * valley ringed by plateaus, which no water reaches.
     */
    private final boolean inland;
    private final SplittableRandom random;
    private final double entranceHeading;
    private double riverRadius;
    private double lakeX;
    private double lakeZ;
    private boolean hasLake;
    /** Water columns of the requested share that found no room beyond the tolerance; 0 if the share was met. */
    private int shortfall;

    /**
     * @param layout the layout, with its shape and entrance
     * @param terraces the floor's levels
     * @param clearing the clearing's columns, which stay dry like the plateau around the stone circle
     * @param entranceDistance each column's distance to the nearest entrance column
     * @param footWidth how far the foot slope reaches into the mountain at each column; lowered beside the lake, so
     *        the mountains rise straight from its water
     * @param waterPercent share of the interior outside the clearing that rivers and lake cover together, in percent
     * @param sea an island's sea around it, or null in a valley
     * @param seaRock the rocks on an island's coast, which stay dry, or null in a valley
     */
    ValleyWater(LavaArenaLayout layout, ValleyTerraces terraces, boolean[][] clearing, float[][] entranceDistance,
            float[][] footWidth, int waterPercent, long seed, boolean[][] sea, boolean[][] seaRock) {
        this.layout = layout;
        this.terraces = terraces;
        this.sea = sea;
        this.seaRock = seaRock;
        inland = sea != null || layout.isVoid() || layout.features().plateauRing();
        shape = layout.shape();
        width = shape.width();
        this.footWidth = footWidth;
        this.entranceDistance = entranceDistance;
        // Water keeps away from the plateau around the stone circle as from the clearing; the share counts on the
        // interior outside the clearing only.
        boolean[][] dry = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                dry[x][z] = clearing[x][z] || terraces.isPlateau(x, z);
            }
        }
        clearingDistance = LavaArenaLayout.distanceToNearest(dry, true);
        water = new boolean[width][width];
        lake = new boolean[width][width];
        level = new byte[width][width];
        fall = new byte[width][width];
        deck = new boolean[width][width];
        deckY = new short[width][width];
        rail = new boolean[width][width];
        part = new Part[width][width];
        facingX = new byte[width][width];
        facingZ = new byte[width][width];
        torch = new boolean[width][width];
        fallWay = new boolean[width][width];
        owner = new int[width][width];
        ownerStep = new int[width][width];
        random = new SplittableRandom(seed ^ 0x5d2c8e4b17a3f961L);
        entranceHeading = StrictMath.atan2(shape.outZ(), shape.outX());
        if (sea != null) {
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    if (sea[x][z]) {
                        water[x][z] = true;
                        level[x][z] = (byte) SEA_LEVEL;
                    }
                }
            }
        }
        quicksandDistance = sea != null && layout.hasQuicksand() ? LavaArenaLayout.distanceToNearest(sea, true) : null;
        int free = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (shape.contains(x, z) && shape.distanceToRim(x, z) >= 0 && !clearing[x][z]) {
                    free++;
                }
            }
        }
        int target = (int) Math.round(waterPercent / 100.0 * free);
        if (target <= 0) {
            return;
        }
        // A small share gives a narrow stream; larger arenas get wider rivers.
        int riverWidth = target < 250 ? 2 : shape.area() < 8000 ? 3 : shape.area() < 14000 ? 4 : 5;
        riverRadius = riverWidth / 2.0;
        seaRivers = sea != null && random.nextInt(100) < SEA_RIVERS_CHANCE && !layout.hasQuicksand();
        int lakeTarget = target >= MIN_LAKE && random.nextInt(100) < LAKE_CHANCE
                ? (int) (target * (0.45 + 0.25 * random.nextDouble()))
                : 0;
        int placed = lakeTarget > 0 ? placeLake(lakeTarget) : 0;
        placeRivers(target - placed);
        blockFalls();
        connect();
        // Before the further bridges, which would otherwise lead onto small cut-off pieces.
        floodPockets();
        widenCascades();
        settleLevels();
        spaceBridges();
        layDecks();
        int missing = target - countWater();
        // The lava forms' tolerance, so both elements keep their shares alike.
        shortfall = missing > Math.round(LavaArenaLimits.LAVA_PERCENT_TOLERANCE / 100.0 * free) ? missing : 0;
    }

    /**
     * Returns how many water columns of the requested share found no room beyond the tolerance of
     * {@link LavaArenaLimits#LAVA_PERCENT_TOLERANCE} percentage points; 0 if the share was met. Small arenas may hold
     * less water than a large share asks for.
     */
    int shortfall() {
        return shortfall;
    }

    /** Returns whether a column holds water: river or lake, also below a bridge; not an island's sea. */
    boolean isWater(int x, int z) {
        return water[x][z] && !isSea(x, z);
    }

    private boolean isSea(int x, int z) {
        return sea != null && sea[x][z];
    }

    /** Counts the water columns of rivers and the lake, without the sea. */
    private int countWater() {
        int count = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                count += isWater(x, z) ? 1 : 0;
            }
        }
        return count;
    }

    /** Returns whether a column belongs to the lake. */
    boolean isLake(int x, int z) {
        return lake[x][z];
    }

    /** Returns the y of a water column's surface: the floor of its level. */
    int surface(int x, int z) {
        return terraces.levelHeight(level[x][z]);
    }

    /**
     * Returns the y up to which water stands in or falls into a water column: its own surface, or the surface of
     * higher water beside it or of the level that a drop row falls from, where water cascades down into it.
     */
    int cascadeTop(int x, int z) {
        int top = surface(x, z);
        if (fall[x][z] > 0) {
            top = Math.max(top, terraces.levelHeight(fall[x][z] - 1));
        }
        for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
            int nx = x + step[0];
            int nz = z + step[1];
            if (nx >= 0 && nz >= 0 && nx < width && nz < width && water[nx][nz]) {
                top = Math.max(top, surface(nx, nz));
            }
        }
        return top;
    }

    /** Returns whether a column belongs to a bridge. */
    boolean isDeck(int x, int z) {
        return x >= 0 && z >= 0 && x < width && z < width && deck[x][z];
    }

    /**
     * Returns the y of a bridge column's blocks: one block above the water below the bridge; its upper slabs are
     * walked on one block above the banks.
     */
    int deck(int x, int z) {
        return deckY[x][z];
    }

    /** Returns the block of a bridge column at its deck; {@link Part#NONE} also off the bridges. */
    Part part(int x, int z) {
        return deck[x][z] ? part[x][z] : Part.NONE;
    }

    /** Returns the x step of the direction a step or edge stair faces. */
    int facingX(int x, int z) {
        return facingX[x][z];
    }

    /** Returns the z step of the direction a step or edge stair faces. */
    int facingZ(int x, int z) {
        return facingZ[x][z];
    }

    /** Returns whether a bridge post carries a torch on its fence. */
    boolean hasTorch(int x, int z) {
        return torch[x][z];
    }

    /** Returns whether a bridge column carries a railing. */
    boolean isRail(int x, int z) {
        return x >= 0 && z >= 0 && x < width && z < width && rail[x][z];
    }

    /**
     * Returns the waterfall anchors: x and z of the first water column of a river at the mountains, and the angle
     * around the arena's center along which its waterfall leads into the mountain.
     */
    List<double[]> fallAnchors() {
        return fallAnchors;
    }

    /** Returns whether water may lie at a column at all: in the open, away from the entrance and the clearing. */
    private boolean isOpen(int x, int z) {
        return shape.contains(x, z) && layout.entrance().kind(x, z) == LavaArenaEntrance.OPEN
                && entranceDistance[x][z] >= ENTRANCE_GAP && clearingDistance[x][z] >= CLEARING_GAP
                && (seaRock == null || !seaRock[x][z]);
    }

    /** Returns a random angle around the center that keeps away from the entrance axis. */
    private double awayFromEntrance() {
        while (true) {
            double angle = random.nextDouble() * 2 * Math.PI;
            if (Math.abs(wrap(angle - entranceHeading)) >= ENTRANCE_ANGLE) {
                return angle;
            }
        }
    }

    private static double wrap(double angle) {
        return StrictMath.atan2(StrictMath.sin(angle), StrictMath.cos(angle));
    }

    /**
     * Places the lake: an irregular blob, against the mountains or freely in the valley, sized to the target.
     *
     * @return the lake's columns
     */
    private int placeLake(int target) {
        boolean[][] best = null;
        int bestCount = 0;
        double bestX = 0;
        double bestZ = 0;
        for (int attempt = 0; attempt < 8 && bestCount < target * 0.9; attempt++) {
            // An island's lake lies inland, away from its beaches.
            boolean atRim = random.nextInt(100) < RIM_LAKE_CHANCE && !inland;
            double angle = awayFromEntrance();
            double rimRadius = shape.rimRadius(angle);
            double estimate = Math.sqrt(target / Math.PI);
            double distance = atRim ? rimRadius - 0.35 * estimate : rimRadius * (0.5 + 0.15 * random.nextDouble());
            double centerX = shape.center() + 0.5 + distance * StrictMath.cos(angle);
            double centerZ = shape.center() + 0.5 + distance * StrictMath.sin(angle);
            boolean[][] mask = largestComponent(rounded(sizedMask(centerX, centerZ, target, LAKE_GAP_WANDER)));
            int count = count(mask);
            if (count < MIN_LAKE / 2) {
                // Too little room for a rounded lake with ragged gaps, as in small arenas: a plain one rather than none.
                mask = largestComponent(sizedMask(centerX, centerZ, target, 0));
                count = count(mask);
            }
            if (count > bestCount) {
                best = mask;
                bestCount = count;
                bestX = centerX;
                bestZ = centerZ;
            }
        }
        if (best == null || bestCount < MIN_LAKE / 2) {
            return 0;
        }
        // The lake lies on the lowest level among its columns, so no shore lies below its water.
        int lakeLevel = ValleyTerraces.LEVELS - 1;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (best[x][z]) {
                    lakeLevel = Math.min(lakeLevel, terraces.floorLevel(x, z));
                }
            }
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (best[x][z]) {
                    lake[x][z] = true;
                    water[x][z] = true;
                    level[x][z] = (byte) lakeLevel;
                }
            }
        }
        hasLake = true;
        lakeX = bestX;
        lakeZ = bestZ;
        // The mountains rise straight from the lake: the foot beside it ends where the water does.
        float[][] toLake = LavaArenaLayout.distanceToNearest(lake, true);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (!lake[x][z] && shape.distanceToRim(x, z) < 0 && toLake[x][z] <= 2) {
                    footWidth[x][z] = Math.min(footWidth[x][z], layout.mountainDepth(x, z));
                }
            }
        }
        return bestCount;
    }

    /**
     * Returns the largest lake around a center whose columns stay within the target.
     *
     * @param wander how many blocks its gaps to the clearing and an island's rim widen by at most along its shore
     */
    private boolean[][] sizedMask(double centerX, double centerZ, int target, double wander) {
        double low = 1;
        double high = width;
        for (int i = 0; i < 20; i++) {
            double middle = (low + high) / 2;
            if (count(lakeMask(centerX, centerZ, middle, wander)) <= target) {
                low = middle;
            } else {
                high = middle;
            }
        }
        return lakeMask(centerX, centerZ, low, wander);
    }

    /**
     * Returns the columns of a lake around a center with a ragged edge, growing with the scale.
     *
     * @param wander how many blocks its gaps to the clearing and an island's rim widen by at most along its shore
     */
    private boolean[][] lakeMask(double centerX, double centerZ, double scale, double wander) {
        boolean[][] mask = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                // The lake may cover the mountains' foot, but no further.
                double widen = wander * layout.noise(42, x / 6.0, z / 6.0);
                if (!isOpen(x, z) || shape.distanceToRim(x, z) <= -footWidth[x][z]
                        || clearingDistance[x][z] < CLEARING_GAP + widen
                        || inland && shape.distanceToRim(x, z) < ISLAND_LAKE_RIM + widen || nearQuicksand(x, z)) {
                    continue;
                }
                double edge = scale * (0.7 + 0.6 * layout.noise(41, x / 9.0, z / 9.0));
                mask[x][z] = StrictMath.hypot(x + 0.5 - centerX, z + 0.5 - centerZ) < edge;
            }
        }
        return mask;
    }

    /**
     * Returns a lake's columns opened with a disk of {@link #LAKE_ROUNDING}: only those that a disk lying wholly in
     * the lake covers, which rounds its corners off and drops single columns and thin necks.
     */
    private boolean[][] rounded(boolean[][] mask) {
        List<int[]> disk = new ArrayList<>();
        for (int dx = -LAKE_ROUNDING; dx <= LAKE_ROUNDING; dx++) {
            for (int dz = -LAKE_ROUNDING; dz <= LAKE_ROUNDING; dz++) {
                if (dx * dx + dz * dz <= LAKE_ROUNDING * LAKE_ROUNDING) {
                    disk.add(new int[] { dx, dz });
                }
            }
        }
        boolean[][] core = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                core[x][z] = mask[x][z] && covers(mask, disk, x, z);
            }
        }
        boolean[][] opened = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (!core[x][z]) {
                    continue;
                }
                for (int[] offset : disk) {
                    opened[x + offset[0]][z + offset[1]] = true;
                }
            }
        }
        return opened;
    }

    /** Returns whether every column of the disk around a column lies in the mask. */
    private boolean covers(boolean[][] mask, List<int[]> disk, int x, int z) {
        for (int[] offset : disk) {
            int nx = x + offset[0];
            int nz = z + offset[1];
            if (nx < 0 || nz < 0 || nx >= width || nz >= width || !mask[nx][nz]) {
                return false;
            }
        }
        return true;
    }

    private int count(boolean[][] mask) {
        int count = 0;
        for (boolean[] column : mask) {
            for (boolean cell : column) {
                count += cell ? 1 : 0;
            }
        }
        return count;
    }

    private boolean[][] largestComponent(boolean[][] mask) {
        int[][] label = new int[width][width];
        int best = 0;
        int bestSize = 0;
        int next = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (!mask[x][z] || label[x][z] != 0) {
                    continue;
                }
                int size = flood(mask, label, x, z, ++next);
                if (size > bestSize) {
                    best = next;
                    bestSize = size;
                }
            }
        }
        boolean[][] kept = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                kept[x][z] = best != 0 && label[x][z] == best;
            }
        }
        return kept;
    }

    /** Labels the four-connected cells of a mask around a start and returns their number. */
    private int flood(boolean[][] mask, int[][] label, int startX, int startZ, int id) {
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[] { startX, startZ });
        label[startX][startZ] = id;
        int size = 0;
        while (!queue.isEmpty()) {
            int[] at = queue.removeFirst();
            size++;
            for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                int nx = at[0] + step[0];
                int nz = at[1] + step[1];
                if (nx >= 0 && nz >= 0 && nx < width && nz < width && mask[nx][nz] && label[nx][nz] == 0) {
                    label[nx][nz] = id;
                    queue.add(new int[] { nx, nz });
                }
            }
        }
        return size;
    }

    /** Places rivers until their share is used, each rising on its own or forking from an earlier one. */
    private void placeRivers(int budget) {
        int remaining = budget;
        for (int i = 0; i < MAX_RIVERS && remaining >= MIN_RIVER; i++) {
            int share = i == 0 && random.nextBoolean() ? (int) (remaining * 0.65) : remaining;
            boolean fork = random.nextInt(100) < FORK_CHANCE
                    && rivers.stream().anyMatch(river -> river.course().size() >= 4 * MIN_RIVER_LENGTH);
            remaining -= runRiver(Math.max(share, Math.min(remaining, MIN_RIVER)), fork);
        }
    }

    /**
     * Runs one river from its source until its share is used or it reaches the lake or the mountains.
     *
     * @return the new water columns
     */
    private int runRiver(int share, boolean fork) {
        double x;
        double z;
        double base;
        double[] anchor = null;
        // A fork carries the level of its river where it leaves it; another river rises above every level.
        int sourceLevel = ValleyTerraces.LEVELS - 1;
        if (fork) {
            List<River> longRivers = rivers.stream().filter(river -> river.course().size() >= 4 * MIN_RIVER_LENGTH)
                    .toList();
            River parent = longRivers.get(random.nextInt(longRivers.size()));
            List<double[]> course = parent.course();
            int at = (int) (course.size() * (0.3 + 0.4 * random.nextDouble()));
            double[] from = course.get(at);
            // The level its parent's water has there, after the parent's drops were laid.
            int fromX = (int) Math.floor(from[0]);
            int fromZ = (int) Math.floor(from[1]);
            sourceLevel = water[fromX][fromZ] ? level[fromX][fromZ] : parent.levels()[at];
            x = from[0];
            z = from[1];
            base = from[2] + (random.nextBoolean() ? 1 : -1) * (0.6 + 0.4 * random.nextDouble());
        } else if (random.nextInt(100) < FALL_CHANCE && !inland) {
            float[][] toWater = LavaArenaLayout.distanceToNearest(water, true);
            double angle = 0;
            double radius = 0;
            for (int attempt = 0; attempt < 20; attempt++) {
                angle = awayFromEntrance();
                radius = shape.rimRadius(angle) - 0.5;
                int cellX = (int) Math.floor(shape.center() + 0.5 + radius * StrictMath.cos(angle));
                int cellZ = (int) Math.floor(shape.center() + 0.5 + radius * StrictMath.sin(angle));
                if (toWater[cellX][cellZ] >= SOURCE_GAP) {
                    break;
                }
                if (attempt == 19) {
                    return 0;
                }
            }
            x = shape.center() + 0.5 + radius * StrictMath.cos(angle);
            z = shape.center() + 0.5 + radius * StrictMath.sin(angle);
            base = angle + Math.PI + (random.nextDouble() - 0.5) * 1.2;
            anchor = new double[] { Math.floor(x), Math.floor(z), angle };
        } else {
            double[] spring = spring();
            if (spring == null) {
                return 0;
            }
            x = spring[0];
            z = spring[1];
            base = random.nextDouble() * 2 * Math.PI;
        }
        boolean toLake = hasLake && random.nextInt(100) < 40;
        // On an island the river heads for the sea instead; the first river that may does.
        boolean toMountains = !toLake && random.nextInt(100) < 40;
        boolean toSea = seaRivers && !toLake && !fork && (toMountains || rivers.isEmpty());
        if (inland) {
            toMountains = false;
        }
        boolean toEdge = toMountains || toSea;
        // A river bound for the sea heads for a stretch of coast away from the portal cave, so it never cuts the cave
        // off together with the sea where no bridge fits.
        double seaAngle = toSea ? awayFromEntrance() : 0;
        double seaRadius = shape.rimRadius(seaAngle) + 6;
        double amplitude = 0.3 + 0.9 * random.nextDouble();
        double wavelength = 25 + 35 * random.nextDouble();
        double phase = random.nextDouble() * 2 * Math.PI;
        List<double[]> course = new ArrayList<>();
        int id = rivers.size() + 1;
        int count = 0;
        double length = 0;
        // The level of the water the river ends in.
        int joinLevel = NO_JOIN;
        int steps = (int) (4 * width / STEP);
        for (int step = 0; step < steps && count < share; step++) {
            if (toLake) {
                double wanted = StrictMath.atan2(lakeZ - z, lakeX - x);
                base += Math.max(-0.03, Math.min(0.03, wrap(wanted - base)));
            } else if (toSea && length >= MIN_RIVER_LENGTH) {
                // Out towards its stretch of coast.
                double wanted = StrictMath.atan2(shape.center() + 0.5 + seaRadius * StrictMath.sin(seaAngle) - z,
                        shape.center() + 0.5 + seaRadius * StrictMath.cos(seaAngle) - x);
                base += Math.max(-0.05, Math.min(0.05, wrap(wanted - base)));
            } else if (length > LOOK_AHEAD && !(toEdge && length >= MIN_RIVER_LENGTH)
                    && shape.distanceToRim((int) Math.floor(x), (int) Math.floor(z)) < RIM_KEEP) {
                // Rivers run through the valley, not along its rim.
                double wanted = StrictMath.atan2(shape.center() + 0.5 - z, shape.center() + 0.5 - x);
                base += Math.max(-0.05, Math.min(0.05, wrap(wanted - base)));
            }
            double heading = base + amplitude * StrictMath.sin(2 * Math.PI * length / wavelength + phase);
            boolean mayEnd = length >= MIN_RIVER_LENGTH;
            // On an island only a river bound for the sea runs on into its shore.
            boolean edgeAhead = mayEnd && (!inland || toSea) && reachesMountains(x, z, heading);
            if (!clearAhead(x, z, heading, id, step) && !edgeAhead
                    && !(mayEnd && joinsAhead(x, z, heading, id, step))) {
                // Steer around the obstacle by the smallest free turn, preferring the side towards the center; end
                // where no side is free.
                double toCenter = wrap(StrictMath.atan2(shape.center() + 0.5 - z, shape.center() + 0.5 - x) - heading);
                double side = toCenter >= 0 ? 1 : -1;
                double turn = 0;
                for (double tried : TURNS) {
                    if (clearAhead(x, z, heading + side * tried, id, step)) {
                        turn = side * tried;
                        break;
                    }
                    if (clearAhead(x, z, heading - side * tried, id, step)) {
                        turn = -side * tried;
                        break;
                    }
                }
                if (turn == 0) {
                    break;
                }
                base += turn;
                heading = base + amplitude * StrictMath.sin(2 * Math.PI * length / wavelength + phase);
            }
            x += STEP * StrictMath.cos(heading);
            z += STEP * StrictMath.sin(heading);
            length += STEP;
            int cellX = (int) Math.floor(x);
            int cellZ = (int) Math.floor(z);
            if (!shape.contains(cellX, cellZ) || shape.distanceToRim(cellX, cellZ) < 0 && !toSea) {
                break;
            }
            // Within reach of other water the river flows into it.
            boolean joined = mayEnd && isOtherWater(cellX, cellZ, id, step);
            if (joined && owner[cellX][cellZ] != id) {
                joinLevel = level[cellX][cellZ];
            }
            if (lake[cellX][cellZ] && mayEnd) {
                break;
            }
            count += stamp(x, z, id, step, toSea);
            course.add(new double[] { x, z, heading });
            if (joined) {
                break;
            }
        }
        if (course.isEmpty()) {
            return count;
        }
        int window = (int) Math.ceil(2 * (riverRadius + 2) / STEP);
        double[] end = course.get(course.size() - 1);
        boolean intoSea = joinLevel == SEA_LEVEL;
        // Over a cliff the river keeps its level up to the edge and falls into the sea there.
        boolean overCliff = intoSea && layout.coast().isCliff((int) Math.floor(end[0]), (int) Math.floor(end[1]));
        int[] levels = levels(course, sourceLevel, fork || anchor != null || intoSea,
                overCliff ? NO_JOIN : joinLevel, window);
        List<int[]> cells = new ArrayList<>();
        for (int cellX = 0; cellX < width; cellX++) {
            for (int cellZ = 0; cellZ < width; cellZ++) {
                if (owner[cellX][cellZ] == id) {
                    level[cellX][cellZ] = (byte) levels[ownerStep[cellX][cellZ]];
                    cells.add(new int[] { cellX, cellZ });
                }
            }
        }
        List<Integer> drops = new ArrayList<>();
        for (int i = 1; i < levels.length; i++) {
            if (levels[i] != levels[i - 1]) {
                drops.add(i);
            }
        }
        for (int d = 0; d < drops.size(); d++) {
            int i = drops.get(d);
            // Each drop moves only the columns of its own two stretches, so close drops keep their rows.
            int from = Math.max(d == 0 ? 0 : drops.get(d - 1), i - window);
            int to = Math.min(d == drops.size() - 1 ? levels.length - 1 : drops.get(d + 1) - 1, i + window);
            straightenDrop(course.get(i), levels[i - 1], levels[i], from, to, cells);
        }
        if (overCliff) {
            fallIntoSea(cells);
        }
        rivers.add(new River(course, levels));
        if (anchor != null && water[(int) anchor[0]][(int) anchor[1]]) {
            fallAnchors.add(anchor);
        }
        return count;
    }

    /**
     * Returns the level of a river's water at each point of its course: the lowest floor level passed since its source,
     * so the river only ever flows down. A spring's river may flow either way from its first point; it takes the way
     * that cuts less deep into the floor.
     *
     * The last points before the river's end take the level of the water it ends in. A river that ends in no water
     * keeps a short last stretch on the level above, see {@link #keepShortEndUp}.
     *
     * @param sourceLevel the highest level the river may start at
     * @param fromStart whether the river flows from its first point, as from a waterfall or a fork
     * @param joinLevel the level of the water the river ends in, {@link #NO_JOIN} if none
     * @param window how many points before its end the river takes the level of the water it ends in
     */
    private int[] levels(List<double[]> course, int sourceLevel, boolean fromStart, int joinLevel, int window) {
        int size = course.size();
        int[] floor = new int[size];
        for (int i = 0; i < size; i++) {
            floor[i] = terraces.floorLevel((int) Math.floor(course.get(i)[0]), (int) Math.floor(course.get(i)[1]));
        }
        int[] forward = new int[size];
        int[] backward = new int[size];
        int lowest = sourceLevel;
        int forwardSum = 0;
        for (int i = 0; i < size; i++) {
            lowest = Math.min(lowest, floor[i]);
            forward[i] = lowest;
            forwardSum += lowest;
        }
        lowest = sourceLevel;
        int backwardSum = 0;
        for (int i = size - 1; i >= 0; i--) {
            lowest = Math.min(lowest, floor[i]);
            backward[i] = lowest;
            backwardSum += lowest;
        }
        int[] levels = fromStart || forwardSum >= backwardSum ? forward : backward;
        if (joinLevel == NO_JOIN) {
            keepShortEndUp(course, levels, levels == forward);
        }
        if (joinLevel != NO_JOIN) {
            // Also where the floor lies lower: the banks then rise to hold the water.
            for (int i = Math.max(0, size - window); i < size; i++) {
                levels[i] = joinLevel;
            }
        }
        return levels;
    }

    /**
     * Lifts the lowest stretch of a river that ends in no water to the level above it until that stretch runs on its
     * level's floor for at least the river's width. A stretch that drops only at the river's very end would lie in the
     * slope between two levels as a small pool, its banks held up by the slope and the drop, with no way out flush
     * with its surface.
     *
     * @param levels the levels along the course, changed in place
     * @param downstreamAtEnd whether the river flows towards the last point of its course rather than its first
     */
    private void keepShortEndUp(List<double[]> course, int[] levels, boolean downstreamAtEnd) {
        int end = downstreamAtEnd ? levels.length - 1 : 0;
        int upstream = downstreamAtEnd ? -1 : 1;
        while (true) {
            int last = levels[end];
            int onFloor = 0;
            int i = end;
            for (; i >= 0 && i < levels.length && levels[i] == last; i += upstream) {
                int x = (int) Math.floor(course.get(i)[0]);
                int z = (int) Math.floor(course.get(i)[1]);
                onFloor += terraces.height(x, z) <= terraces.levelHeight(last) ? 1 : 0;
            }
            if (i < 0 || i >= levels.length || onFloor * STEP >= 2 * riverRadius) {
                return;
            }
            for (int j = end; j != i; j += upstream) {
                levels[j] = levels[i];
            }
        }
    }

    /**
     * Lays a river's drop between two levels along a straight row across it, along the axis closest to its heading:
     * the river's columns near the drop lie on the upper level before that row and on the lower level from it, and
     * the lower water's row next to the upper water falls from the upper level.
     *
     * @param point the first point of the course on the new level
     * @param before the level before the point
     * @param after the level from the point on
     * @param from the first point of the course whose columns follow the row
     * @param to the last point of the course whose columns follow the row
     * @param cells the river's columns
     */
    private void straightenDrop(double[] point, int before, int after, int from, int to, List<int[]> cells) {
        boolean alongX = Math.abs(StrictMath.cos(point[2])) >= Math.abs(StrictMath.sin(point[2]));
        int direction = (int) Math.signum(alongX ? StrictMath.cos(point[2]) : StrictMath.sin(point[2]));
        int line = (int) Math.floor(alongX ? point[0] : point[1]);
        // The row of lower water beside the upper water: from the line on if the river falls, just before it if it
        // rises towards the water it ends in.
        int curtain = after < before ? line : line - direction;
        int upper = Math.max(before, after);
        for (int[] cell : cells) {
            int x = cell[0];
            int z = cell[1];
            if (ownerStep[x][z] < from || ownerStep[x][z] > to) {
                continue;
            }
            int along = alongX ? x : z;
            byte moved = (byte) ((along - line) * direction < 0 ? before : after);
            if (moved != level[x][z]) {
                // A column that changes its level no longer lies in an earlier drop's row.
                level[x][z] = moved;
                fall[x][z] = 0;
            }
            if (along == curtain) {
                fall[x][z] = (byte) Math.max(fall[x][z], upper + 1);
            }
        }
    }

    /**
     * Lets a river fall into the sea from each of its columns beside it: such a column lies at sea level and falls
     * from the river's level, so the river's higher water never stands open to the sea.
     *
     * @param cells the river's columns
     */
    private void fallIntoSea(List<int[]> cells) {
        List<int[]> edge = new ArrayList<>();
        for (int[] cell : cells) {
            int x = cell[0];
            int z = cell[1];
            if (level[x][z] > SEA_LEVEL && besideSea(x, z)) {
                edge.add(cell);
            }
        }
        for (int[] cell : edge) {
            int x = cell[0];
            int z = cell[1];
            fall[x][z] = (byte) Math.max(fall[x][z], level[x][z] + 1);
            level[x][z] = SEA_LEVEL;
        }
    }

    /** Returns whether a column lies beside the sea. */
    private boolean besideSea(int x, int z) {
        for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
            int nx = x + step[0];
            int nz = z + step[1];
            if (nx >= 0 && nz >= 0 && nx < width && nz < width && sea[nx][nz]) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns a spring in the valley, away from the mountains and other water, or null if there is none. A few random
     * tries come first; where they all miss, as on a small island amid a wide sea, the spring is drawn from every
     * column that fits.
     */
    private double[] spring() {
        boolean[][] inlandWater = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                inlandWater[x][z] = water[x][z] && !isSea(x, z);
            }
        }
        float[][] toWater = LavaArenaLayout.distanceToNearest(inlandWater, true);
        for (int attempt = 0; attempt < 60; attempt++) {
            int x = random.nextInt(width);
            int z = random.nextInt(width);
            if (isSpring(x, z, toWater)) {
                return new double[] { x + 0.5, z + 0.5 };
            }
        }
        List<int[]> springs = new ArrayList<>();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (isSpring(x, z, toWater)) {
                    springs.add(new int[] { x, z });
                }
            }
        }
        if (springs.isEmpty()) {
            return null;
        }
        int[] chosen = springs.get(random.nextInt(springs.size()));
        return new double[] { chosen[0] + 0.5, chosen[1] + 0.5 };
    }

    /**
     * Returns whether a river may rise at a column. In the desert there is no mountain foot to keep away from: a river
     * may rise wherever it has room before the quicksand's gap.
     */
    private boolean isSpring(int x, int z, float[][] toWater) {
        double rim = quicksandDistance != null ? riverRadius + 1 : SPRING_RIM;
        return isOpen(x, z) && shape.distanceToRim(x, z) >= rim && !nearQuicksand(x, z)
                && toWater[x][z] >= SOURCE_GAP;
    }

    /** Returns whether a column lies within the gap that keeps fresh water from the desert's quicksand. */
    private boolean nearQuicksand(int x, int z) {
        return quicksandDistance != null && quicksandDistance[x][z] < QUICKSAND_GAP + 1;
    }

    /**
     * Returns whether a river may run on along a heading: open valley ahead with room for its width, and no other
     * water, which it would cross or run into.
     */
    private boolean clearAhead(double x, double z, double heading, int id, int step) {
        int aheadX = (int) Math.floor(x + LOOK_AHEAD * StrictMath.cos(heading));
        int aheadZ = (int) Math.floor(z + LOOK_AHEAD * StrictMath.sin(heading));
        return isOpen(aheadX, aheadZ) && shape.distanceToRim(aheadX, aheadZ) >= riverRadius + 1
                && !isOtherWater(aheadX, aheadZ, id, step);
    }

    /** Returns whether a heading leads a river into other water within the open valley. */
    private boolean joinsAhead(double x, double z, double heading, int id, int step) {
        int aheadX = (int) Math.floor(x + LOOK_AHEAD * StrictMath.cos(heading));
        int aheadZ = (int) Math.floor(z + LOOK_AHEAD * StrictMath.sin(heading));
        return isOpen(aheadX, aheadZ) && isOtherWater(aheadX, aheadZ, id, step);
    }

    /**
     * Returns whether a column holds water other than the river's own recent course: the lake, another river or an
     * earlier stretch of the same river.
     */
    private boolean isOtherWater(int x, int z, int id, int step) {
        if (x < 0 || z < 0 || x >= width || z >= width || !water[x][z]) {
            return false;
        }
        return owner[x][z] != id || step - ownerStep[x][z] > 3 * (LOOK_AHEAD + riverRadius) / STEP;
    }

    /** Returns whether a heading leads a river into the mountains, away from the entrance and the clearing. */
    private boolean reachesMountains(double x, double z, double heading) {
        int aheadX = (int) Math.floor(x + LOOK_AHEAD * StrictMath.cos(heading));
        int aheadZ = (int) Math.floor(z + LOOK_AHEAD * StrictMath.sin(heading));
        return shape.contains(aheadX, aheadZ) && shape.distanceToRim(aheadX, aheadZ) < riverRadius + 1
                && entranceDistance[aheadX][aheadZ] >= ENTRANCE_GAP;
    }

    /**
     * Marks the river's water around a point of its course, its width varying a little along the way.
     *
     * @return the new water columns
     */
    /** @param toSea whether the river runs on over an island's shore into the sea */
    private int stamp(double x, double z, int id, int step, boolean toSea) {
        double radius = Math.max(1, riverRadius * (0.85 + 0.3 * layout.noise(42, x / 12.0, z / 12.0)));
        int count = 0;
        for (int cellX = (int) Math.floor(x - radius); cellX <= (int) Math.floor(x + radius); cellX++) {
            for (int cellZ = (int) Math.floor(z - radius); cellZ <= (int) Math.floor(z + radius); cellZ++) {
                double dx = cellX + 0.5 - x;
                double dz = cellZ + 0.5 - z;
                boolean inside = shape.distanceToRim(cellX, cellZ) >= 0 || toSea && isOpen(cellX, cellZ)
                        && shape.distanceToRim(cellX, cellZ) > -footWidth[cellX][cellZ];
                if (dx * dx + dz * dz <= radius * radius && isOpen(cellX, cellZ) && inside && !water[cellX][cellZ]
                        && !nearQuicksand(cellX, cellZ)) {
                    water[cellX][cellZ] = true;
                    owner[cellX][cellZ] = id;
                    ownerStep[cellX][cellZ] = step;
                    count++;
                }
            }
        }
        return count;
    }

    /**
     * Lays bridges until no larger piece of ground is cut off from the arrival, as far as a bridge can reach it. On an
     * island the river mouths cut the coast, so no foot leads around a river there: only where no bridge away from
     * the rim joins a pocket, a bridge may land on the coast.
     */
    private void connect() {
        for (int round = 0; round < 64; round++) {
            boolean[][] reached = reach();
            boolean[][] pocket = pockets(reached);
            Bridge found = find(reached, pocket, false);
            if (found == null && sea != null) {
                found = find(reached, pocket, true);
            }
            if (found == null) {
                return;
            }
            build(found);
        }
    }

    /** Returns the first bridge along the rivers that joins reached ground with a pocket, or null if there is none. */
    private Bridge find(boolean[][] reached, boolean[][] pocket, boolean onCoast) {
        for (River river : rivers) {
            for (int i = 0; i < river.course().size(); i += 4) {
                Bridge bridge = plan(river.course().get(i), onCoast);
                if (bridge != null && joins(bridge, reached, pocket)) {
                    return bridge;
                }
            }
        }
        return null;
    }

    /**
     * Lays further bridges where the way on foot between a river's banks is long: around its end, its source or
     * over the mountains' foot, where a waterfall may block it.
     */
    private void spaceBridges() {
        int maxDetour = maxDetour();
        for (River river : rivers) {
            List<double[]> course = river.course();
            for (int i = 0; i < course.size(); i += 4) {
                double[] point = course.get(i);
                if (nearBridge(point)) {
                    continue;
                }
                Bridge bridge = plan(point, false);
                if (bridge != null && detour(bridge) > maxDetour) {
                    build(bridge);
                }
            }
        }
    }

    /**
     * Returns how many blocks longer the way on foot between a bridge's ends is than the bridge, or
     * {@link Integer#MAX_VALUE} if there is none.
     */
    private int detour(Bridge bridge) {
        int fromX = bridge.x(bridge.from(), 0);
        int fromZ = bridge.z(bridge.from(), 0);
        int toX = bridge.x(bridge.to(), 0);
        int toZ = bridge.z(bridge.to(), 0);
        int[][] steps = new int[width][width];
        for (int[] column : steps) {
            Arrays.fill(column, -1);
        }
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[] { fromX, fromZ });
        steps[fromX][fromZ] = 0;
        int length = bridge.to() - bridge.from();
        while (!queue.isEmpty()) {
            int[] at = queue.removeFirst();
            int walked = steps[at[0]][at[1]];
            if (at[0] == toX && at[1] == toZ) {
                return walked - length;
            }
            // Beyond the allowed detour the bridge is wanted anyway.
            if (walked > length + maxDetour()) {
                return Integer.MAX_VALUE;
            }
            for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                int nx = at[0] + step[0];
                int nz = at[1] + step[1];
                if (nx >= 0 && nz >= 0 && nx < width && nz < width && steps[nx][nz] < 0 && isGround(nx, nz)) {
                    steps[nx][nz] = walked + 1;
                    queue.add(new int[] { nx, nz });
                }
            }
        }
        return Integer.MAX_VALUE;
    }

    /** Returns how many blocks longer the way on foot may be before a bridge is laid. */
    private int maxDetour() {
        return sea != null ? ISLAND_MAX_DETOUR : MAX_DETOUR;
    }

    private boolean nearBridge(double[] point) {
        for (int[] middle : bridgeMiddles) {
            if (StrictMath.hypot(middle[0] + 0.5 - point[0], middle[1] + 0.5 - point[1]) < 0.6 * BRIDGE_SPACING) {
                return true;
            }
        }
        return false;
    }

    /**
     * Plans a bridge across the river at a point of its course, along the axis closest to straight across, or returns
     * null if no bridge fits there: it must start and end on dry ground on every lane, inside the interior and away
     * from the lake and the entrance, with open valley ground beyond each end, away from the rim unless on the coast.
     *
     * @param point a point of a river's course: x, z and the direction of flow
     * @param onCoast whether the bridge may reach onto the ground beyond the rim and its banks may lie there, as on an
     *            island's coast, which no foot leads around
     * @return the bridge, or null if none fits there
     */
    private Bridge plan(double[] point, boolean onCoast) {
        double acrossX = -StrictMath.sin(point[2]);
        double acrossZ = StrictMath.cos(point[2]);
        boolean alongX = Math.abs(acrossX) >= Math.abs(acrossZ);
        int middleX = (int) Math.floor(point[0]);
        int middleZ = (int) Math.floor(point[1]);
        Bridge probe = new Bridge(alongX, middleX, middleZ, 0, 0);
        int from = 0;
        int to = 0;
        for (int lane = FIRST_LANE; lane <= LAST_LANE; lane++) {
            int low = bank(probe, lane, -1);
            int high = bank(probe, lane, 1);
            if (low == 0 || high == 0) {
                return null;
            }
            from = Math.min(from, low);
            to = Math.max(to, high);
        }
        Bridge bridge = new Bridge(alongX, middleX, middleZ, from, to);
        for (int along = from; along <= to; along++) {
            for (int lane = FIRST_LANE; lane <= LAST_LANE; lane++) {
                int x = bridge.x(along, lane);
                int z = bridge.z(along, lane);
                boolean end = along == from || along == to;
                if (!shape.contains(x, z) || shape.distanceToRim(x, z) < (onCoast ? -footWidth[x][z] : 0)
                        || lake[x][z] || deck[x][z]
                        || layout.entrance().kind(x, z) != LavaArenaEntrance.OPEN || end && water[x][z]) {
                    return null;
                }
            }
        }
        // Each end needs open valley ground on its bank; near the rim the mountains' foot leads around the river, while
        // on the coast any dry ground will do.
        for (int lane = FIRST_LANE; lane <= LAST_LANE; lane++) {
            for (int beyond = 0; beyond <= BANK_ROOM; beyond++) {
                for (int along : new int[] { from - beyond, to + beyond }) {
                    int x = bridge.x(along, lane);
                    int z = bridge.z(along, lane);
                    boolean bank = onCoast ? isGround(x, z) : shape.distanceToRim(x, z) >= RIM_ROOM;
                    if (!shape.contains(x, z) || !bank || water[x][z]
                            || layout.entrance().kind(x, z) != LavaArenaEntrance.OPEN) {
                        return null;
                    }
                }
            }
        }
        // A bridge leads across water, not over dry ground beside a river.
        for (int lane = 0; lane <= 1; lane++) {
            if (!water[bridge.x(0, lane)][bridge.z(0, lane)]) {
                return null;
            }
        }
        // All water below and beside the bridge lies on one level, so no cascade runs below it.
        int bridgeLevel = level[bridge.x(0, 0)][bridge.z(0, 0)];
        for (int along = from - 1; along <= to + 1; along++) {
            for (int lane = FIRST_LANE - 1; lane <= LAST_LANE + 1; lane++) {
                int x = bridge.x(along, lane);
                int z = bridge.z(along, lane);
                if (x >= 0 && z >= 0 && x < width && z < width && water[x][z] && level[x][z] != bridgeLevel) {
                    return null;
                }
            }
        }
        return bridge;
    }

    /**
     * Returns the offset of the first dry column from a bridge's middle along one direction of a lane, or 0 if there
     * is none within reach.
     */
    private int bank(Bridge bridge, int lane, int direction) {
        for (int along = direction; Math.abs(along) <= MAX_BRIDGE_REACH; along += direction) {
            int x = bridge.x(along, lane);
            int z = bridge.z(along, lane);
            if (x < 0 || z < 0 || x >= width || z >= width) {
                return 0;
            }
            if (!water[x][z]) {
                return along;
            }
        }
        return 0;
    }

    /** Returns whether a bridge joins reached ground with a cut-off pocket. */
    private boolean joins(Bridge bridge, boolean[][] reached, boolean[][] pocket) {
        int fromX = bridge.x(bridge.from(), 0);
        int fromZ = bridge.z(bridge.from(), 0);
        int toX = bridge.x(bridge.to(), 0);
        int toZ = bridge.z(bridge.to(), 0);
        return reached[fromX][fromZ] && pocket[toX][toZ] || reached[toX][toZ] && pocket[fromX][fromZ];
    }

    /**
     * Lays a bridge and wears it: each bridge draws its own damage from its position, so the same seed gives the same
     * bridges.
     */
    private void build(Bridge bridge) {
        SplittableRandom wear = new SplittableRandom(layout.hash(bridge.middleX(), bridge.middleZ(), 70));
        for (int along = bridge.from(); along <= bridge.to(); along++) {
            boolean end = along == bridge.from() || along == bridge.to();
            boolean edge = !end && (along == bridge.from() + 1 || along == bridge.to() - 1);
            // Towards the deck for a step, towards the nearer bank for an edge.
            int direction = along == bridge.from() ? 1 : -1;
            if (edge) {
                direction = along == bridge.from() + 1 ? -1 : 1;
            }
            for (int lane = FIRST_LANE; lane <= LAST_LANE; lane++) {
                int x = bridge.x(along, lane);
                int z = bridge.z(along, lane);
                boolean outer = lane == FIRST_LANE || lane == LAST_LANE;
                deck[x][z] = true;
                part[x][z] = end ? (outer ? Part.POST : Part.STEP) : edge && outer ? Part.EDGE : Part.SLAB;
                facingX[x][z] = (byte) (bridge.alongX() ? direction : 0);
                facingZ[x][z] = (byte) (bridge.alongX() ? 0 : direction);
                rail[x][z] = outer;
                torch[x][z] = outer && end && wear.nextInt(100) < TORCH_CHANCE;
            }
            if (end && wear.nextInt(100) < MISSING_STEP_CHANCE) {
                // One of the two stairs: the other still leads up.
                wearOut(bridge, along, wear.nextBoolean() ? 0 : 1);
            } else if (!end && !edge && wear.nextInt(100) < MISSING_SLAB_CHANCE) {
                // One slab of the row, so the other walkway lane still carries over it.
                wearOut(bridge, along, FIRST_LANE + wear.nextInt(LAST_LANE - FIRST_LANE + 1));
            }
        }
        for (int lane : new int[] { FIRST_LANE, LAST_LANE }) {
            boolean gap = false;
            for (int along = bridge.from(); along <= bridge.to(); along++) {
                gap = wear.nextInt(100) < (gap ? WIDER_GAP_CHANCE : MISSING_FENCE_CHANCE);
                int x = bridge.x(along, lane);
                int z = bridge.z(along, lane);
                if (gap && part[x][z] != Part.POST) {
                    rail[x][z] = false;
                }
            }
        }
        bridgeMiddles.add(new int[] { bridge.middleX(), bridge.middleZ() });
        bridges.add(bridge);
    }

    /** Takes one block out of a bridge, with the fence that stood on it. */
    private void wearOut(Bridge bridge, int along, int lane) {
        int x = bridge.x(along, lane);
        int z = bridge.z(along, lane);
        part[x][z] = Part.NONE;
        rail[x][z] = false;
    }

    /**
     * Marks the foot columns along each waterfall's way into the mountain, a few blocks to each side: the layout cuts
     * the waterfalls only later, but no one walks around a river through them.
     */
    private void blockFalls() {
        for (double[] anchor : fallAnchors) {
            double cos = StrictMath.cos(anchor[2]);
            double sin = StrictMath.sin(anchor[2]);
            for (double along = 0; along <= FALL_REACH; along += 0.5) {
                for (double across = -FALL_HALF_WIDTH; across <= FALL_HALF_WIDTH; across += 0.5) {
                    int x = (int) Math.floor(anchor[0] + 0.5 + along * cos - across * sin);
                    int z = (int) Math.floor(anchor[1] + 0.5 + along * sin + across * cos);
                    if (x >= 0 && z >= 0 && x < width && z < width && shape.distanceToRim(x, z) < 0) {
                        fallWay[x][z] = true;
                    }
                }
            }
        }
    }

    /** Returns whether a column is dry walkable ground: in the interior or on the mountains' foot. */
    private boolean isGround(int x, int z) {
        return shape.contains(x, z) && (!water[x][z] || deck[x][z]) && !fallWay[x][z]
                && shape.distanceToRim(x, z) >= -footWidth[x][z];
    }

    /** Returns the dry ground connected to the portal cave's path. */
    private boolean[][] reach() {
        boolean[][] reached = new boolean[width][width];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (layout.entrance().kind(x, z) != LavaArenaEntrance.OPEN && isGround(x, z)) {
                    reached[x][z] = true;
                    queue.add(new int[] { x, z });
                }
            }
        }
        while (!queue.isEmpty()) {
            int[] at = queue.removeFirst();
            for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                int nx = at[0] + step[0];
                int nz = at[1] + step[1];
                if (nx >= 0 && nz >= 0 && nx < width && nz < width && !reached[nx][nz] && isGround(nx, nz)) {
                    reached[nx][nz] = true;
                    queue.add(new int[] { nx, nz });
                }
            }
        }
        return reached;
    }

    /**
     * Floods the interior ground that the water cuts off and no bridge reaches, each piece at the level of most of the
     * water around it. Pieces that reach onto the mountains' foot stay: the foot leads around the water.
     */
    private void floodPockets() {
        boolean[][] reached = reach();
        boolean[][] cut = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                // The desert's rocks stay rock: its quicksand floods only the ground they cut off.
                cut[x][z] = isGround(x, z) && !reached[x][z] && !deck[x][z]
                        && !(layout.hasQuicksand() && seaRock != null && seaRock[x][z]);
            }
        }
        int[][] label = new int[width][width];
        int next = 0;
        for (int startX = 0; startX < width; startX++) {
            for (int startZ = 0; startZ < width; startZ++) {
                if (!cut[startX][startZ] || label[startX][startZ] != 0) {
                    continue;
                }
                flood(cut, label, startX, startZ, ++next);
                // In a valley the mountains' foot leads around the water; an island's shore does not, as rivers cross
                // it, nor does the void's crumbling edge.
                boolean interior = true;
                int[] beside = new int[ValleyTerraces.LEVELS - SEA_LEVEL];
                List<int[]> cells = new ArrayList<>();
                for (int x = 0; x < width; x++) {
                    for (int z = 0; z < width; z++) {
                        if (label[x][z] != next) {
                            continue;
                        }
                        cells.add(new int[] { x, z });
                        interior &= shape.distanceToRim(x, z) >= 0 || inland;
                        for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                            int nx = x + step[0];
                            int nz = z + step[1];
                            if (nx >= 0 && nz >= 0 && nx < width && nz < width && water[nx][nz]) {
                                beside[level[nx][nz] - SEA_LEVEL]++;
                            }
                        }
                    }
                }
                // Larger pieces were left without a bridge only where none fits; they stay land rather than vanish.
                if (!interior || inland && cells.size() >= MIN_POCKET) {
                    continue;
                }
                // The level of most of the water around it, so the shortest stretch of its shore cascades; the lower
                // one when two are equal.
                int chosen = sea == null ? -SEA_LEVEL : 0;
                for (int at = chosen + 1; at < beside.length; at++) {
                    if (beside[at] > beside[chosen]) {
                        chosen = at;
                    }
                }
                if (layout.hasQuicksand() && breaksQuicksandGap(cells, chosen == 0)) {
                    // Between fresh water and the quicksand the piece stays sand, so neither borders the other.
                    continue;
                }
                for (int[] cell : cells) {
                    water[cell[0]][cell[1]] = true;
                    level[cell[0]][cell[1]] = (byte) (chosen + SEA_LEVEL);
                    // The desert's quicksand takes in a piece at its level rather than leave fresh water in it.
                    if (chosen == 0 && layout.hasQuicksand()) {
                        sea[cell[0]][cell[1]] = true;
                    }
                }
            }
        }
    }

    /**
     * Returns whether flooding a piece of the desert would bring fresh water and quicksand within
     * {@link #QUICKSAND_GAP} of each other.
     *
     * @param quicksand whether the piece would take in quicksand rather than fresh water
     */
    private boolean breaksQuicksandGap(List<int[]> cells, boolean quicksand) {
        for (int[] cell : cells) {
            for (int dx = -QUICKSAND_GAP; dx <= QUICKSAND_GAP; dx++) {
                for (int dz = -QUICKSAND_GAP; dz <= QUICKSAND_GAP; dz++) {
                    int x = cell[0] + dx;
                    int z = cell[1] + dz;
                    // Water of the other kind within the gap.
                    if (x >= 0 && z >= 0 && x < width && z < width && StrictMath.hypot(dx, dz) < QUICKSAND_GAP + 1
                            && water[x][z] && isSea(x, z) != quicksand) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Carries each cascade across its river: where water falls into a river column from higher water behind it, the
     * river's columns of the same level to either side fall from that level, too, as long as higher water or a bank
     * lies behind them. So no falling water stands beside open water where rivers meet; the banks beside and behind
     * the row then rise to the higher level.
     */
    private void widenCascades() {
        int[][] steps = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (!water[x][z] || owner[x][z] == 0) {
                    continue;
                }
                for (int[] step : steps) {
                    int nx = x + step[0];
                    int nz = z + step[1];
                    if (nx >= 0 && nz >= 0 && nx < width && nz < width && water[nx][nz] && level[nx][nz] > level[x][z]) {
                        queue.add(new int[] { x, z, step[0], step[1], level[nx][nz] });
                    }
                }
            }
        }
        while (!queue.isEmpty()) {
            int[] at = queue.removeFirst();
            int top = terraces.levelHeight(at[4]);
            for (int side : new int[] { -1, 1 }) {
                // Along the row, across the direction the water falls from.
                int nx = at[0] + side * at[3];
                int nz = at[1] + side * at[2];
                if (nx < 0 || nz < 0 || nx >= width || nz >= width || !water[nx][nz] || owner[nx][nz] == 0
                        || level[nx][nz] != level[at[0]][at[1]] || cascadeTop(nx, nz) >= top) {
                    continue;
                }
                int backX = nx + at[2];
                int backZ = nz + at[3];
                boolean backed = backX < 0 || backZ < 0 || backX >= width || backZ >= width || !water[backX][backZ]
                        || level[backX][backZ] > level[nx][nz];
                if (backed) {
                    fall[nx][nz] = (byte) (at[4] + 1);
                    queue.add(new int[] { nx, nz, at[2], at[3], at[4] });
                }
            }
        }
    }

    /**
     * Keeps water of different levels apart except along cascades, so no falling water stands beside open water. Where
     * higher water touches lower water without falling into it, the whole stretch of higher water around it, all its
     * connected water of that level, sinks to the lower level; its banks rise beside it. Then a cascade row that would
     * still stand open to lower water on more than its front becomes bank, which the layout raises to the higher
     * level.
     */
    private void settleLevels() {
        int[][] steps = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        boolean sunk;
        do {
            sunk = false;
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    if (!water[x][z]) {
                        continue;
                    }
                    for (int[] step : steps) {
                        int nx = x + step[0];
                        int nz = z + step[1];
                        if (nx >= 0 && nz >= 0 && nx < width && nz < width && water[nx][nz]
                                && level[nx][nz] < level[x][z] && fall[nx][nz] <= level[x][z]) {
                            sink(x, z, level[nx][nz]);
                            sunk = true;
                            break;
                        }
                    }
                }
            }
        } while (sunk);
        keepFallsBelowHigherWater();
        // Each new bank may leave another cascade open at its side, until none is left.
        List<int[]> dry = new ArrayList<>();
        do {
            dry.clear();
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    if (!water[x][z] || deck[x][z] || fall[x][z] == 0 && cascadeTop(x, z) == surface(x, z)) {
                        continue;
                    }
                    int top = cascadeTop(x, z);
                    int open = 0;
                    for (int[] step : steps) {
                        int nx = x + step[0];
                        int nz = z + step[1];
                        if (nx >= 0 && nz >= 0 && nx < width && nz < width && water[nx][nz]
                                && cascadeTop(nx, nz) < top) {
                            open++;
                        }
                    }
                    if (open > 1) {
                        dry.add(new int[] { x, z });
                    }
                }
            }
            for (int[] cell : dry) {
                water[cell[0]][cell[1]] = false;
                lake[cell[0]][cell[1]] = false;
                fall[cell[0]][cell[1]] = 0;
            }
        } while (!dry.isEmpty());
    }

    /** Lowers the connected water of a column's level around it to a lower level. */
    private void sink(int startX, int startZ, int to) {
        int from = level[startX][startZ];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[] { startX, startZ });
        level[startX][startZ] = (byte) to;
        while (!queue.isEmpty()) {
            int[] at = queue.removeFirst();
            for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                int nx = at[0] + step[0];
                int nz = at[1] + step[1];
                if (nx >= 0 && nz >= 0 && nx < width && nz < width && water[nx][nz] && level[nx][nz] == from) {
                    level[nx][nz] = (byte) to;
                    queue.add(new int[] { nx, nz });
                }
            }
        }
    }

    /**
     * Keeps a column's falling water only where it falls from higher water: beside water of at least the level it
     * falls from, or along its row beside such a column.
     */
    private void keepFallsBelowHigherWater() {
        int[][] steps = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        boolean[][] fed = new boolean[width][width];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (fall[x][z] == 0 || fall[x][z] - 1 <= level[x][z]) {
                    continue;
                }
                for (int[] step : steps) {
                    int nx = x + step[0];
                    int nz = z + step[1];
                    if (nx >= 0 && nz >= 0 && nx < width && nz < width && water[nx][nz]
                            && level[nx][nz] >= fall[x][z] - 1) {
                        fed[x][z] = true;
                    }
                }
                if (fed[x][z]) {
                    queue.add(new int[] { x, z });
                }
            }
        }
        while (!queue.isEmpty()) {
            int[] at = queue.removeFirst();
            for (int[] step : steps) {
                int nx = at[0] + step[0];
                int nz = at[1] + step[1];
                if (nx >= 0 && nz >= 0 && nx < width && nz < width && !fed[nx][nz]
                        && fall[nx][nz] == fall[at[0]][at[1]] && level[nx][nz] == level[at[0]][at[1]]) {
                    fed[nx][nz] = true;
                    queue.add(new int[] { nx, nz });
                }
            }
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (!fed[x][z]) {
                    fall[x][z] = 0;
                }
            }
        }
    }

    /** Lays each bridge's deck one block above the water below it, once the water's levels are settled. */
    private void layDecks() {
        for (Bridge bridge : bridges) {
            int y = surface(bridge.x(0, 0), bridge.z(0, 0)) + 1;
            for (int along = bridge.from(); along <= bridge.to(); along++) {
                for (int lane = FIRST_LANE; lane <= LAST_LANE; lane++) {
                    deckY[bridge.x(along, lane)][bridge.z(along, lane)] = (short) y;
                }
            }
        }
    }

    /** Returns the cut-off pieces of interior ground with at least {@link #MIN_POCKET} columns. */
    private boolean[][] pockets(boolean[][] reached) {
        boolean[][] cut = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                cut[x][z] = isGround(x, z) && !reached[x][z];
            }
        }
        int[][] label = new int[width][width];
        List<Integer> sizes = new ArrayList<>();
        sizes.add(0);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (cut[x][z] && label[x][z] == 0) {
                    sizes.add(flood(cut, label, x, z, sizes.size()));
                }
            }
        }
        boolean[][] pocket = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                pocket[x][z] = label[x][z] != 0 && sizes.get(label[x][z]) >= MIN_POCKET;
            }
        }
        return pocket;
    }
}
