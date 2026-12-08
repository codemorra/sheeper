package de.codemorra.sheeper.world.arena;

import java.util.ArrayDeque;
import java.util.SplittableRandom;

/**
 * The data stage of the lava arena: a caldera floor with a central crater lake inside a mountain range, and the
 * {@link LavaArenaEntrance} with the portal cave and the stairway down to the floor. It holds only heights and
 * masks, in coordinates relative to the arena's minimum corner, so that its invariants can be tested without
 * Minecraft. {@link LavaArenaTemplate} turns it into blocks.
 */
final class LavaArenaLayout {
    /** Height of the basin floor; the stepped floor lies up to two blocks above it. */
    static final int FLOOR = 12;
    /** The lava surface block, two blocks below the floor, so the crater lake lies slightly sunken. */
    static final int LAVA_LEVEL = FLOOR - 2;
    static final int HEIGHT = 64;
    /** Width of the climbable rubble slope at the mountain's foot. */
    static final int FOOT_WIDTH = 10;
    static final int WALL_WIDTH = 8;
    /**
     * Lowest crest height. A visitor limited to the lower part of the basin and the foot slope must not
     * be able to look over the crest into the empty dimension.
     */
    static final int CREST_MIN = FLOOR + 30;
    static final int CREST_SPAN = 16;
    /** Floor between the entrance and the crater lake. */
    private static final int LAKE_CLEARANCE = 8;
    private static final double MAX_LAKE_RADIUS = 0.85;
    private static final int ANGLES = 720;

    /** Column kinds of the entrance. */
    static final byte OPEN = 0;
    static final byte PATH = 1;
    static final byte CAVE = 2;
    static final byte CAVE_ROCK = 3;

    /** Parts of the return portal. */
    static final int NO_PORTAL = 0;
    static final int PORTAL_FRAME = 1;
    static final int PORTAL_OPENING = 2;

    private final ArenaShape shape;
    private final int width;
    private final long seed;
    private final LavaArenaEntrance entrance;
    private final boolean[][] lake;
    private final float[][] shore;
    private final short[][] ground;
    private final short[][] lavaTop;
    private int lavaColumns;

    LavaArenaLayout(int area, int craterLakePercent, long seed) {
        if (!LavaArenaLimits.allowsCraterLakePercent(craterLakePercent)) {
            throw new IllegalArgumentException("Invalid crater lake share: " + craterLakePercent);
        }
        this.seed = seed;
        shape = new ArenaShape(area, seed);
        width = shape.width();
        lake = new boolean[width][width];
        ground = new short[width][width];
        lavaTop = new short[width][width];

        SplittableRandom random = new SplittableRandom(seed ^ 0x3845adec1cfabe31L);
        double[] outline = lakeOutline(random);
        entrance = new LavaArenaEntrance(shape, seed);
        double heading = Math.atan2(shape.outZ(), shape.outX());
        double rim = shape.entranceRim();
        shapeLake(outline, heading, rim, craterLakePercent);
        shore = distanceToNearest(lake, true);
        shapeGround();
    }

    ArenaShape shape() {
        return shape;
    }

    int width() {
        return width;
    }

    LavaArenaEntrance entrance() {
        return entrance;
    }

    int arrivalX() {
        return entrance.arrivalX();
    }

    int arrivalZ() {
        return entrance.arrivalZ();
    }

    /** Returns the y of the arriving player's feet, on the cave floor. */
    int arrivalY() {
        return entrance.arrivalY();
    }

    /** Returns the x step of the direction that leads from the portal out of the cave. */
    int exitX() {
        return entrance.exitX();
    }

    /** Returns the z step of the direction that leads from the portal out of the cave. */
    int exitZ() {
        return entrance.exitZ();
    }

    int lavaColumns() {
        return lavaColumns;
    }

    /** Returns the y of the highest solid block; for lava columns, of the lake bed; for the cave, of its roof. */
    int groundAt(int x, int z) {
        return ground[x][z];
    }

