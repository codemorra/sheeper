package de.codemorra.sheeper.entity;

import de.codemorra.sheeper.registry.ModParticles;
import de.codemorra.sheeper.world.ArenaWater;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A vortex as a client sees it: a funnel of bubbles that stands on its tip and opens upward. Three arms wind down its
 * wall, and a dense core rises in its middle. It is only a picture and never moves a player.
 *
 * @param tip the funnel's lower end
 * @param height from the tip to the opening, in blocks
 * @param top radius of the opening, in blocks
 * @param strength how fast and how dense the bubbles turn; the maelstrom uses 1 to 4
 * @param density factor on the number of bubbles
 * @param rotation the arms' turn in degrees
 * @param inward initial speed of the wall's bubbles toward the axis
 */
public record WaterVortexFunnel(Vec3 tip, double height, double top, double strength, double density, double rotation,
        double inward) {
    private static final int ARMS = 3;
    private static final double TIP_RADIUS = 0.15;
    /** Bends the wall inward, so the funnel narrows to a long tip. */
    private static final double WALL_CURVE = 1.4;
    /** Share of the funnel's radius that the core fills, and its largest radius in blocks. */
    private static final double CORE_SHARE = 0.45;
    private static final double MAX_CORE_RADIUS = 1.4;

    /**
     * Adds the bubbles of one tick. Call once per client tick.
     *
     * @param far whether they also show beyond the usual 32 blocks; the caller then has to respect the player's
     *        particle setting, which such particles ignore
     */
    public void spawnBubbles(Level level, RandomSource random, boolean far) {
        for (int index = 0; index < (6 + strength * 5) * density; index++) {
            spawnOnWall(level, random, far);
        }
        for (int index = 0; index < (6 + strength * 6) * density; index++) {
            spawnInCore(level, random, far);
        }
    }

    private double radius(double share) {
        return TIP_RADIUS + (top - TIP_RADIUS) * Math.pow(share, WALL_CURVE);
    }

    private void spawnOnWall(Level level, RandomSource random, boolean far) {
        double share = random.nextDouble();
        double angle = rotation * Mth.DEG_TO_RAD
                + random.nextInt(ARMS) * Math.PI * 2 / ARMS + share * Math.PI * 1.5 + random.nextGaussian() * 0.12;
        spawn(level, angle, radius(share), share * height, 0.3 + strength * 0.3, inward, -0.4, far);
    }

    private void spawnInCore(Level level, RandomSource random, boolean far) {
        double share = random.nextDouble();
        double radius = Math.min(MAX_CORE_RADIUS, radius(share) * CORE_SHARE) * Math.sqrt(random.nextDouble());
        spawn(level, random.nextDouble() * Math.PI * 2, radius, share * height, 0.3 + strength * 0.2, 0, 0.6, far);
    }

    /**
     * Adds a bubble that turns with the arms; near the axis it moves slower, so it stays in the funnel.
     *
     * @param angle place around the axis in radians
     * @param radius distance from the axis
     * @param above distance above the tip
     * @param around initial speed around the axis
     * @param toward initial speed toward the axis
     * @param upward initial vertical speed
     */
    private void spawn(Level level, double angle, double radius, double above, double around, double toward,
            double upward, boolean far) {
        double x = Math.cos(angle);
        double z = Math.sin(angle);
        Vec3 point = tip.add(x * radius, above, z * radius);
        if (!level.getFluidState(new BlockPos(point)).is(FluidTags.WATER)
                || !ArenaWater.isClearWaterPoint(level, point)) {
            return;
        }
        // A bubble covers about 1.3 times its initial speed before the water stops it.
        double tangent = Math.min(around, radius * 0.6);
        double pull = Math.min(toward, radius * 0.6);
        level.addAlwaysVisibleParticle(ModParticles.ARENA_BUBBLE.get(), far, point.x, point.y, point.z,
                -x * pull - z * tangent, upward, -z * pull + x * tangent);
    }
}
