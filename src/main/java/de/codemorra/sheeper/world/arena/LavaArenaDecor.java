package de.codemorra.sheeper.world.arena;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.function.BooleanSupplier;

/**
 * The decoration of a lava arena in its data stage, placed last.
 * <ul>
 * <li>Floor: geysers sunken into the floor like the dips, placed first; cracks, crust at lava edges, scree fans at
 * the wall foot and dirt patches only change the top block; scattered single bottom slabs form shallow dips in place of the top block and bumps on it; dead
 * bushes, mushrooms and stalagmites stand on it.</li>
 * <li>Mountains: rock strata, glowing magma cracks in unwalkable wall parts (never a top face) and glow lichen in wall
 * niches.</li>
 * <li>Portal cave: glow lichen, hanging roots, mushrooms and patches of tuff and calcite on the inner walls and floor.</li>
 * <li>Way into the arena: occasional torches on the railing.</li>
 * </ul>
 * Stalagmites are the only obstacles: they keep clear of the entrance, bridges, lava and formations, and never cut the
 * walkable ground apart. Dips, bumps and geysers stay away from lava, so the exits flush with it stay free; geysers
 * also keep clear of the entrance, bridges, the crater lake, formations and each other. The
 * barrier and the cave rows next to it stay undecorated.
 */
final class LavaArenaDecor {
    /** Kinds of a floor column's top block. */
    static final byte PLAIN = 0;
    static final byte DIRT = 2;
    static final byte CRACK = 3;
    static final byte SCREE = 4;
    static final byte CRUST = 5;
    /** A bottom slab in place of the top block: a shallow dip in the floor. */
    static final byte DIP = 6;
    /** A geyser's vent in place of the top block, sunken like a dip. */
    static final byte GEYSER = 7;

    /** Kinds of the block on top of the ground. */
    static final byte NONE = 0;
    static final byte DEAD_BUSH = 1;
    static final byte MUSHROOM = 2;
    static final byte STALAGMITE = 3;
    /** A bottom slab on the ground: a shallow bump on the floor. */
    static final byte BUMP = 4;

    /** Kinds of rock bands in the mountains and patches in the cave. */
    static final byte NO_STONE = 0;
    static final byte TUFF = 1;
    static final byte BLACKSTONE = 2;
    static final byte BASALT = 3;
    static final byte CALCITE = 4;

    static final int MAX_STALAGMITE = 2;
    /** Obstacles keep the stairway, its apron and the cave clear, like the rock formations. */
    private static final int ENTRANCE_GAP = 7;
    /** Flat decoration keeps the entrance's own materials readable. */
    private static final int PATCH_ENTRANCE_GAP = 3;
    /** Obstacles keep the exits flush with the lava free. */
    private static final int LAVA_GAP = 2;
    private static final int BRIDGE_GAP = 3;
    private static final int CRATER_GAP = 4;
    private static final int ROCK_GAP = 2;
    /** Geysers keep this far from lava, so a launched player does not land in it right away. */
    private static final int GEYSER_LAVA_GAP = 3;
    /** Least distance between two geysers. */
    private static final int GEYSER_SPACING = 10;
    /** One in this many open floor columns carries a dead bush on its own patch of dirt. */
    private static final int SINGLE_BUSH_ODDS = 90;
    /** One in this many open floor columns away from lava and the entrance sinks into a dip or rises into a bump. */
    private static final int UNEVEN_ODDS = 9;
    /** One in this many open floor columns far from lava carries a mushroom. */
    private static final int MUSHROOM_ODDS = 60;
    private static final int MUSHROOM_LAVA_GAP = 8;
    /** One in this many cave air blocks at the rock carries glow lichen. */
    private static final int LICHEN_ODDS = 3;
    private static final int ATTEMPTS = 40;
    /** Rock strata repeat about every this many blocks of height, each 1 or 2 blocks thick. */
    private static final int STRATUM_SPACING = 5;
    /** Glowing cracks stay this many blocks above the basin floor. */
    private static final int CRACK_MIN_HEIGHT = 4;
    /** One in this many air blocks in a wall niche carries glow lichen. */
    private static final int WALL_LICHEN_ODDS = 30;

