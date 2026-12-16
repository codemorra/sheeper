package de.codemorra.sheeper.world.arena;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * The rock ceiling of the cave layout in its data stage: two or three layers of rock with cavities between them. The
 * lowest layer's underside lies at the boundary's ceiling plane and hangs down jagged, with single stalactites, but
 * always leaves room to jump over walkable ground. Openings in the lowest layer lie anywhere below the ceiling and
 * show the layers above; openings in the middle layer lie beside or partly above them, so the view reaches the top
 * layer only here and there. Lavafalls spring from pools on the lowest or the middle layer's top and pour through
 * the openings, from layer to layer and several through one opening where its rim allows, but only into lakes and
 * rivers, as finished flow shapes that the arena's protection keeps from spreading. Columns whose ground reaches
 * the ceiling, such as the wall, are solid up to the template's top, so nothing hides above them; towards them the
 * ceiling comes down in uneven steps. Rock spires and basalt groups reach up into the ceiling: above each one the
 * ceiling hangs down in its mirror image until its highest column meets it. Around each pillar's shaft the ceiling
 * flares down as its head; above a broken pillar's stump a counterpart hangs down, apart from it. Below the lowest
 * layer hang single dripstone stalactites, more of them over lava, rock cones with a dripstone tip over lava, and
 * patches of weeping vines, some hanging from a shroomlight; shroomlights also sit alone in the underside. Narrow
 * ledges run along the wall here and there, too high above the walkable ground to be reached.
 */
final class LavaArenaCeiling {
    /** Blocks by which the lowest layer's underside hangs down at most below the ceiling plane. */
    static final int MAX_HANG = 4;
    /** Air blocks kept above walkable ground and beside it, enough for a jump. */
    static final int HEADROOM = 4;
    /** Columns from the wall over which the lowest layer comes down towards it, up to a block per column. */
    private static final int WALL_BLEND = 6;
    /** Least thickness of a layer and its random extra. */
    private static final int LAYER_MIN = 4;
    private static final int LAYER_SPAN = 3;
    /** Least height of the cavity between two layers and its random extra. */
    private static final int CAVITY_MIN = 5;
    private static final int CAVITY_SPAN = 4;
    /** One opening in the lowest layer per this many columns of the interior, at least one (test value). */
    private static final int AREA_PER_OPENING = 1200;
    private static final int MAX_OPENINGS = 16;
    private static final double OPENING_MIN_RADIUS = 4;
    private static final double OPENING_RADIUS_SPAN = 8;
    /** Largest radius of an opening relative to its mean radius, by its ragged outline. */
    private static final double OPENING_REACH = 1.25;
    /** Chance in percent that an opening of the lowest layer has one in the middle layer near it. */
    private static final int MIDDLE_OPENING_CHANCE = 60;
    /** Chance in percent that lava pours through an opening of the lowest layer; the first one always has a fall. */
    private static final int FALL_CHANCE = 60;
    /** Lavafalls through one opening: at most this many, each further one with this chance, this far apart. */
    private static final int MAX_FALLS_PER_OPENING = 3;
    private static final int EXTRA_FALL_CHANCE = 45;
    private static final int FALL_SPACING = 4;
    /**
     * Chance in percent that, with three layers, a lavafall's pool is fed from the middle layer; otherwise the lava
     * springs from the pool on the lowest layer.
     */
    private static final int UPPER_SOURCE_CHANCE = 50;
    /** Least columns of lava an opening spans. */
    private static final int OPENING_MIN_COLUMNS = 6;
    /** Least blocks between two openings, and between an opening and a rock formation. */
    private static final int OPENING_GAP = 5;
    private static final int FORMATION_GAP = 2;
    private static final int ATTEMPTS = 40;
    /** One stalactite on about every this many columns. */
    private static final int STALACTITE_SPACING = 30;
    private static final int MAX_STALACTITE = 3;
    /** Over lava, one stalactite on about every this many columns. */
    private static final int LAVA_STALACTITE_SPACING = 12;
    /** Over lava, one rock cone on about every this many columns (test value). */
    private static final int CONE_SPACING = 60;
    private static final int CONE_MIN = 4;
    private static final int CONE_SPAN = 6;
    /** Length of a cone's dripstone tip. */
    private static final int CONE_TIP = 2;
    /** Air kept between anything hanging from the ceiling and the lava or rock below it. */
    private static final int HANG_CLEARANCE = 3;
    /** Vine patches cover the share of the ceiling where their noise exceeds this, one in this many columns there. */
    private static final double VINE_PATCH = 0.72;
    private static final int VINE_ODDS = 3;
    /** Vines above walkable ground hang 1 to this many blocks; elsewhere up to the longer length. */
    private static final int SHORT_VINE = 4;
    private static final int LONG_VINE = 8;
    /** One in this many vines hangs from a shroomlight; one in this many other underside columns holds one. */
    private static final int VINE_LIGHT_ODDS = 5;
    private static final int LONE_LIGHT_ODDS = 400;
    /** Nothing hangs from the ceiling this close to the stairway and the portal cave. */
    private static final int ENTRANCE_GAP = 4;
    /** Ledges lie this high above the floor plane and their random extra (test values). */
    private static final int LEDGE_BASE = 7;
    private static final int LEDGE_SPAN = 6;
    /**
     * Ledges lie at least this high above every walkable ground within {@link #LEDGE_REACH} columns, so neither a jump
     * nor a geyser's launch at its default height reaches them.
     */
    private static final int LEDGE_RISE = 6;
    private static final int LEDGE_REACH = 4;
    /** Ledges keep this far from the entrance and from lavafalls down the wall. */
    private static final int LEDGE_ENTRANCE_GAP = 6;
    private static final int LEDGE_FALL_GAP = 2;
    /** Least air between a broken pillar's stump and its hanging counterpart. */
    private static final int STUMP_GAP = 3;

