package de.codemorra.sheeper.world.arena;

import java.util.Arrays;

/**
 * The fog edge of an arena without an enclosing mountain range: a smooth closed curve around the interior where the
 * fog starts. In polar coordinates around its center the curve's radius is a short Fourier series, so it follows the
 * interior's shape without the outline's sharper bends. The fog thickens gradually from nothing at the edge to full
 * density {@link #FOG_RAMP} blocks further out, so its start goes unnoticed. The side bound follows
 * {@link #BOUND_BEYOND_FOG} blocks beyond the edge, just in front of the scenery standing in the fog; the surrounding
 * terrain ends {@link #SEA_BEYOND_FOG} blocks beyond the edge.
 */
public final class ArenaEdge {
    /** Highest harmonic of the radius: low enough to stay smooth, high enough to follow the outline. */
    public static final int HARMONICS = 4;
    /** Number of radius coefficients: the mean plus a cosine and a sine term per harmonic. */
    public static final int COEFFICIENTS = 1 + 2 * HARMONICS;
    /** Distance beyond the fog edge where the fog reaches full density (test value). */
    public static final double FOG_RAMP = 31;
    /** Distance of the side bound beyond the fog edge; scenery in the fog stays behind it, out of reach (test value). */
    public static final double BOUND_BEYOND_FOG = 2;
    /** Distance beyond the fog edge where the surrounding terrain ends, behind the fully dense fog. */
    public static final double SEA_BEYOND_FOG = FOG_RAMP + 3;

    private final double centerX;
    private final double centerZ;
    private final double[] coefficients;
    private final double minRadius;
    private final double maxRadius;

    /**
     * @param centerX the polar center's x, relative to the arena's center column or in world coordinates
     * @param centerZ the polar center's z
     * @param coefficients the radius as {@code a0, a1, b1, a2, b2, ...}: {@code r(t) = a0 + sum(ak cos kt + bk sin kt)}
     *        with {@code t = atan2(dz, dx)}
     * @throws IllegalArgumentException if a value is not finite, the count is wrong or the radius is not positive
     */
    public ArenaEdge(double centerX, double centerZ, double[] coefficients) {
        if (coefficients.length != COEFFICIENTS || !Double.isFinite(centerX) || !Double.isFinite(centerZ)
                || Arrays.stream(coefficients).anyMatch(value -> !Double.isFinite(value))) {
            throw new IllegalArgumentException("Invalid arena edge");
        }
        this.centerX = centerX;
        this.centerZ = centerZ;
        this.coefficients = coefficients.clone();
        double min = Double.MAX_VALUE;
        double max = 0;
        for (int i = 0; i < 360; i++) {
            double radius = radiusAt(Math.toRadians(i));
            min = Math.min(min, radius);
            max = Math.max(max, radius);
        }
        if (!(min > 0)) {
            throw new IllegalArgumentException("Invalid arena edge radius: " + min);
        }
        // Sampling misses at most a sliver between the samples; keep a margin so the bounds stay safe.
        minRadius = min * 0.98;
        maxRadius = max * 1.02;
    }

    public double centerX() {
        return centerX;
    }

    public double centerZ() {
        return centerZ;
    }

    /** Returns a copy of the radius coefficients. */
    public double[] coefficients() {
        return coefficients.clone();
    }

    /** Returns a lower bound of the fog edge's distance from its center. */
    public double minRadius() {
        return minRadius;
    }

    /** Returns an upper bound of the fog edge's distance from its center. */
    public double maxRadius() {
        return maxRadius;
    }

    /** Returns the fog edge's distance from its center in one direction, {@code atan2(dz, dx)} in radians. */
    public double radiusAt(double angle) {
        double radius = coefficients[0];
        for (int k = 1; k <= HARMONICS; k++) {
            radius += coefficients[2 * k - 1] * StrictMath.cos(k * angle)
                    + coefficients[2 * k] * StrictMath.sin(k * angle);
        }
        return radius;
    }

    /**
     * Returns how far a point lies beyond the fog edge along the direction from its center, as the fog measures it;
     * negative inside.
     */
    public double distance(double x, double z) {
        double dx = x - centerX;
        double dz = z - centerZ;
        return StrictMath.hypot(dx, dz) - radiusAt(StrictMath.atan2(dz, dx));
    }

    /**
     * Returns whether a point lies within the fog edge pushed outwards by a margin.
     *
     * @param grow the margin in blocks, 0 for the fog edge itself
     */
    public boolean contains(double x, double z, double grow) {
        double dx = x - centerX;
        double dz = z - centerZ;
        return StrictMath.hypot(dx, dz) <= radiusAt(StrictMath.atan2(dz, dx)) + grow;
    }

    /** Returns whether a point lies within the side bound. */
    public boolean withinBound(double x, double z) {
        return contains(x, z, BOUND_BEYOND_FOG);
    }

    /** Returns this edge moved by an offset, for example from template to world coordinates. */
    ArenaEdge moved(double x, double z) {
        return new ArenaEdge(centerX + x, centerZ + z, coefficients);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ArenaEdge edge && centerX == edge.centerX && centerZ == edge.centerZ
                && Arrays.equals(coefficients, edge.coefficients);
    }

    @Override
    public int hashCode() {
        return 31 * (31 * Double.hashCode(centerX) + Double.hashCode(centerZ)) + Arrays.hashCode(coefficients);
    }

    @Override
    public String toString() {
        return "ArenaEdge[" + centerX + ", " + centerZ + ", " + Arrays.toString(coefficients) + "]";
    }
}
