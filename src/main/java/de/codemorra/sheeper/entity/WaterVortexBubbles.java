package de.codemorra.sheeper.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The maelstrom's vortex as a client sees it: a {@link WaterVortexFunnel} that stands with its tip on the ground below
 * the circling boss and opens above it. It widens and thickens with the suction.
 */
final class WaterVortexBubbles {
    /** Synchronized strength without a vortex, and while the boss circles before the suction begins. */
    static final int NONE = 0;
    static final int FORMING = 1;
    /** Height in blocks for which the bubble counts are meant, and how much a taller funnel raises them at most. */
    private static final double USUAL_HEIGHT = 8;
    private static final double MAX_DENSITY = 2;
    /** How far the funnel opens above the boss, in blocks. */
    private static final double RISE = 0.5;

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
        new WaterVortexFunnel(tip, height, top, strength, density, boss.getMaelstromRotation(),
                strength == FORMING ? 0 : 0.4 + strength * 0.4).spawnBubbles(boss.level, boss.getRandom(), false);
    }
}