    private final LavaArenaLayout layout;
    private final int width;
    private final long seed;
    /** The stream of the current attempt; each attempt has its own, so no outcome shifts the attempts after it. */
    private SplittableRandom random;
    private final float[][] entranceDistance;
    private final float[][] lavaDistance;
    private final float[][] bridgeDistance;
    private final float[][] craterDistance;
    private final float[][] rockDistance;
    private final byte[][] floor;
    private final byte[][] cover;
    /** The height of a stalagmite, 1 or 2. */
    private final byte[][] coverHeight;
    /** Magma blocks of glowing cracks by packed position. */
    private final Set<Long> glow = new HashSet<>();
    /** The walkable columns connected to the arrival. */
    private boolean[][] reached;

    /** @param areaPerGeyser interior area in blocks squared per geyser; 0 for no geysers */
    LavaArenaDecor(LavaArenaLayout layout, long seed, int areaPerGeyser) {
        this.layout = layout;
        width = layout.width();
        this.seed = seed;
        floor = new byte[width][width];
        cover = new byte[width][width];
        coverHeight = new byte[width][width];
        boolean[][] entrance = new boolean[width][width];
        boolean[][] lava = new boolean[width][width];
        boolean[][] bridge = new boolean[width][width];
        boolean[][] crater = new boolean[width][width];
        boolean[][] rock = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                entrance[x][z] = layout.entranceAt(x, z) != LavaArenaEntrance.OPEN;
                lava[x][z] = layout.isLava(x, z) || layout.forms().isNotch(x, z) || layout.falls().isFall(x, z);
                bridge[x][z] = layout.forms().isBridge(x, z) || layout.falls().isCrossing(x, z);
                crater[x][z] = layout.isCraterLake(x, z);
                rock[x][z] = layout.rocks().isBase(x, z);
            }
        }
        entranceDistance = LavaArenaLayout.distanceToNearest(entrance, true);
        lavaDistance = LavaArenaLayout.distanceToNearest(lava, true);
        bridgeDistance = LavaArenaLayout.distanceToNearest(bridge, true);
        craterDistance = LavaArenaLayout.distanceToNearest(crater, true);
        rockDistance = LavaArenaLayout.distanceToNearest(rock, true);
        reached = reach();

        // Counts grow with the arena; the look is tuned in game.
        int area = layout.shape().area();
        if (areaPerGeyser > 0) {
            // Drawn from the columns that fit, as open floor is only a small part of the footprint.
            List<int[]> spots = new ArrayList<>();
            for (int x = 1; x < width - 1; x++) {
                for (int z = 1; z < width - 1; z++) {
                    if (fitsObstacle(x, z) && lavaDistance[x][z] >= GEYSER_LAVA_GAP) {
                        spots.add(new int[] { x, z });
                    }
                }
            }
            List<int[]> geysers = new ArrayList<>();
            if (!spots.isEmpty()) {
                repeat(Math.max(1, Math.round((float) area / areaPerGeyser)), 0x3c6ef372fe94f82bL,
                        () -> geyser(spots.get(random.nextInt(spots.size())), geysers));
            }
        }
        repeat(Math.max(3, area / 1200), 0x2f6c8e1b93d4a705L, this::floorCrack);
        crust();
        List<int[]> foot = new ArrayList<>();
        List<int[]> walls = new ArrayList<>();
        for (int x = 1; x < width - 1; x++) {
            for (int z = 1; z < width - 1; z++) {
                float depth = layout.mountainDepth(x, z);
                if (depth > 0 && depth >= layout.footWidth(x, z) - 1.5F && isScreeGround(x, z)
                        && entranceDistance[x][z] >= PATCH_ENTRANCE_GAP) {
                    foot.add(new int[] { x, z });
                }
                if (isRock(x, z) && depth > layout.footWidth(x, z) + 1) {
                    walls.add(new int[] { x, z });
                }
            }
        }
        if (!foot.isEmpty()) {
            repeat(Math.max(3, area / 1500), 0x6b43a9b5c2d1e087L,
                    () -> screeFan(foot.get(random.nextInt(foot.size()))));
        }
        if (!walls.isEmpty()) {
            repeat(Math.max(3, area / 1500), 0x1f83d9abfb41bd6bL,
                    () -> glowCrack(walls.get(random.nextInt(walls.size()))));
        }
        repeat(Math.max(1, area / 6000), 0x5be0cd19137e2179L, this::bushPatch);
        repeat(Math.max(3, area / 800), 0x510e527fade682d1L, this::stalagmites);
        scatter();
    }

    /** Returns the kind of a column's top block, one of {@link #PLAIN} to {@link #DIRT}. */
    byte floorAt(int x, int z) {
        return floor[x][z];
    }

    /**
     * Returns the kind of the block on top of a column's ground or cave floor, one of {@link #NONE} to
     * {@link #STALAGMITE}.
     */
    byte coverAt(int x, int z) {
        return cover[x][z];
    }

    /** Returns the height of a stalagmite in blocks. */
    int stalagmiteHeight(int x, int z) {
        return coverHeight[x][z];
    }

    /** Returns whether a column holds a stalagmite, which visitors cannot walk through. */
    boolean isObstacle(int x, int z) {
        return cover[x][z] == STALAGMITE;
    }

    /** Returns whether a block in a mountain wall glows as part of a magma crack. */
    boolean isGlowCrack(int x, int y, int z) {
        return glow.contains(key(x, y, z));
    }

    /** Returns the rock band of a mountain block, or {@link #NO_STONE} for the mountain's normal rock. */
    byte stratumAt(int x, int y, int z) {
        double t = y + 4 * layout.noise(50, x / 24.0, z / 24.0);
        int layer = (int) Math.floor(t / STRATUM_SPACING);
        long roll = layout.hash(layer, 0, 51);
        int thickness = 1 + (int) (roll % 2);
        if (t - layer * STRATUM_SPACING >= thickness) {
            return NO_STONE;
        }
        return switch ((int) (roll / 2 % 4)) {
            case 1 -> TUFF;
            case 2 -> BLACKSTONE;
            case 3 -> BASALT;
            default -> NO_STONE;
        };
    }

    /**
     * Returns the patch of other stone that a block of the cave's rock or floor belongs to, or {@link #NO_STONE}.
     * Patches follow smooth noise that drifts with the height, with a rough edge, so they form irregular blobs. They
     * only show on the inside of the cave beyond the barrier, never on the mountain above it or around its mouth.
     */
    byte caveStoneAt(int x, int y, int z) {
        if (!facesInnerCave(x, y, z)) {
            return NO_STONE;
        }
        double rough = (layout.hash(x ^ (y << 20), z, 52) % 100) / 100.0 * 0.12;
        double u = (x + y * 0.6) / 3.5;
        double v = (z - y * 0.4) / 3.5;
        if (layout.noise(53, u, v) + rough > 0.78) {
            return TUFF;
        }
        return layout.noise(54, u, v) + rough > 0.86 ? CALCITE : NO_STONE;
    }

    /**
     * Returns whether glow lichen grows in an air block of a wall niche outside the cave, away from lava and the
     * floor's own decoration.
     */
    boolean isWallLichen(int x, int y, int z) {
        if (layout.hash(x ^ (y << 20), z, 43) % WALL_LICHEN_ODDS != 0 || !layout.shape().contains(x, z)
                || !isRock(x, z) && !layout.isWalkableZone(x, z) || layout.isLava(x, z)
                || layout.falls().isFall(x, z) || layout.forms().isNotch(x, z)
                || layout.entranceAt(x, z) != LavaArenaEntrance.OPEN || layout.rocks().isBase(x, z)
                || y < layout.groundAt(x, z) + 2 || lavaDistance[x][z] < 4) {
            return false;
        }
        return isWallSolid(x + 1, y, z) || isWallSolid(x - 1, y, z) || isWallSolid(x, y, z + 1)
                || isWallSolid(x, y, z - 1);
    }

    /** Returns whether a block outside the cave is solid ground or rock that wall lichen may grow on. */
    boolean isWallSolid(int x, int y, int z) {
        return x >= 0 && z >= 0 && x < width && z < width && layout.shape().contains(x, z) && !layout.isLava(x, z)
                && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN && !layout.falls().isFall(x, z)
                && !layout.forms().isNotch(x, z) && y <= layout.groundAt(x, z);
    }

    /** Returns whether hanging roots grow from the cave's roof into an air block. */
    boolean isHangingRoots(int x, int y, int z) {
        LavaArenaEntrance cave = layout.entrance();
        return isUndecoratedCaveAir(x, y, z) && y == cave.airTop(x, z) && layout.hash(x, z, 44) % 4 == 0;
    }

    /**
     * Returns whether a torch stands on the railing post of a column: on about every sixth post, never on two
     * neighboring ones.
     */
    boolean isRailTorch(int x, int z) {
        if (!isTorchCandidate(x, z)) {
            return false;
        }
        long roll = layout.hash(x, z, 60);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if ((dx != 0 || dz != 0) && isTorchCandidate(x + dx, z + dz) && layout.hash(x + dx, z + dz, 60) < roll) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean isTorchCandidate(int x, int z) {
        return x >= 0 && z >= 0 && x < width && z < width && layout.entranceAt(x, z) == LavaArenaEntrance.RAIL
                && layout.hash(x, z, 60) % 6 == 0;
    }

    /** Returns whether a block touches the cave's air beyond the barrier and its neighboring rows. */
    private boolean facesInnerCave(int x, int y, int z) {
        LavaArenaEntrance cave = layout.entrance();
        for (int[] step : new int[][] { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } }) {
            int nx = x + step[0];
            int ny = y + step[1];
            int nz = z + step[2];
            if (nx >= 0 && nz >= 0 && nx < width && nz < width && cave.isCaveAir(nx, ny, nz)
                    && !cave.isNearBarrier(nx, nz)) {
                return true;
            }
        }
        return false;
    }

    /** Returns whether a cave air block lies away from the portal, its lanterns and the barrier. */
    private boolean isUndecoratedCaveAir(int x, int y, int z) {
        LavaArenaEntrance cave = layout.entrance();
        return cave.isCaveAir(x, y, z) && cave.portalAt(x, y, z) == LavaArenaEntrance.NO_PORTAL
                && cave.fixtureAt(x, y, z) == LavaArenaEntrance.NO_FIXTURE && !cave.isNearBarrier(x, z);
    }

    /**
     * Returns whether glow lichen grows in a block of cave air: on a wall or the roof, never on the portal, in or next
     * to the barrier or on the floor.
     */
    boolean isLichen(int x, int y, int z) {
        if (!isUndecoratedCaveAir(x, y, z) || layout.hash(x ^ (y << 20), z, 40) % LICHEN_ODDS != 0) {
            return false;
        }
        return isCaveRock(x, y + 1, z) || isCaveRock(x + 1, y, z) || isCaveRock(x - 1, y, z)
                || isCaveRock(x, y, z + 1) || isCaveRock(x, y, z - 1);
    }

    /** Returns whether a block next to the cave's air is its rock, as opposed to air or the portal. */
    boolean isCaveRock(int x, int y, int z) {
        LavaArenaEntrance cave = layout.entrance();
        return x >= 0 && z >= 0 && x < width && z < width && !cave.isCaveAir(x, y, z)
                && cave.portalAt(x, y, z) == LavaArenaEntrance.NO_PORTAL;
    }

    /** Makes attempts, each with its own random stream, until a count of them succeeded or the attempts run out. */
    private void repeat(int count, long salt, BooleanSupplier attempt) {
        int placed = 0;
        for (int i = 0; i < count * ATTEMPTS && placed < count; i++) {
            random = new SplittableRandom(seed ^ salt ^ (i + 1) * 0x9e3779b97f4a7c15L);
            placed += attempt.getAsBoolean() ? 1 : 0;
        }
    }

    /** Returns whether flat decoration may change a column's top block. */
    private boolean isOpenFloor(int x, int z) {
        return x > 0 && z > 0 && x < width - 1 && z < width - 1 && layout.isInterior(x, z) && layout.isWalkableZone(x, z)
                && layout.isPlainFloor(x, z) && !layout.isMagma(x, z) && !layout.isObsidian(x, z)
                && entranceDistance[x][z] >= PATCH_ENTRANCE_GAP && bridgeDistance[x][z] >= 1;
    }

    /** A patch of dirt with a natural outline, about every third column carrying a dead bush. */
    private boolean bushPatch() {
        int x = 1 + random.nextInt(width - 2);
        int z = 1 + random.nextInt(width - 2);
        if (!isOpenFloor(x, z) || floor[x][z] != PLAIN || lavaDistance[x][z] < 3) {
            return false;
        }
        List<int[]> cells = blob(x, z, 1.5 + 1.5 * random.nextDouble());
        if (cells.size() < 4) {
            return false;
        }
        for (int[] cell : cells) {
            floor[cell[0]][cell[1]] = DIRT;
            if (random.nextInt(3) == 0) {
                cover[cell[0]][cell[1]] = DEAD_BUSH;
            }
        }
        return true;
    }

    /** Returns the open plain floor columns without cover within a ragged circle. */
    private List<int[]> blob(int x, int z, double radius) {
        List<int[]> cells = new ArrayList<>();
        int reach = (int) Math.ceil(radius);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int cx = x + dx;
                int cz = z + dz;
                if (Math.hypot(dx, dz) <= radius * (0.75 + 0.5 * random.nextDouble()) && isOpenFloor(cx, cz)
                        && floor[cx][cz] == PLAIN && cover[cx][cz] == NONE) {
                    cells.add(new int[] { cx, cz });
                }
            }
        }
        return cells;
    }

    /** A cluster of 1 to 4 stalagmites, at most {@link #MAX_STALAGMITE} high, on the plain floor. */
    private boolean stalagmites() {
        int x = 1 + random.nextInt(width - 2);
        int z = 1 + random.nextInt(width - 2);
        if (!fitsObstacle(x, z)) {
            return false;
        }
        List<int[]> tips = new ArrayList<>();
        int count = 1 + random.nextInt(4);
        for (int[] cell : blob(x, z, 1.5)) {
            if (tips.size() < count && fitsObstacle(cell[0], cell[1]) && random.nextInt(2) == 0) {
                tips.add(cell);
            }
        }
        if (tips.isEmpty()) {
            tips.add(new int[] { x, z });
        }
        for (int[] tip : tips) {
            cover[tip[0]][tip[1]] = STALAGMITE;
            coverHeight[tip[0]][tip[1]] = (byte) (1 + random.nextInt(MAX_STALAGMITE));
        }
        if (!keepsGroundConnected()) {
            for (int[] tip : tips) {
                cover[tip[0]][tip[1]] = NONE;
                coverHeight[tip[0]][tip[1]] = 0;
            }
            return false;
        }
        return true;
    }

    /** Returns whether an obstacle may stand on a column. */
    private boolean fitsObstacle(int x, int z) {
        return isOpenFloor(x, z) && floor[x][z] == PLAIN && cover[x][z] == NONE
                && entranceDistance[x][z] >= ENTRANCE_GAP && lavaDistance[x][z] >= LAVA_GAP
                && bridgeDistance[x][z] >= BRIDGE_GAP && craterDistance[x][z] >= CRATER_GAP
                && rockDistance[x][z] >= ROCK_GAP;
    }

    /**
     * Single dead bushes on their own dirt across the floor, shallow dips and bumps, and single brown mushrooms in dim spots:
     * along the cave's walls and on the floor far from lava.
     */
    private void scatter() {
        LavaArenaEntrance cave = layout.entrance();
        int y = LavaArenaEntrance.CAVE_FLOOR + 1;
        for (int x = 1; x < width - 1; x++) {
            for (int z = 1; z < width - 1; z++) {
                long roll = layout.hash(x, z, 41);
                if (layout.entranceAt(x, z) == LavaArenaEntrance.CAVE) {
                    boolean wall = isCaveRock(x + 1, y, z) || isCaveRock(x - 1, y, z) || isCaveRock(x, y, z + 1)
                            || isCaveRock(x, y, z - 1);
                    if (wall && roll % 3 == 0 && cave.isCaveAir(x, y, z) && !cave.isNearBarrier(x, z)
                            && !cave.isLanding(x, z) && cave.portalAt(x, y, z) == LavaArenaEntrance.NO_PORTAL) {
                        cover[x][z] = MUSHROOM;
                    }
                } else if (isOpenFloor(x, z) && floor[x][z] == PLAIN && cover[x][z] == NONE) {
                    if (roll % SINGLE_BUSH_ODDS == 0 && lavaDistance[x][z] >= LAVA_GAP) {
                        floor[x][z] = DIRT;
                        cover[x][z] = DEAD_BUSH;
                    } else if (roll / SINGLE_BUSH_ODDS % MUSHROOM_ODDS == 0
                            && lavaDistance[x][z] >= MUSHROOM_LAVA_GAP) {
                        cover[x][z] = MUSHROOM;
                    } else if (layout.hash(x, z, 48) % UNEVEN_ODDS == 0 && lavaDistance[x][z] >= LAVA_GAP
                            && entranceDistance[x][z] >= PATCH_ENTRANCE_GAP + 1) {
                        if (layout.hash(x, z, 49) % 2 == 0) {
                            floor[x][z] = DIP;
                        } else {
                            cover[x][z] = BUMP;
                        }
                    }
                }
            }
        }
    }

    /** A geyser at a spot of open floor away from lava and the entrance, unless another geyser stands near. */
    private boolean geyser(int[] spot, List<int[]> placed) {
        int x = spot[0];
        int z = spot[1];
        for (int[] other : placed) {
            if (Math.hypot(other[0] - x, other[1] - z) < GEYSER_SPACING) {
                return false;
            }
        }
        placed.add(new int[] { x, z });
        floor[x][z] = GEYSER;
        return true;
    }

    /** A crack in the floor: a narrow winding line of darker rock, flush with the floor. */
    private boolean floorCrack() {
        int x = 1 + random.nextInt(width - 2);
        int z = 1 + random.nextInt(width - 2);
        if (!isOpenFloor(x, z) || floor[x][z] != PLAIN) {
            return false;
        }
        double heading = random.nextDouble() * Math.PI * 2;
        int length = 6 + random.nextInt(11);
        double px = x + 0.5;
        double pz = z + 0.5;
        List<int[]> cells = new ArrayList<>();
        for (int step = 0; step < length; step++) {
            int cx = (int) Math.floor(px);
            int cz = (int) Math.floor(pz);
            if (!isOpenFloor(cx, cz) || floor[cx][cz] != PLAIN) {
                break;
            }
            cells.add(new int[] { cx, cz });
            heading += (random.nextDouble() - 0.5) * 1.2;
            px += Math.cos(heading);
            pz += Math.sin(heading);
        }
        if (cells.size() < 5) {
            return false;
        }
        for (int[] cell : cells) {
            floor[cell[0]][cell[1]] = CRACK;
        }
        return true;
    }

    /** Cooled crust on part of the floor directly at the lava. */
    private void crust() {
        for (int x = 1; x < width - 1; x++) {
            for (int z = 1; z < width - 1; z++) {
                if (isOpenFloor(x, z) && floor[x][z] == PLAIN && lavaDistance[x][z] <= 2
                        && layout.hash(x, z, 46) % 3 == 0) {
                    floor[x][z] = CRUST;
                }
            }
        }
    }

    /** Returns whether a column of the floor or foot slope may turn into scree. */
    private boolean isScreeGround(int x, int z) {
        return x > 0 && z > 0 && x < width - 1 && z < width - 1 && layout.isWalkableZone(x, z)
                && layout.isPlainFloor(x, z) && !layout.isMagma(x, z) && !layout.isObsidian(x, z)
                && floor[x][z] == PLAIN && bridgeDistance[x][z] >= 1;
    }

    /** A fan of scree that widens from the wall's foot down the foot slope towards the arena's center. */
    private boolean screeFan(int[] start) {
        int center = layout.shape().center();
        double heading = Math.atan2(center - start[1], center - start[0]) + (random.nextDouble() - 0.5) * 0.6;
        int length = 4 + random.nextInt(6);
        List<int[]> cells = new ArrayList<>();
        for (int step = 0; step <= length; step++) {
            double half = 0.5 + step * 0.45;
            double px = start[0] + 0.5 + Math.cos(heading) * step;
            double pz = start[1] + 0.5 + Math.sin(heading) * step;
            int reach = (int) Math.ceil(half);
            for (int side = -reach; side <= reach; side++) {
                if (Math.abs(side) > half * (0.7 + 0.6 * random.nextDouble())) {
                    continue;
                }
                int cx = (int) Math.floor(px - Math.sin(heading) * side);
                int cz = (int) Math.floor(pz + Math.cos(heading) * side);
                if (isScreeGround(cx, cz) && entranceDistance[cx][cz] >= PATCH_ENTRANCE_GAP) {
                    cells.add(new int[] { cx, cz });
                }
            }
        }
        if (cells.size() < 6) {
            return false;
        }
        for (int[] cell : cells) {
            floor[cell[0]][cell[1]] = SCREE;
        }
        return true;
    }

    /** Returns whether a column is mountain rock without entrance, lavafall or river notch. */
    private boolean isRock(int x, int z) {
        return layout.shape().contains(x, z) && layout.mountainDepth(x, z) > 0
                && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN && !layout.falls().isFall(x, z)
                && !layout.forms().isNotch(x, z) && !layout.isWalkableZone(x, z) && !layout.isVoidColumn(x, z);
    }

    /** Returns whether a block of a mountain column shows a side face to a lower neighboring column. */
    private boolean isExposedWall(int x, int y, int z) {
        for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
            int nx = x + step[0];
            int nz = z + step[1];
            if (nx >= 0 && nz >= 0 && nx < width && nz < width && layout.groundAt(nx, nz) < y) {
                return true;
            }
        }
        return false;
    }

    /**
     * A glowing crack that runs down a steep wall above the foot slope, as magma in the wall's face. It never forms a
     * top face, so no visitor can stand on it.
     */
    private boolean glowCrack(int[] start) {
        int x = start[0];
        int z = start[1];
        int y = layout.groundAt(x, z) - 1 - random.nextInt(3);
        int length = 5 + random.nextInt(8);
        List<Long> blocks = new ArrayList<>();
        int[][] steps = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        for (int step = 0; step < length && y >= LavaArenaLayout.FLOOR + CRACK_MIN_HEIGHT; step++) {
            if (isRock(x, z) && layout.mountainDepth(x, z) > layout.footWidth(x, z) + 1 && y < layout.groundAt(x, z)
                    && isExposedWall(x, y, z)) {
                blocks.add(key(x, y, z));
            }
            if (random.nextInt(2) == 0) {
                int[] side = steps[random.nextInt(4)];
                x = Math.max(1, Math.min(width - 2, x + side[0]));
                z = Math.max(1, Math.min(width - 2, z + side[1]));
            } else {
                y--;
            }
        }
        if (blocks.size() < 3) {
            return false;
        }
        glow.addAll(blocks);
        return true;
    }



    /** Checks that the walkable ground stays connected after obstacles were set; the obstacles themselves excepted. */
    private boolean keepsGroundConnected() {
        boolean[][] now = reach();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (reached[x][z] && !now[x][z] && !isObstacle(x, z)) {
                    return false;
                }
            }
        }
        reached = now;
        return true;
    }

    /** Packs a position: x and z below 4096, y below 256. */
    private static long key(int x, int y, int z) {
        return (long) x << 20 | (long) z << 8 | y;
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
                if (layout.isWalkableZone(nx, nz) && !isObstacle(nx, nz) && !visited[nx][nz]
                        && Math.abs(layout.surfaceAt(nx, nz) - layout.surfaceAt(at[0], at[1])) <= 1) {
                    visited[nx][nz] = true;
                    queue.add(new int[] { nx, nz });
                }
            }
        }
        return visited;
    }
}
