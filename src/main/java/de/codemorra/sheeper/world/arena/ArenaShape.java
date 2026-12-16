package de.codemorra.sheeper.world.arena;

import java.util.SplittableRandom;

/**
 * A connected, irregular interior with a continuous outer ring that depends on the layout: the mountain range, a lava
 * sea up to the island's edge with a stretch of mountains on the portal side, the void beyond a crumbling cliff edge,
 * or the cave's rock wall, which opens in a few bays of lava sea that run out into the fog. On one block axis the mountains bulge outwards, or a rock floats in the void, and hold the portal cave without
 * taking room from the interior.
 */
final class ArenaShape {
    private static final int SAMPLES = 720;
    /** Width of the margin around the interior that holds the mountain range. */
    static final int MOUNTAIN_WIDTH = 30;
    // The generator envelope is independent of the configurable test range. Measured over 5,000 seeds at the largest
    // area: up to 176 for the mountains and 189 for the island; the rest is headroom.
    static final int MAX_HALF_SPAN = 200;
    /** Smallest rim distance from the center on the entrance axis, which leaves room for the stairway and floor. */
    static final int MIN_ENTRANCE_RIM = 20;
    /**
     * Half the width around the entrance axis over which the rim runs straight across in front of the portal cave;
     * beyond it the rim turns back out at 45 degrees until it meets the outline. The entrance axis lies where the rim
     * comes closest to the center, so the outline beside it often curves out; the straight front keeps the interior
     * from reaching around the cave, so the mountains enclose it on both sides.
     */
    private static final int ENTRANCE_FRONT_HALF_WIDTH = LavaArenaEntrance.ROCK_HALF_WIDTH + 6;
    /** Depth below the rim of the center of the round bulge around the entrance axis. */
    private static final int BULGE_CENTER_DEPTH = 22;
    private static final int BULGE_RADIUS = 20;
    /** Extra margin of the footprint, so that the bulge fits on any axis. */
    private static final int BULGE_MARGIN = BULGE_CENTER_DEPTH + BULGE_RADIUS - MOUNTAIN_WIDTH;
    /** Half the angle around the entrance axis over which the island's mountains stand at full height. */
    private static final double RANGE_HALF_ANGLE = Math.toRadians(35);
    /** Angle beyond that over which the fog edge moves back in to the usual distance from the shore. */
    private static final double RANGE_TAPER_ANGLE = Math.toRadians(20);
    /** Extra distance of the fog edge where the island's mountains stand, so their wall stays clear of the fog. */
    private static final int RANGE_FOG_GAP = 10;
    /** An arm of the island's mountains bends back by up to this many blocks at this distance along it (test values). */
    private static final double ARM_BEND = 8;
    private static final double ARM_BEND_REACH = 40;
    /** Least lava sea between the island's shore and the start of the fog edge (test value). */
    static final int FOG_GAP = 10;
    /** The void layout's floating rock: depth of its center beyond the rim and its radius. */
    private static final int ROCK_CENTER_DEPTH = 22;
    private static final int ROCK_RADIUS = 14;
    /** Width of the void layout's crumbling ring beyond the rim. */
    static final int CRUMBLE_WIDTH = 3;
    /** Least void between the cliff edge and the start of the fog edge (test value). */
    static final int VOID_FOG_GAP = 8;
    /** Half the width of the corridor across the void that holds the rock arch to the floating rock. */
    private static final int BRIDGE_HALF_WIDTH = 8;
    /** The cave's bays of lava sea: their number, half their width at the rim and how much they widen outwards. */
    private static final int MIN_BAYS = 2;
    private static final int MAX_BAYS = 4;
    private static final double BAY_MIN_HALF_WIDTH = 6;
    private static final double BAY_MAX_HALF_WIDTH = 14;
    private static final double BAY_WIDENING = 0.3;
    /** Bays keep this angle from the entrance axis, so the portal cave always lies in a stretch of wall. */
    private static final double BAY_AXIS_GAP = Math.toRadians(70);

