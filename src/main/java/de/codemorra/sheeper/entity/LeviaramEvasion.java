package de.codemorra.sheeper.entity;

import java.util.List;

import javax.annotation.Nullable;

import de.codemorra.sheeper.config.SheeperConfig;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/**
 * Leviaram's dodge: a short, fast slither out of a predicted shot's way. The boss keeps its visible, full-size body
 * and takes no damage until it arrives. Server only and not saved: a loaded boss simply stands where it was, which
 * always fits its body.
 */
final class LeviaramEvasion {
    private static final double MOVEMENT_PER_TICK = 0.4;
    private static final double[] DISTANCES = {7, 5};
    /** The invulnerability takes effect in the tick of the detection. */
    private static final int MINIMUM_REACTION_TICKS = 2;
    private static final float TURN_PER_TICK = 30;

    private final LeviaramEntity boss;
    @Nullable
    private Vec3 destination;
    private long nextAt;

    LeviaramEvasion(LeviaramEntity boss) {
        this.boss = boss;
    }

    /**
     * Starts an evasion from a predicted hit on any part of the body, if the full body has a clear way to one side.
     *
     * @return whether the boss evades now
     */
    boolean tryStart(ServerLevel level, List<ServerPlayer> participants) {
        long now = level.getGameTime();
        if (!WaterSheeperConfig.WATER_DODGE_ENABLED.get() || now < nextAt || !boss.isInArenaWater()) {
            return false;
        }
        var shot = IncomingProjectile.find(level, boss.getHitBoxes(), boss.getDeltaMovement(), participants,
                MINIMUM_REACTION_TICKS);
        if (shot == null) {
            return false;
        }
        nextAt = now + IncomingProjectile.PREDICTION_TICKS;
        Vec3 side = new Vec3(-shot.motion().z, 0, shot.motion().x).normalize();
        if (side.lengthSqr() == 0) {
            side = new Vec3(1, 0, 0);
        }
        // Prefer moving away from the impact point before trying the other side.
        if (shot.impact().subtract(boss.getBoundingBox().getCenter()).dot(side) > 0) {
            side = side.reverse();
        }
        Vec3 start = boss.position();
        for (double distance : DISTANCES) {
            for (Vec3 end : List.of(start.add(side.scale(distance)), start.subtract(side.scale(distance)))) {
                if (boss.canTravelAtFullSize(start, end)) {
                    destination = end;
                    boss.getNavigation().stop();
                    boss.setDeltaMovement(Vec3.ZERO);
                    boss.setEvading(true);
                    boss.playSound(SoundEvents.DOLPHIN_SWIM, 1.5F, 0.6F);
                    return true;
                }
            }
        }
        return false;
    }

    /** Moves on toward the destination and ends the evasion there, or where something blocks the way. */
    void tick() {
        if (destination == null) {
            return;
        }
        Vec3 current = boss.position();
        Vec3 motion = destination.subtract(current);
        double speed = MOVEMENT_PER_TICK * boss.getSpeedFactor();
        boolean arriving = motion.lengthSqr() <= speed * speed;
        if (!arriving) {
            motion = motion.normalize().scale(speed);
        }
        Vec3 next = current.add(motion);
        if (!boss.canTravelAtFullSize(current, next)) {
            stop();
            return;
        }
        float yaw = (float) (Mth.atan2(motion.z, motion.x) * Mth.RAD_TO_DEG) - 90;
        boss.setYRot(Mth.approachDegrees(boss.getYRot(), yaw, TURN_PER_TICK));
        boss.yBodyRot = boss.getYRot();
        boss.move(MoverType.SELF, motion);
        if (arriving || boss.position().distanceToSqr(next) > 1.0E-6) {
            stop();
        }
    }

    /** Ends a running evasion where the boss is, and with it the invulnerability; its cooldown starts now. */
    void stop() {
        if (destination != null) {
            destination = null;
            nextAt = boss.level.getGameTime() + SheeperConfig.secondsToTicks(boss.getDodgeCooldownSeconds());
            boss.setDeltaMovement(Vec3.ZERO);
            boss.setEvading(false);
        }
    }

    /** Ends a running evasion and makes the next one available at once, after the arena has fully reset. */
    void reset() {
        stop();
        nextAt = 0;
    }
}
