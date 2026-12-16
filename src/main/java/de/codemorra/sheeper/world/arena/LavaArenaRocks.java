package de.codemorra.sheeper.world.arena;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * The rock formations of a lava arena in its data stage: spires and groups of basalt columns on larger open floor or
 * standing in side lakes and rivers, crust floes flush with their lava, and scattered single rock blocks and heaps on
 * the floor and foot slope. Formations keep clear of the crater lake, puddles, the entrance, bridges, lava exits and
 * lavafalls, with free ground between them, so the walkable ground stays one connected area; ground that a formation
 * would enclose becomes part of it. Likewise lava that a formation would cut off from every exit becomes rock, and
 * rock in lava takes no more interior lava than the further lava share allows. Every formation stays
 * below the boundary's ceiling. In the cave pillars take the place of most spires and basalt groups: main pillars and
 * thin pillars whose shaft reaches up to the ceiling, which hangs down around it as their head, and broken pillars, a
 * stump below a counterpart hanging from the ceiling. On the island crust floes lie in the sea in front of the shore,
 * and sea stacks rise from it further out, before the side bound.
 */
final class LavaArenaRocks {
    /** Formation kinds, which set the material of a column. */
    static final byte NONE = 0;
    static final byte SPIRE = 1;
    static final byte BASALT = 2;
    static final byte BLOCK = 3;
    /** A small plate of cooled crust flush with a lava surface. */
    static final byte FLOE = 4;
    /** Two to four loose rocks lying together on the floor. */
    static final byte HEAP = 5;
    /** A main pillar's shaft, from its surface up to the ceiling. */
    static final byte PILLAR = 6;
    /** A thin pillar's shaft, one column up to the ceiling. */
    static final byte THIN_PILLAR = 7;
    /** A broken pillar's stump. */
    static final byte STUMP = 8;
    /** The flared foot around a pillar's shaft or stump. */
    static final byte PILLAR_FOOT = 9;

    /**
     * A pillar of the cave, for the ceiling to shape its head or hanging counterpart.
     *
     * @param kind {@link #PILLAR}, {@link #THIN_PILLAR} or {@link #STUMP}
     * @param shaft the shaft's radius; columns this close to the center belong to the shaft
     * @param head how far the ceiling's flare reaches beyond the shaft
     * @param headHeight how far the ceiling hangs down at the shaft's edge; for a stump, how far its counterpart hangs
     *        down
     */
    record Pillar(byte kind, int x, int z, double shaft, double head, int headHeight) {
    }

    /** The highest rock of a formation, below the boundary's ceiling plane. */
    static final int MAX_TOP = ArenaBoundary.CEILING - 3;
    /** Free ground kept between formations; single blocks may lie closer. */
    private static final int GAP = 3;
    private static final int BLOCK_GAP = 2;
    /** Formations stay clear of the stairway, its apron and the cave, so the way into the arena stays readable. */
    private static final int ENTRANCE_GAP = 7;
    /** Formations on the floor keep the exits flush with the lava free. */
    private static final int LAVA_GAP = 2;
    private static final int FALL_GAP = 2;
    private static final int BRIDGE_GAP = 3;
    /** Formations keep the walkable ring around the crater lake open. */
    private static final int CRATER_GAP = 4;
    /** Formations on the floor stand where open ground reaches this far around them, not squeezed between lava. */
    private static final int OPEN_GROUND = 5;
    /** Formations stay on the floor, away from the foot slope; single blocks may lie on it. */
    private static final int RIM_GAP = 3;
    /** Ground that a formation encloses becomes part of it, up to this many columns. */
    private static final int MAX_ENCLOSED = 6;
    private static final int ATTEMPTS = 40;
    /** Lava pools from this many columns keep {@link LavaArenaLayout#MIN_EXITS} exits around a formation. */
    private static final int SPLIT_POOL = 4;
    /** Sea floes lie this far from the island's shore at most; sea stacks at least this far, up to the side bound. */
    private static final int SEA_FLOE_REACH = 6;
    private static final int SEA_STACK_GAP = 3;
    /** Sea stacks rise at least this high above the lava, too high to climb from a floe. */
    private static final int SEA_STACK_MIN = 5;
    /** The outer ring of a pillar's foot stands this high, too high to step or jump onto. */
    private static final int FOOT_MIN = 2;