    private final ArenaSkeleton skeleton;
    private final int center;
    private final float[][] distances;
    private final int area;
    private final Outline outline;
    private final double scale;
    private final int outX;
    private final int outZ;
    private final double entranceRim;
    private final int bulgeDepth;
    private final int bulgeRadius;
    /** The fog edge relative to the center column, or null for a layout enclosed by mountains. */
    private final ArenaEdge edge;
    /**
     * Where the island's mountains leave the rim on either side, relative to the center column: the point on the rim
     * and the wall's outward normal there, as {x, z, normal x, normal z}. Beyond, the wall runs on straight.
     */
    private final double[][] rangeEnds = new double[2][];
    /**
     * Per arm, how its wall bends away from a straight line: depth added per squared block along the arm; positive bends
     * it forward towards the island, negative back.
     */
    private final double[] armBend = new double[2];
    /** The cave's bays: their direction from the center and half their width at the rim; empty in other layouts. */
    private final double[][] bays;

    ArenaShape(ArenaSkeleton skeleton, int targetArea, long seed) {
        if (targetArea <= 0) {
            throw new IllegalArgumentException("Invalid arena area: " + targetArea);
        }
        this.skeleton = skeleton;
        SplittableRandom random = new SplittableRandom(seed);
        outline = new Outline(1.05 + random.nextDouble() * 0.25, angle(random), angle(random),
                angle(random), angle(random));
        double sum = 0;
        double maxRadius = 0;
        for (int i = 0; i < SAMPLES; i++) {
            double radius = outline.radius(i * (2 * Math.PI) / SAMPLES);
            sum += radius * radius;
            maxRadius = Math.max(maxRadius, radius);
        }
        // The polar area integral is half the integral of the squared radius.
        double fitted = Math.sqrt(targetArea / (Math.PI * sum / SAMPLES));
        // The straight front before the portal cave takes some interior; growing the outline makes up for it. The
        // outline only grows, so the axis keeps the room it was chosen for.
        int axis = entranceAxis(fitted);
        for (int pass = 0; pass < 3; pass++) {
            fitted *= Math.sqrt(targetArea / (double) Math.max(1, interiorArea(fitted, maxRadius, axis)));
        }
        scale = fitted;

        outX = Math.round((float) StrictMath.cos(axis * Math.PI / 2));
        outZ = Math.round((float) StrictMath.sin(axis * Math.PI / 2));
        entranceRim = rimRadius(axis * Math.PI / 2);
        double axisAngle = StrictMath.atan2(outZ, outX);
        for (int side = 0; side < 2; side++) {
            double angle = axisAngle + (side == 0 ? RANGE_HALF_ANGLE : -RANGE_HALF_ANGLE);
            double px = rimRadius(angle) * StrictMath.cos(angle);
            double pz = rimRadius(angle) * StrictMath.sin(angle);
            double step = 0.01;
            double tx = rimRadius(angle + step) * StrictMath.cos(angle + step)
                    - rimRadius(angle - step) * StrictMath.cos(angle - step);
            double tz = rimRadius(angle + step) * StrictMath.sin(angle + step)
                    - rimRadius(angle - step) * StrictMath.sin(angle - step);
            double length = StrictMath.hypot(tx, tz);
            // The rim runs counterclockwise, so its outward normal points to the right of the tangent.
            rangeEnds[side] = new double[] { px, pz, tz / length, -tx / length };
        }
        // Drawn from a stream of their own, so the other random choices stay as they were.
        SplittableRandom bends = new SplittableRandom(seed ^ 0x4f1bbcdcbfa53e0aL);
        for (int side = 0; side < 2; side++) {
            // Back by up to ARM_BEND blocks at ARM_BEND_REACH along the arm, forward by up to half of it, so the arm
            // stays clear of the island's shore.
            armBend[side] = (bends.nextDouble() * 1.5 - 1) * ARM_BEND / (ARM_BEND_REACH * ARM_BEND_REACH);
        }

        bays = skeleton == ArenaSkeleton.CAVE ? planBays(seed) : new double[0][];
        boolean floating = skeleton == ArenaSkeleton.VOID;
        bulgeDepth = floating ? ROCK_CENTER_DEPTH : BULGE_CENTER_DEPTH;
        bulgeRadius = floating ? ROCK_RADIUS : BULGE_RADIUS;
        edge = switch (skeleton) {
            case ISLAND, CAVE -> fitEdge(true);
            case VOID -> fitEdge(false);
            case MOUNTAINS -> null;
        };
        center = switch (skeleton) {
            case MOUNTAINS -> (int) Math.ceil(maxRadius * scale) + MOUNTAIN_WIDTH + BULGE_MARGIN + 2;
            case ISLAND, CAVE -> (int) Math.ceil(Math.max(edge.maxRadius() + ArenaEdge.SEA_BEYOND_FOG,
                    entranceRim + bulgeDepth + bulgeRadius)) + 2;
            // Around the plateau a ring of void holds its floating debris.
            case VOID -> (int) Math.ceil(Math.max(maxRadius * scale + CRUMBLE_WIDTH + 1,
                    entranceRim + bulgeDepth + bulgeRadius) + LavaArenaDebris.REACH) + 2;
        };
        if (center > MAX_HALF_SPAN) {
            throw new IllegalStateException("Arena outline exceeds its maximum footprint");
        }
        distances = new float[center * 2 + 1][center * 2 + 1];
        int counted = 0;
        for (int x = 0; x < width(); x++) {
            for (int z = 0; z < width(); z++) {
                int dx = x - center;
                int dz = z - center;
                float distance = (float) rimDistance(dx, dz, scale, outX, outZ, entranceRim);
                distances[x][z] = distance;
                if (distance >= 0) {
                    counted++;
                }
            }
        }
        area = counted;
    }

