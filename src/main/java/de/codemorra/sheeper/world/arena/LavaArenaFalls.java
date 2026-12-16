package de.codemorra.sheeper.world.arena;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/**
 * The lavafalls of a lava arena in its data stage. Each one springs from the mountain wall or from the crest and
 * cascades in a groove one block deep down the wall and over the foot slope straight into the lava at one of the
 * {@link LavaArenaForms#fallAnchors() anchors}, so no lava crosses open floor. A lavafall from the wall pours out of
 * an opening in the rock: its lava reaches a few columns into the mountain below rock. Where a lavafall's groove
 * would cut interior ground off from the arrival, a natural rock bridge flush with the ground beside it leads across,
 * with the lava running one block deeper below it; if no bridge reconnects the ground, the lavafall is left out. The lava of a column fills the groove
 * and reaches up to the lava of the column above it, so the flow forms one continuous finished shape that the
 * arena's protection keeps from spreading.
 */
final class LavaArenaFalls {
    /** Chance in percent that a lavafall springs from the crest rather than from the wall. */
    private static final int CREST_CHANCE = 35;
    /** Chance in percent that a lavafall is two columns wide. */
    private static final int WIDE_CHANCE = 50;
    /** Lavafalls keep three blocks free around the stairway, its apron and the cave. */
    private static final int ENTRANCE_GAP = 4;
    /**
     * A lavafall crosses at most this many interior columns before it reaches its lava, so floor stays dry; a diagonal
     * step at the rim takes two.
     */
    private static final int MAX_INTERIOR_COLUMNS = 3;
    /** Fewest blocks a spring in the wall lies above the foot slope. */
    private static final int MIN_WALL_SPRING = 2;
    /** Columns by which the lava of a spring in the wall reaches into the mountain below rock. */
    private static final int INNER_COLUMNS = 2;
    /** Air between the lava and the rock in the opening of a spring in the wall, so the opening shows. */
    private static final int OPENING = 1;

    /**
     * One lavafall.
     *
     * @param columns its way as x, z pairs, from the spring down to the column next to its lava, each one beside the
     *        previous one; a spring in the wall starts inside the mountain, below rock
     * @param level the y of the surface of the lava it ends in
     */
    record Fall(List<int[]> columns, int level) {
    }

    private final int width;
    private final boolean[][] fall;
    private final short[][] bottom;
    private final short[][] top;
    /** For columns inside the mountain: the lowest and highest y of the rock above the lava; 0 elsewhere. */
    private final short[][] roofBottom;
    private final short[][] roofTop;
    /** Columns of a rock bridge across a lavafall, walkable on top of their roof. */
    private final boolean[][] crossing;
    private final List<Fall> falls = new ArrayList<>();
    /** The walkable columns connected to the arrival. */
    private boolean[][] reached;

    /**
     * @param layout the layout with its final ground, before the lavafalls cut their grooves
     * @param anchors the lavafall anchors of the lava forms
     * @param entranceDistance each column's distance to the nearest entrance column
     * @param footWidth how far the walkable foot slope reaches into the mountain at each column
     */
    LavaArenaFalls(LavaArenaLayout layout, List<double[]> anchors, float[][] entranceDistance, float[][] footWidth,
            long seed) {
        width = layout.width();
        fall = new boolean[width][width];
        bottom = new short[width][width];
        top = new short[width][width];
        roofBottom = new short[width][width];
        roofTop = new short[width][width];
        crossing = new boolean[width][width];
        reached = reach(layout);
        SplittableRandom random = new SplittableRandom(seed ^ 0x2f6b8e1d93a7c405L);
        for (double[] anchor : anchors) {
            boolean crest = random.nextInt(100) < CREST_CHANCE;
            int spring = crest ? LavaArenaLayout.WALL_WIDTH + 1
                    : MIN_WALL_SPRING + random.nextInt(LavaArenaLayout.WALL_WIDTH - MIN_WALL_SPRING - 1);
            boolean wide = random.nextInt(100) < WIDE_CHANCE;
            int side = random.nextBoolean() ? 1 : -1;
            add(layout, (int) anchor[0], (int) anchor[1], anchor[2], spring, wide, side, entranceDistance, footWidth);
        }
    }

    /** Returns the lavafalls; a fall whose way was blocked is left out. */
    List<Fall> falls() {
        return falls;
    }

    /** Returns whether a column belongs to a lavafall. */
    boolean isFall(int x, int z) {
        return fall[x][z];
    }

    /** Returns the y of a lavafall column's lowest lava block, which lies in its groove. */
    int bottom(int x, int z) {
        return bottom[x][z];
    }

    /** Returns the y of a lavafall column's highest lava block, level with the lowest lava of the column above. */
    int top(int x, int z) {
        return top[x][z];
    }

