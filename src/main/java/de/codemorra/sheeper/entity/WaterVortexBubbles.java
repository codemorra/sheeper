package de.codemorra.sheeper.entity;

import de.codemorra.sheeper.registry.ModParticles;
import de.codemorra.sheeper.world.ArenaWater;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * The maelstrom's vortex as a client sees it: a funnel of bubbles that stands with its tip on the ground below the
 * circling boss and opens above it. Three arms wind down its wall, and a dense core rises in its middle. It widens and
 * thickens with the suction, but is only a picture and never moves a player.
 */
final class WaterVortexBubbles {
    /** Synchronized strength without a vortex, and while the boss circles before the suction begins. */
    static final int NONE = 0;
    static final int FORMING = 1;
    private static final int ARMS = 3;
    /** Height in blocks for which the bubble counts are meant, and how much a taller funnel raises them at most. */
    private static final double USUAL_HEIGHT = 8;
    private static final double MAX_DENSITY = 2;
    /** How far the funnel opens above the boss, in blocks. */
    private static final double RISE = 0.5;
    private static final double TIP_RADIUS = 0.15;
    /** Bends the wall inward, so the funnel narrows to a long tip. */
    private static final double WALL_CURVE = 1.4;
    /** Share of the funnel's radius that the core fills, and its largest radius in blocks. */
    private static final double CORE_SHARE = 0.45;
    private static final double MAX_CORE_RADIUS = 1.4;

    private final LeviaramEntity boss;

    WaterVortexBubbles(LeviaramEntity boss) {
        this.boss = boss;
    }

    /** Adds the bubbles of one tick at the synchronized strength. Call once per client tick. */
    void tick() {
        int strength = boss.getVortexStrength();
        if (strength == NONE) {
            return;
        }
        Vec3 tip = boss.groundBelow();
        double height = boss.getBoundingBox().maxY + RISE - tip.y;
        double top = boss.getBbWidth() * 0.5 + 0.9 + strength * 1.5;
        double density = Mth.clamp(height / USUAL_HEIGHT, 1, MAX_DENSITY);
        RandomSource random = boss.getRandom();
        for (int index = 0; index < (6 + strength * 5) * density; index++) {
            spawnOnWall(random, tip, height, top, strength);
        }
        for (int index = 0; index < (6 + strength * 6) * density; index++) {
            spawnInCore(random, tip, height, top, strength);
        }
    }

    private static double radius(double share, double top) {
        return TIP_RADIUS + (top - TIP_RADIUS) * Math.pow(share, WALL_CURVE);
    }

    private void spawnOnWall(RandomSource random, Vec3 tip, double height, double top, int strength) {
        double share = random.nextDouble();
        double radius = radius(share, top);
        double angle = boss.getMaelstromRotation() * Mth.DEG_TO_RAD
                + random.nextInt(ARMS) * Math.PI * 2 / ARMS + share * Math.PI * 1.5 + random.nextGaussian() * 0.12;
        spawn(tip, angle, radius, share * height, 0.3 + strength * 0.3, strength == FORMING ? 0 : 0.4 + strength * 0.4,
                -0.4);
    }

    private void spawnInCore(RandomSource random, Vec3 tip, double height, double top, int strength) {
        double share = random.nextDouble();
        double radius = Math.min(MAX_CORE_RADIUS, radius(share, top) * CORE_SHARE) * Math.sqrt(random.nextDouble());
        spawn(tip, random.nextDouble() * Math.PI * 2, radius, share * height, 0.3 + strength * 0.2, 0, 0.6);
    }

    /**
     * Adds a bubble that turns the same way as the boss; near the axis it moves slower, so it stays in the funnel.
     *
     * @param tip the funnel's lower end
     * @param angle place around the axis in radians
     * @param radius distance from the axis
     * @param height distance above the tip
     * @param around initial speed around the axis
     * @param inward initial speed toward the axis
     * @param upward initial vertical speed
     */
    private void spawn(Vec3 tip, double angle, double radius, double height, double around, double inward,
            double upward) {
        double x = Math.cos(angle);
        double z = Math.sin(angle);
        Vec3 point = tip.add(x * radius, height, z * radius);
        if (!boss.level.getFluidState(new BlockPos(point)).is(FluidTags.WATER)
                || !ArenaWater.isClearWaterPoint(boss.level, point)) {
            return;
        }
        // A bubble covers about 1.3 times its initial speed before the water stops it.
        double tangent = Math.min(around, radius * 0.6);
        double pull = Math.min(inward, radius * 0.6);
        boss.level.addAlwaysVisibleParticle(ModParticles.ARENA_BUBBLE.get(), point.x, point.y, point.z,
                -x * pull - z * tangent, upward, -z * pull + x * tangent);
    }
}