    /**
     * Fits the fog edge around a layout without an enclosing range: a smooth curve that keeps at least
     * {@link #FOG_GAP} blocks of sea in front of every shore of the island, and further out before its mountains on the
     * portal side, or {@link #VOID_FOG_GAP} blocks of void beyond the cliff. It keeps the portal cave clear of the fog
     * and, on the island, within the side bound. The required distance per direction is smoothed to a few harmonics,
     * then pushed out until it is met everywhere, so the fog follows the interior without its sharp bends.
     *
     * @param island whether to fit the island's edge rather than the void's
     */
    private ArenaEdge fitEdge(boolean island) {
        double[] required = new double[SAMPLES];
        // The fog, and the island's side bound, lie half a column behind the cave's farthest rock.
        double behindCave = entranceRim + LavaArenaEntrance.ROCK_REACH + 1.5
                - (island ? ArenaEdge.BOUND_BEYOND_FOG : 0);
        double axisAngle = StrictMath.atan2(outZ, outX);
        for (int i = 0; i < SAMPLES; i++) {
            double angle = i * (2 * Math.PI) / SAMPLES;
            double off = angle - axisAngle;
            required[i] = rimRadius(angle)
                    + (island ? FOG_GAP + RANGE_FOG_GAP * rangeWeight(off) : VOID_FOG_GAP);
            // Directions through the cave's rock reach the line just behind it.
            if (StrictMath.cos(off) > 0
                    && Math.abs(behindCave * StrictMath.tan(off)) <= LavaArenaEntrance.ROCK_HALF_WIDTH + 1) {
                required[i] = Math.max(required[i], behindCave / StrictMath.cos(off));
            }
        }
        double[] coefficients = new double[ArenaEdge.COEFFICIENTS];
        for (int i = 0; i < SAMPLES; i++) {
            double angle = i * (2 * Math.PI) / SAMPLES;
            coefficients[0] += required[i] / SAMPLES;
            for (int k = 1; k <= ArenaEdge.HARMONICS; k++) {
                coefficients[2 * k - 1] += 2 * required[i] * StrictMath.cos(k * angle) / SAMPLES;
                coefficients[2 * k] += 2 * required[i] * StrictMath.sin(k * angle) / SAMPLES;
            }
        }
        ArenaEdge smooth = new ArenaEdge(0, 0, coefficients);
        double shortfall = 0;
        for (int i = 0; i < SAMPLES; i++) {
            shortfall = Math.max(shortfall, required[i] - smooth.radiusAt(i * (2 * Math.PI) / SAMPLES));
        }
        // A little extra covers the directions between the samples.
        coefficients[0] += shortfall + 0.5;
        return new ArenaEdge(0, 0, coefficients);
    }

