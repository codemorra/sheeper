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
 * preferably against the mountains, where it covers their foot so they rise straight from the water. Wooden bridges
 * lead across the rivers wherever ground would otherwise be cut off or the way around a river would be long, if both
 * banks offer open ground away from the rim: a level deck of upper slabs one block above the banks, with the water
 * running on below it unchanged. On each bank a plank post
 * with a torch stands on either side of two stairs up to the deck; upside-down stairs edge the deck next to the banks,
 * and a fence runs from post to post. The bridges are old and worn: a stair, a slab, a stretch of fence or a torch
 * may be missing, each bridge differently, but the deck can always be crossed. The layout lays all water flush with
 * the floor; this class only decides where it lies.
 */
final class ValleyWater {
    /**
     * The y of every bridge's blocks: one block above the water, which lies flush with the lowest floor; its upper
     * slabs are walked on one block above the banks.
     */
    static final int DECK = LavaArenaLayout.FLOOR + 1;
    /** The block of a bridge column at {@link #DECK}. */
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
    /** A new river rises at least this many blocks away from other water, so rivers spread over the valley. */
    private static final int SOURCE_GAP = 25;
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
    /** Cut-off ground of at least this many columns gets a bridge; smaller pockets are filled with water later. */
    static final int MIN_POCKET = 25;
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