    private final LavaArenaLayout layout;
    private final int width;
    private final int layers;
    /** Per layer, the y of its lowest and highest block; a pool's lava lies at its top. */
    private final short[][][] under;
    private final short[][][] top;
    /** Per layer below the top one, its openings. */
    private final boolean[][][] open;
    /** Per layer below the top one, the columns whose top block is lava. */
    private final boolean[][][] pool;
    /** Columns that are solid from their ground up to the template's top. */
    private final boolean[][] merged;
    /** The lowest y that the lowest layer's underside may hang down to: above walkable ground and beside it. */
    private final short[][] lowest;
    /** The lowest layer's underside before formations reached up into it. */
    private final short[][] plainUnder;
    /** Per lavafall column, the y of its lowest and highest lava block; 0 elsewhere. */
    private final short[][] fallBottom;
    private final short[][] fallTop;
    private final byte[][] stalactite;
    /** The formation kind whose rock the lowest layer hangs down as at a column. */
    private final byte[][] hangKind;
    /** Per column, how many of its stalactite's top blocks are rock, for a cone. */
    private final byte[][] cone;
    /** Per column, the length of its weeping vine. */
    private final byte[][] vine;
    /** Columns whose underside block is a shroomlight. */
    private final boolean[][] shroomlight;
    /** Per column, the y of its ledge's top and its thickness; 0 for none. */
    private final short[][] ledgeTop;
    private final byte[][] ledgeThickness;