    /**
     * Spreads the cave's bays over the rim away from the entrance axis: each lies in its own share of the free arc, at
     * a random place within it, so they neither touch each other nor the portal cave's wall.
     *
     * @return per bay its direction as {@code atan2(dz, dx)} and half its width at the rim
     */
    private double[][] planBays(long seed) {
        // Its own stream, so the bays change nothing else drawn from the seed.
        SplittableRandom random = new SplittableRandom(seed ^ 0x5be0cd19137e2179L);
        int count = MIN_BAYS + random.nextInt(MAX_BAYS - MIN_BAYS + 1);
        double axisAngle = StrictMath.atan2(outZ, outX);
        double share = (2 * Math.PI - 2 * BAY_AXIS_GAP) / count;
        double[][] planned = new double[count][];
        for (int i = 0; i < count; i++) {
            double angle = axisAngle + BAY_AXIS_GAP + share * (i + 0.2 + 0.6 * random.nextDouble());
            double rim = rimRadius(angle);
            // Narrower on a small arena, and never more than a fifth of the share's length along the rim.
            double halfWidth = Math.min(BAY_MAX_HALF_WIDTH, Math.max(BAY_MIN_HALF_WIDTH,
                    Math.min(rim * 0.25, share * rim / 5)));
            planned[i] = new double[] { angle, BAY_MIN_HALF_WIDTH + random.nextDouble() * (halfWidth - BAY_MIN_HALF_WIDTH) };
        }
        return planned;
    }

    /**
     * Returns how far a column lies behind the cave's wall, in blocks; negative in front of it. The wall follows the
     * rim except in the bays, straight strips around their direction that widen outwards. Beside a bay the wall's
     * depth is the column's distance from the bay's side, so the wall turns along it out through the fog and nobody
     * gets behind it.
     */
    double caveWallDepth(int x, int z) {
        double dx = x - center;
        double dz = z - center;
        double depth = -distances[x][z];
        for (double[] bay : bays) {
            double cos = StrictMath.cos(bay[0]);
            double sin = StrictMath.sin(bay[0]);
            double along = dx * cos + dz * sin;
            if (along <= 0) {
                continue;
            }
            double rim = rimRadius(bay[0]);
            double halfWidth = bay[1] + Math.max(0, along - rim) * BAY_WIDENING;
            depth = Math.min(depth, Math.abs(-dx * sin + dz * cos) - halfWidth);
        }
        return depth;
    }

    /**
     * Returns whether the rim in a direction lies on a stretch of the cave's wall rather than in a bay, with a margin
     * to each bay's side; always true outside the cave.
     *
     * @param margin the blocks the rim point keeps from each bay's strip
     */
    boolean wallAtRim(double angle, double margin) {
        double radius = rimRadius(angle);
        double dx = radius * StrictMath.cos(angle);
        double dz = radius * StrictMath.sin(angle);
        for (double[] bay : bays) {
            double cos = StrictMath.cos(bay[0]);
            double sin = StrictMath.sin(bay[0]);
            if (dx * cos + dz * sin > 0 && Math.abs(-dx * sin + dz * cos) < bay[1] + margin) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns a column's distance inside the rim, negative outside: to the outline, or to the straight front before
     * the portal cave where that lies closer.
     *
     * @param dx the column's x offset from the center column
     * @param dz the column's z offset
     */
    private double rimDistance(int dx, int dz, double scale, int axisX, int axisZ, double axisRim) {
        double distance = outline.radius(StrictMath.atan2(dz, dx)) * scale - StrictMath.hypot(dx, dz);
        int axial = dx * axisX + dz * axisZ;
        if (axial > 0) {
            // Centered between the lateral positions 0 and 1, like everything leading out of the cave.
            double lateral = Math.abs(-dx * axisZ + dz * axisX - 0.5);
            distance = Math.min(distance, axisRim + Math.max(0, lateral - ENTRANCE_FRONT_HALF_WIDTH) - axial);
        }
        return distance;
    }

    /** Counts the interior columns that an outline scale gives, with the straight front before the portal cave. */
    private int interiorArea(double scale, double maxRadius, int axis) {
        int axisX = Math.round((float) StrictMath.cos(axis * Math.PI / 2));
        int axisZ = Math.round((float) StrictMath.sin(axis * Math.PI / 2));
        double axisRim = outline.radius(axis * Math.PI / 2) * scale;
        int reach = (int) Math.ceil(maxRadius * scale) + 1;
        int counted = 0;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                counted += rimDistance(dx, dz, scale, axisX, axisZ, axisRim) >= 0 ? 1 : 0;
            }
        }
        return counted;
    }