    /** A river's course as points x, z and heading. */
    private record River(List<double[]> course) {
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
    private final ArenaShape shape;
    private final int width;
    private final float[][] footWidth;
    private final float[][] entranceDistance;
    private final float[][] clearingDistance;
    private final boolean[][] water;
    private final boolean[][] lake;
    private final boolean[][] deck;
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
    private final List<double[]> fallAnchors = new ArrayList<>();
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
     * @param clearing the clearing's columns, which stay dry
     * @param entranceDistance each column's distance to the nearest entrance column
     * @param footWidth how far the foot slope reaches into the mountain at each column; lowered beside the lake, so
     *        the mountains rise straight from its water
     * @param waterPercent share of the interior outside the clearing that rivers and lake cover together, in percent
     */
    ValleyWater(LavaArenaLayout layout, boolean[][] clearing, float[][] entranceDistance, float[][] footWidth,
            int waterPercent, long seed) {
        this.layout = layout;
        shape = layout.shape();
        width = shape.width();
        this.footWidth = footWidth;
        this.entranceDistance = entranceDistance;
        clearingDistance = LavaArenaLayout.distanceToNearest(clearing, true);
        water = new boolean[width][width];
        lake = new boolean[width][width];
        deck = new boolean[width][width];
        rail = new boolean[width][width];
        part = new Part[width][width];
        facingX = new byte[width][width];
        facingZ = new byte[width][width];
        torch = new boolean[width][width];
        fallWay = new boolean[width][width];
        owner = new int[width][width];
        ownerStep = new int[width][width];
        random = new SplittableRandom(seed ^ 0x5d2c8e4b17a3f961L);
        entranceHeading = Math.atan2(shape.outZ(), shape.outX());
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
        int lakeTarget = target >= MIN_LAKE && random.nextInt(100) < LAKE_CHANCE
                ? (int) (target * (0.45 + 0.25 * random.nextDouble()))
                : 0;
        int placed = lakeTarget > 0 ? placeLake(lakeTarget) : 0;
        placeRivers(target - placed);
        blockFalls();
        connect();
        spaceBridges();
        int missing = target - count(water);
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

    /** Returns whether a column holds water: river or lake, also below a bridge. */
    boolean isWater(int x, int z) {
        return water[x][z];
    }

    /** Returns whether a column belongs to the lake. */
    boolean isLake(int x, int z) {
        return lake[x][z];
    }

    /** Returns whether a column belongs to a bridge, whose deck lies at {@link #DECK}. */
    boolean isDeck(int x, int z) {
        return x >= 0 && z >= 0 && x < width && z < width && deck[x][z];
    }

    /** Returns the block of a bridge column at {@link #DECK}; {@link Part#NONE} also off the bridges. */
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
                && entranceDistance[x][z] >= ENTRANCE_GAP && clearingDistance[x][z] >= CLEARING_GAP;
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
        return Math.atan2(Math.sin(angle), Math.cos(angle));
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
            boolean atRim = random.nextInt(100) < RIM_LAKE_CHANCE;
            double angle = awayFromEntrance();
            double rimRadius = shape.rimRadius(angle);
            double estimate = Math.sqrt(target / Math.PI);
            double distance = atRim ? rimRadius - 0.35 * estimate : rimRadius * (0.5 + 0.15 * random.nextDouble());
            double centerX = shape.center() + 0.5 + distance * Math.cos(angle);
            double centerZ = shape.center() + 0.5 + distance * Math.sin(angle);
            double low = 1;
            double high = width;
            for (int i = 0; i < 20; i++) {
                double middle = (low + high) / 2;
                if (count(lakeMask(centerX, centerZ, middle)) <= target) {
                    low = middle;
                } else {
                    high = middle;
                }
            }
            boolean[][] mask = largestComponent(lakeMask(centerX, centerZ, low));
            int count = count(mask);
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
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (best[x][z]) {
                    lake[x][z] = true;
                    water[x][z] = true;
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

    /** Returns the columns of a lake around a center with a ragged edge, growing with the scale. */
    private boolean[][] lakeMask(double centerX, double centerZ, double scale) {
        boolean[][] mask = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                // The lake may cover the mountains' foot, but no further.
                if (!isOpen(x, z) || shape.distanceToRim(x, z) <= -footWidth[x][z]) {
                    continue;
                }
                double edge = scale * (0.7 + 0.6 * layout.noise(41, x / 9.0, z / 9.0));
                mask[x][z] = Math.hypot(x + 0.5 - centerX, z + 0.5 - centerZ) < edge;
            }
        }
        return mask;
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
        if (fork) {
            List<River> longRivers = rivers.stream().filter(river -> river.course().size() >= 4 * MIN_RIVER_LENGTH)
                    .toList();
            List<double[]> course = longRivers.get(random.nextInt(longRivers.size())).course();
            double[] from = course.get((int) (course.size() * (0.3 + 0.4 * random.nextDouble())));
            x = from[0];
            z = from[1];
            base = from[2] + (random.nextBoolean() ? 1 : -1) * (0.6 + 0.4 * random.nextDouble());
        } else if (random.nextInt(100) < FALL_CHANCE) {
            float[][] toWater = LavaArenaLayout.distanceToNearest(water, true);
            double angle = 0;
            double radius = 0;
            for (int attempt = 0; attempt < 20; attempt++) {
                angle = awayFromEntrance();
                radius = shape.rimRadius(angle) - 0.5;
                int cellX = (int) Math.floor(shape.center() + 0.5 + radius * Math.cos(angle));
                int cellZ = (int) Math.floor(shape.center() + 0.5 + radius * Math.sin(angle));
                if (toWater[cellX][cellZ] >= SOURCE_GAP) {
                    break;
                }
                if (attempt == 19) {
                    return 0;
                }
            }
            x = shape.center() + 0.5 + radius * Math.cos(angle);
            z = shape.center() + 0.5 + radius * Math.sin(angle);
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
        boolean toMountains = !toLake && random.nextInt(100) < 40;
        double amplitude = 0.3 + 0.9 * random.nextDouble();
        double wavelength = 25 + 35 * random.nextDouble();
        double phase = random.nextDouble() * 2 * Math.PI;
        List<double[]> course = new ArrayList<>();
        int id = rivers.size() + 1;
        int count = 0;
        double length = 0;
        int steps = (int) (4 * width / STEP);
        for (int step = 0; step < steps && count < share; step++) {
            if (toLake) {
                double wanted = Math.atan2(lakeZ - z, lakeX - x);
                base += Math.max(-0.03, Math.min(0.03, wrap(wanted - base)));
            } else if (length > LOOK_AHEAD && !(toMountains && length >= MIN_RIVER_LENGTH)
                    && shape.distanceToRim((int) Math.floor(x), (int) Math.floor(z)) < RIM_KEEP) {
                // Rivers run through the valley, not along its rim.
                double wanted = Math.atan2(shape.center() + 0.5 - z, shape.center() + 0.5 - x);
                base += Math.max(-0.05, Math.min(0.05, wrap(wanted - base)));
            }
            double heading = base + amplitude * Math.sin(2 * Math.PI * length / wavelength + phase);
            boolean mayEnd = length >= MIN_RIVER_LENGTH;
            if (!clearAhead(x, z, heading, id, step) && !(mayEnd && reachesMountains(x, z, heading))
                    && !(mayEnd && joinsAhead(x, z, heading, id, step))) {
                // Steer around the obstacle by the smallest free turn, preferring the side towards the center; end
                // where no side is free.
                double toCenter = wrap(Math.atan2(shape.center() + 0.5 - z, shape.center() + 0.5 - x) - heading);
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
                heading = base + amplitude * Math.sin(2 * Math.PI * length / wavelength + phase);
            }
            x += STEP * Math.cos(heading);
            z += STEP * Math.sin(heading);
            length += STEP;
            int cellX = (int) Math.floor(x);
            int cellZ = (int) Math.floor(z);
            if (!shape.contains(cellX, cellZ) || shape.distanceToRim(cellX, cellZ) < 0) {
                break;
            }
            // Within reach of other water the river flows into it.
            boolean joined = mayEnd && isOtherWater(cellX, cellZ, id, step);
            if (lake[cellX][cellZ] && mayEnd) {
                break;
            }
            count += stamp(x, z, id, step);
            course.add(new double[] { x, z, heading });
            if (joined) {
                break;
            }
        }
        if (course.isEmpty()) {
            return count;
        }
        rivers.add(new River(course));
        if (anchor != null && water[(int) anchor[0]][(int) anchor[1]]) {
            fallAnchors.add(anchor);
        }
        return count;
    }

    /** Returns a spring in the valley, away from the mountains and other water, or null if none is found. */
    private double[] spring() {
        float[][] toWater = LavaArenaLayout.distanceToNearest(water, true);
        for (int attempt = 0; attempt < 60; attempt++) {
            int x = random.nextInt(width);
            int z = random.nextInt(width);
            if (isOpen(x, z) && shape.distanceToRim(x, z) >= 12 && toWater[x][z] >= SOURCE_GAP) {
                return new double[] { x + 0.5, z + 0.5 };
            }
        }
        return null;
    }

    /**
     * Returns whether a river may run on along a heading: open valley ahead with room for its width, and no other
     * water, which it would cross or run into.
     */
    private boolean clearAhead(double x, double z, double heading, int id, int step) {
        int aheadX = (int) Math.floor(x + LOOK_AHEAD * Math.cos(heading));
        int aheadZ = (int) Math.floor(z + LOOK_AHEAD * Math.sin(heading));
        return isOpen(aheadX, aheadZ) && shape.distanceToRim(aheadX, aheadZ) >= riverRadius + 1
                && !isOtherWater(aheadX, aheadZ, id, step);
    }

    /** Returns whether a heading leads a river into other water within the open valley. */
    private boolean joinsAhead(double x, double z, double heading, int id, int step) {
        int aheadX = (int) Math.floor(x + LOOK_AHEAD * Math.cos(heading));
        int aheadZ = (int) Math.floor(z + LOOK_AHEAD * Math.sin(heading));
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
        int aheadX = (int) Math.floor(x + LOOK_AHEAD * Math.cos(heading));
        int aheadZ = (int) Math.floor(z + LOOK_AHEAD * Math.sin(heading));
        return shape.contains(aheadX, aheadZ) && shape.distanceToRim(aheadX, aheadZ) < riverRadius + 1
                && entranceDistance[aheadX][aheadZ] >= ENTRANCE_GAP;
    }

    /**
     * Marks the river's water around a point of its course, its width varying a little along the way.
     *
     * @return the new water columns
     */
    private int stamp(double x, double z, int id, int step) {
        double radius = Math.max(1, riverRadius * (0.85 + 0.3 * layout.noise(42, x / 12.0, z / 12.0)));
        int count = 0;
        for (int cellX = (int) Math.floor(x - radius); cellX <= (int) Math.floor(x + radius); cellX++) {
            for (int cellZ = (int) Math.floor(z - radius); cellZ <= (int) Math.floor(z + radius); cellZ++) {
                double dx = cellX + 0.5 - x;
                double dz = cellZ + 0.5 - z;
                if (dx * dx + dz * dz <= radius * radius && isOpen(cellX, cellZ)
                        && shape.distanceToRim(cellX, cellZ) >= 0 && !water[cellX][cellZ]) {
                    water[cellX][cellZ] = true;
                    owner[cellX][cellZ] = id;
                    ownerStep[cellX][cellZ] = step;
                    count++;
                }
            }
        }
        return count;
    }

    /** Lays bridges until no larger piece of ground is cut off from the arrival, as far as a bridge can reach it. */
    private void connect() {
        for (int round = 0; round < 64; round++) {
            boolean[][] reached = reach();
            boolean[][] pocket = pockets(reached);
            Bridge found = null;
            search:
            for (River river : rivers) {
                for (int i = 0; i < river.course().size(); i += 4) {
                    Bridge bridge = plan(river.course().get(i));
                    if (bridge != null && joins(bridge, reached, pocket)) {
                        found = bridge;
                        break search;
                    }
                }
            }
            if (found == null) {
                return;
            }
            build(found);
        }
    }

    /**
     * Lays further bridges where the way on foot between a river's banks is long: around its end, its source or
     * over the mountains' foot, where a waterfall may block it.
     */
    private void spaceBridges() {
        for (River river : rivers) {
            List<double[]> course = river.course();
            for (int i = 0; i < course.size(); i += 4) {
                double[] point = course.get(i);
                if (nearBridge(point)) {
                    continue;
                }
                Bridge bridge = plan(point);
                if (bridge != null && detour(bridge) > MAX_DETOUR) {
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
            if (walked > length + MAX_DETOUR) {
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

    private boolean nearBridge(double[] point) {
        for (int[] middle : bridgeMiddles) {
            if (Math.hypot(middle[0] + 0.5 - point[0], middle[1] + 0.5 - point[1]) < 0.6 * BRIDGE_SPACING) {
                return true;
            }
        }
        return false;
    }

    /**
     * Plans a bridge across the river at a point of its course, along the axis closest to straight across, or returns
     * null if no bridge fits there: it must start and end on dry ground on every lane, inside the interior and away
     * from the lake and the entrance, with open valley ground beyond each end, away from the rim.
     */
    private Bridge plan(double[] point) {
        double acrossX = -Math.sin(point[2]);
        double acrossZ = Math.cos(point[2]);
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
                if (!shape.contains(x, z) || shape.distanceToRim(x, z) < 0 || lake[x][z] || deck[x][z]
                        || layout.entrance().kind(x, z) != LavaArenaEntrance.OPEN || end && water[x][z]) {
                    return null;
                }
            }
        }
        // Each end needs open valley ground on its bank; near the rim the mountains' foot leads around the river.
        for (int lane = FIRST_LANE; lane <= LAST_LANE; lane++) {
            for (int beyond = 0; beyond <= BANK_ROOM; beyond++) {
                for (int along : new int[] { from - beyond, to + beyond }) {
                    int x = bridge.x(along, lane);
                    int z = bridge.z(along, lane);
                    if (!shape.contains(x, z) || shape.distanceToRim(x, z) < RIM_ROOM || water[x][z]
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
            double cos = Math.cos(anchor[2]);
            double sin = Math.sin(anchor[2]);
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
