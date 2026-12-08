package de.codemorra.sheeper.world.arena;

import java.util.SplittableRandom;

/**
 * A connected, irregular interior with a continuous outer margin for the mountain range. On one block axis the
 * range bulges outwards, where it holds the portal cave without taking room from the interior.
 */
final class ArenaShape {
    private static final int SAMPLES = 720;
    /** Width of the margin around the interior that holds the mountain range. */
    static final int MOUNTAIN_WIDTH = 30;
    // The generator envelope is independent of the configurable test range.
    static final int MAX_HALF_SPAN = 300;
    /** Smallest rim distance from the center on the entrance axis, which leaves room for the stairway and floor. */
    static final int MIN_ENTRANCE_RIM = 20;
    /** Depth below the rim of the center of the round bulge around the entrance axis. */
    private static final int BULGE_CENTER_DEPTH = 22;
    private static final int BULGE_RADIUS = 20;
    /** Extra margin of the footprint, so that the bulge fits on any axis. */
    private static final int BULGE_MARGIN = BULGE_CENTER_DEPTH + BULGE_RADIUS - MOUNTAIN_WIDTH;

    private final int center;
    private final float[][] distances;
    private final int area;
    private final Outline outline;
    private final double scale;
    private final int outX;
    private final int outZ;
    private final double entranceRim;

    ArenaShape(int targetArea, long seed) {
        if (targetArea <= 0) {
            throw new IllegalArgumentException("Invalid arena area: " + targetArea);
        }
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
        scale = Math.sqrt(targetArea / (Math.PI * sum / SAMPLES));
        center = (int) Math.ceil(maxRadius * scale) + MOUNTAIN_WIDTH + BULGE_MARGIN + 2;
        if (center > MAX_HALF_SPAN) {
            throw new IllegalStateException("Arena outline exceeds its maximum footprint");
        }
        distances = new float[center * 2 + 1][center * 2 + 1];
        int counted = 0;
        for (int x = 0; x < width(); x++) {
            for (int z = 0; z < width(); z++) {
                int dx = x - center;
                int dz = z - center;
                float distance = (float) (outline.radius(Math.atan2(dz, dx)) * scale - Math.hypot(dx, dz));
                distances[x][z] = distance;
                if (distance >= 0) {
                    counted++;
                }
            }
        }
        area = counted;

        int axis = entranceAxis();
        outX = Math.round((float) Math.cos(axis * Math.PI / 2));
        outZ = Math.round((float) Math.sin(axis * Math.PI / 2));
        entranceRim = rimRadius(axis * Math.PI / 2);
    }

    /**
     * Picks the block axis direction with the shortest rim distance that still leaves room for the entrance, so that
     * the cave lies close to the crater lake; without such a direction, the one with the most room.
     *
     * @return the direction as a quarter turn from +x towards +z, 0 to 3
     */
    private int entranceAxis() {
        int shortest = -1;
        int longest = 0;
        for (int axis = 0; axis < 4; axis++) {
            double radius = rimRadius(axis * Math.PI / 2);
            if (radius >= MIN_ENTRANCE_RIM && (shortest < 0 || radius < rimRadius(shortest * Math.PI / 2))) {
                shortest = axis;
            }
            if (radius > rimRadius(longest * Math.PI / 2)) {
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

    private boolean isInBulge(int x, int z) {
        return Math.hypot(axial(x, z) - entranceRim - BULGE_CENTER_DEPTH, lateral(x, z)) <= BULGE_RADIUS;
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
        return x >= 0 && z >= 0 && x < width() && z < width()
                && (distances[x][z] >= -MOUNTAIN_WIDTH || isInBulge(x, z));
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
            double ellipse = 1 / Math.hypot(Math.cos(axis) / stretch, Math.sin(axis) * stretch);
            return ellipse * (1 + 0.17 * Math.cos(3 * angle + lobes) + 0.09 * Math.cos(5 * angle + inlets)
                    + 0.045 * Math.cos(2 * angle + bend));
        }
    }
}