    /** Returns whether a column is part of a rock bridge across a lavafall, walkable on top of its roof. */
    boolean isCrossing(int x, int z) {
        return crossing[x][z];
    }

    /**
     * Returns the y of the lowest rock above the lava of a column inside the mountain or of a rock bridge; 0 for an
     * open column.
     */
    int roofBottom(int x, int z) {
        return roofBottom[x][z];
    }

    /**
     * Returns the y of the highest rock above the lava of a column inside the mountain or of a rock bridge, which is
     * the walkable surface of the bridge; 0 for an open column.
     */
    int roofTop(int x, int z) {
        return roofTop[x][z];
    }

    /**
     * Traces a lavafall from its anchor into the mountain and keeps it if its way is clear.
     *
     * @param spring how many blocks beyond the foot slope the lavafall springs from the wall
     * @param wide whether a second column runs beside the way
     * @param side the side of the second column
     */
    private void add(LavaArenaLayout layout, int anchorX, int anchorZ, double angle, int spring, boolean wide,
            int side, float[][] entranceDistance, float[][] footWidth) {
        boolean inWall = spring <= LavaArenaLayout.WALL_WIDTH;
        List<int[]> way = trace(layout.shape(), footWidth, anchorX, anchorZ, angle, spring, inWall ? INNER_COLUMNS : 0);
        if (way == null) {
            return;
        }
        // The way starts behind the last lava column on it: that is the lava the lavafall ends in.
        int last = -1;
        for (int i = 0; i < way.size(); i++) {
            if (layout.isLava(way.get(i)[0], way.get(i)[1])) {
                last = i;
            }
        }
        int level = layout.lavaTopAt(way.get(last)[0], way.get(last)[1]);
        List<int[]> main = new ArrayList<>(way.subList(last + 1, way.size()));
        if (main.isEmpty() || !clear(layout, main, entranceDistance)) {
            return;
        }
        int interior = 0;
        for (int[] column : main) {
            interior += layout.isInterior(column[0], column[1]) ? 1 : 0;
        }
        if (interior > MAX_INTERIOR_COLUMNS) {
            return;
        }
        Collections.reverse(main);
        List<int[]> beside = new ArrayList<>();
        if (wide) {
            // Beside the dominant direction of the way, so the second column touches the first one at every step.
            int[] head = main.get(0);
            int[] end = main.get(main.size() - 1);
            boolean alongX = Math.abs(head[0] - end[0]) >= Math.abs(head[1] - end[1]);
            for (int[] column : main) {
                int[] next = alongX ? new int[] { column[0], column[1] + side } : new int[] { column[0] + side, column[1] };
                beside.add(contains(main, next) ? null : next);
            }
            List<int[]> extra = new ArrayList<>();
            for (int[] column : beside) {
                if (column != null) {
                    extra.add(column);
                }
            }
            if (!clear(layout, extra, entranceDistance)) {
                beside.clear();
            }
        }
        int inner = inWall ? INNER_COLUMNS : 0;
        int[] grounds = new int[main.size()];
        for (int i = 0; i < main.size(); i++) {
            grounds[i] = layout.groundAt(main.get(i)[0], main.get(i)[1]);
            if (!beside.isEmpty() && beside.get(i) != null) {
                grounds[i] = Math.min(grounds[i], layout.groundAt(beside.get(i)[0], beside.get(i)[1]));
            }
        }
        int[] heights = new int[main.size()];
        for (int i = inner; i < main.size(); i++) {
            // The lava only ever flows down, and never below the lava it ends in.
            heights[i] = Math.max(level, i > inner ? Math.min(grounds[i], heights[i - 1]) : grounds[i]);
        }
        heights[heights.length - 1] = level;
        int springLevel = heights[inner];
        boolean roofed = true;
        for (int i = 0; i < inner; i++) {
            roofed &= grounds[i] >= springLevel + 1 + (i == inner - 1 ? OPENING : 0);
        }
        if (!roofed) {
            // Where a crack leaves no rock above the lava, the lavafall springs at the surface instead.
            main = new ArrayList<>(main.subList(inner, main.size()));
            if (!beside.isEmpty()) {
                beside = new ArrayList<>(beside.subList(inner, beside.size()));
            }
            heights = Arrays.copyOfRange(heights, inner, heights.length);
            grounds = Arrays.copyOfRange(grounds, inner, grounds.length);
            inner = 0;
        }
        for (int i = 0; i < inner; i++) {
            heights[i] = springLevel;
        }
        for (int i = 0; i < main.size(); i++) {
            fall[main.get(i)[0]][main.get(i)[1]] = true;
            if (!beside.isEmpty() && beside.get(i) != null) {
                fall[beside.get(i)[0]][beside.get(i)[1]] = true;
            }
        }
        int bridge = keepsGroundConnected(layout) ? -1 : bridge(layout, main, beside, grounds, heights, level, inner);
        if (bridge == -2) {
            for (int i = 0; i < main.size(); i++) {
                fall[main.get(i)[0]][main.get(i)[1]] = false;
                if (!beside.isEmpty() && beside.get(i) != null) {
                    fall[beside.get(i)[0]][beside.get(i)[1]] = false;
                }
            }
            return;
        }
        for (int i = 0; i < main.size(); i++) {
            int upper = i > 0 ? heights[i - 1] : heights[i];
            int lowestRock = 0;
            int highestRock = 0;
            if (i < inner) {
                lowestRock = springLevel + 1 + (i == inner - 1 ? OPENING : 0);
            } else if (i == bridge) {
                lowestRock = grounds[i];
                highestRock = grounds[i];
            }
            mark(layout, main.get(i), heights[i], upper, lowestRock, highestRock);
            if (!beside.isEmpty() && beside.get(i) != null) {
                mark(layout, beside.get(i), heights[i], upper, lowestRock, highestRock);
            }
        }
        falls.add(new Fall(main, level));
    }

