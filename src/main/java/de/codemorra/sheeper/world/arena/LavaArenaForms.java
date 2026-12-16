package de.codemorra.sheeper.world.arena;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Places the further lava forms of a lava arena in its data stage: side lakes, rivers near the edge with rock bridges,
 * and small lava puddles all over the floor. Each seed shows each enabled form with a fixed chance, at least one of
 * them, and splits the requested share between them; what the chosen forms cannot hold overflows to the other enabled forms, side lakes
 * first. Forms keep walkable ground between each other, the crater lake and the entrance. Lakes and rivers lie up to
 * two blocks above the crater lake, each at its own level.
 * <p>
 * Some side lakes reach the mountain edge. Each of them and the short arms by which every river reaches the rim, one
 * or more per river, become anchors of {@link LavaArenaFalls}; the way of each lavafall from there into the mountains
 * is kept clear of the entrance and of river ends. Each end of an open river either flows into the mountain or ends
 * rounded on the floor.
 */
final class LavaArenaForms {
    /** Walkable ground kept between lakes, rivers and the crater lake. */
    private static final int GAP = 4;
    /** Walkable ground kept around a puddle. */
    private static final int PUDDLE_GAP = 3;
    /**
     * Puddles lie on flat floor, beyond the banks that slope down to other lava and beyond the crater lake's rim wall,
     * so they sit flush in the floor rather than cut into a slope.
     */
    private static final int PUDDLE_BANK_GAP = 7;
    private static final int PUDDLE_CRATER_GAP = 13;
    /** Lava keeps three blocks of floor free around the stairway, its apron and the cave. */
    private static final int ENTRANCE_GAP = 4;
    /** Each chosen form receives at least this share of the requested lava, in percent. */
    private static final int MIN_FORM_SHARE = 25;
    /** Chance in percent that a seed shows an enabled form; one enabled form always appears. */
    private static final int FORM_CHANCE = 75;
    /** Samples of a ring river's course: two per degree. */
    private static final int RING_SAMPLES = 720;
    private static final int MAX_LEVEL_OFFSET = 2;
    private static final int MIN_RIVER_ARC = 30;
    private static final int MAX_RIVER_WIDTH = 6;
    /** Blocks over which a river turns from its course to the mountain edge at either end. */
    private static final int RIVER_RAMP = 10;
    private static final double BRIDGE_SPACING = 28;
    private static final int PUDDLE_SPAN = 4;
    private static final int MIN_PUDDLE = 4;
    /** Chance in percent that a side lake reaches the mountain edge and receives a lavafall. */
    private static final int MOUNTAIN_LAKE_CHANCE = 40;
    /**
     * On the island side lakes keep this far from the rim, beyond which the shore sinks to the sea; elsewhere floor
     * lakes keep {@link #FLOOR_LAKE_RIM}.
     */
    private static final int ISLAND_LAKE_RIM = 6;
    private static final int FLOOR_LAKE_RIM = 3;
    /** Distance from the rim within which a lake column counts as reaching the mountain edge. */
    static final double MOUNTAIN_EDGE = 1;
    /** Half width of a river's arm to the rim. */
    private static final double ARM_HALF_WIDTH = 1.2;
    /** A river gets one arm with a lavafall plus up to one more per this many blocks of its length. */
    private static final double ARM_SPACING = 90;
    /**
     * How far a lavafall may reach into the mountain: across the widest foot slope and the whole wall up to the crest.
     */
    static final int MAX_FALL_DEPTH = LavaArenaLayout.FOOT_WIDTH + LavaArenaLayout.WALL_WIDTH + 2;
    /** Entrance clearance of a lavafall's way: its own gap plus room for a second column beside it. */
    private static final int FALL_ENTRANCE_GAP = ENTRANCE_GAP + 1;

    private enum Kind {
        RIVER, LAKES, PUDDLES
    }

    private final ArenaShape shape;
    private final int width;
    private final SplittableRandom random;
    private final boolean[][] craterLake;
    private final boolean[][] lava;
    private final boolean[][] sideLake;
    private final boolean[][] puddle;
    private final short[][] level;
    private final boolean[][] notch;
    private final boolean[][] bridge;
    private final float[][] entranceDistance;
    private final float[][] footWidth;
    /** The middle of the stairway's apron, where a ring river's bridge leads into the arena. */
    private final double apronX;
    private final double apronZ;
    private final boolean[][] obstacle;
    /** Obstacles except side lakes: side lakes may grow into each other. */
    private final boolean[][] lakeObstacle;
    private float[][] room;
    private float[][] lakeRoom;
    /** Distances to lava with banks (lakes, rivers, notches) and to puddles. */
    private float[][] bankRoom;
    private float[][] puddleRoom;
    private final float[][] craterRoom;
    /** Whether puddles were added since the distances were computed. */
    private boolean roomOutdated;
    /** Marks the columns of the current lake fill without clearing an array per attempt. */
    private final int[][] stamp;
    private int stampId;
    private final int minLake;
    private final int maxLake;
    private int shortfall;
    private int tolerance;
    /** Lavafall anchors: x and z of a lava column at the mountain edge and the angle of the way into the mountain. */
    private final List<double[]> fallAnchors = new ArrayList<>();