    private final LavaArenaLayout layout;
    private final int width;
    /** Forms of a spire: upright, leaning with its peak off its foot, or broken off beside its fallen top. */
    private static final int UPRIGHT = 0;
    private static final int LEANING = 1;
    private static final int BROKEN = 2;

    private final SplittableRandom random;
    private final float[][] entranceDistance;
    private final float[][] lavaDistance;
    private final float[][] fallDistance;
    private final float[][] bridgeDistance;
    private final float[][] craterDistance;
    /** For floor columns, the distance to the nearest column that is not open walkable interior floor. */
    private final float[][] openGround;
    /** The kind of a formation's column, or {@link #NONE}. */
    private final byte[][] base;
    /** The y of the highest block of a formation's column. */
    private final short[][] top;
    /** The y of the ground or lake bed a formation stands on. */
    private final short[][] footing;
    /** The walkable columns connected to the arrival. */
    private boolean[][] reached;
    /** How many more interior lava columns may still become rock. */
    private int lavaBudget;
    private final List<Pillar> pillars = new ArrayList<>();
    /** The pillar that the formation being tried would add, or null. */
    private Pillar trying;

    /**
     * @param layout the layout with its final ground and lavafalls
     * @param entranceDistance each column's distance to the nearest entrance column
     * @param lavaBudget how many interior lava columns may become rock without the further lava share leaving its
     *        tolerance
     */
    LavaArenaRocks(LavaArenaLayout layout, float[][] entranceDistance, int lavaBudget, long seed) {
        this(layout, entranceDistance, lavaBudget, seed, true);
    }

