package de.codemorra.sheeper.world.arena;

import java.util.SplittableRandom;

/** A connected, irregular interior with a continuous outer margin for the mountain range and shell. */
final class ArenaShape {
    private static final int SAMPLES = 720;
    /** Width of the margin around the interior that holds the mountain range and the one-block shell. */
    static final int MOUNTAIN_WIDTH = 30;
    // The generator envelope is independent of the configurable test range.
    static final int MAX_HALF_SPAN = 300;

    private final int center;
    private final float[][] distances;
    private final int area;
    private final Outline outline;
    private final double scale;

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
        center = (int) Math.ceil(maxRadius * scale) + MOUNTAIN_WIDTH + 2;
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
        return x >= 0 && z >= 0 && x < width() && z < width() && distances[x][z] >= -MOUNTAIN_WIDTH;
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