    /**
     * @param craterLake the crater lake's columns
     * @param entranceDistance each column's distance to the nearest entrance column
     * @param footWidth how far the walkable foot slope reaches into the mountain at each column
     * @param entrance the portal cave and stairway
     * @param base the columns that the further lava share refers to: the interior outside the crater lake
     */
    LavaArenaForms(ArenaShape shape, boolean[][] craterLake, float[][] entranceDistance, float[][] footWidth,
            LavaArenaEntrance entrance, LavaTerrain terrain, long seed, int base) {
        this.shape = shape;
        this.craterLake = craterLake;
        this.entranceDistance = entranceDistance;
        this.footWidth = footWidth;
        width = shape.width();
        random = new SplittableRandom(seed ^ 0x5c4a1f0b2d93e687L);
        lava = new boolean[width][width];
        sideLake = new boolean[width][width];
        puddle = new boolean[width][width];
        level = new short[width][width];
        notch = new boolean[width][width];
        bridge = new boolean[width][width];
        obstacle = new boolean[width][width];
        lakeObstacle = new boolean[width][width];
        stamp = new int[width][width];
        craterRoom = LavaArenaLayout.distanceToNearest(craterLake, true);
        double sumX = 0;
        double sumZ = 0;
        int aprons = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (shape.contains(x, z) && entrance.kind(x, z) == LavaArenaEntrance.APRON) {
                    sumX += x;
                    sumZ += z;
                    aprons++;
                }
            }
        }
        apronX = aprons > 0 ? sumX / aprons : shape.center();
        apronZ = aprons > 0 ? sumZ / aprons : shape.center();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                obstacle[x][z] = craterLake[x][z];
                lakeObstacle[x][z] = obstacle[x][z];
            }
        }
        // Lakes grow with the arena, so a large arena holds more of them rather than a few huge ones.
        minLake = Math.max(30, shape.area() / 200);
        maxLake = Math.max(minLake + 10, shape.area() / 60);
        updateRoom();
        if (terrain.hasFurtherLava()) {
            place(terrain, (int) Math.round(terrain.lavaPercent() / 100.0 * base),
                    (int) Math.floor(LavaArenaLimits.LAVA_PERCENT_TOLERANCE / 100.0 * base));
        }
    }

    /** Returns whether a column holds lava of a side lake, a river or a puddle inside the arena. */
    boolean isLava(int x, int z) {
        return lava[x][z];
    }

    /** Returns the y of the top lava block of a lake, river or notch column; puddles take the floor's height. */
    int levelAt(int x, int z) {
        return level[x][z];
    }

    /** Returns whether a column holds lava of a puddle, whose level the layout sets from the floor around it. */
    boolean isPuddle(int x, int z) {
        return puddle[x][z];
    }

    /** Returns whether a column is where a river flows one block into the mountain, below rock. */
    boolean isNotch(int x, int z) {
        return notch[x][z];
    }

    /** Returns whether a column is a rock bridge over a river. */
    boolean isBridge(int x, int z) {
        return bridge[x][z];
    }

    /** Returns how many requested lava columns the enabled forms could not hold beyond the tolerance; usually 0. */
    int shortfall() {
        return shortfall;
    }

    /**
     * Returns the lavafall anchors: x and z of a lava column at the mountain edge, and the angle around the arena's
     * center along which the lavafall's way leads from it into the mountain.
     */
    List<double[]> fallAnchors() {
        return fallAnchors;
    }

    /** Returns whether the way of a lavafall from the rim along an angle into the mountain is clear. */
    private boolean fallClear(double angle) {
        double radius = shape.rimRadius(angle) - 0.5;
        return fallClear((int) Math.floor(shape.center() + 0.5 + radius * StrictMath.cos(angle)),
                (int) Math.floor(shape.center() + 0.5 + radius * StrictMath.sin(angle)), angle);
    }

    /**
     * Returns whether the way of a lavafall from an anchor up into the mountain, as {@link LavaArenaFalls} traces it,
     * keeps clear of the entrance and of river ends in the mountain, up to its highest spring on the crest.
     */
    private boolean fallClear(int anchorX, int anchorZ, double angle) {
        if (anchorX < 0 || anchorZ < 0 || anchorX >= width || anchorZ >= width) {
            return false;
        }
        List<int[]> way = LavaArenaFalls.trace(shape, footWidth, anchorX, anchorZ, angle,
                LavaArenaLayout.WALL_WIDTH + 1, 0);
        if (way == null) {
            return false;
        }
        for (int[] column : way) {
            int x = column[0];
            int z = column[1];
            if (x < 1 || z < 1 || x >= width - 1 || z >= width - 1 || entranceDistance[x][z] < FALL_ENTRANCE_GAP) {
                return false;
            }
            for (int[] step : new int[][] { { 0, 0 }, { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                if (notch[x + step[0]][z + step[1]]) {
                    return false;
                }
            }
        }
        return true;
    }

    private void updateRoom() {
        room = LavaArenaLayout.distanceToNearest(obstacle, true);
        lakeRoom = LavaArenaLayout.distanceToNearest(lakeObstacle, true);
        boolean[][] banked = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                banked[x][z] = (lava[x][z] || notch[x][z]) && !puddle[x][z];
            }
        }
        bankRoom = LavaArenaLayout.distanceToNearest(banked, true);
        puddleRoom = LavaArenaLayout.distanceToNearest(puddle, true);
        roomOutdated = false;
    }

    private void place(LavaTerrain terrain, int target, int tolerance) {
        List<Kind> enabled = new ArrayList<>();
        // Rivers run along a mountain wall; the island and the void lack one, so the other forms take their share.
        ArenaSkeleton skeleton = shape.skeleton();
        if (terrain.rivers() && (skeleton == ArenaSkeleton.MOUNTAINS || skeleton == ArenaSkeleton.CAVE)) {
            enabled.add(Kind.RIVER);
        }
        if (terrain.puddles()) {
            enabled.add(Kind.PUDDLES);
        }
        if (terrain.lakes()) {
            enabled.add(Kind.LAKES);
        }
        if (enabled.isEmpty()) {
            // Only the crater lake remains.
            shortfall = target > tolerance ? target : 0;
            return;
        }
        this.tolerance = tolerance;
        List<Kind> chosen = new ArrayList<>();
        for (Kind kind : enabled) {
            if (random.nextInt(100) < FORM_CHANCE) {
                chosen.add(kind);
            }
        }
        if (chosen.isEmpty()) {
            chosen.add(enabled.get(random.nextInt(enabled.size())));
        }
        // Rivers first, they need the long free stretches along the rim; puddles last, they fill the gaps.
        chosen.sort(null);
        double[] weights = new double[chosen.size()];
        double sum = 0;
        for (int i = 0; i < weights.length; i++) {
            weights[i] = random.nextDouble();
            sum += weights[i];
        }
        int carry = 0;
        for (int i = 0; i < chosen.size(); i++) {
            double share = MIN_FORM_SHARE + (100 - MIN_FORM_SHARE * chosen.size()) * weights[i] / sum;
            int want = (int) Math.round(target * share / 100) + carry;
            carry = want - place(chosen.get(i), want);
        }
        // Overflow to the enabled forms, lakes first, until nothing more fits.
        List<Kind> overflow = new ArrayList<>(enabled);
        overflow.sort((a, b) -> a == Kind.LAKES ? -1 : b == Kind.LAKES ? 1 : a.compareTo(b));
        boolean progress = true;
        while (carry > tolerance && progress) {
            progress = false;
            for (Kind kind : overflow) {
                if (carry <= tolerance) {
                    break;
                }
                int got = place(kind, carry);
                carry -= got;
                progress |= got > 0;
            }
        }
        shortfall = carry > tolerance ? carry : 0;
    }

    /** Places forms of one kind until they hold about {@code want} interior lava columns; returns how many. */
    private int place(Kind kind, int want) {
        if (roomOutdated && kind != Kind.PUDDLES) {
            updateRoom();
        }
        int got = 0;
        while (got < want) {
            int added = switch (kind) {
                case RIVER -> placeRiver(want - got);
                case PUDDLES -> placePuddle(want - got);
                case LAKES -> placeLake(want - got);
            };
            if (added <= 0) {
                break;
            }
            got += added;
        }
        return got;
    }

    private short drawLevel() {
        return (short) (LavaArenaLayout.LAVA_LEVEL + random.nextInt(MAX_LEVEL_OFFSET + 1));
    }

    // Side lakes

    private int placeLake(int remaining) {
        int want = Math.min(remaining, minLake + random.nextInt(maxLake - minLake + 1));
        if (want < minLake / 2) {
            return 0;
        }
        // A lake that cannot reach the mountain edge with a clear way for its lavafall lies on the floor instead. The
        // island's edge is its shore, where no lavafall comes down, so its lakes always lie on the floor.
        boolean island = shape.skeleton() == ArenaSkeleton.ISLAND;
        int got = !island && random.nextInt(100) < MOUNTAIN_LAKE_CHANCE ? placeLake(want, true) : 0;
        return got > 0 ? got : placeLake(want, false);
    }

    /**
     * Places one side lake of about {@code want} columns.
     *
     * @param mountain whether the lake reaches the mountain edge, where a lavafall comes down into it
     * @return the lake's columns, or 0 if it does not fit
     */
    private int placeLake(int want, boolean mountain) {
        int[] center = lakeCenter(mountain, want);
        if (center == null) {
            return 0;
        }
        int centerX = center[0];
        int centerZ = center[1];
        int rimLimit = mountain ? 0 : shape.skeleton() == ArenaSkeleton.ISLAND ? ISLAND_LAKE_RIM : FLOOR_LAKE_RIM;
        double[] outline = LavaArenaLayout.lakeOutline(random);
        double low = 1;
        double high = 3 + 1.5 * Math.sqrt(want);
        double bestRadius = 0;
        int bestCount = -1;
        for (int i = 0; i < 12; i++) {
            double radius = (low + high) / 2;
            int count = fillLake(outline, centerX, centerZ, radius, rimLimit).size();
            // Prefer staying below the request: a further lake can take the rest, but excess cannot be undone.
            boolean better = bestCount < 0 || (count <= want ? bestCount > want || count > bestCount
                    : bestCount > want && count < bestCount);
            if (better) {
                bestRadius = radius;
                bestCount = count;
            }
            if (count < want) {
                low = radius;
            } else {
                high = radius;
            }
        }
        // Small enclosed holes join the lake; a lake that cuts off more floor shrinks until it no longer does.
        boolean[][] best = null;
        for (int i = 0; i < 6 && best == null && bestCount >= minLake / 2; i++) {
            boolean[][] mask = new boolean[width][width];
            for (int[] cell : fillLake(outline, centerX, centerZ, bestRadius, rimLimit)) {
                mask[cell[0]][cell[1]] = true;
            }
            int cut = cutOff(mask, Math.max(4, bestCount / 10));
            if (cut >= 0) {
                best = mask;
                bestCount += cut;
            } else {
                bestRadius *= 0.85;
                bestCount = fillLake(outline, centerX, centerZ, bestRadius, rimLimit).size();
            }
        }
        if (best == null || bestCount < minLake / 2) {
            return 0;
        }
        double[] anchor = mountain ? lakeAnchor(best) : null;
        if (mountain && anchor == null) {
            return 0;
        }
        short surface = drawLevel();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (best[x][z]) {
                    for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                        int nx = x + step[0];
                        int nz = z + step[1];
                        if (nx >= 0 && nz >= 0 && nx < width && nz < width && sideLake[nx][nz]) {
                            // A lake that grows into another one takes its level.
                            surface = level[nx][nz];
                        }
                    }
                }
            }
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (best[x][z]) {
                    lava[x][z] = true;
                    sideLake[x][z] = true;
                    obstacle[x][z] = true;
                }
            }
        }
        levelLakes(best, surface);
        if (anchor != null) {
            fallAnchors.add(anchor);
        }
        updateRoom();
        return bestCount;
    }

    /**
     * Picks the center of a new side lake: the roomiest free spot, with a little randomness, so lakes spread over the
     * free floor. A lake at the mountain lies close enough to the rim to reach it, where a lavafall can come down.
     *
     * @return x and z of the center, or null if no spot is free
     */
    private int[] lakeCenter(boolean mountain, int want) {
        int[] center = null;
        double bestScore = 0;
        double maxRim = 4 + Math.sqrt(want) / 2;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                float rim = shape.distanceToRim(x, z);
                if ((mountain ? rim < 3 || rim > maxRim : rim < 6) || room[x][z] < 2 || lakeRoom[x][z] < GAP + 1
                        || entranceDistance[x][z] < ENTRANCE_GAP + 1 || puddleRoom[x][z] < PUDDLE_BANK_GAP + 1) {
                    continue;
                }
                double score = (mountain ? room[x][z] : Math.min(room[x][z], rim)) + 6 * random.nextDouble();
                if (score > bestScore && (!mountain
                        || fallClear(StrictMath.atan2(z - shape.center(), x - shape.center())))) {
                    bestScore = score;
                    center = new int[] { x, z };
                }
            }
        }
        return center;
    }

    /**
     * Returns the lavafall anchor of a lake at the lake column closest to the rim, or null if the lake does not reach
     * the mountain edge or the lavafall's way from there is not clear.
     */
    private double[] lakeAnchor(boolean[][] lake) {
        int anchorX = -1;
        int anchorZ = -1;
        float nearest = Float.MAX_VALUE;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (lake[x][z] && shape.distanceToRim(x, z) < nearest) {
                    nearest = shape.distanceToRim(x, z);
                    anchorX = x;
                    anchorZ = z;
                }
            }
        }
        if (nearest > MOUNTAIN_EDGE) {
            return null;
        }
        double angle = StrictMath.atan2(anchorZ - shape.center(), anchorX - shape.center());
        return fallClear(anchorX, anchorZ, angle) ? new double[] { anchorX, anchorZ, angle } : null;
    }

    /** Sets every side lake connected to the new lake to one level, so touching lakes never spill into each other. */
    private void levelLakes(boolean[][] added, short surface) {
        boolean[][] reached = new boolean[width][width];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (added[x][z]) {
                    reached[x][z] = true;
                    queue.add(new int[] { x, z });
                }
            }
        }
        while (!queue.isEmpty()) {
            int[] at = queue.removeFirst();
            level[at[0]][at[1]] = surface;
            for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                int x = at[0] + step[0];
                int z = at[1] + step[1];
                if (x >= 0 && z >= 0 && x < width && z < width && !reached[x][z] && sideLake[x][z]) {
                    reached[x][z] = true;
                    queue.add(new int[] { x, z });
                }
            }
        }
    }

    /**
     * Finds the interior ground that lava at the masked columns would cut off from the ground at the entrance, which
     * the layout would seal with lava. The foot slope connects ground, too.
     *
     * @param limit the most columns that may be cut off; they are added to the mask
     * @return the columns added to the mask, or -1 if more than {@code limit} would be cut off
     */
    private int cutOff(boolean[][] mask, int limit) {
        boolean[][] reached = new boolean[width][width];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        // The stairway and its apron, which lava keeps away from.
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (entranceDistance[x][z] == 0 && isGround(mask, x, z)) {
                    queue.add(new int[] { x, z });
                    reached[x][z] = true;
                }
            }
        }
        while (!queue.isEmpty()) {
            int[] at = queue.removeFirst();
            for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                int x = at[0] + step[0];
                int z = at[1] + step[1];
                if (x >= 0 && z >= 0 && x < width && z < width && !reached[x][z] && isGround(mask, x, z)) {
                    reached[x][z] = true;
                    queue.add(new int[] { x, z });
                }
            }
        }
        int cut = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (isGround(mask, x, z) && !reached[x][z] && shape.distanceToRim(x, z) >= 0) {
                    cut++;
                }
            }
        }
        if (cut > limit) {
            return -1;
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (isGround(mask, x, z) && !reached[x][z] && shape.distanceToRim(x, z) >= 0 && touchesOtherLava(x, z)) {
                    // The hole would join the lake to lava at another level.
                    return -1;
                }
            }
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (isGround(mask, x, z) && !reached[x][z] && shape.distanceToRim(x, z) >= 0) {
                    mask[x][z] = true;
                }
            }
        }
        return cut;
    }

    private boolean touchesOtherLava(int x, int z) {
        for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
            int nx = x + step[0];
            int nz = z + step[1];
            if (nx >= 0 && nz >= 0 && nx < width && nz < width
                    && (craterLake[nx][nz] || lava[nx][nz] && !sideLake[nx][nz] || notch[nx][nz])) {
                return true;
            }
        }
        return false;
    }

    /** Returns whether a column is walkable ground as the layout sees it when sealing pockets: interior or foot slope. */
    private boolean isGround(boolean[][] mask, int x, int z) {
        return shape.contains(x, z) && shape.distanceToRim(x, z) >= -footWidth[x][z] && !craterLake[x][z]
                && !lava[x][z] && !mask[x][z];
    }

    /**
     * Fills the lake outline from its center over free columns; returns the filled columns.
     *
     * @param rimLimit the least distance to the rim of a lake column
     */
    private List<int[]> fillLake(double[] outline, int centerX, int centerZ, double radius, int rimLimit) {
        stampId++;
        List<int[]> cells = new ArrayList<>();
        cells.add(new int[] { centerX, centerZ });
        stamp[centerX][centerZ] = stampId;
        for (int i = 0; i < cells.size(); i++) {
            int[] at = cells.get(i);
            for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                int x = at[0] + step[0];
                int z = at[1] + step[1];
                if (x < 0 || z < 0 || x >= width || z >= width || stamp[x][z] == stampId || lava[x][z]
                        || lakeRoom[x][z] < GAP || entranceDistance[x][z] < ENTRANCE_GAP
                        || shape.distanceToRim(x, z) < rimLimit
                        || puddleRoom[x][z] < PUDDLE_BANK_GAP) {
                    continue;
                }
                double angle = StrictMath.atan2(z - centerZ, x - centerX);
                if (StrictMath.hypot(x - centerX, z - centerZ) < radius * LavaArenaLayout.outlineAt(outline, angle)) {
                    stamp[x][z] = stampId;
                    cells.add(new int[] { x, z });
                }
            }
        }
        return cells;
    }

    // Rivers

    private int placeRiver(int want) {
        // Sometimes a ring around the whole arena, if the share allows one; only the mountains enclose it all around.
        if (random.nextBoolean() && shape.skeleton() == ArenaSkeleton.MOUNTAINS) {
            int ring = placeRing(want + tolerance);
            if (ring > 0) {
                return ring;
            }
        }
        // Rivers of varied length: the share makes one long river or several shorter ones.
        int target = random.nextInt(100) < 40 ? want : (int) Math.round(want * (0.35 + 0.4 * random.nextDouble()));
        for (int attempt = 0; attempt < 8; attempt++) {
            double start = random.nextDouble() * 2 * Math.PI;
            int direction = random.nextBoolean() ? 1 : -1;
            double inset = 5 + random.nextInt(4);
            double riverWidth = 3 + random.nextInt(2);
            double[] lattice = lattice();
            long bridgeSeed = random.nextLong();
            short surface = drawLevel();
            boolean startMountain = random.nextBoolean();
            boolean endMountain = random.nextBoolean();
            double feasible = feasibleArc(start, direction, inset, riverWidth);
            if (feasible < MIN_RIVER_ARC) {
                continue;
            }
            if (target / riverWidth > feasible) {
                riverWidth = Math.min(MAX_RIVER_WIDTH, Math.ceil(target / feasible));
            }
            double low = MIN_RIVER_ARC;
            double high = feasible;
            double bestArc = low;
            int bestCount = -1;
            for (int i = 0; i < 14; i++) {
                double arc = (low + high) / 2;
                int count = river(start, direction, inset, riverWidth, arc, lattice, bridgeSeed, surface, startMountain,
                        endMountain, 0);
                if (bestCount < 0 || Math.abs(count - target) < Math.abs(bestCount - target)) {
                    bestCount = count;
                    bestArc = arc;
                }
                if (count < target) {
                    low = arc;
                } else {
                    high = arc;
                }
            }
            int count = river(start, direction, inset, riverWidth, bestArc, lattice, bridgeSeed, surface, startMountain,
                    endMountain, armCount(bestArc));
            if (count < 0) {
                // No arm reaches the rim with a clear way for its lavafall.
                continue;
            }
            updateRoom();
            return count;
        }
        return 0;
    }

    /**
     * Places a river that circles the whole arena near the rim without ends. In front of the stairway it bends
     * around the apron, and a rock bridge there always leads from the apron into the arena.
     *
     * @param limit the most interior lava columns the ring may hold
     * @return the ring's interior lava columns, or 0 if no ring fits
     */
    private int placeRing(int limit) {
        double inset = 5 + random.nextInt(4);
        double riverWidth = 3 + random.nextInt(2);
        long bridgeSeed = random.nextLong();
        short surface = drawLevel();
        double perimeter = 0;
        for (int i = 0; i < RING_SAMPLES; i++) {
            perimeter += (shape.rimRadius(2 * Math.PI * i / RING_SAMPLES) - inset) * 2 * Math.PI / RING_SAMPLES;
        }
        // Lattices as long as the ring's features, so the wobble closes seamlessly.
        double[] depthLattice = Arrays.copyOf(lattice(), Math.max(3, Math.min(64, (int) Math.round(perimeter / 15))));
        double[] widthLattice = Arrays.copyOf(lattice(), Math.max(3, Math.min(64, (int) Math.round(perimeter / 9))));
        double clear = riverWidth / 2 + 0.6 + ENTRANCE_GAP;
        double[] base = new double[RING_SAMPLES];
        double[] bend = new double[RING_SAMPLES];
        for (int i = 0; i < RING_SAMPLES; i++) {
            double angle = 2 * Math.PI * i / RING_SAMPLES;
            double turn = (double) i / RING_SAMPLES;
            base[i] = shape.rimRadius(angle) - inset
                    - 1.5 * (noise(depthLattice, turn * depthLattice.length) * 2 - 1);
            // Moves the course inwards until it keeps clear of the stairway and its apron.
            while (true) {
                int x = (int) Math.round(shape.center() + (base[i] - bend[i]) * StrictMath.cos(angle));
                int z = (int) Math.round(shape.center() + (base[i] - bend[i]) * StrictMath.sin(angle));
                if (x < 0 || z < 0 || x >= width || z >= width || base[i] - bend[i] < base[i] / 2) {
                    return 0;
                }
                if (entranceDistance[x][z] >= clear) {
                    break;
                }
                bend[i] += 0.5;
            }
        }
        // The bend widens to both sides, so the river curves around the apron instead of kinking.
        double[] smooth = new double[RING_SAMPLES];
        for (int i = 0; i < RING_SAMPLES; i++) {
            for (int j = 0; j < RING_SAMPLES; j++) {
                int steps = Math.abs(i - j);
                double arc = Math.min(steps, RING_SAMPLES - steps) * 2 * Math.PI / RING_SAMPLES * base[i];
                smooth[i] = Math.max(smooth[i], bend[j] - 0.6 * arc);
            }
        }
        List<double[]> course = new ArrayList<>();
        double along = 0;
        double entranceAlong = 0;
        double nearest = Double.MAX_VALUE;
        double previousX = 0;
        double previousZ = 0;
        for (int i = 0; i <= RING_SAMPLES; i++) {
            int index = i % RING_SAMPLES;
            double angle = 2 * Math.PI * index / RING_SAMPLES;
            double radius = base[index] - smooth[index];
            double cx = shape.center() + radius * StrictMath.cos(angle);
            double cz = shape.center() + radius * StrictMath.sin(angle);
            int x = (int) Math.round(cx);
            int z = (int) Math.round(cz);
            if (shape.distanceToRim(x, z) < 1 || room[x][z] < riverWidth / 2 + GAP) {
                return 0;
            }
            if (i > 0) {
                along += StrictMath.hypot(cx - previousX, cz - previousZ);
            }
            previousX = cx;
            previousZ = cz;
            // The bridge lies where the course passes closest to the apron.
            double apart = StrictMath.hypot(cx - apronX, cz - apronZ);
            if (i < RING_SAMPLES && apart < nearest) {
                nearest = apart;
                entranceAlong = along;
            }
            if (i < RING_SAMPLES) {
                double half = riverWidth / 2
                        + 0.6 * (noise(widthLattice, (double) index / RING_SAMPLES * widthLattice.length) * 2 - 1);
                course.add(new double[] { cx, cz, along, half, 0 });
            }
        }
        double length = along;
        SplittableRandom bridgeRandom = new SplittableRandom(bridgeSeed);
        int bridges = Math.max(2, (int) Math.round(length / BRIDGE_SPACING));
        double[] bridgeAt = new double[bridges];
        double[] bridgeWidth = new double[bridges];
        bridgeAt[0] = entranceAlong;
        bridgeWidth[0] = 3;
        for (int i = 1; i < bridges; i++) {
            bridgeAt[i] = entranceAlong + length * i / bridges + (bridgeRandom.nextDouble() - 0.5) * 6;
            bridgeWidth[i] = 2 + bridgeRandom.nextInt(2);
        }
        List<Double> arms = addArms(course, length, true, bridgeAt, armCount(length));
        if (arms.isEmpty()) {
            return 0;
        }
        int count = rasterize(course, length, true, bridgeAt, bridgeWidth, surface, false, arms, false, false);
        if (count > limit) {
            return 0;
        }
        rasterize(course, length, true, bridgeAt, bridgeWidth, surface, true, arms, false, false);
        updateRoom();
        return count;
    }

    /** Draws how many arms with a lavafall a river of the given length wants: one, plus more on long rivers. */
    private int armCount(double length) {
        return 1 + random.nextInt(1 + (int) (length / ARM_SPACING));
    }

    /**
     * Adds short arms to a river's course that lead from the river straight to the rim, where lavafalls come down.
     * Each lies midway between two bridges, or between an open river's end and its outer bridge, where its way into
     * the mountain is clear. A ring's arms lie as far from the entrance's bridge as possible.
     *
     * @param course the river's course; the arms' points are appended, marked with the arm's number from 1
     * @param length the course's length; for an open river without its ramps
     * @param bridgeAt the bridges' positions along the course; for a ring the entrance's bridge first
     * @param wanted the most arms to add
     * @return the angles of the added arms around the arena's center, in the order of their numbers; empty if none
     *         fits
     */
    private List<Double> addArms(List<double[]> course, double length, boolean ring, double[] bridgeAt, int wanted) {
        List<Double> middles = new ArrayList<>();
        if (ring) {
            for (int i = 0; i < bridgeAt.length; i++) {
                double next = i + 1 < bridgeAt.length ? bridgeAt[i + 1] : bridgeAt[0] + length;
                middles.add(((bridgeAt[i] + next) / 2 % length + length) % length);
            }
            double entranceAlong = bridgeAt[0];
            middles.sort((a, b) -> Double.compare(ringApart(b, entranceAlong, length),
                    ringApart(a, entranceAlong, length)));
        } else {
            double[] stops = new double[bridgeAt.length + 2];
            stops[stops.length - 1] = length;
            System.arraycopy(bridgeAt, 0, stops, 1, bridgeAt.length);
            Arrays.sort(stops);
            for (int i = 0; i + 1 < stops.length; i++) {
                middles.add((stops[i] + stops[i + 1]) / 2);
            }
            for (int i = middles.size() - 1; i > 0; i--) {
                int j = random.nextInt(i + 1);
                middles.set(i, middles.set(j, middles.get(i)));
            }
        }
        List<double[]> river = new ArrayList<>(course);
        List<Double> angles = new ArrayList<>();
        for (double middle : middles) {
            if (angles.size() >= wanted) {
                break;
            }
            double[] junction = null;
            for (double[] point : river) {
                double apart = ring ? ringApart(point[2], middle, length) : Math.abs(point[2] - middle);
                if (junction == null || apart < (ring ? ringApart(junction[2], middle, length)
                        : Math.abs(junction[2] - middle))) {
                    junction = point;
                }
            }
            double angle = StrictMath.atan2(junction[1] - shape.center(), junction[0] - shape.center());
            if (!fallClear(angle)) {
                continue;
            }
            List<double[]> arm = new ArrayList<>();
            boolean fits = true;
            double end = shape.rimRadius(angle) + 1;
            for (double radius = StrictMath.hypot(junction[0] - shape.center(), junction[1] - shape.center());
                    radius <= end && fits; radius += 0.5) {
                double cx = shape.center() + radius * StrictMath.cos(angle);
                double cz = shape.center() + radius * StrictMath.sin(angle);
                int x = (int) Math.round(cx);
                int z = (int) Math.round(cz);
                fits = entranceDistance[x][z] >= ARM_HALF_WIDTH + ENTRANCE_GAP
                        && (shape.distanceToRim(x, z) < 0 || room[x][z] >= ARM_HALF_WIDTH + GAP);
                arm.add(new double[] { cx, cz, junction[2], ARM_HALF_WIDTH, angles.size() + 1 });
            }
            if (fits) {
                course.addAll(arm);
                angles.add(angle);
            }
        }
        return angles;
    }

    /** Returns the distance between two positions along a ring of the given length. */
    private static double ringApart(double a, double b, double length) {
        double apart = Math.abs(a - b) % length;
        return Math.min(apart, length - apart);
    }

    /**
     * Returns the longest course, without its two ramps, that a river starting at an angle can follow along the rim
     * without coming close to other lava or the entrance.
     */
    private double feasibleArc(double start, int direction, double inset, double riverWidth) {
        double length = 0;
        double angle = start;
        double limit = 2 * Math.PI * shape.rimRadius(start);
        while (length < limit) {
            double radius = shape.rimRadius(angle) - inset;
            int x = (int) Math.round(shape.center() + radius * StrictMath.cos(angle));
            int z = (int) Math.round(shape.center() + radius * StrictMath.sin(angle));
            if (x < 0 || z < 0 || x >= width || z >= width || shape.distanceToRim(x, z) < 1
                    || room[x][z] < riverWidth / 2 + GAP || entranceDistance[x][z] < riverWidth / 2 + ENTRANCE_GAP
                    || !shape.wallAtRim(angle, inset + riverWidth)) {
                break;
            }
            length++;
            angle += direction / Math.max(4, radius);
        }
        return length - 2 * RIVER_RAMP;
    }

    /**
     * Lays out a river: it follows the rim at the inset over {@code arc} blocks. Each end either turns to the mountain
     * edge, where its lava reaches one block into the mountain, or ends rounded on the floor. Rock bridges cross it at
     * intervals, and arms lead to the rim for its lavafalls.
     *
     * @param startMountain whether the start end flows into the mountain
     * @param endMountain whether the far end flows into the mountain
     * @param arms the most arms with a lavafall; 0 to only count the river's interior lava without keeping it
     * @return the interior lava columns, or -1 if the river should be kept but no arm fits
     */
    private int river(double start, int direction, double inset, double riverWidth, double arc, double[] lattice,
            long bridgeSeed, short surface, boolean startMountain, boolean endMountain, int arms) {
        SplittableRandom bridgeRandom = new SplittableRandom(bridgeSeed);
        int bridges = Math.max(1, (int) Math.round(arc / BRIDGE_SPACING));
        double[] bridgeAt = new double[bridges];
        double[] bridgeWidth = new double[bridges];
        for (int i = 0; i < bridges; i++) {
            bridgeAt[i] = arc * (i + 0.5) / bridges + (bridgeRandom.nextDouble() - 0.5) * 6;
            bridgeWidth[i] = 2 + bridgeRandom.nextInt(2);
        }
        List<double[]> course = new ArrayList<>();
        // The river, ramps included, lies within the stretch that feasibleArc checked from the start on.
        double angle = start;
        for (double s = startMountain ? -RIVER_RAMP : 0; s <= arc + (endMountain ? RIVER_RAMP : 0); s += 0.5) {
            double depth;
            if (s < 0) {
                depth = lerp(-1, inset, smooth((s + RIVER_RAMP) / RIVER_RAMP));
            } else if (s > arc) {
                depth = lerp(inset, -1, smooth((s - arc) / RIVER_RAMP));
            } else {
                depth = inset + 1.5 * (noise(lattice, s / 15) * 2 - 1);
            }
            double radius = shape.rimRadius(angle) - depth;
            double half = riverWidth / 2 + 0.6 * (noise(lattice, 40 + s / 9) * 2 - 1);
            course.add(new double[] { shape.center() + radius * StrictMath.cos(angle),
                    shape.center() + radius * StrictMath.sin(angle), s, half, 0 });
            angle += direction * 0.5 / Math.max(4, shape.rimRadius(angle) - inset);
        }
        if (arms == 0) {
            return rasterize(course, arc, false, bridgeAt, bridgeWidth, surface, false, List.of(), false, false);
        }
        List<Double> angles = addArms(course, arc, false, bridgeAt, arms);
        if (angles.isEmpty()) {
            return -1;
        }
        return rasterize(course, arc, false, bridgeAt, bridgeWidth, surface, true, angles, startMountain, endMountain);
    }

    /**
     * Turns a river's course into lava columns and bridges.
     *
     * @param course points of the course: x, z, position along it, half width, and the number of the arm from 1 or 0
     * @param length the course's length between its ramps; for a ring its whole length
     * @param ring whether the course closes on itself, without ends
     * @param apply whether to keep the river and anchor its lavafalls; otherwise only its interior lava is counted
     * @param fallAngles per arm, the angle along which its lavafall's way leads into the mountain
     * @param startNotch whether the start end reaches one block into the mountain
     * @param endNotch whether the far end reaches one block into the mountain
     * @return the interior lava columns
     */
    private int rasterize(List<double[]> course, double length, boolean ring, double[] bridgeAt, double[] bridgeWidth,
            short surface, boolean apply, List<Double> fallAngles, boolean startNotch, boolean endNotch) {
        float[][] best = new float[width][width];
        float[][] along = new float[width][width];
        int[][] arm = new int[width][width];
        for (float[] row : best) {
            Arrays.fill(row, Float.MAX_VALUE);
        }
        for (double[] point : course) {
            double cx = point[0];
            double cz = point[1];
            double half = point[3];
            int reach = (int) Math.ceil(half) + 1;
            for (int x = (int) Math.floor(cx) - reach; x <= (int) Math.ceil(cx) + reach; x++) {
                for (int z = (int) Math.floor(cz) - reach; z <= (int) Math.ceil(cz) + reach; z++) {
                    if (x < 0 || z < 0 || x >= width || z >= width) {
                        continue;
                    }
                    float outside = (float) (StrictMath.hypot(x - cx, z - cz) - half);
                    if (outside < best[x][z]) {
                        best[x][z] = outside;
                        along[x][z] = (float) point[2];
                        arm[x][z] = (int) point[4];
                    }
                }
            }
        }
        int count = 0;
        int[][] anchors = new int[fallAngles.size()][];
        float[] nearest = new float[fallAngles.size()];
        Arrays.fill(nearest, Float.MAX_VALUE);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                // Each column keeps its distance to other forms, so a river's end never touches lava at another level.
                if (best[x][z] > 0 || room[x][z] < GAP || entranceDistance[x][z] < ENTRANCE_GAP) {
                    continue;
                }
                float rim = shape.distanceToRim(x, z);
                if (rim < 0) {
                    // An open river's end may reach into the mountain, by one block below the rock.
                    boolean notched = along[x][z] < 0 ? startNotch : along[x][z] > length && endNotch;
                    if (apply && !ring && notched && rim >= -1) {
                        notch[x][z] = true;
                        level[x][z] = surface;
                        obstacle[x][z] = true;
                        lakeObstacle[x][z] = true;
                    }
                    continue;
                }
                boolean isBridge = false;
                for (int i = 0; i < bridgeAt.length; i++) {
                    double apart = Math.abs(along[x][z] - bridgeAt[i]);
                    if (ring) {
                        apart = Math.abs(apart % length);
                        apart = Math.min(apart, length - apart);
                    }
                    isBridge |= apart < bridgeWidth[i] / 2;
                }
                isBridge &= ring || along[x][z] >= 0 && along[x][z] <= length;
                if (!isBridge) {
                    count++;
                    int number = arm[x][z];
                    if (number > 0 && rim < nearest[number - 1]) {
                        nearest[number - 1] = rim;
                        anchors[number - 1] = new int[] { x, z };
                    }
                }
                if (apply) {
                    lava[x][z] = !isBridge;
                    bridge[x][z] = isBridge;
                    level[x][z] = surface;
                    obstacle[x][z] = true;
                    lakeObstacle[x][z] = true;
                }
            }
        }
        for (int i = 0; apply && i < anchors.length; i++) {
            if (anchors[i] != null) {
                fallAnchors.add(new double[] { anchors[i][0], anchors[i][1], fallAngles.get(i) });
            }
        }
        return count;
    }

    // Puddles

    /** Places one puddle of at most 4 × 4 blocks with a natural outline at a random free spot. */
    private int placePuddle(int remaining) {
        for (int attempt = 0; attempt < 60; attempt++) {
            int originX = random.nextInt(width - PUDDLE_SPAN);
            int originZ = random.nextInt(width - PUDDLE_SPAN);
            boolean[][] cells = puddleShape();
            int count = 0;
            boolean fits = true;
            for (int dx = 0; dx < PUDDLE_SPAN && fits; dx++) {
                for (int dz = 0; dz < PUDDLE_SPAN && fits; dz++) {
                    if (cells[dx][dz]) {
                        int x = originX + dx;
                        int z = originZ + dz;
                        fits = shape.distanceToRim(x, z) >= 2 && isClear(x, z) && bankRoom[x][z] >= PUDDLE_BANK_GAP
                                && craterRoom[x][z] >= PUDDLE_CRATER_GAP;
                        count++;
                    }
                }
            }
            if (!fits || count > remaining + MIN_PUDDLE) {
                continue;
            }
            for (int dx = 0; dx < PUDDLE_SPAN; dx++) {
                for (int dz = 0; dz < PUDDLE_SPAN; dz++) {
                    if (cells[dx][dz]) {
                        int x = originX + dx;
                        int z = originZ + dz;
                        lava[x][z] = true;
                        puddle[x][z] = true;
                        obstacle[x][z] = true;
                        lakeObstacle[x][z] = true;
                    }
                }
            }
            // Puddles check their surroundings directly, so the distances are only refreshed for other forms.
            roomOutdated = true;
            return count;
        }
        return 0;
    }

    /** Returns whether no obstacle lies closer to a column than {@link #PUDDLE_GAP}. */
    private boolean isClear(int x, int z) {
        if (room[x][z] < PUDDLE_GAP || entranceDistance[x][z] < ENTRANCE_GAP) {
            return false;
        }
        for (int dx = -PUDDLE_GAP + 1; dx < PUDDLE_GAP; dx++) {
            for (int dz = -PUDDLE_GAP + 1; dz < PUDDLE_GAP; dz++) {
                int nx = x + dx;
                int nz = z + dz;
                if (nx >= 0 && nz >= 0 && nx < width && nz < width && obstacle[nx][nz]
                        && StrictMath.hypot(dx, dz) < PUDDLE_GAP) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Draws a connected puddle outline inside a 4 × 4 box: inner cells are likely, corners rare, and the outline
     * never fills a whole rectangle.
     */
    private boolean[][] puddleShape() {
        while (true) {
            boolean[][] cells = new boolean[PUDDLE_SPAN][PUDDLE_SPAN];
            for (int dx = 0; dx < PUDDLE_SPAN; dx++) {
                for (int dz = 0; dz < PUDDLE_SPAN; dz++) {
                    double distance = StrictMath.hypot(dx - 1.5, dz - 1.5);
                    cells[dx][dz] = random.nextDouble() < 1.15 - 0.45 * distance;
                }
            }
            // Keep the part connected to an inner cell.
            boolean[][] kept = new boolean[PUDDLE_SPAN][PUDDLE_SPAN];
            int startX = 1 + random.nextInt(2);
            int startZ = 1 + random.nextInt(2);
            if (!cells[startX][startZ]) {
                continue;
            }
            ArrayDeque<int[]> queue = new ArrayDeque<>();
            queue.add(new int[] { startX, startZ });
            kept[startX][startZ] = true;
            int count = 1;
            int minX = startX;
            int maxX = startX;
            int minZ = startZ;
            int maxZ = startZ;
            while (!queue.isEmpty()) {
                int[] at = queue.removeFirst();
                for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                    int x = at[0] + step[0];
                    int z = at[1] + step[1];
                    if (x >= 0 && z >= 0 && x < PUDDLE_SPAN && z < PUDDLE_SPAN && cells[x][z] && !kept[x][z]) {
                        kept[x][z] = true;
                        count++;
                        minX = Math.min(minX, x);
                        maxX = Math.max(maxX, x);
                        minZ = Math.min(minZ, z);
                        maxZ = Math.max(maxZ, z);
                        queue.add(new int[] { x, z });
                    }
                }
            }
            boolean rectangle = count == (maxX - minX + 1) * (maxZ - minZ + 1);
            // Ground enclosed by the puddle would be unreachable: every free cell must reach the box's border.
            boolean[][] open = new boolean[PUDDLE_SPAN][PUDDLE_SPAN];
            ArrayDeque<int[]> border = new ArrayDeque<>();
            for (int dx = 0; dx < PUDDLE_SPAN; dx++) {
                for (int dz = 0; dz < PUDDLE_SPAN; dz++) {
                    boolean edge = dx == 0 || dz == 0 || dx == PUDDLE_SPAN - 1 || dz == PUDDLE_SPAN - 1;
                    if (edge && !kept[dx][dz]) {
                        open[dx][dz] = true;
                        border.add(new int[] { dx, dz });
                    }
                }
            }
            while (!border.isEmpty()) {
                int[] at = border.removeFirst();
                for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                    int x = at[0] + step[0];
                    int z = at[1] + step[1];
                    if (x >= 0 && z >= 0 && x < PUDDLE_SPAN && z < PUDDLE_SPAN && !kept[x][z] && !open[x][z]) {
                        open[x][z] = true;
                        border.add(new int[] { x, z });
                    }
                }
            }
            boolean hole = false;
            for (int dx = 0; dx < PUDDLE_SPAN; dx++) {
                for (int dz = 0; dz < PUDDLE_SPAN; dz++) {
                    hole |= !kept[dx][dz] && !open[dx][dz];
                }
            }
            if (count >= MIN_PUDDLE && !rectangle && !hole) {
                return kept;
            }
        }
    }

    // Noise

    /** Draws the lattice of a smooth one-dimensional noise curve. */
    private double[] lattice() {
        double[] values = new double[64];
        for (int i = 0; i < values.length; i++) {
            values[i] = random.nextDouble();
        }
        return values;
    }

    /** Smooth noise in [0, 1) with a feature size of one lattice step; wraps after the lattice length. */
    private static double noise(double[] lattice, double position) {
        double wrapped = Math.floorMod((long) Math.floor(position), lattice.length) + (position - Math.floor(position));
        int lower = (int) Math.floor(wrapped);
        return lerp(lattice[lower], lattice[(lower + 1) % lattice.length], smooth(wrapped - lower));
    }

    private static double smooth(double t) {
        double clamped = Math.max(0, Math.min(1, t));
        return clamped * clamped * (3 - 2 * clamped);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }
}