    /**
     * @param formations whether formations stand in the basin at all; without them every column stays free
     */
    LavaArenaRocks(LavaArenaLayout layout, float[][] entranceDistance, int lavaBudget, long seed, boolean formations) {
        this.layout = layout;
        this.entranceDistance = entranceDistance;
        this.lavaBudget = lavaBudget;
        width = layout.width();
        random = new SplittableRandom(seed ^ 0x71d3a95c08e2b64fL);
        base = new byte[width][width];
        top = new short[width][width];
        footing = new short[width][width];
        if (!formations) {
            lavaDistance = null;
            fallDistance = null;
            bridgeDistance = null;
            craterDistance = null;
            openGround = null;
            return;
        }
        boolean[][] lava = new boolean[width][width];
        boolean[][] fall = new boolean[width][width];
        boolean[][] bridge = new boolean[width][width];
        boolean[][] crater = new boolean[width][width];
        boolean[][] open = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                fall[x][z] = layout.forms().isNotch(x, z) || layout.falls().isFall(x, z);
                lava[x][z] = layout.isLava(x, z) || fall[x][z];
                bridge[x][z] = layout.forms().isBridge(x, z);
                crater[x][z] = layout.isCraterLake(x, z);
                open[x][z] = layout.isInterior(x, z) && layout.isWalkableZone(x, z)
                        && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN && !bridge[x][z];
            }
        }
        lavaDistance = LavaArenaLayout.distanceToNearest(lava, true);
        fallDistance = LavaArenaLayout.distanceToNearest(fall, true);
        bridgeDistance = LavaArenaLayout.distanceToNearest(bridge, true);
        craterDistance = LavaArenaLayout.distanceToNearest(crater, true);
        openGround = LavaArenaLayout.distanceToNearest(open, false);
        reached = reach();

        // Counts grow with the arena; the look is tuned in game.
        int area = layout.shape().area();
        if (layout.shape().skeleton() == ArenaSkeleton.CAVE) {
            place(Math.max(2, area / 1500), PILLAR);
            place(Math.max(1, area / 1500), THIN_PILLAR);
            place(Math.max(1, area / 2500), STUMP);
            place(Math.max(1, area / 3000), SPIRE);
            place(Math.max(1, area / 5000), BASALT);
        } else {
            place(Math.max(3, area / 600), SPIRE);
            place(Math.max(3, area / 1000), BASALT);
        }
        if (layout.shape().skeleton() == ArenaSkeleton.ISLAND) {
            placeInSea();
        }
        place(Math.max(8, area / 125), BLOCK);
        place(Math.max(3, area / 500), HEAP);
        place(Math.max(3, area / 400), FLOE);
    }

    /** Returns the formation kind of a column, or {@link #NONE} if no formation stands on it. */
    byte baseAt(int x, int z) {
        return base[x][z];
    }

    /** Returns whether a formation stands on a column. */
    boolean isBase(int x, int z) {
        return base[x][z] != NONE;
    }

    /** Returns the y of the highest block of a formation column. */
    int topAt(int x, int z) {
        return top[x][z];
    }

    /** Returns the y of the ground or lake bed a formation column stands on. */
    int footingAt(int x, int z) {
        return footing[x][z];
    }

    /**
     * Places the island's crust floes in the sea in front of its shore and its sea stacks further out, before the side
     * bound. The sea has no exits to keep and no further lava share to count.
     */
    private void placeInSea() {
        boolean[][] land = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                land[x][z] = layout.shape().contains(x, z) && !(layout.isSea(x, z) && layout.isLava(x, z));
            }
        }
        float[][] landDistance = LavaArenaLayout.distanceToNearest(land, true);
        ArenaEdge edge = layout.shape().edge();
        int center = layout.shape().center();
        // Counts follow the shore's length, which grows with the root of the area (test values).
        int shore = (int) Math.sqrt(layout.shape().area());
        int floes = Math.max(4, shore / 4);
        int stacks = Math.max(2, shore / 12);
        for (int attempt = 0; attempt < floes * ATTEMPTS && floes > 0; attempt++) {
            int x = 1 + random.nextInt(width - 2);
            int z = 1 + random.nextInt(width - 2);
            if (landDistance[x][z] > SEA_FLOE_REACH || !freeSea(x, z, BLOCK_GAP, landDistance, edge, center)) {
                continue;
            }
            List<int[]> cells = new ArrayList<>();
            cluster(x, z, 1 + random.nextInt(4), 0, cells);
            if (cells.stream().allMatch(cell -> freeSea(cell[0], cell[1], 0, landDistance, edge, center))) {
                cells.forEach(cell -> set(cell[0], cell[1], FLOE, cell[2]));
                floes--;
            }
        }
        for (int attempt = 0; attempt < stacks * ATTEMPTS && stacks > 0; attempt++) {
            int x = 1 + random.nextInt(width - 2);
            int z = 1 + random.nextInt(width - 2);
            if (!freeSea(x, z, GAP, landDistance, edge, center)) {
                continue;
            }
            List<int[]> cells = new ArrayList<>();
            spire(x, z, cells, false);
            int lava = layout.lavaTopAt(x, z);
            boolean fits = cells.stream().allMatch(cell -> freeSea(cell[0], cell[1], 0, landDistance, edge, center)
                    && landDistance[cell[0]][cell[1]] >= SEA_STACK_GAP && cell[2] >= lava + SEA_STACK_MIN - 3);
            if (fits && cells.stream().anyMatch(cell -> cell[2] >= lava + SEA_STACK_MIN)) {
                // Even a stack's outer columns stand too high to step onto from the lava or a floe.
                cells.forEach(cell -> set(cell[0], cell[1], SPIRE, Math.max(cell[2], lava + 2)));
                stacks--;
            }
        }
    }

    /**
     * Returns whether a sea column within the side bound is free for a rock, with free sea of a gap to other rocks.
     */
    private boolean freeSea(int x, int z, int gap, float[][] landDistance, ArenaEdge edge, int center) {
        if (x < 1 || z < 1 || x >= width - 1 || z >= width - 1 || !layout.isSea(x, z) || !layout.isLava(x, z)
                || landDistance[x][z] < 1 || !edge.withinBound(x - center, z - center)) {
            return false;
        }
        for (int dx = -gap; dx <= gap; dx++) {
            for (int dz = -gap; dz <= gap; dz++) {
                int nx = x + dx;
                int nz = z + dz;
                if (nx >= 0 && nz >= 0 && nx < width && nz < width && StrictMath.hypot(dx, dz) <= gap
                        && base[nx][nz] != NONE) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Returns the pillars of the cave; empty in other layouts. */
    List<Pillar> pillars() {
        return pillars;
    }

    private static boolean isPillar(byte kind) {
        return kind == PILLAR || kind == THIN_PILLAR || kind == STUMP;
    }

    /** Places formations of a kind at random free spots. */
    private void place(int count, byte kind) {
        int placed = 0;
        for (int attempt = 0; attempt < count * ATTEMPTS && placed < count; attempt++) {
            placed += formation(kind) ? 1 : 0;
        }
    }

    /** Places one formation of a kind at a random free spot; returns whether it fits. */
    private boolean formation(byte kind) {
        int x = 1 + random.nextInt(width - 2);
        int z = 1 + random.nextInt(width - 2);
        // A formation stands either wholly on the floor or wholly in one lake or river.
        boolean inLava = layout.isLava(x, z);
        boolean small = kind == BLOCK || kind == HEAP;
        if (small && inLava || kind == FLOE && !inLava || !fits(x, z, kind, inLava)) {
            return false;
        }
        List<int[]> cells = new ArrayList<>();
        trying = null;
        switch (kind) {
            case PILLAR, THIN_PILLAR, STUMP -> pillar(kind, x, z, cells);
            // Above the void, spires on the floor lean or have broken off.
            case SPIRE -> spire(x, z, cells, !inLava && layout.shape().skeleton() == ArenaSkeleton.VOID);
            case BASALT -> basaltGroup(x, z, cells);
            case FLOE -> cluster(x, z, 1 + random.nextInt(3), 0, cells);
            case HEAP -> cluster(x, z, 2 + random.nextInt(3), 1, cells);
            default -> cells.add(new int[] { x, z, surface(x, z) + 1 });
        }
        // A pillar's foot may run out to narrower ground, but its shaft stands amid open ground.
        if (trying != null && !inLava && openGround[x][z] < OPEN_GROUND + trying.shaft()) {
            return false;
        }
        List<int[]> kept = new ArrayList<>();
        for (int[] cell : cells) {
            if (fits(cell[0], cell[1], kind, inLava)) {
                kept.add(cell);
            } else if (isPillar(kind) && cell[3] == kind) {
                // A pillar keeps its whole shaft, which the ceiling joins.
                return false;
            }
        }
        if (inLava && kept.size() > lavaBudget) {
            return false;
        }
        for (int[] cell : kept) {
            set(cell[0], cell[1], cell.length > 3 ? (byte) cell[3] : kind, cell[2]);
        }
        // Rock in lava takes no walkable ground, but it may cut lava off from its exits.
        byte filler = isPillar(kind) ? PILLAR_FOOT : kind;
        boolean fits = inLava ? keepsLavaExits(kept, filler) : keepsGroundConnected(filler, x, z);
        if (!fits) {
            for (int[] cell : kept) {
                base[cell[0]][cell[1]] = NONE;
            }
            return false;
        }
        if (inLava) {
            lavaBudget -= kept.size();
        }
        if (trying != null) {
            pillars.add(trying);
        }
        return true;
    }

    private void set(int x, int z, byte kind, int cellTop) {
        base[x][z] = kind;
        top[x][z] = (short) cellTop;
        footing[x][z] = (short) layout.groundAt(x, z);
    }

    /**
     * Checks that the lava around a formation in lava keeps an exit flush with its surface, and two for a larger pool.
     * Small cut-off lava becomes part of the formation, within the lava budget.
     *
     * @param cells the formation's columns, already set
     * @return whether all lava keeps an exit; otherwise the cut-off lava is left as it was
     */
    private boolean keepsLavaExits(List<int[]> cells, byte kind) {
        boolean[][] seen = new boolean[width][width];
        List<int[]> enclosed = new ArrayList<>();
        for (int[] cell : cells) {
            for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                int x = cell[0] + step[0];
                int z = cell[1] + step[1];
                if (!isOpenLava(x, z) || seen[x][z]) {
                    continue;
                }
                int level = layout.lavaTopAt(x, z);
                List<int[]> pool = new ArrayList<>();
                Set<Long> exits = new HashSet<>();
                ArrayDeque<int[]> queue = new ArrayDeque<>();
                queue.add(new int[] { x, z });
                seen[x][z] = true;
                while (!queue.isEmpty()) {
                    int[] at = queue.removeFirst();
                    pool.add(at);
                    for (int[] next : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                        int nx = at[0] + next[0];
                        int nz = at[1] + next[1];
                        if (isOpenLava(nx, nz) && layout.lavaTopAt(nx, nz) == level) {
                            if (!seen[nx][nz]) {
                                seen[nx][nz] = true;
                                queue.add(new int[] { nx, nz });
                            }
                        } else if (layout.isWalkableZone(nx, nz) && base[nx][nz] == NONE
                                && layout.groundAt(nx, nz) == level) {
                            exits.add((long) nx << 32 | nz);
                        }
                    }
                }
                if (exits.isEmpty()) {
                    enclosed.addAll(pool);
                } else if (pool.size() >= SPLIT_POOL && exits.size() < LavaArenaLayout.MIN_EXITS) {
                    // A formation must not split off a larger pool that only one exit would still reach.
                    return false;
                }
            }
        }
        if (enclosed.size() > MAX_ENCLOSED || cells.size() + enclosed.size() > lavaBudget) {
            return false;
        }
        for (int[] cell : enclosed) {
            // Lavafalls pour into this lava; turning it to rock would leave them ending on dry ground.
            if (fallDistance[cell[0]][cell[1]] < FALL_GAP) {
                return false;
            }
        }
        for (int[] cell : enclosed) {
            // Floes stay flush with the lava; other formations rise above it.
            set(cell[0], cell[1], kind, layout.lavaTopAt(cell[0], cell[1]) + (kind == FLOE ? 0 : 1));
        }
        lavaBudget -= enclosed.size();
        return true;
    }

    /** Returns whether a column holds lava that no formation covers. */
    private boolean isOpenLava(int x, int z) {
        return x >= 0 && z >= 0 && x < width && z < width && layout.isLava(x, z) && base[x][z] == NONE;
    }

    /** Returns the y of the surface of a column: its lava or its ground. */
    private int surface(int x, int z) {
        return layout.isLava(x, z) ? layout.lavaTopAt(x, z) : layout.groundAt(x, z);
    }

    /**
     * Returns whether a formation may take a column, with free ground to other formations.
     *
     * @param inLava whether the formation stands in a lake or river rather than on the floor
     */
    private boolean fits(int x, int z, byte kind, boolean inLava) {
        if (x < 1 || z < 1 || x >= width - 1 || z >= width - 1 || !layout.shape().contains(x, z)
                || layout.entranceAt(x, z) != LavaArenaEntrance.OPEN || entranceDistance[x][z] < ENTRANCE_GAP
                || fallDistance[x][z] < FALL_GAP || bridgeDistance[x][z] < BRIDGE_GAP) {
            return false;
        }
        if (inLava) {
            if (!layout.isLava(x, z) || layout.forms().isPuddle(x, z) || !layout.isInterior(x, z)
                    || layout.isCraterLake(x, z)) {
                return false;
            }
        } else {
            boolean small = kind == BLOCK || kind == HEAP;
            float minRim = small ? 1 - layout.footWidth(x, z) : RIM_GAP;
            if (!layout.isWalkableZone(x, z) || layout.shape().distanceToRim(x, z) < minRim
                    || lavaDistance[x][z] < LAVA_GAP || craterDistance[x][z] < CRATER_GAP
                    || !small && !isPillar(kind) && kind != PILLAR_FOOT && openGround[x][z] < OPEN_GROUND) {
                return false;
            }
        }
        int gap = kind == BLOCK || kind == HEAP || kind == FLOE ? BLOCK_GAP : GAP;
        for (int dx = -gap; dx <= gap; dx++) {
            for (int dz = -gap; dz <= gap; dz++) {
                int nx = x + dx;
                int nz = z + dz;
                if (nx >= 0 && nz >= 0 && nx < width && nz < width && StrictMath.hypot(dx, dz) <= gap
                        && base[nx][nz] != NONE) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * A pillar: a main pillar's or a stump's round shaft with a rough outline, or a thin pillar's single column, inside
     * a flared foot that falls off outwards but stays {@link #FOOT_MIN} high. Shafts of standing pillars reach
     * {@link #MAX_TOP}, where the ceiling meets them. Cells: x, z, top, kind.
     */
    private void pillar(byte kind, int x, int z, List<int[]> cells) {
        boolean thin = kind == THIN_PILLAR;
        double shaft = thin ? 0.5 : 1.5 + 1.5 * random.nextDouble();
        double foot = thin ? 1.5 : 1 + 1.5 * random.nextDouble();
        int flare = thin ? 3 : 3 + random.nextInt(3);
        int stump = 3 + random.nextInt(6);
        int reach = (int) Math.ceil(shaft + foot);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                // Thin pillars keep their single column; wider outlines are roughened.
                double distance = StrictMath.hypot(dx, dz) * (thin ? 1 : 0.9 + 0.2 * random.nextDouble());
                int surface = surface(x + dx, z + dz);
                if (distance <= shaft) {
                    int cellTop = kind == STUMP ? surface + stump + random.nextInt(3) : MAX_TOP;
                    cells.add(new int[] { x + dx, z + dz, Math.min(MAX_TOP, cellTop), kind });
                } else if (distance <= shaft + foot) {
                    double t = (distance - shaft) / foot;
                    int height = FOOT_MIN + (int) Math.round((flare - FOOT_MIN) * (1 - t) * (1 - t));
                    cells.add(new int[] { x + dx, z + dz, Math.min(MAX_TOP, surface + height), PILLAR_FOOT });
                }
            }
        }
        int hang = kind == STUMP ? 3 + random.nextInt(5) : flare + 1;
        trying = new Pillar(kind, x, z, shaft, thin ? 1.5 : foot + 0.5 + random.nextDouble(), hang);
    }

    /**
     * A tapering spire with a rough outline, 5 to 13 blocks above its surface. Cells: x, z, top, and the kind for the
     * fragments of a broken one.
     *
     * @param varied whether the spire may lean or have broken off instead of standing upright
     */
    private void spire(int x, int z, List<int[]> cells, boolean varied) {
        double radius = 1 + 1.2 * random.nextDouble();
        int height = 5 + random.nextInt(9);
        int surface = surface(x, z);
        int roll = varied ? random.nextInt(5) : 0;
        int form = roll == 0 ? UPRIGHT : roll <= 2 ? LEANING : BROKEN;
        if (form == LEANING) {
            leaningSpire(x, z, radius, height + 2, surface, cells);
            return;
        }
        int stump = form == BROKEN ? surface + Math.max(2, (int) Math.round(height * (0.3 + 0.2 * random.nextDouble())))
                : MAX_TOP;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                double distance = StrictMath.hypot(dx, dz);
                if (distance > radius * (0.8 + 0.4 * random.nextDouble())) {
                    continue;
                }
                double t = distance / (radius + 0.5);
                int cellTop = surface + (int) Math.round(height * (1 - 0.7 * t * t)) + random.nextInt(2);
                // A broken spire ends in a jagged break.
                cellTop = Math.min(cellTop, stump + random.nextInt(3) - 1);
                cellTop = Math.min(MAX_TOP, Math.max(cellTop, surface(x + dx, z + dz) + 2));
                cells.add(new int[] { x + dx, z + dz, cellTop });
            }
        }
        if (form == BROKEN) {
            fallenTop(x, z, radius, height - (stump - surface), cells);
        }
    }

    /**
     * A spire leaning over: a wedge stretched along its lean, highest at its front end and sloping down to its back,
     * so the peak stands well off its foot.
     */
    private void leaningSpire(int x, int z, double radius, int height, int surface, List<int[]> cells) {
        double angle = 2 * Math.PI * random.nextDouble();
        double alongX = StrictMath.cos(angle);
        double alongZ = StrictMath.sin(angle);
        double length = 1.6 * radius + 1.5;
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double along = dx * alongX + dz * alongZ;
                double across = -dx * alongZ + dz * alongX;
                double reach = StrictMath.hypot(along / length, across / radius);
                if (reach > 0.8 + 0.4 * random.nextDouble()) {
                    continue;
                }
                // From 0 at the back end to 1 at the front end, where the peak stands.
                double front = Math.min(1, Math.max(0, (along / length + 1) / 2));
                double rise = 0.3 + 0.7 * front * front * (1 - 0.6 * Math.abs(across) / radius);
                int cellTop = surface + (int) Math.round(height * rise) + random.nextInt(2);
                cellTop = Math.min(MAX_TOP, Math.max(cellTop, surface(x + dx, z + dz) + 2));
                cells.add(new int[] { x + dx, z + dz, cellTop });
            }
        }
    }

    /**
     * The top broken off a spire, lying beside its stump: a fallen piece of the spire's rock pointing away from it,
     * and loose fragments around its foot.
     */
    private void fallenTop(int x, int z, double radius, int lost, List<int[]> cells) {
        double angle = 2 * Math.PI * random.nextDouble();
        double alongX = StrictMath.cos(angle);
        double alongZ = StrictMath.sin(angle);
        int length = Math.max(3, Math.min(7, lost));
        double start = radius + 1.5;
        for (int step = 0; step < length; step++) {
            double reach = start + step;
            int fx = x + (int) Math.round(reach * alongX);
            int fz = z + (int) Math.round(reach * alongZ);
            // Thicker near the stump, tapering to its tip.
            int top = surface(fx, fz) + (step < length / 2 ? 2 : 1);
            cells.add(new int[] { fx, fz, top, SPIRE });
            if (step < length / 2) {
                int sx = fx + (int) Math.round(-alongZ);
                int sz = fz + (int) Math.round(alongX);
                cells.add(new int[] { sx, sz, surface(sx, sz) + 1, SPIRE });
            }
        }
        int fragments = 3 + random.nextInt(4);
        for (int i = 0; i < fragments; i++) {
            double reach = radius + 1 + 2.5 * random.nextDouble();
            double spread = angle + (random.nextDouble() - 0.5) * 2.4;
            int fx = x + (int) Math.round(reach * StrictMath.cos(spread));
            int fz = z + (int) Math.round(reach * StrictMath.sin(spread));
            cells.add(new int[] { fx, fz, surface(fx, fz) + 1, HEAP });
        }
    }

    /**
     * A few columns grown from one, each a given height above its surface; the first one block higher for heaps.
     * Cells: x, z, top.
     */
    private void cluster(int x, int z, int count, int height, List<int[]> cells) {
        cells.add(new int[] { x, z, surface(x, z) + height + (height > 0 && count > 2 ? 1 : 0) });
        int[][] steps = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        int cx = x;
        int cz = z;
        for (int i = 1; i < count; i++) {
            int[] step = steps[random.nextInt(4)];
            cx += step[0];
            cz += step[1];
            int nx = cx;
            int nz = cz;
            if (cells.stream().noneMatch(cell -> cell[0] == nx && cell[1] == nz)) {
                cells.add(new int[] { nx, nz, surface(nx, nz) + height });
            }
        }
    }

    /** A group of basalt columns of varied height, tallest in the middle. Cells: x, z, top. */
    private void basaltGroup(int x, int z, List<int[]> cells) {
        double radius = 2.5 + 2 * random.nextDouble();
        int reach = (int) Math.ceil(radius);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double t = StrictMath.hypot(dx, dz) / radius;
                if (t > 1 || random.nextDouble() >= 0.75 - 0.35 * t) {
                    continue;
                }
                int height = 1 + (int) Math.round((1 - t) * (3 + random.nextInt(4))) + random.nextInt(2);
                cells.add(new int[] { x + dx, z + dz, Math.min(MAX_TOP, surface(x + dx, z + dz) + height) });
            }
        }
        if (cells.isEmpty()) {
            cells.add(new int[] { x, z, surface(x, z) + 2 });
        }
    }

    /**
     * Checks that the walkable ground stays connected after a formation was set. Ground near the formation that it
     * cut off becomes part of it.
     *
     * @return whether the ground stays connected; otherwise the cut-off ground is left as it was
     */
    private boolean keepsGroundConnected(byte kind, int x, int z) {
        boolean[][] now = reach();
        List<int[]> lost = new ArrayList<>();
        int box = GAP + 6;
        for (int cx = 0; cx < width; cx++) {
            for (int cz = 0; cz < width; cz++) {
                if (reached[cx][cz] && !now[cx][cz] && base[cx][cz] == NONE) {
                    if (Math.abs(cx - x) > box || Math.abs(cz - z) > box) {
                        return false;
                    }
                    lost.add(new int[] { cx, cz });
                }
            }
        }
        if (lost.size() > MAX_ENCLOSED) {
            return false;
        }
        for (int[] cell : lost) {
            set(cell[0], cell[1], kind, layout.groundAt(cell[0], cell[1]) + 1);
        }
        reached = now;
        return true;
    }

    /** Returns the walkable columns that visitors reach from the arrival, stepping at most one block up or down. */
    private boolean[][] reach() {
        boolean[][] visited = new boolean[width][width];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        visited[layout.arrivalX()][layout.arrivalZ()] = true;
        queue.add(new int[] { layout.arrivalX(), layout.arrivalZ() });
        while (!queue.isEmpty()) {
            int[] at = queue.removeFirst();
            for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                int nx = at[0] + step[0];
                int nz = at[1] + step[1];
                if (layout.isWalkableZone(nx, nz) && base[nx][nz] == NONE && !visited[nx][nz]
                        && Math.abs(layout.surfaceAt(nx, nz) - layout.surfaceAt(at[0], at[1])) <= 1) {
                    visited[nx][nz] = true;
                    queue.add(new int[] { nx, nz });
                }
            }
        }
        return visited;
    }
}
