package de.codemorra.sheeper.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.world.phys.Vec3;

/**
 * Random, smooth paths of the water orb's beams. They depend only on seed, tick, number and speed, so server and
 * clients follow the same beams without exchanging their directions. Most beams stay near the horizontal, because
 * arena water is shallow compared with its width; the others wander freely, straight up and down included. Beams steer
 * away from each other, and each level beam keeps to its own sector, so they spread around the orb instead of bunching
 * up.
 */
final class WaterOrbPaths {
    /** Steepest angle of the level beams above or below the horizontal, in radians. */
    static final double LEVEL_LIMIT = Math.toRadians(30);
    private static final double LEVEL_SHARE = 0.75;
    /** Distance from the limit within which level beams climb ever more slowly, so they never cross it. */
    private static final double LIMIT_SOFTNESS = Math.toRadians(15);
    /** Tightest random bend of a path, in radians of heading per radian travelled. */
    private static final double MAX_WANDER = 1;
    /** Tightest bend including the steering away from other beams. */
    private static final double MAX_BEND = 5;
    private static final double BEND_SMOOTHING = 0.2;
    /** Angle between two beams from which on they steer away from each other, ever harder the closer they come. */
    private static final double AVOIDANCE_RANGE = Math.toRadians(55);
    private static final double AVOIDANCE = 20;
    /** Share of the way to the limit from which on level beams are pushed back, and how hard at the limit. */
    private static final double LIMIT_PUSH_START = 0.4;
    private static final double LIMIT_PUSH = 1;
    /** Pull of a level beam toward its own sector around the orb, one sector away from its middle or farther. */
    private static final double HOME_PULL = 0.6;
    /** Speed at which all sectors turn together, as a share of the beams' speed, so no place stays safe. */
    private static final double DRIFT_SHARE = 0.3;
    /** Random start directions tried per free beam, of which the one farthest from the other beams is taken. */
    private static final int START_ATTEMPTS = 20;
    private static final int WANDER_TICKS_MIN = 20;
    private static final int WANDER_TICKS_MAX = 60;

    private final long seed;
    private final int beamCount;
    /** Angle each beam turns per tick, in radians. */
    private final double step;
    private final List<Beam> beams = new ArrayList<>();
    private Random random;
    private int tick;
    /** Turn of all sectors per tick, in radians. */
    private double drift;

    /**
     * @param seed selects the paths
     * @param beamCount number of beams
     * @param degreesPerSecond how fast each beam turns; 0 keeps them still
     */
    WaterOrbPaths(long seed, int beamCount, double degreesPerSecond) {
        this.seed = seed;
        this.beamCount = beamCount;
        step = Math.toRadians(degreesPerSecond) / 20;
        restart();
    }

    /** @return how many of the beams stay near the horizontal; they come first */
    static int levelBeams(int beamCount) {
        return (int) Math.round(beamCount * LEVEL_SHARE);
    }

    /**
     * @param tick ticks since the beams left the orb; any order is allowed, but going back starts over internally
     * @return the unit direction of each beam
     */
    List<Vec3> directions(int tick) {
        if (tick < this.tick) {
            restart();
        }
        while (this.tick < tick) {
            // All beams react to the same moment, so their order does not matter.
            beams.forEach(this::steer);
            beams.forEach(this::advance);
            this.tick++;
        }
        return beams.stream().map(beam -> beam.direction).toList();
    }

