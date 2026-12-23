package de.codemorra.sheeper.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Client-side presentation of Leviaram's trident strike: the upper body turns to the struck player, lowers and draws
 * back the trident, thrusts and returns. Turning is only drawn, so it disturbs neither swimming nor aiming.
 */
final class LeviaramStrikeAnimation {
    private static final float LOWERED_TICK = 5;
    /** The thrust ends just before the server's hit, whose launch reaches the player without the drawing's delay. */
    private static final float THRUST_TICK = 6;
    private static final float THRUST_DURATION = 3;
    private static final float RETURN_TICK = 11;
    private static final float TURN_SMOOTHING = 0.4F;
    private static final float MAX_PITCH = 70 * Mth.DEG_TO_RAD;
    /** Height of the shoulders relative to the main hitbox. */
    private static final double SHOULDER_HEIGHT = 0.6;

    private final LeviaramEntity boss;
    /** Ticks since the strike began, 0 without one. */
    private int ticks;
    private float previousPitch;
    private float pitch;
    private float previousTurn;
    private float turn;

    LeviaramStrikeAnimation(LeviaramEntity boss) {
        this.boss = boss;
    }

    /** Follows the synchronized strike. Call once per client tick after the boss has moved. */
    void tick() {
        int targetId = boss.getStrikeTargetId();
        ticks = targetId == LeviaramEntity.NO_STRIKE ? 0 : ticks + 1;
        previousPitch = pitch;
        previousTurn = turn;
        Entity target = ticks > 0 && ticks <= RETURN_TICK ? boss.level.getEntity(targetId) : null;
        if (target != null) {
            Vec3 shoulder = boss.position().add(0, boss.getBbHeight() * SHOULDER_HEIGHT, 0);
            Vec3 way = target.getBoundingBox().getCenter().subtract(shoulder);
            float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
            // Relative to the current turn, so a target crossing behind the back does not reverse the turn.
            turn += Mth.wrapDegrees(yaw - boss.yBodyRot - turn) * TURN_SMOOTHING;
            float aimed = (float) Mth.clamp(Math.atan2(-way.y, way.horizontalDistance()), -MAX_PITCH, MAX_PITCH);
            pitch += (aimed - pitch) * TURN_SMOOTHING;
        } else {
            turn = Math.abs(turn) < 0.1F ? 0 : turn * (1 - TURN_SMOOTHING);
            pitch *= 1 - TURN_SMOOTHING;
        }
    }

    boolean isActive() {
        return ticks > 0;
    }

    /**
     * @param partialTick interpolation fraction
     * @return the strike's current pose, all zero without one
     */
    StrikePose pose(float partialTick) {
        float time = ticks == 0 ? 0 : ticks - 1 + partialTick;
        float aim = ease(time / LOWERED_TICK)
                * (1 - ease((time - RETURN_TICK) / (LeviaramPushback.ACTION_TICKS - RETURN_TICK)));
        return new StrikePose(aim, ease((time - THRUST_TICK) / THRUST_DURATION),
                Mth.lerp(partialTick, previousPitch, pitch), Mth.lerp(partialTick, previousTurn, turn));
    }

    private static float ease(float progress) {
        float clamped = Mth.clamp(progress, 0, 1);
        return clamped * clamped * (3 - 2 * clamped);
    }
}