    /**
     * Lays a rock bridge across a lavafall that cuts walkable ground off: one block thick and flush with the ground of
     * its step, on walkable ground that reconnects the cut-off ground, as close to the lava as possible. Below it and
     * in the step above, the lava runs one block deeper, so it passes under the rock.
     *
     * @param grounds per step, the ground before the groove
     * @param heights per step, the lowest lava; lowered around the bridge if one is laid
     * @return the index of the bridged step, or -2 if no bridge reconnects the ground
     */
    private int bridge(LavaArenaLayout layout, List<int[]> main, List<int[]> beside, int[] grounds, int[] heights,
            int level, int inner) {
        for (int i = main.size() - 1; i > inner; i--) {
            int lava = grounds[i] - 1;
            if (lava < level) {
                continue;
            }
            List<int[]> step = new ArrayList<>();
            step.add(main.get(i));
            if (!beside.isEmpty() && beside.get(i) != null) {
                step.add(beside.get(i));
            }
            boolean walkable = true;
            for (int[] column : step) {
                walkable &= layout.isWalkableZone(column[0], column[1]);
            }
            if (!walkable) {
                continue;
            }
            for (int[] column : step) {
                crossing[column[0]][column[1]] = true;
                roofTop[column[0]][column[1]] = (short) grounds[i];
            }
            if (keepsGroundConnected(layout)) {
                for (int j = i - 1; j < heights.length; j++) {
                    heights[j] = Math.max(j == heights.length - 1 ? level : Math.min(heights[j], lava), level);
                }
                return i;
            }
            for (int[] column : step) {
                crossing[column[0]][column[1]] = false;
                roofTop[column[0]][column[1]] = 0;
            }
        }
        return -2;
    }

    /**
     * @param lowestRock the y of the lowest rock above the lava for a column inside the mountain or of a rock bridge;
     *        0 for an open column
     * @param highestRock the y of the highest rock above the lava of a rock bridge; 0 to reach up to the ground
     */
    private void mark(LavaArenaLayout layout, int[] column, int lowest, int highest, int lowestRock, int highestRock) {
        fall[column[0]][column[1]] = true;
        bottom[column[0]][column[1]] = (short) lowest;
        top[column[0]][column[1]] = (short) highest;
        if (lowestRock > 0) {
            roofBottom[column[0]][column[1]] = (short) lowestRock;
            roofTop[column[0]][column[1]] = (short) (highestRock > 0 ? highestRock : layout.groundAt(column[0], column[1]));
        }
    }

