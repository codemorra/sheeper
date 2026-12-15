package de.codemorra.sheeper.world.arena;

import java.util.List;

/**
 * A shaft of daylight falling through an opening in an arena's roof, which the client draws as a glowing haze. The
 * shaft keeps the opening's outline at its top and slants down from there along the light; only how it looks depends
 * on it.
 *
 * @param x the opening's centre at the top
 * @param z the opening's centre at the top
 * @param radius the shaft's radius in blocks
 * @param top the y where the shaft starts
 * @param surface the y of the water's surface, below which the light fades with depth
 * @param bottom the y where the shaft ends
 */
public record ArenaLightShaft(double x, double z, double radius, double top, double surface, double bottom) {
    /** The most shafts one arena has; a client rejects more. */
    public static final int MAX_COUNT = 16;
    /** A client rejects wider shafts; the openings are far narrower. */
    public static final double MAX_RADIUS = 64;

    // Received by the network thread, read by the render thread.
    private static volatile List<ArenaLightShaft> client = List.of();

    /**
     * @throws IllegalArgumentException if a value is not finite, the radius is not positive or too wide, or the
     *         shaft has no height
     */
    public ArenaLightShaft {
        if (!Double.isFinite(x) || !Double.isFinite(z) || !Double.isFinite(top) || !Double.isFinite(surface)
                || !Double.isFinite(bottom) || !(radius > 0 && radius <= MAX_RADIUS) || top <= bottom) {
            throw new IllegalArgumentException("Invalid light shaft: " + x + ", " + z + ", " + radius + ", " + top
                    + ", " + surface + ", " + bottom);
        }
    }

    /** Stores the light shafts of the arena around the local player; none outside every arena. */
    public static void receive(List<ArenaLightShaft> shafts) {
        client = List.copyOf(shafts);
    }

    /** Returns the light shafts of the arena around the local player. */
    public static List<ArenaLightShaft> client() {
        return client;
    }
}