    LavaArenaCeiling(LavaArenaLayout layout, long seed) {
        this.layout = layout;
        width = layout.width();
        SplittableRandom random = new SplittableRandom(seed ^ 0x510e527fade682d1L);
        layers = 2 + random.nextInt(2);
        under = new short[layers][width][width];
        top = new short[layers][width][width];
        open = new boolean[layers - 1][width][width];
        pool = new boolean[layers - 1][width][width];
        merged = new boolean[width][width];
        lowest = new short[width][width];
        plainUnder = new short[width][width];
        fallBottom = new short[width][width];
        fallTop = new short[width][width];
        stalactite = new byte[width][width];
        hangKind = new byte[width][width];
        cone = new byte[width][width];
        vine = new byte[width][width];
        shroomlight = new boolean[width][width];
        ledgeTop = new short[width][width];
        ledgeThickness = new byte[width][width];
        ArenaShape shape = layout.shape();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (!shape.contains(x, z)) {
                    continue;
                }
                lowest[x][z] = (short) jumpRoomFloor(x, z);
                double jag = 0.65 * layout.noise(70, x / 6.0, z / 6.0) + 0.35 * layout.noise(71, x / 2.5, z / 2.5);
                int hang = (int) Math.round(MAX_HANG * Math.min(1, Math.max(0, (jag - 0.25) / 0.5)));
                int bottom = Math.max(ArenaBoundary.CEILING - hang, lowest[x][z]);
                for (int layer = 0; layer < layers; layer++) {
                    under[layer][x][z] = (short) bottom;
                    if (layer == layers - 1) {
                        top[layer][x][z] = (short) (LavaArenaLayout.HEIGHT - 1);
                        break;
                    }
                    int thickness = LAYER_MIN + (int) (layout.noise(72 + layer, x / 11.0, z / 11.0) * LAYER_SPAN);
                    // The first layer's thickness counts from the ceiling plane, not from where its underside hangs.
                    int layerTop = Math.max(bottom, layer == 0 ? ArenaBoundary.CEILING : bottom) + thickness;
                    top[layer][x][z] = (short) layerTop;
                    double cavityJag = 0.6 * layout.noise(75 + layer, x / 7.0, z / 7.0)
                            + 0.4 * layout.noise(77 + layer, x / 3.0, z / 3.0);
                    bottom = layerTop + 1 + CAVITY_MIN + (int) (cavityJag * CAVITY_SPAN);
                }
                merged[x][z] = touchesCeiling(x, z);
            }
        }
        // The ceiling comes down to the wall in uneven steps instead of meeting it in a straight edge.
        float[][] wallDistance = LavaArenaLayout.distanceToNearest(merged, true);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (!shape.contains(x, z) || merged[x][z] || wallDistance[x][z] >= WALL_BLEND) {
                    continue;
                }
                double drop = (WALL_BLEND - wallDistance[x][z]) * (0.6 + 0.8 * layout.noise(84, x / 4.0, z / 4.0));
                under[0][x][z] = (short) Math.max(lowest[x][z], under[0][x][z] - (int) drop);
                merged[x][z] = touchesCeiling(x, z);
            }
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                plainUnder[x][z] = under[0][x][z];
            }
        }
        List<int[]> openings = planOpenings(random);
        if (layers == 3) {
            openMiddleLayer(openings, random);
        }
        // The first opening above lava always gets a lavafall.
        boolean poured = false;
        for (int[] opening : openings) {
            if (!poured || random.nextInt(100) < FALL_CHANCE) {
                poured |= pourThrough(opening, random);
            }
        }
        reachDownToFormations();
        reachDownToPillars();
        boolean[][] entrance = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                entrance[x][z] = layout.entranceAt(x, z) != LavaArenaEntrance.OPEN;
            }
        }
        float[][] entranceDistance = LavaArenaLayout.distanceToNearest(entrance, true);
        placeCones(entranceDistance);
        placeStalactites(entranceDistance);
        placeVines(entranceDistance);
        placeLedges(entranceDistance);
    }

    /** Returns whether a column's ground or lavafall reaches up to the lowest layer's underside. */
    private boolean touchesCeiling(int x, int z) {
        int solidTop = Math.max(layout.groundAt(x, z), layout.passageTop(x, z));
        if (layout.falls().isFall(x, z)) {
            solidTop = Math.max(solidTop, layout.falls().top(x, z));
        }
        return solidTop + 1 >= under[0][x][z];
    }

    /** Returns the lowest y the lowest layer may hang down to at a column: jump room above all walkable ground nearby. */
    private int jumpRoomFloor(int x, int z) {
        int lowestY = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (layout.isWalkableZone(x + dx, z + dz)) {
                    lowestY = Math.max(lowestY, layout.surfaceAt(x + dx, z + dz) + 1 + HEADROOM);
                }
            }
        }
        return lowestY;
    }

    /** Returns whether an opening may span a column: anywhere below the ceiling, away from the wall. */
    private boolean opensAbove(int x, int z) {
        return layout.shape().contains(x, z) && !merged[x][z];
    }

    /** Returns whether lava may pour down onto a column: into a crater lake, side lake or river of the interior. */
    private boolean takesFall(int x, int z) {
        return inside(x, z) && layout.isLava(x, z) && layout.isInterior(x, z) && !layout.isSea(x, z)
                && !layout.forms().isPuddle(x, z);
    }

    /**
     * Cuts the openings into the lowest layer: round holes with a ragged outline anywhere below the ceiling, apart from
     * each other and from rock formations.
     *
     * @return per opening its center and its radius in tenths of a block
     */
    private List<int[]> planOpenings(SplittableRandom random) {
        int wanted = Math.min(MAX_OPENINGS, 1 + layout.shape().area() / AREA_PER_OPENING);
        // Centers lie in the interior, where visitors see the openings; half of them above lava, so lava pours.
        List<int[]> candidates = new ArrayList<>();
        List<int[]> lava = new ArrayList<>();
        boolean[][] formation = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                formation[x][z] = layout.rocks().isBase(x, z);
                if (opensAbove(x, z) && layout.isInterior(x, z)) {
                    candidates.add(new int[] { x, z });
                    if (takesFall(x, z)) {
                        lava.add(new int[] { x, z });
                    }
                }
            }
        }
        float[][] formationDistance = LavaArenaLayout.distanceToNearest(formation, true);
        List<int[]> planned = new ArrayList<>();
        for (int attempt = 0; attempt < wanted * ATTEMPTS && planned.size() < wanted && !candidates.isEmpty();
                attempt++) {
            List<int[]> from = !lava.isEmpty() && random.nextBoolean() ? lava : candidates;
            int[] center = from.get(random.nextInt(from.size()));
            int cx = center[0];
            int cz = center[1];
            // An opening shrinks to keep clear of rock formations, which reach up into the ceiling.
            double radius = Math.min(OPENING_MIN_RADIUS + random.nextDouble() * OPENING_RADIUS_SPAN,
                    (formationDistance[cx][cz] - FORMATION_GAP) / OPENING_REACH);
            if (radius < OPENING_MIN_RADIUS || planned.stream().anyMatch(other -> StrictMath.hypot(other[0] - cx,
                    other[1] - cz) < (radius + other[2] / 10.0) * OPENING_REACH + OPENING_GAP)) {
                continue;
            }
            List<int[]> columns = new ArrayList<>();
            int reach = (int) Math.ceil(radius * OPENING_REACH);
            for (int x = Math.max(0, cx - reach); x <= Math.min(width - 1, cx + reach); x++) {
                for (int z = Math.max(0, cz - reach); z <= Math.min(width - 1, cz + reach); z++) {
                    double outline = radius * (0.75 + 0.5 * layout.noise(79, x / 3.0, z / 3.0));
                    if (StrictMath.hypot(x - cx, z - cz) <= outline && opensAbove(x, z)) {
                        columns.add(new int[] { x, z });
                    }
                }
            }
            if (columns.size() < OPENING_MIN_COLUMNS) {
                continue;
            }
            for (int[] column : columns) {
                open[0][column[0]][column[1]] = true;
            }
            planned.add(new int[] { cx, cz, (int) Math.round(radius * 10) });
        }
        return planned;
    }

    /**
     * Opens the middle layer near many openings of the lowest layer: a ragged hole of its own size, shifted aside by
     * about the lower opening's radius, so it lies partly above it or only beside it. Visitors looking up see the
     * middle layer with a hole off to one side and through it, here and there, the top layer, rather than shafts
     * straight through every layer.
     */
    private void openMiddleLayer(List<int[]> openings, SplittableRandom random) {
        for (int[] opening : openings) {
            if (random.nextInt(100) >= MIDDLE_OPENING_CHANCE) {
                continue;
            }
            double lower = opening[2] / 10.0;
            double radius = lower * (0.5 + 0.4 * random.nextDouble());
            double turn = random.nextDouble() * 2 * Math.PI;
            double shift = lower * (0.5 + 0.8 * random.nextDouble());
            double cx = opening[0] + StrictMath.cos(turn) * shift;
            double cz = opening[1] + StrictMath.sin(turn) * shift;
            int reach = (int) Math.ceil(radius * OPENING_REACH);
            for (int x = (int) cx - reach; x <= (int) cx + reach; x++) {
                for (int z = (int) cz - reach; z <= (int) cz + reach; z++) {
                    if (!inside(x, z) || !opensAbove(x, z)) {
                        continue;
                    }
                    double outline = radius * (0.75 + 0.5 * layout.noise(88, x / 3.0, z / 3.0));
                    if (StrictMath.hypot(x - cx, z - cz) <= outline) {
                        open[1][x][z] = true;
                    }
                }
            }
        }
    }

    /**
     * Lets lava pour through an opening in the lowest layer into the lake or river below it, in up to
     * {@link #MAX_FALLS_PER_OPENING} lavafalls apart from each other where its rim allows; an opening above dry ground
     * stays without a lavafall.
     *
     * @return whether lava pours through the opening
     */
    private boolean pourThrough(int[] opening, SplittableRandom random) {
        int wanted = 1;
        while (wanted < MAX_FALLS_PER_OPENING && random.nextInt(100) < EXTRA_FALL_CHANCE) {
            wanted++;
        }
        List<int[]> poured = new ArrayList<>();
        for (int i = 0; i < wanted; i++) {
            if (!pourOnce(opening, poured, random)) {
                break;
            }
        }
        return !poured.isEmpty();
    }

    /**
     * Lets one lavafall pour through an opening in the lowest layer: from a pool on the layer's top beside the opening,
     * one or two columns wide, down into a lake or river below. With a third layer, the pool may be fed by a lavafall
     * from a pool on the middle layer through a small opening in it; otherwise the lava springs from the pool itself.
     *
     * @param poured the columns of the opening's earlier lavafalls, which this one keeps its distance from; its own
     *        columns are added
     * @return whether the lavafall found room
     */
    private boolean pourOnce(int[] opening, List<int[]> poured, SplittableRandom random) {
        // Opening columns beside the layer's rock, each with the step towards that rock.
        List<int[]> rims = new ArrayList<>();
        int[][] steps = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        int reach = (int) Math.ceil(opening[2] / 10.0 * 1.25) + 1;
        for (int x = opening[0] - reach; x <= opening[0] + reach; x++) {
            for (int z = opening[1] - reach; z <= opening[1] + reach; z++) {
                int fx = x;
                int fz = z;
                if (!inside(x, z) || !open[0][x][z] || !takesFall(x, z) || poured.stream()
                        .anyMatch(other -> StrictMath.hypot(other[0] - fx, other[1] - fz) < FALL_SPACING)) {
                    continue;
                }
                for (int[] step : steps) {
                    if (holdsPool(0, x + step[0], z + step[1]) && holdsPool(0, x + 2 * step[0], z + 2 * step[1])) {
                        rims.add(new int[] { x, z, step[0], step[1] });
                    }
                }
            }
        }
        if (rims.isEmpty()) {
            return false;
        }
        int[] rim = rims.get(random.nextInt(rims.size()));
        int sx = rim[2];
        int sz = rim[3];
        List<int[]> fall = new ArrayList<>();
        fall.add(new int[] { rim[0], rim[1] });
        // A wide fall takes the column beside it along the rim, if that one lies on the rim too.
        int ax = rim[0] - sz;
        int az = rim[1] + sx;
        if (random.nextBoolean() && inside(ax, az) && open[0][ax][az] && takesFall(ax, az)
                && holdsPool(0, ax + sx, az + sz)) {
            fall.add(new int[] { ax, az });
        }
        // The pool lies on the layer behind the fall: two rows deep, a column wider on each side.
        List<int[]> poolColumns = new ArrayList<>();
        for (int[] column : fall) {
            for (int depth = 1; depth <= 2; depth++) {
                for (int side = -1; side <= 1; side++) {
                    int px = column[0] + depth * sx - side * sz;
                    int pz = column[1] + depth * sz + side * sx;
                    if (holdsPool(0, px, pz) && poolColumns.stream().noneMatch(c -> c[0] == px && c[1] == pz)) {
                        poolColumns.add(new int[] { px, pz });
                    }
                }
            }
        }
        int level = fillPool(0, poolColumns);
        for (int[] column : fall) {
            setFall(column[0], column[1], layout.lavaTopAt(column[0], column[1]) + 1, level);
            poured.add(column);
        }
        if (layers < 3 || random.nextInt(100) >= UPPER_SOURCE_CHANCE) {
            return true;
        }
        // The middle layer opens above the pool's far row, which the upper lavafall pours into.
        int[] lower = fall.get(0);
        int cx = lower[0] + 2 * sx;
        int cz = lower[1] + 2 * sz;
        if (!inside(cx, cz) || !pool[0][cx][cz] || !holdsPool(1, cx + sx, cz + sz)
                || !holdsPool(1, cx + 2 * sx, cz + 2 * sz)) {
            return true;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                // The opening reaches back over the lower pool, never forward over the upper one.
                int ox = cx + dx;
                int oz = cz + dz;
                if (inside(ox, oz) && !merged[ox][oz] && (ox - cx) * sx + (oz - cz) * sz <= 0) {
                    open[1][ox][oz] = true;
                }
            }
        }
        List<int[]> upperPool = new ArrayList<>();
        for (int depth = 1; depth <= 2; depth++) {
            for (int side = -1; side <= 1; side++) {
                int px = cx + depth * sx - side * sz;
                int pz = cz + depth * sz + side * sx;
                if (holdsPool(1, px, pz)) {
                    upperPool.add(new int[] { px, pz });
                }
            }
        }
        setFall(cx, cz, level + 1, fillPool(1, upperPool));
        return true;
    }

    /** Returns whether a column of a layer may hold a pool: rock under the open cavity, away from the wall. */
    private boolean holdsPool(int layer, int x, int z) {
        return inside(x, z) && layout.shape().contains(x, z) && !merged[x][z] && !open[layer][x][z]
                && !pool[layer][x][z] && fallTop[x][z] == 0 && !(layer > 0 && open[layer - 1][x][z]);
    }

    /**
     * Fills a pool on a layer's top at the lowest top among its columns, so its lava lies level.
     *
     * @return the y of the pool's lava
     */
    private int fillPool(int layer, List<int[]> columns) {
        int level = Integer.MAX_VALUE;
        for (int[] column : columns) {
            level = Math.min(level, top[layer][column[0]][column[1]]);
        }
        for (int[] column : columns) {
            top[layer][column[0]][column[1]] = (short) level;
            pool[layer][column[0]][column[1]] = true;
        }
        return level;
    }

    private void setFall(int x, int z, int bottom, int highest) {
        fallBottom[x][z] = (short) bottom;
        fallTop[x][z] = (short) highest;
    }

    /**
     * Lets the lowest layer hang down over every rock spire and basalt group as its mirror image: over each column by
     * the share of the formation's height that the column reaches, so the highest column meets the ceiling.
     */
    private void reachDownToFormations() {
        LavaArenaRocks rocks = layout.rocks();
        boolean[][] seen = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                byte kind = rocks.baseAt(x, z);
                if (seen[x][z] || kind != LavaArenaRocks.SPIRE && kind != LavaArenaRocks.BASALT) {
                    continue;
                }
                // A basalt group's columns stand apart, so a formation joins columns up to two blocks away.
                List<int[]> group = new ArrayList<>();
                ArrayDeque<int[]> queue = new ArrayDeque<>();
                queue.add(new int[] { x, z });
                seen[x][z] = true;
                while (!queue.isEmpty()) {
                    int[] at = queue.removeFirst();
                    group.add(at);
                    for (int dx = -2; dx <= 2; dx++) {
                        for (int dz = -2; dz <= 2; dz++) {
                            int nx = at[0] + dx;
                            int nz = at[1] + dz;
                            if (inside(nx, nz) && !seen[nx][nz] && rocks.baseAt(nx, nz) == kind) {
                                seen[nx][nz] = true;
                                queue.add(new int[] { nx, nz });
                            }
                        }
                    }
                }
                int foot = Integer.MAX_VALUE;
                int peak = Integer.MIN_VALUE;
                for (int[] column : group) {
                    foot = Math.min(foot, rocks.footingAt(column[0], column[1]));
                    peak = Math.max(peak, rocks.topAt(column[0], column[1]));
                }
                for (int[] column : group) {
                    int cx = column[0];
                    int cz = column[1];
                    if (merged[cx][cz]) {
                        continue;
                    }
                    double rise = peak > foot ? (double) (rocks.topAt(cx, cz) - foot) / (peak - foot) : 1;
                    int hanging = (int) Math.round(under[0][cx][cz] + (peak + 1 - under[0][cx][cz]) * rise);
                    under[0][cx][cz] = (short) Math.max(rocks.topAt(cx, cz) + 1, Math.min(under[0][cx][cz], hanging));
                    hangKind[cx][cz] = kind;
                }
            }
        }
    }

    /**
     * Lets the lowest layer meet every standing pillar's shaft and flare down around it as its head, falling off outwards
     * like the pillar's foot; above a stump it hangs down as the broken-off counterpart, {@link #STUMP_GAP} above it.
     * Everywhere the jump room over walkable ground is kept.
     */
    private void reachDownToPillars() {
        LavaArenaRocks rocks = layout.rocks();
        for (LavaArenaRocks.Pillar pillar : rocks.pillars()) {
            int reach = (int) Math.ceil(pillar.shaft() + pillar.head());
            boolean stump = pillar.kind() == LavaArenaRocks.STUMP;
            for (int x = pillar.x() - reach; x <= pillar.x() + reach; x++) {
                for (int z = pillar.z() - reach; z <= pillar.z() + reach; z++) {
                    if (!inside(x, z) || merged[x][z] || open[0][x][z]) {
                        continue;
                    }
                    double distance = StrictMath.hypot(x - pillar.x(), z - pillar.z());
                    boolean shaft = distance <= pillar.shaft() && rocks.baseAt(x, z) == pillar.kind();
                    int bottom;
                    byte kind;
                    if (shaft && !stump) {
                        bottom = rocks.topAt(x, z) + 1;
                        kind = pillar.kind();
                    } else if (shaft) {
                        // A jagged break, like the stump's top.
                        bottom = under[0][x][z] - pillar.headHeight() - (int) (layout.hash(x, z, 85) % 3);
                        bottom = Math.max(bottom, rocks.topAt(x, z) + 1 + STUMP_GAP);
                        kind = LavaArenaRocks.STUMP;
                    } else if (distance <= pillar.shaft() + pillar.head()) {
                        double t = (distance - pillar.shaft()) / pillar.head();
                        int flare = (int) Math.round((stump ? 1 : pillar.headHeight()) * (1 - t) * (1 - t));
                        bottom = under[0][x][z] - flare;
                        if (rocks.isBase(x, z)) {
                            bottom = Math.max(bottom, rocks.topAt(x, z) + 1 + (stump ? STUMP_GAP : 0));
                        }
                        kind = LavaArenaRocks.PILLAR_FOOT;
                    } else {
                        continue;
                    }
                    bottom = Math.max(bottom, lowest[x][z]);
                    if (bottom < under[0][x][z]) {
                        under[0][x][z] = (short) bottom;
                        hangKind[x][z] = kind;
                    }
                }
            }
        }
    }

    /**
     * Returns whether something may hang from the lowest layer's plain underside at a column: below the ceiling, away
     * from the wall, openings, lavafalls, formations, the entrance and what already hangs there.
     */
    private boolean hangsFree(int x, int z, float[][] entranceDistance) {
        return inside(x, z) && layout.shape().contains(x, z) && !merged[x][z] && !open[0][x][z] && fallTop[x][z] == 0
                && under[0][x][z] == plainUnder[x][z] && stalactite[x][z] == 0 && vine[x][z] == 0
                && entranceDistance[x][z] >= ENTRANCE_GAP;
    }

    /**
     * Returns how far something may hang from the lowest layer at a column: keeping the jump room over walkable ground
     * and {@link #HANG_CLEARANCE} above the lava or rock below.
     */
    private int hangRoom(int x, int z) {
        int below = Math.max(layout.groundAt(x, z), layout.lavaTopAt(x, z)) + HANG_CLEARANCE;
        return under[0][x][z] - Math.max(lowest[x][z], below);
    }

    /** Hangs rock cones with a dripstone tip over lava: 1 or 2 columns in radius, longest in the middle. */
    private void placeCones(float[][] entranceDistance) {
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (!hangsFree(x, z, entranceDistance) || !layout.isLava(x, z)
                        || layout.hash(x, z, 90) % CONE_SPACING != 0) {
                    continue;
                }
                int radius = 1 + (int) (layout.hash(x, z, 91) % 2);
                int length = Math.min(CONE_MIN + (int) (layout.hash(x, z, 92) % CONE_SPAN), hangRoom(x, z));
                if (length < CONE_MIN) {
                    continue;
                }
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        int cx = x + dx;
                        int cz = z + dz;
                        double distance = StrictMath.hypot(dx, dz);
                        if (distance == 0 || distance > radius + 0.3 || !hangsFree(cx, cz, entranceDistance)) {
                            continue;
                        }
                        int ring = Math.min(hangRoom(cx, cz), (int) Math.round(length * (1 - distance / (radius + 1))));
                        if (ring > 0) {
                            stalactite[cx][cz] = (byte) ring;
                            cone[cx][cz] = (byte) ring;
                        }
                    }
                }
                stalactite[x][z] = (byte) length;
                cone[x][z] = (byte) (length - CONE_TIP);
            }
        }
    }

    /** Hangs single dripstone stalactites from the lowest layer, more of them over lava, keeping the jump room. */
    private void placeStalactites(float[][] entranceDistance) {
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                int spacing = layout.isLava(x, z) ? LAVA_STALACTITE_SPACING : STALACTITE_SPACING;
                if (!hangsFree(x, z, entranceDistance) || layout.hash(x, z, 80) % spacing != 0) {
                    continue;
                }
                int length = Math.min(MAX_STALACTITE, under[0][x][z] - lowest[x][z]);
                length = Math.min(length, 1 + (int) (layout.hash(x, z, 81) % MAX_STALACTITE));
                stalactite[x][z] = (byte) Math.max(0, length);
            }
        }
    }

    /**
     * Hangs weeping vines in patches, short above walkable ground and longer elsewhere, some from a shroomlight, and
     * sets single shroomlights into the underside.
     */
    private void placeVines(float[][] entranceDistance) {
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (!hangsFree(x, z, entranceDistance)) {
                    continue;
                }
                if (layout.noise(90, x / 5.0, z / 5.0) > VINE_PATCH && layout.hash(x, z, 93) % VINE_ODDS == 0) {
                    boolean overGround = lowest[x][z] > 0;
                    int wanted = overGround ? 1 + (int) (layout.hash(x, z, 94) % SHORT_VINE)
                            : 2 + (int) (layout.hash(x, z, 94) % (LONG_VINE - 1));
                    int length = Math.min(wanted, hangRoom(x, z));
                    if (length > 0) {
                        vine[x][z] = (byte) length;
                        shroomlight[x][z] = layout.hash(x, z, 95) % VINE_LIGHT_ODDS == 0;
                    }
                } else if (layout.hash(x, z, 96) % LONE_LIGHT_ODDS == 0) {
                    shroomlight[x][z] = true;
                }
            }
        }
    }

    /**
     * Runs narrow ledges along the wall where a noise band allows: one block deep and two thick against the wall, here
     * and there a second, thinner row in front. Each lies {@link #LEDGE_RISE} above all walkable ground within
     * {@link #LEDGE_REACH} columns, with air above and below it.
     */
    private void placeLedges(float[][] entranceDistance) {
        boolean[][] fall = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                fall[x][z] = layout.falls().isFall(x, z);
            }
        }
        float[][] fallDistance = LavaArenaLayout.distanceToNearest(fall, true);
        int[][] steps = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        for (int row = 1; row <= 2; row++) {
            for (int x = 1; x < width - 1; x++) {
                for (int z = 1; z < width - 1; z++) {
                    if (!layout.shape().contains(x, z) || merged[x][z] || ledgeTop[x][z] != 0
                            || stalactite[x][z] != 0 || vine[x][z] != 0
                            || layout.noise(91, x / 8.0, z / 8.0) < 0.6 || row == 2 && layout.noise(92, x / 3.0,
                                    z / 3.0) < 0.5
                            || entranceDistance[x][z] < LEDGE_ENTRANCE_GAP || fallDistance[x][z] < LEDGE_FALL_GAP) {
                        continue;
                    }
                    int y = LavaArenaLayout.FLOOR + LEDGE_BASE + (int) Math.round(layout.noise(93, x / 14.0, z / 14.0)
                            * LEDGE_SPAN);
                    boolean backed = false;
                    for (int[] step : steps) {
                        int nx = x + step[0];
                        int nz = z + step[1];
                        // The first row leans against the wall, the second against the first row at its height.
                        if (row == 1) {
                            backed |= merged[nx][nz] || layout.groundAt(nx, nz) > y;
                        } else if (!backed && ledgeThickness[nx][nz] == 2) {
                            backed = true;
                            y = ledgeTop[nx][nz];
                        }
                    }
                    int thickness = row == 1 ? 2 : 1;
                    if (backed && y - thickness > layout.groundAt(x, z) + 1 && y + 2 < under[0][x][z]
                            && y >= highestWalkable(x, z) + LEDGE_RISE) {
                        ledgeTop[x][z] = (short) y;
                        ledgeThickness[x][z] = (byte) thickness;
                    }
                }
            }
        }
    }

    /** Returns the highest walkable surface within {@link #LEDGE_REACH} columns, or 0 if there is none. */
    private int highestWalkable(int x, int z) {
        int highest = 0;
        for (int dx = -LEDGE_REACH; dx <= LEDGE_REACH; dx++) {
            for (int dz = -LEDGE_REACH; dz <= LEDGE_REACH; dz++) {
                if (StrictMath.hypot(dx, dz) <= LEDGE_REACH && layout.isWalkableZone(x + dx, z + dz)) {
                    highest = Math.max(highest, layout.surfaceAt(x + dx, z + dz));
                }
            }
        }
        return highest;
    }

    private boolean inside(int x, int z) {
        return x >= 0 && z >= 0 && x < width && z < width;
    }

    /** Returns the number of rock layers. */
    int layers() {
        return layers;
    }

    /** Returns the y of the lowest layer's lowest block at a column, which its stalactites hang from. */
    int underside(int x, int z) {
        return under[0][x][z];
    }

    /** Returns the lowest y the lowest layer may hang down to at a column, for jump room over walkable ground. */
    int lowestUnderside(int x, int z) {
        return lowest[x][z];
    }

    /** Returns whether the lowest layer is open above a column. */
    boolean isOpening(int x, int z) {
        return open[0][x][z];
    }

    /** Returns whether a column is solid from its ground up to the template's top. */
    boolean isMerged(int x, int z) {
        return merged[x][z];
    }

    /**
     * Returns whether a block above a column's ground is ceiling rock: in one of the layers outside their openings and
     * pools, or above ground that reaches the ceiling.
     */
    boolean isRock(int x, int y, int z) {
        if (isLedge(x, y, z)) {
            return true;
        }
        if (merged[x][z]) {
            // The stairway's passage stays open below its roof.
            return layout.passageBottom(x, z) == 0 || y >= layout.passageBottom(x, z);
        }
        for (int layer = 0; layer < layers; layer++) {
            boolean hole = layer < layers - 1 && open[layer][x][z];
            boolean lava = layer < layers - 1 && pool[layer][x][z] && y == top[layer][x][z];
            if (!hole && !lava && y >= under[layer][x][z] && y <= top[layer][x][z]) {
                return true;
            }
        }
        return false;
    }

    /** Returns whether a block holds the lava of a pool on a layer's top. */
    boolean isPool(int x, int y, int z) {
        for (int layer = 0; layer < layers - 1; layer++) {
            if (pool[layer][x][z] && y == top[layer][x][z]) {
                return true;
            }
        }
        return false;
    }

    /** Returns whether a block holds the lava of a lavafall through an opening. */
    boolean isFall(int x, int y, int z) {
        return fallTop[x][z] != 0 && y >= fallBottom[x][z] && y <= fallTop[x][z];
    }

    /** Returns whether a block belongs to the part of the lowest layer that hangs down to meet a formation. */
    boolean isFormationHang(int x, int y, int z) {
        return !merged[x][z] && y >= under[0][x][z] && y < plainUnder[x][z];
    }

    /** Returns the formation kind whose rock the lowest layer hangs down as at a column, for its material. */
    byte hangKindAt(int x, int z) {
        return hangKind[x][z];
    }

    /** Returns the length of the stalactite below a column's ceiling, cone rock and dripstone, 0 for none. */
    int stalactiteLength(int x, int z) {
        return stalactite[x][z];
    }

    /** Returns how many of the stalactite's top blocks at a column are a cone's rock. */
    int coneLength(int x, int z) {
        return cone[x][z];
    }

    /** Returns the length of the weeping vine below a column's ceiling, 0 for none. */
    int vineLength(int x, int z) {
        return vine[x][z];
    }

    /** Returns whether a block is a shroomlight in the lowest layer's underside. */
    boolean isShroomlight(int x, int y, int z) {
        return shroomlight[x][z] && y == under[0][x][z];
    }

    /** Returns whether a block belongs to a ledge on the wall. */
    boolean isLedge(int x, int y, int z) {
        return ledgeTop[x][z] != 0 && y <= ledgeTop[x][z] && y > ledgeTop[x][z] - ledgeThickness[x][z];
    }

    /**
     * Returns whether a ceiling block is a glowing magma vein: thin winding bands on the underside of each layer, where
     * visitors see them from below.
     */
    boolean isVein(int x, int y, int z) {
        if (merged[x][z]) {
            return false;
        }
        for (int layer = 0; layer < layers; layer++) {
            if (y >= under[layer][x][z] && y <= under[layer][x][z] + 1) {
                double band = layout.noise(82 + layer, (x + 0.7 * y) / 9.0, (z - 0.5 * y) / 9.0);
                return Math.abs(band - 0.5) < 0.025;
            }
        }
        return false;
    }
}