    /**
     * Returns the columns from the anchor up into the mountain, each beside the previous one, up to the first column
     * that lies {@code spring} blocks beyond the foot slope and {@code inner} further columns; null if the way leaves
     * the arena or turns back onto itself. The way climbs straight up the slope, so it crosses the foot slope on the shortest way; where the
     * slope gives no direction it keeps to the angle. {@link LavaArenaForms} checks the same way before it anchors a
     * lavafall.
     *
     * @param footWidth how far the walkable foot slope reaches into the mountain at each column
     * @param spring how many blocks beyond the foot slope the lavafall springs
     * @param inner how many columns the lava reaches into the mountain beyond its spring
     */
    static List<int[]> trace(ArenaShape shape, float[][] footWidth, int anchorX, int anchorZ, double angle, int spring,
            int inner) {
        List<int[]> way = new ArrayList<>();
        way.add(new int[] { anchorX, anchorZ });
        int x = anchorX;
        int z = anchorZ;
        double px = anchorX + 0.5;
        double pz = anchorZ + 0.5;
        double dirX = StrictMath.cos(angle);
        double dirZ = StrictMath.sin(angle);
        int springAt = -1;
        for (int i = 0; i < 4 * (LavaArenaForms.MAX_FALL_DEPTH + 40); i++) {
            double gradX = rim(shape, x - 1, z) - rim(shape, x + 1, z);
            double gradZ = rim(shape, x, z - 1) - rim(shape, x, z + 1);
            double length = StrictMath.hypot(gradX, gradZ);
            if (length > 0.1) {
                dirX = gradX / length;
                dirZ = gradZ / length;
            }
            px += dirX * 0.25;
            pz += dirZ * 0.25;
            int nx = (int) Math.floor(px);
            int nz = (int) Math.floor(pz);
            if (nx == x && nz == z) {
                continue;
            }
            if (nx != x && nz != z) {
                // A diagonal step goes over the corner column nearer to the way, so the lava stays connected.
                double viaX = StrictMath.hypot(nx + 0.5 - px, z + 0.5 - pz);
                double viaZ = StrictMath.hypot(x + 0.5 - px, nz + 0.5 - pz);
                int[] corner = viaX <= viaZ ? new int[] { nx, z } : new int[] { x, nz };
                if (!shape.contains(corner[0], corner[1]) || contains(way, corner)) {
                    return null;
                }
                way.add(corner);
            }
            // Where two parts of the rim meet in a crease, the slope can turn the way back onto itself.
            if (!shape.contains(nx, nz) || contains(way, new int[] { nx, nz })) {
                return null;
            }
            way.add(new int[] { nx, nz });
            x = nx;
            z = nz;
            if (springAt < 0 && -shape.distanceToRim(x, z) >= footWidth[x][z] + spring) {
                springAt = way.size() - 1;
            }
            if (springAt >= 0 && way.size() - 1 - springAt >= inner) {
                return way;
            }
        }
        return null;
    }

    /** Returns the signed distance of a column to the rim, positive inside; far outside for columns off the grid. */
    private static float rim(ArenaShape shape, int x, int z) {
        return x < 0 || z < 0 || x >= shape.width() || z >= shape.width() ? -Float.MAX_VALUE / 4
                : shape.distanceToRim(x, z);
    }

    /** Returns whether columns are free for a lavafall: no lava, river end, bridge, other lavafall or entrance. */
    private boolean clear(LavaArenaLayout layout, List<int[]> columns, float[][] entranceDistance) {
        for (int[] column : columns) {
            int x = column[0];
            int z = column[1];
            if (x < 0 || z < 0 || x >= width || z >= width || !layout.shape().contains(x, z) || layout.isLava(x, z)
                    || layout.forms().isNotch(x, z) || layout.forms().isBridge(x, z) || fall[x][z]
                    || entranceDistance[x][z] < ENTRANCE_GAP) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns whether every interior column reached before the lavafall was set is still reached. A dead end of the
     * foot slope between rock may be cut off.
     */
    private boolean keepsGroundConnected(LavaArenaLayout layout) {
        boolean[][] now = reach(layout);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (reached[x][z] && !now[x][z] && (!fall[x][z] || crossing[x][z]) && layout.isInterior(x, z)) {
                    return false;
                }
            }
        }
        reached = now;
        return true;
    }

    /** Returns the walkable columns that visitors reach from the arrival, stepping at most one block up or down. */
    private boolean[][] reach(LavaArenaLayout layout) {
        boolean[][] visited = new boolean[width][width];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        visited[layout.arrivalX()][layout.arrivalZ()] = true;
        queue.add(new int[] { layout.arrivalX(), layout.arrivalZ() });
        while (!queue.isEmpty()) {
            int[] at = queue.removeFirst();
            for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                int nx = at[0] + step[0];
                int nz = at[1] + step[1];
                if (layout.isWalkableZone(nx, nz) && (!fall[nx][nz] || crossing[nx][nz]) && !visited[nx][nz]
                        && Math.abs(surface(layout, nx, nz) - surface(layout, at[0], at[1])) <= 1) {
                    visited[nx][nz] = true;
                    queue.add(new int[] { nx, nz });
                }
            }
        }
        return visited;
    }

    /** Returns the walkable surface of a column, on top of a rock bridge for a bridge column. */
    private int surface(LavaArenaLayout layout, int x, int z) {
        return crossing[x][z] ? roofTop[x][z] : layout.surfaceAt(x, z);
    }

    private static boolean contains(List<int[]> columns, int[] column) {
        for (int[] other : columns) {
            if (other[0] == column[0] && other[1] == column[1]) {
                return true;
            }
        }
        return false;
    }
}