    /**
     * Picks the block axis direction with the shortest rim distance that still leaves room for the entrance, so that
     * the cave lies close to the crater lake; without such a direction, the one with the most room.
     *
     * @return the direction as a quarter turn from +x towards +z, 0 to 3
     */
    private int entranceAxis(double scale) {
        int shortest = -1;
        int longest = 0;
        for (int axis = 0; axis < 4; axis++) {
            double radius = outline.radius(axis * Math.PI / 2) * scale;
            if (radius >= MIN_ENTRANCE_RIM && (shortest < 0 || radius < outline.radius(shortest * Math.PI / 2) * scale)) {
                shortest = axis;
            }
            if (radius > outline.radius(longest * Math.PI / 2) * scale) {
                longest = axis;
            }
        }
        return shortest >= 0 ? shortest : longest;
    }

    /** Returns the x step of the entrance axis, which points from the center towards the portal cave. */
    int outX() {
        return outX;
    }

    /** Returns the z step of the entrance axis. */
    int outZ() {
        return outZ;
    }

    /** Returns the distance from the center to the rim along the entrance axis. */
    double entranceRim() {
        return entranceRim;
    }

    /** Returns the position of a column along the entrance axis, counted from the center. */
    int axial(int x, int z) {
        return (x - center) * outX + (z - center) * outZ;
    }

    /** Returns the position of a column across the entrance axis, counted from the axis. */
    int lateral(int x, int z) {
        return -(x - center) * outZ + (z - center) * outX;
    }

    /** Returns the x of the column at an axial and lateral position. */
    int columnX(int axial, int lateral) {
        return center + outX * axial - outZ * lateral;
    }

    /** Returns the z of the column at an axial and lateral position. */
    int columnZ(int axial, int lateral) {
        return center + outZ * axial + outX * lateral;
    }

    /** Returns whether a column lies in the round bulge on the entrance axis: the mountains' or the floating rock. */
    boolean isInBulge(int x, int z) {
        return bulgeReach(x, z) <= 1;
    }

    /** Returns the axial position of the bulge's front, where it lies closest to the interior. */
    double bulgeFront() {
        return entranceRim + bulgeDepth - bulgeRadius;
    }

    /** Returns a column's distance from the bulge's center relative to its radius: 0 at the center, 1 at its outline. */
    double bulgeReach(int x, int z) {
        return StrictMath.hypot(axial(x, z) - entranceRim - bulgeDepth, lateral(x, z)) / bulgeRadius;
    }

