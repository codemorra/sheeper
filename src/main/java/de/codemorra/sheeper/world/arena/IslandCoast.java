package de.codemorra.sheeper.world.arena;

import java.util.SplittableRandom;

/**
 * The coast of an island alone in the open sea, in its data stage: one to four stretches around the island, each a
 * sandy beach that sinks to the sea's level, a stone cliff or a grass cliff, in random shares, so every island mixes
 * them differently: all beach, half beach and half cliff, a quarter beach and three quarters stone, and so on. At least
 * one stretch is a beach, where whoever falls into the sea climbs back out. A cliff's ground rises to the edge, above
 * the floor's level where that lies low, and drops straight to the sea, which lies deep in front of it; a stone cliff
 * opens in hollows at the waterline, where the sea reaches into the rock.
 */
final class IslandCoast {
    /** The kinds of a stretch of coast. */
    enum Kind {
        BEACH, STONE_CLIFF, GRASS_CLIFF
    }

    /** Most stretches around one island (test value). */
    private static final int MAX_STRETCHES = 4;
    /** A cliff's edge lies at least this many blocks above the sea, plus up to the span (test values). */
    private static final int MIN_CLIFF = 3;
    private static final int CLIFF_SPAN = 3;
    /** Radians by which the border between two stretches wanders along the coast (test value). */
    private static final double BORDER_WANDER = 0.15;
    /** Half the angle around a column's direction over which {@link #cliffShare} looks for cliffs (test value). */
    private static final double SHARE_HALF_ANGLE = 0.4;
    private static final int SHARE_SAMPLES = 9;
    /**
     * A stone cliff's hollows: where the hollow noise exceeds its threshold they reach up to this many columns into the
     * rock from the sea, from this many blocks below the sea's surface up to one or two above it, under a roof of at
     * least this many blocks (test values).
     */
    private static final double HOLLOW_FROM = 0.55;
    private static final int HOLLOW_REACH = 3;
    private static final int HOLLOW_BELOW = 2;
    private static final int HOLLOW_ROOF = 2;

    private final LavaArenaLayout layout;
    private final double centerX;
    private final double centerZ;
    private final double rotation;
    /** Per stretch, the share of the full turn at which it ends, counted from the rotation; the last ends at 1. */
    private final double[] ends;
    private final Kind[] kinds;

    IslandCoast(LavaArenaLayout layout, long seed) {
        this.layout = layout;
        centerX = layout.shape().center();
        centerZ = layout.shape().center();
        SplittableRandom random = new SplittableRandom(seed ^ 0x6a09e667bb67ae85L);
        int count = 1 + random.nextInt(MAX_STRETCHES);
        rotation = random.nextDouble() * 2 * Math.PI;
        double[] weights = new double[count];
        double total = 0;
        for (int i = 0; i < count; i++) {
            weights[i] = 0.6 + random.nextDouble();
            total += weights[i];
        }
        ends = new double[count];
        kinds = new Kind[count];
        double sum = 0;
        boolean beach = false;
        int largest = 0;
        for (int i = 0; i < count; i++) {
            sum += weights[i] / total;
            ends[i] = i == count - 1 ? 1 : sum;
            // A single stretch around the whole island is a beach.
            kinds[i] = count == 1 ? Kind.BEACH : Kind.values()[random.nextInt(Kind.values().length)];
            beach |= kinds[i] == Kind.BEACH;
            largest = weights[i] > weights[largest] ? i : largest;
        }
        if (!beach) {
            kinds[largest] = Kind.BEACH;
        }
    }

    /** Returns the kind of the coast's stretch in whose direction from the island's center a column lies. */
    Kind kindAt(int x, int z) {
        double wander = BORDER_WANDER * 2 * (layout.noise(90, x / 20.0, z / 20.0) - 0.5);
        return kindInDirection(Math.atan2(z - centerZ, x - centerX) + wander);
    }

    /**
     * Returns the share of cliffs among the coast around a column's direction from the island's center, from 0 before
     * a beach to 1 before a cliff, blending across a border, so the land rises smoothly towards the cliffs.
     */
    double cliffShare(int x, int z) {
        double angle = Math.atan2(z - centerZ, x - centerX);
        int cliffs = 0;
        for (int i = 0; i < SHARE_SAMPLES; i++) {
            double offset = SHARE_HALF_ANGLE * (2.0 * i / (SHARE_SAMPLES - 1) - 1);
            cliffs += kindInDirection(angle + offset) != Kind.BEACH ? 1 : 0;
        }
        return cliffs / (double) SHARE_SAMPLES;
    }

    private Kind kindInDirection(double angle) {
        double turn = (angle - rotation) / (2 * Math.PI);
        double share = turn - Math.floor(turn);
        for (int i = 0; i < ends.length; i++) {
            if (share < ends[i]) {
                return kinds[i];
            }
        }
        return kinds[kinds.length - 1];
    }

    /**
     * Returns the y of the highest block of a stone cliff's hollow in a column, below which the sea reaches into the
     * rock, or {@link Integer#MIN_VALUE} without one. Call only once the layout is finished.
     */
    int hollowTop(int x, int z) {
        if (kindAt(x, z) != Kind.STONE_CLIFF || layout.isLava(x, z) || layout.isCaveHill(x, z)
                || layout.mountainDepth(x, z) <= 0) {
            return Integer.MIN_VALUE;
        }
        double strength = (layout.noise(93, x / 5.0, z / 5.0) - HOLLOW_FROM) / (1 - HOLLOW_FROM);
        if (strength <= 0 || layout.shoreDistance(x, z) > Math.ceil(strength * HOLLOW_REACH)) {
            return Integer.MIN_VALUE;
        }
        int top = Math.min(LavaArenaLayout.LAVA_LEVEL + 1 + (int) Math.round(layout.noise(94, x / 3.0, z / 3.0)),
                layout.groundAt(x, z) - HOLLOW_ROOF);
        return top >= hollowBottom() ? top : Integer.MIN_VALUE;
    }

    /** Returns the y of the lowest block of every hollow, below the sea's surface. */
    int hollowBottom() {
        return LavaArenaLayout.LAVA_LEVEL - HOLLOW_BELOW;
    }

    /** Returns whether a column lies in the direction of a cliff. */
    boolean isCliff(int x, int z) {
        return kindAt(x, z) != Kind.BEACH;
    }

    /** Returns the least height of a cliff's ground at a column: the edge's height above the sea, varying along it. */
    int cliffTop(int x, int z) {
        return LavaArenaLayout.LAVA_LEVEL + MIN_CLIFF + (int) Math.round(CLIFF_SPAN * layout.noise(91, x / 9.0, z / 9.0));
    }
}