    /** Returns the y of the block that visitors walk on: the cave floor in the cave, otherwise the ground. */
    int surfaceAt(int x, int z) {
        return entrance.kind(x, z) == LavaArenaEntrance.CAVE ? LavaArenaEntrance.CAVE_FLOOR : ground[x][z];
    }

    /** Returns the entrance kind of a column, one of the kinds of {@link LavaArenaEntrance}. */
    byte entranceAt(int x, int z) {
        return entrance.kind(x, z);
    }

    /** Returns whether the entrance protects this column: the cave, terrace and stairway with a margin. */
    boolean isProtectedEntrance(int x, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int nx = x + dx;
                int nz = z + dz;
                if (nx >= 0 && nz >= 0 && nx < width && nz < width && entrance.kind(nx, nz) != LavaArenaEntrance.OPEN) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Returns the y of the top lava block, or 0 for a column without lava. */
    int lavaTopAt(int x, int z) {
        return lavaTop[x][z];
    }

    boolean isLava(int x, int z) {
        return lake[x][z];
    }

    /** Returns the distance to the nearest lava column; 0 for lava itself. */
    float shoreDistance(int x, int z) {
        return shore[x][z];
    }

    boolean isInterior(int x, int z) {
        return shape.distanceToRim(x, z) >= 0;
    }

    /** Returns how far a column lies outside the interior, in blocks; 0 inside it. */
    float mountainDepth(int x, int z) {
        return Math.max(0, -shape.distanceToRim(x, z));
    }

    /** Magma only directly at the lake shore, where the arena's later lava rain will start. */
    boolean isMagma(int x, int z) {
        return !lake[x][z] && entranceAt(x, z) == LavaArenaEntrance.OPEN && shore[x][z] <= 1.5F
                && hash(x, z, 11) % 7 == 0;
    }

    boolean isObsidian(int x, int z) {
        return !lake[x][z] && entranceAt(x, z) == LavaArenaEntrance.OPEN && shore[x][z] <= 2.5F && !isMagma(x, z)
                && hash(x, z, 12) % 9 == 0;
    }

    /** Returns a stable pseudo-random value for a column and purpose. */
    long hash(int x, int z, int salt) {
        return mix(mix(seed ^ (salt * 0x632be59bd9b4e019L)) + x * 0x9e3779b97f4a7c15L + z * 0xc2b2ae3d27d4eb4fL) >>> 1;
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }

    /** Smooth value noise in [0, 1) with a feature size of one lattice cell. */
    private double noise(int salt, double x, double z) {
        int x0 = (int) Math.floor(x);
        int z0 = (int) Math.floor(z);
        double fx = smooth(x - x0);
        double fz = smooth(z - z0);
        double top = lerp(corner(salt, x0, z0), corner(salt, x0 + 1, z0), fx);
        double bottom = lerp(corner(salt, x0, z0 + 1), corner(salt, x0 + 1, z0 + 1), fx);
        return lerp(top, bottom, fz);
    }

    private double corner(int salt, int x, int z) {
        return (hash(x, z, 100 + salt) >>> 10) * 0x1.0p-53;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    /** Builds the angular radius profile of the lake: broad lobes plus sharp random spikes for jagged edges. */
    private static double[] lakeOutline(SplittableRandom random) {
        double[] phases = new double[4];
        for (int i = 0; i < phases.length; i++) {
            phases[i] = random.nextDouble() * 2 * Math.PI;
        }
        int spikes = 36;
        double[] spike = new double[spikes];
        for (int i = 0; i < spikes; i++) {
            spike[i] = random.nextDouble() * 2 - 1;
        }
        double[] outline = new double[ANGLES];
        for (int i = 0; i < ANGLES; i++) {
            double angle = i * 2 * Math.PI / ANGLES;
            double position = angle / (2 * Math.PI) * spikes;
            int lower = (int) Math.floor(position) % spikes;
            double along = position - Math.floor(position);
            double jagged = lerp(spike[lower], spike[(lower + 1) % spikes], along);
            outline[i] = 1 + 0.16 * Math.cos(2 * angle + phases[0]) + 0.12 * Math.cos(3 * angle + phases[1])
                    + 0.09 * Math.cos(5 * angle + phases[2]) + 0.06 * Math.cos(7 * angle + phases[3]) + 0.25 * jagged;
        }
        return outline;
    }

    private static double outlineAt(double[] outline, double angle) {
        double position = (angle < 0 ? angle + 2 * Math.PI : angle) / (2 * Math.PI) * ANGLES;
        int lower = (int) Math.floor(position) % ANGLES;
        return lerp(outline[lower], outline[(lower + 1) % ANGLES], position - Math.floor(position));
    }

    /** Scales the crater lake until its columns match the requested share of the interior. */
    private void shapeLake(double[] outline, double heading, double rim, int craterLakePercent) {
        float[][] radial = new float[width][width];
        float[][] profile = new float[width][width];
        float[][] limit = new float[width][width];
        // Keeps the lake away from the stairway and the floor in front of it, with a smooth outline.
        double narrow = Math.max(0.12, (entrance.minAxial() - LAKE_CLEARANCE) / rim);
        boolean[][] entranceColumns = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                entranceColumns[x][z] = entrance.kind(x, z) != LavaArenaEntrance.OPEN;
            }
        }
        float[][] clearance = distanceToNearest(entranceColumns, true);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                float distance = shape.distanceToRim(x, z);
                if (distance < 0 || clearance[x][z] < LAKE_CLEARANCE) {
                    continue;
                }
                int dx = x - shape.center();
                int dz = z - shape.center();
                double radius = Math.hypot(dx, dz);
                double angle = Math.atan2(dz, dx);
                radial[x][z] = (float) (radius / (distance + radius));
                profile[x][z] = (float) outlineAt(outline, angle);
                double away = Math.abs(Math.atan2(Math.sin(angle - heading), Math.cos(angle - heading)));
                double t = Math.min(1, Math.max(0, (away - 0.3) / 0.7));
                limit[x][z] = (float) lerp(narrow, MAX_LAKE_RADIUS, smooth(t));
            }
        }

        long wanted = Math.round(craterLakePercent / 100.0 * shape.area());
        double low = 0.02;
        double high = 4;
        double best = low;
        long bestMiss = Long.MAX_VALUE;
        for (int i = 0; i < 24; i++) {
            double scale = (low + high) / 2;
            long count = countLake(radial, profile, limit, scale);
            if (Math.abs(count - wanted) < bestMiss) {
                bestMiss = Math.abs(count - wanted);
                best = scale;
            }
            if (count < wanted) {
                low = scale;
            } else {
                high = scale;
            }
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (shape.distanceToRim(x, z) >= 0 && inLake(radial, profile, limit, best, x, z)) {
                    lake[x][z] = true;
                    lavaColumns++;
                }
            }
        }
        sealPockets();
    }

    /** Turns ground that only touches the rest of the interior diagonally into lava, so no pocket stays unreachable. */
    private void sealPockets() {
        boolean[][] reached = new boolean[width][width];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        // Just inside the rim on the entrance axis, where the stairway reaches the floor and the lake keeps away.
        int start = (int) Math.floor(shape.entranceRim()) - 1;
        int startX = shape.columnX(start, 0);
        int startZ = shape.columnZ(start, 0);
        queue.add(new int[] { startX, startZ });
        reached[startX][startZ] = true;
        while (!queue.isEmpty()) {
            int[] at = queue.removeFirst();
            for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                int nx = at[0] + step[0];
                int nz = at[1] + step[1];
                if (nx >= 0 && nz >= 0 && nx < width && nz < width && !reached[nx][nz] && !lake[nx][nz]
                        && shape.distanceToRim(nx, nz) >= 0) {
                    reached[nx][nz] = true;
                    queue.add(new int[] { nx, nz });
                }
            }
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (shape.distanceToRim(x, z) >= 0 && !lake[x][z] && !reached[x][z]) {
                    lake[x][z] = true;
                    lavaColumns++;
                }
            }
        }
    }

    private long countLake(float[][] radial, float[][] profile, float[][] limit, double scale) {
        long count = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (shape.distanceToRim(x, z) >= 0 && inLake(radial, profile, limit, scale, x, z)) {
                    count++;
                }
            }
        }
        return count;
    }

    private static boolean inLake(float[][] radial, float[][] profile, float[][] limit, double scale, int x, int z) {
        return radial[x][z] < Math.min(scale * profile[x][z], limit[x][z]);
    }

    /**
     * Computes the distance to the nearest column whose mask equals {@code source} with a two-pass
     * chamfer transform. Neighboring columns differ by at most one block, so slopes derived from it
     * never become steeper than the distance itself.
     */
    private float[][] distanceToNearest(boolean[][] mask, boolean source) {
        float[][] distance = new float[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                distance[x][z] = mask[x][z] == source ? 0 : Float.MAX_VALUE / 4;
            }
        }
        float diagonal = (float) Math.sqrt(2);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                float value = distance[x][z];
                if (x > 0) {
                    value = Math.min(value, distance[x - 1][z] + 1);
                    if (z > 0) {
                        value = Math.min(value, distance[x - 1][z - 1] + diagonal);
                    }
                    if (z < width - 1) {
                        value = Math.min(value, distance[x - 1][z + 1] + diagonal);
                    }
                }
                if (z > 0) {
                    value = Math.min(value, distance[x][z - 1] + 1);
                }
                distance[x][z] = value;
            }
        }
        for (int x = width - 1; x >= 0; x--) {
            for (int z = width - 1; z >= 0; z--) {
                float value = distance[x][z];
                if (x < width - 1) {
                    value = Math.min(value, distance[x + 1][z] + 1);
                    if (z > 0) {
                        value = Math.min(value, distance[x + 1][z - 1] + diagonal);
                    }
                    if (z < width - 1) {
                        value = Math.min(value, distance[x + 1][z + 1] + diagonal);
                    }
                }
                if (z < width - 1) {
                    value = Math.min(value, distance[x][z + 1] + 1);
                }
                distance[x][z] = value;
            }
        }
        return distance;
    }

    private void shapeGround() {
        float[][] inner = distanceToNearest(lake, false);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (!shape.contains(x, z)) {
                    continue;
                }
                byte kind = entrance.kind(x, z);
                if (lake[x][z]) {
                    int depth = Math.min(4, 1 + (int) (inner[x][z] / 3));
                    ground[x][z] = (short) (LAVA_LEVEL - depth);
                    lavaTop[x][z] = LAVA_LEVEL;
                } else if (kind == LavaArenaEntrance.OPEN || kind == LavaArenaEntrance.CAVE
                        || kind == LavaArenaEntrance.CAVE_ROCK) {
                    ground[x][z] = (short) columnHeight(x, z, bankedFloor(x, z));
                } else {
                    int natural = columnHeight(x, z, bankedFloor(x, z));
                    boolean railing = kind == LavaArenaEntrance.RAIL || kind == LavaArenaEntrance.RAIL_GAP;
                    if (railing && shape.distanceToRim(x, z) < -FOOT_WIDTH && natural >= entrance.surface(x, z) + 2) {
                        // The mountain wall rises beside the way and needs no railing.
                        entrance.open(x, z);
                        ground[x][z] = (short) natural;
                    } else {
                        ground[x][z] = (short) entrance.surface(x, z);
                    }
                }
            }
        }
        limitSlopes();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                byte kind = entrance.kind(x, z);
                if (kind == LavaArenaEntrance.CAVE || kind == LavaArenaEntrance.CAVE_ROCK) {
                    ground[x][z] = (short) Math.max(ground[x][z], LavaArenaEntrance.ROOF_TOP);
                }
            }
        }
    }

    /** The basin floor with its low steps, sloping down to the lake and rising to a broken crater rim. */
    private int bankedFloor(int x, int z) {
        int floor = FLOOR + (int) Math.floor(3 * noise(0, x / 22.0, z / 22.0));
        double distance = shore[x][z];
        // The shore is flush with the lava surface, so visitors can climb out anywhere.
        int bank = LAVA_LEVEL + (int) Math.floor(distance * 0.5);
        int rim = (int) Math.floor(Math.max(0, Math.min(2.4, 2.9 - Math.abs(distance - 7) * 0.5)));
        boolean broken = noise(1, x / 14.0, z / 14.0) > 0.62;
        return Math.min(floor, bank) + (broken ? 0 : rim);
    }

    private int columnHeight(int x, int z, int floor) {
        double depth = mountainDepth(x, z);
        double rubble = 1.6 * noise(2, x / 9.0, z / 9.0);
        if (depth < FOOT_WIDTH) {
            return floor + (int) Math.floor(0.6 * depth + rubble);
        }
        double start = floor + Math.floor(0.6 * FOOT_WIDTH + rubble);
        double crest = CREST_MIN + Math.floor(CREST_SPAN * noise(3, x / 16.0, z / 16.0));
        double t = Math.min(1, (depth - FOOT_WIDTH) / WALL_WIDTH);
        double height = lerp(start, crest, t);
        if (t < 1) {
            double envelope = Math.sin(Math.PI * t);
            height += 2.5 * envelope * (noise(4, x / 7.0, z / 7.0) * 2 - 1);
            double crack = noise(5, x / 5.0, z / 5.0);
            if (crack > 0.8) {
                height -= 7 * envelope * (crack - 0.8) / 0.2;
            }
        }
        return (int) Math.round(height);
    }

    /**
     * Evens out the walkable ground so that neighboring columns never differ by more than one block. The entrance
     * keeps its heights: first the ground around it is lowered where it rises too steeply, then raised where it
     * falls away too steeply.
     */
    private void limitSlopes() {
        for (int sign : new int[] { -1, 1 }) {
            boolean changed;
            int passes = 0;
            do {
                changed = false;
                for (int x = 0; x < width; x++) {
                    for (int z = 0; z < width; z++) {
                        changed |= limitSlope(x, z, sign);
                    }
                }
                for (int x = width - 1; x >= 0; x--) {
                    for (int z = width - 1; z >= 0; z--) {
                        changed |= limitSlope(x, z, sign);
                    }
                }
            } while (changed && ++passes < 60);
        }
    }

    /**
     * Moves one column towards its neighbors.
     *
     * @param sign -1 to lower the column to one block above its lowest neighbor, 1 to raise it to one block below
     *        its highest neighbor
     * @return whether the column changed
     */
    private boolean limitSlope(int x, int z, int sign) {
        if (!isWalkableZone(x, z) || entrance.kind(x, z) != LavaArenaEntrance.OPEN) {
            return false;
        }
        int limit = ground[x][z];
        for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
            int nx = x + step[0];
            int nz = z + step[1];
            // Ground beside a railing sinks towards its base, so the way runs in a cut rather than below a cliff. It
            // is not raised to it, which could contradict the railing of a lower part of the stairway nearby.
            boolean railing = sign < 0 && shape.contains(nx, nz) && (entrance.kind(nx, nz) == LavaArenaEntrance.RAIL
                    || entrance.kind(nx, nz) == LavaArenaEntrance.RAIL_GAP);
            if (isWalkableZone(nx, nz) || railing) {
                int bound = surfaceAt(nx, nz) - sign;
                limit = sign < 0 ? Math.min(limit, bound) : Math.max(limit, bound);
            }
        }
        if (limit != ground[x][z]) {
            ground[x][z] = (short) limit;
            return true;
        }
        return false;
    }

    /**
     * The interior and the foot slope without lava, plus the cave floor, the terrace, the stairway and its apron: the ground
     * that visitors are meant to walk on, at {@link #surfaceAt}. The railing, its gaps and worn gaps in the stairs
     * are left out.
     */
    boolean isWalkableZone(int x, int z) {
        if (x < 0 || z < 0 || x >= width || z >= width || !shape.contains(x, z) || lake[x][z]) {
            return false;
        }
        return switch (entrance.kind(x, z)) {
            case LavaArenaEntrance.PATH, LavaArenaEntrance.TERRACE, LavaArenaEntrance.CAVE, LavaArenaEntrance.APRON -> true;
            case LavaArenaEntrance.OPEN -> shape.distanceToRim(x, z) >= -FOOT_WIDTH;
            default -> false;
        };
    }
}