    /**
     * Returns how far a column lies behind the wall of the island's mountains on the portal side, in blocks; negative
     * in front of it. Around the entrance axis the wall follows the rim. Where it leaves the rim, it runs on straight
     * as an arm into the sea, bending gently back or forward, beyond the side bound into the fog, so no one gets behind
     * the mountains; the arm never reaches into the interior. Columns that no part of the wall faces get negative
     * infinity.
     */
    double rangeDepth(int x, int z) {
        double dx = x - center;
        double dz = z - center;
        double off = StrictMath.atan2(dz, dx) - StrictMath.atan2(outZ, outX);
        off = StrictMath.atan2(StrictMath.sin(off), StrictMath.cos(off));
        double rimDepth = -distances[x][z];
        if (Math.abs(off) <= RANGE_HALF_ANGLE) {
            return rimDepth;
        }
        if (Math.abs(off) > RANGE_HALF_ANGLE + Math.PI / 2) {
            return Double.NEGATIVE_INFINITY;
        }
        int side = off > 0 ? 0 : 1;
        double[] end = rangeEnds[side];
        double along = (dx - end[0]) * end[3] - (dz - end[1]) * end[2];
        double lineDepth = (dx - end[0]) * end[2] + (dz - end[1]) * end[3] + armBend[side] * along * along;
        return Math.min(lineDepth, rimDepth);
    }

    /** Returns how fully the fog edge keeps its extra distance before the island's mountains at a column. */
    double rangeWeight(int x, int z) {
        return rangeWeight(StrictMath.atan2(z - center, x - center) - StrictMath.atan2(outZ, outX));
    }

    /** @param off the direction's angle from the entrance axis, in radians */
    private static double rangeWeight(double off) {
        double away = Math.abs(StrictMath.atan2(StrictMath.sin(off), StrictMath.cos(off)));
        double t = Math.min(1, Math.max(0, (RANGE_HALF_ANGLE + RANGE_TAPER_ANGLE - away) / RANGE_TAPER_ANGLE));
        return t * t * (3 - 2 * t);
    }

    ArenaSkeleton skeleton() {
        return skeleton;
    }

    /** Returns the fog edge relative to the center column, or null for a layout enclosed by mountains. */
    ArenaEdge edge() {
        return edge;
    }

    int center() {
        return center;
    }

    int width() {
        return distances.length;
    }

    int area() {
        return area;
    }

    /**
     * Returns the distance from the center to the rim of the interior in one direction.
     *
     * @param angle the direction as {@code atan2(dz, dx)} in radians
     */
    double rimRadius(double angle) {
        return outline.radius(angle) * scale;
    }

    float distanceToRim(int x, int z) {
        return distances[x][z];
    }

    boolean contains(int x, int z) {
        if (x < 0 || z < 0 || x >= width() || z >= width()) {
            return false;
        }
        if (isInBulge(x, z)) {
            return true;
        }
        if (skeleton == ArenaSkeleton.VOID) {
            // The plateau with its crumbling ring and the corridor of the rock arch; the void between stays empty. The
            // corridor starts well inside the rim on the axis, because the rim beside the axis may lie further in.
            int axial = axial(x, z);
            return distances[x][z] >= -CRUMBLE_WIDTH - 1 || Math.abs(lateral(x, z)) <= BRIDGE_HALF_WIDTH
                    && axial >= entranceRim - BRIDGE_HALF_WIDTH && axial <= entranceRim + bulgeDepth;
        }
        return edge == null ? distances[x][z] >= -MOUNTAIN_WIDTH
                : edge.contains(x - center, z - center, ArenaEdge.SEA_BEYOND_FOG);
    }

    boolean isInsideShell(int x, int z) {
        return contains(x - 1, z - 1) && contains(x - 1, z + 1)
                && contains(x + 1, z - 1) && contains(x + 1, z + 1)
                && contains(x - 1, z) && contains(x + 1, z) && contains(x, z - 1) && contains(x, z + 1)
                && contains(x, z);
    }

    private static double angle(SplittableRandom random) {
        return random.nextDouble() * (2 * Math.PI);
    }

    private record Outline(double stretch, double rotation, double bend, double lobes, double inlets) {
        double radius(double angle) {
            double axis = angle - rotation;
            double ellipse = 1 / StrictMath.hypot(StrictMath.cos(axis) / stretch, StrictMath.sin(axis) * stretch);
            return ellipse * (1 + 0.17 * StrictMath.cos(3 * angle + lobes) + 0.09 * StrictMath.cos(5 * angle + inlets)
                    + 0.045 * StrictMath.cos(2 * angle + bend));
        }
    }
}