    private void restart() {
        random = new Random(seed);
        tick = 0;
        beams.clear();
        int level = levelBeams(beamCount);
        double turn = random.nextDouble() * 2 * Math.PI;
        drift = step * DRIFT_SHARE * (random.nextBoolean() ? 1 : -1);
        for (int index = 0; index < beamCount; index++) {
            boolean isLevel = index < level;
            double home = turn + index * 2 * Math.PI / Math.max(1, level);
            Vec3 direction = isLevel ? levelStart(home) : freeStart();
            // Any vector not parallel to the direction gives a perpendicular one.
            Vec3 other = Math.abs(direction.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
            Vec3 side = direction.cross(other).normalize();
            beams.add(new Beam(isLevel, home, direction, rotate(side, direction, random.nextDouble() * 2 * Math.PI)));
        }
    }

    private Vec3 levelStart(double yaw) {
        return direction(yaw, StrictMath.sin((random.nextDouble() * 2 - 1) * LEVEL_LIMIT * 0.9));
    }

    /** Draws a direction far from the beams that already have one. */
    private Vec3 freeStart() {
        Vec3 best = null;
        double bestDistance = -1;
        for (int attempt = 0; attempt < START_ATTEMPTS; attempt++) {
            Vec3 direction = direction(random.nextDouble() * 2 * Math.PI, random.nextDouble() * 2 - 1);
            double distance = beams.stream().mapToDouble(beam -> beam.direction.distanceToSqr(direction)).min()
                    .orElse(Double.MAX_VALUE);
            if (distance > bestDistance) {
                best = direction;
                bestDistance = distance;
            }
        }
        return best;
    }

    private static Vec3 direction(double yaw, double y) {
        double horizontal = Math.sqrt(1 - y * y);
        return new Vec3(StrictMath.cos(yaw) * horizontal, y, StrictMath.sin(yaw) * horizontal);
    }

    /** Bends a path slowly to random sides and away from the beams around it. */
    private void steer(Beam beam) {
        if (--beam.wanderTicks <= 0) {
            beam.wander = (random.nextDouble() * 2 - 1) * MAX_WANDER;
            beam.wanderTicks = WANDER_TICKS_MIN + random.nextInt(WANDER_TICKS_MAX - WANDER_TICKS_MIN + 1);
        }
        Vec3 push = Vec3.ZERO;
        for (Beam other : beams) {
            double angle = StrictMath.acos(Math.max(-1, Math.min(1, beam.direction.dot(other.direction))));
            if (other != beam && angle < AVOIDANCE_RANGE) {
                double closeness = 1 - angle / AVOIDANCE_RANGE;
                Vec3 away = beam.direction.scale(beam.direction.dot(other.direction)).subtract(other.direction);
                push = push.add(away.normalize().scale(closeness * closeness));
            }
        }
        if (beam.level) {
            double elevation = StrictMath.asin(beam.direction.y);
            double closeness = Math.max(0, Math.abs(elevation) / LEVEL_LIMIT - LIMIT_PUSH_START)
                    / (1 - LIMIT_PUSH_START);
            push = push.add(up(beam.direction).scale(-Math.signum(elevation) * LIMIT_PUSH * closeness));
            double offset = Math.IEEEremainder(beam.home + drift * tick
                    - StrictMath.atan2(beam.direction.z, beam.direction.x), 2 * Math.PI);
            double sectors = offset * levelBeams(beamCount) / (2 * Math.PI);
            push = push.add(east(beam.direction).scale(Math.max(-1, Math.min(1, sectors)) * HOME_PULL));
        }
        double sideways = push.dot(beam.direction.cross(beam.heading));
        // Heading straight for others needs a turn as well, to whichever side is freer.
        double turn = sideways + Math.copySign(Math.max(0, -push.dot(beam.heading)), sideways);
        double target = Math.max(-MAX_BEND, Math.min(MAX_BEND, beam.wander + AVOIDANCE * turn));
        beam.bend += (target - beam.bend) * BEND_SMOOTHING;
    }

    /** Moves a beam one tick along its heading. */
    private void advance(Beam beam) {
        Vec3 heading = rotate(beam.heading, beam.direction, beam.bend * step);
        if (beam.level) {
            heading = keepLevel(beam, heading);
        }
        double cos = StrictMath.cos(step);
        double sin = StrictMath.sin(step);
        Vec3 direction = beam.direction.scale(cos).add(heading.scale(sin)).normalize();
        Vec3 ahead = heading.scale(cos).subtract(beam.direction.scale(sin));
        beam.heading = ahead.subtract(direction.scale(ahead.dot(direction))).normalize();
        beam.direction = direction;
    }

    /** Flattens a heading that climbs or falls too steeply for its distance to the limit and bends it back. */
    private static Vec3 keepLevel(Beam beam, Vec3 heading) {
        double horizontal = Math.sqrt(1 - beam.direction.y * beam.direction.y);
        double sign = Math.signum(heading.y);
        double steepness = Math.abs(heading.y) / horizontal;
        double margin = LEVEL_LIMIT - sign * StrictMath.asin(beam.direction.y);
        double allowed = StrictMath.sin(Math.max(0, Math.min(1, margin / LIMIT_SOFTNESS)) * Math.PI / 2);
        if (steepness <= allowed) {
            return heading;
        }
        Vec3 east = east(beam.direction);
        double side = heading.dot(east) < 0 ? -1 : 1;
        // Bending toward positive angles raises a heading to the west and lowers one to the east.
        beam.wander = side * sign * Math.max(Math.abs(beam.wander), MAX_WANDER / 2);
        return east.scale(side * Math.sqrt(1 - allowed * allowed)).add(up(beam.direction).scale(sign * allowed));
    }

    /** Returns the unit vector that points straight up along the sphere of directions; not for vertical ones. */
    private static Vec3 up(Vec3 direction) {
        return new Vec3(0, 1, 0).subtract(direction.scale(direction.y)).normalize();
    }

    /** Returns the horizontal unit vector toward growing yaw; not for vertical directions. */
    private static Vec3 east(Vec3 direction) {
        return new Vec3(-direction.z, 0, direction.x).normalize();
    }

    /** Rotates a vector perpendicular to a unit axis about that axis. */
    private static Vec3 rotate(Vec3 vector, Vec3 axis, double angle) {
        return vector.scale(StrictMath.cos(angle)).add(axis.cross(vector).scale(StrictMath.sin(angle)));
    }

    private static final class Beam {
        final boolean level;
        /** Yaw of the middle of a level beam's sector at the start, in radians. */
        final double home;
        Vec3 direction;
        /** Unit vector perpendicular to the direction, toward which it turns. */
        Vec3 heading;
        double bend;
        /** Random part of the bend, renewed after the remaining ticks. */
        double wander;
        int wanderTicks;

        Beam(boolean level, double home, Vec3 direction, Vec3 heading) {
            this.level = level;
            this.home = home;
            this.direction = direction;
            this.heading = heading;
        }
    }
}
