package de.codemorra.sheeper.entity;

import javax.annotation.Nullable;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Moves Leviaram's upper body: it leans with the swimming speed, turns to the target of an attack while the tail keeps
 * following the swimming direction, throws with the left arm and aims or raises the trident with the right one.
 * Server and client each run it on the same synchronized state, so attacks leave from where the client draws hand and
 * trident.
 */
final class LeviaramPosture {
    /** What the default attack does with the upper body; synchronized by its order. */
    enum Stance {
        /** No attack; the upper body follows the swimming direction. */
        NONE,
        /** Turned to the target between two throws. */
        READY,
        /** The left arm draws back while the projectile forms in its hand. */
        DRAW,
        /** The projectile has left the hand. */
        THROW,
        /** The trident points at the target. */
        BEAM
    }

    /** Length of the warning before each throw. */
    static final int DRAW_TICKS = 8;
    /** Horizontal speed in blocks per tick at which the upper body leans fully; about half the default circling. */
    private static final double FULL_LEAN_SPEED = 0.08;
    private static final float FULL_LEAN = 30 * Mth.DEG_TO_RAD;
    /** Share of the remaining lean change applied per tick. */
    private static final float LEAN_SMOOTHING = 0.2F;
    /** The same while the boss slows down; it keeps the lean through the short stops between two waypoints. */
    private static final float LEAN_RETURN_SMOOTHING = 0.06F;
    private static final float TURN_SMOOTHING = 0.4F;
    /** Steepest angle at which arms and trident follow a target above or below. */
    private static final float MAX_PITCH = 70 * Mth.DEG_TO_RAD;
    /** Height of the shoulders relative to the main hitbox. */
    private static final double SHOULDER_HEIGHT = 0.6;
    /** Share of an arm's way into or out of its attack pose per tick. */
    private static final float ARM_STEP = 0.2F;
    private static final float RELEASE_STEP = 1 / 3F;
    /** Ticks the left arm stays stretched out after a throw. */
    private static final int FOLLOW_THROUGH_TICKS = 5;

    /** How far the right arm is raised forward to carry the trident, and the trident's tilt then. */
    private static final float HOLDING_ARM = -0.95F;
    private static final float TRIDENT_TILT = 0.12F;
    /** The left arm stretched out to its side and slightly down before a throw, and swung forward after it. */
    private static final float DRAWN_LEFT_ARM = 0;
    private static final float DRAWN_LEFT_SPREAD = 70 * Mth.DEG_TO_RAD;
    private static final float THROWN_LEFT_ARM = -1.5F;
    /** The right arm behind the levelled trident during a beam; it follows half of the target's height. */
    private static final float BEAM_ARM = -0.5F;
    /** The right arm holding the upright trident high below the water orb. */
    private static final float RAISED_ARM = -2.7F;
    /** The right arm in a trident strike: drawn back and thrust forward at a target on the same height. */
    private static final float DRAWN_ARM = 0.6F;
    private static final float THRUST_ARM = -1.5F;
    /** How far the upper body leans back while the trident is drawn, and forward in the thrust. */
    private static final float DRAWN_LEAN = -0.2F;
    private static final float THRUST_LEAN = 0.35F;
    private static final float LOWERED_TICK = 5;
    /** The thrust ends just before the server's hit, whose launch reaches the player without the drawing's delay. */
    private static final float THRUST_TICK = 6;
    private static final float THRUST_DURATION = 3;
    private static final float RETURN_TICK = 11;

    private final LeviaramEntity boss;
    private Motion previous = Motion.REST;
    private Motion current = Motion.REST;
    private Stance lastStance = Stance.NONE;
    private boolean released;
    private int followThroughTicks;
    /** Ticks since a trident strike began, 0 without one. */
    private int strikeTicks;

    LeviaramPosture(LeviaramEntity boss) {
        this.boss = boss;
    }

    /** Follows the synchronized attacks. Call once per tick on both sides, after the boss has moved. */
    void tick() {
        Stance stance = boss.getStance();
        if (stance == Stance.THROW && lastStance != Stance.THROW) {
            released = true;
            followThroughTicks = FOLLOW_THROUGH_TICKS;
        } else if (followThroughTicks > 0) {
            followThroughTicks--;
        }
        if (stance == Stance.DRAW && lastStance != Stance.DRAW) {
            released = false;
            followThroughTicks = 0;
        }
        lastStance = stance;

        int strikeTarget = boss.getStrikeTargetId();
        strikeTicks = strikeTarget == LeviaramEntity.NO_STRIKE ? 0 : strikeTicks + 1;
        Entity struck = strikeTicks > 0 && strikeTicks <= RETURN_TICK ? boss.level.getEntity(strikeTarget) : null;
        Vec3 strikeAim = struck == null ? null : struck.getBoundingBox().getCenter();
        Vec3 aim = stance == Stance.NONE ? null : boss.getAimPoint();

        previous = current;
        float turn = turn(strikeAim != null ? strikeAim : aim);
        if (Math.abs(turn) > 180) {
            // Drawn alike, but the way back never leads through completed turns.
            float whole = Math.copySign(360, turn);
            turn -= whole;
            previous = previous.withTurn(previous.turn - whole);
        }
        boolean throwing = stance == Stance.DRAW || followThroughTicks > 0;
        float leftArm = approach(current.leftArm, throwing, ARM_STEP);
        current = new Motion(lean(), turn, pitch(current.pitch, aim), pitch(current.strikePitch, strikeAim),
                current.focus + ((aim == null ? 0 : 1) - current.focus) * TURN_SMOOTHING,
                approach(current.beam, stance == Stance.BEAM, ARM_STEP),
                approach(current.raise, boss.isHoldingWaterOrb(), ARM_STEP), leftArm,
                released && leftArm > 0 ? Math.min(1, current.release + RELEASE_STEP) : 0,
                stance == Stance.DRAW ? Math.min(1, current.formed + 1F / DRAW_TICKS) : 0);
    }

    /** Leans with the horizontal swimming speed; upright when still, in bubble form and during the maelstrom. */
    private float lean() {
        boolean upright = !boss.isAlive() || boss.isInBubbleForm() || boss.isMaelstromSpinning();
        float target = upright ? 0 : (float) Math.min(1,
                Math.hypot(boss.getX() - boss.xo, boss.getZ() - boss.zo) / FULL_LEAN_SPEED);
        return current.lean + (target - current.lean)
                * (upright || target > current.lean ? LEAN_SMOOTHING : LEAN_RETURN_SMOOTHING);
    }

    private float turn(@Nullable Vec3 aim) {
        if (aim == null) {
            return Math.abs(current.turn) < 0.1F ? 0 : current.turn * (1 - TURN_SMOOTHING);
        }
        // Relative to the current turn, so a target crossing behind the back does not reverse the turn.
        return current.turn + Mth.wrapDegrees(yawTo(boss.position(), aim) - boss.yBodyRot - current.turn)
                * TURN_SMOOTHING;
    }

    private float pitch(float angle, @Nullable Vec3 aim) {
        return angle + ((aim == null ? 0 : pitchTo(boss.position(), aim)) - angle) * TURN_SMOOTHING;
    }

    private static float yawTo(Vec3 feet, Vec3 aim) {
        return (float) (Mth.atan2(aim.z - feet.z, aim.x - feet.x) * Mth.RAD_TO_DEG) - 90;
    }

    private float pitchTo(Vec3 feet, Vec3 aim) {
        Vec3 way = aim.subtract(shoulders(feet));
        return (float) Mth.clamp(Math.atan2(-way.y, way.horizontalDistance()), -MAX_PITCH, MAX_PITCH);
    }

    /** Returns the middle between the shoulders for a boss at the given feet position. */
    Vec3 shoulders(Vec3 feet) {
        return feet.add(0, boss.getBbHeight() * SHOULDER_HEIGHT, 0);
    }

    private static float approach(float value, boolean active, float step) {
        return Mth.clamp(value + (active ? step : -step), 0, 1);
    }

    /** @return whether an arm or the trident is stretched out beyond the carried pose */
    boolean isReaching() {
        return strikeTicks > 0 || current.beam > 0 || current.raise > 0 || current.leftArm > 0;
    }

    /**
     * @param partialTick interpolation fraction
     * @return the upper body's additional yaw toward a target in degrees
     */
    float getTurn(float partialTick) {
        return Mth.lerp(partialTick, previous.turn, current.turn);
    }

    /**
     * @param partialTick interpolation fraction
     * @return how far the projectile in the left hand has formed, 0 without one to 1
     */
    float getFormedProjectile(float partialTick) {
        return Mth.lerp(partialTick, previous.formed, current.formed);
    }

    /**
     * @param partialTick interpolation fraction
     * @return the pose at this moment
     */
    LeviaramPose pose(float partialTick) {
        float time = strikeTicks == 0 ? 0 : strikeTicks - 1 + partialTick;
        float strike = ease(time / LOWERED_TICK)
                * (1 - ease((time - RETURN_TICK) / (LeviaramPushback.ACTION_TICKS - RETURN_TICK)));
        return compose(previous.lerp(current, partialTick), strike, ease((time - THRUST_TICK) / THRUST_DURATION));
    }

    /**
     * @param feet proposed boss position
     * @param aim the target
     * @return where the trident's tip would be at this position once it points at the target
     */
    Vec3 aimedTridentTip(Vec3 feet, Vec3 aim) {
        return aimedPose(feet, aim).tridentTip(feet, yawTo(feet, aim), boss.getSizeMultiplier());
    }

    /**
     * @param feet proposed boss position
     * @param aim the target
     * @return where the left hand would be at this position when it throws at the target
     */
    Vec3 aimedLeftHand(Vec3 feet, Vec3 aim) {
        return aimedPose(feet, aim).leftHand(feet, yawTo(feet, aim), boss.getSizeMultiplier());
    }

    /** Returns how high above the feet the trident's tip is once it is fully raised. */
    double raisedTridentHeight() {
        return compose(new Motion(0, 0, 0, 0, 0, 0, 1, 0, 0, 0), 0, 0)
                .tridentTip(Vec3.ZERO, 0, boss.getSizeMultiplier()).y;
    }

    private LeviaramPose aimedPose(Vec3 feet, Vec3 aim) {
        return compose(new Motion(0, 0, pitchTo(feet, aim), 0, 1, 1, 0, 1, 0, 1), 0, 0);
    }

    /** Turns the motion's progress values into the angles of torso, arms and trident. */
    private static LeviaramPose compose(Motion motion, float strike, float thrust) {
        // Turned to the side or back, the torso leans less or backward, as the body still swims its own way.
        float waist = Mth.lerp(strike, motion.lean * FULL_LEAN * Mth.cos(motion.turn * Mth.DEG_TO_RAD),
                Mth.lerp(thrust, DRAWN_LEAN, THRUST_LEAN));
        float beam = ease(motion.beam);
        float raise = ease(motion.raise);
        float rightAim = Math.max(strike, Math.max(beam, raise));
        // Beam, strike and raising never start together, but one may still return while another begins.
        float strikeShare = rightAim == 0 ? 0 : strike / (strike + beam + raise);
        float raiseShare = rightAim == 0 ? 0 : raise / (strike + beam + raise);
        float beamShare = 1 - strikeShare - raiseShare;
        float rightArm = beamShare * (BEAM_ARM + motion.pitch / 2 - waist)
                + strikeShare * Mth.lerp(thrust, DRAWN_ARM, THRUST_ARM + motion.strikePitch - waist)
                + raiseShare * (RAISED_ARM - waist);
        float trident = beamShare * (Mth.HALF_PI + motion.pitch)
                + strikeShare * (Mth.HALF_PI + motion.strikePitch) - waist;
        float leftAim = ease(motion.leftArm);
        float leftArm = Mth.lerp(ease(motion.release), DRAWN_LEFT_ARM, THROWN_LEFT_ARM + motion.pitch - waist);
        return new LeviaramPose(waist, motion.turn, motion.focus, motion.pitch, rightAim,
                Mth.lerp(rightAim, HOLDING_ARM, rightArm), Mth.lerp(rightAim, TRIDENT_TILT, trident), leftAim,
                leftAim * leftArm, leftAim * (1 - ease(motion.release)) * DRAWN_LEFT_SPREAD);
    }

    private static float ease(float progress) {
        float clamped = Mth.clamp(progress, 0, 1);
        return clamped * clamped * (3 - 2 * clamped);
    }

    /**
     * The smoothed movements at the end of a tick: lean from 0 (upright) to 1 (full), turn in degrees, both pitches in
     * radians, and the progress of the other movements from 0 to 1.
     */
    private record Motion(float lean, float turn, float pitch, float strikePitch, float focus, float beam,
            float raise, float leftArm, float release, float formed) {
        static final Motion REST = new Motion(0, 0, 0, 0, 0, 0, 0, 0, 0, 0);

        Motion withTurn(float changed) {
            return new Motion(lean, changed, pitch, strikePitch, focus, beam, raise, leftArm, release, formed);
        }

        Motion lerp(Motion next, float progress) {
            return new Motion(Mth.lerp(progress, lean, next.lean), Mth.lerp(progress, turn, next.turn),
                    Mth.lerp(progress, pitch, next.pitch), Mth.lerp(progress, strikePitch, next.strikePitch),
                    Mth.lerp(progress, focus, next.focus), Mth.lerp(progress, beam, next.beam),
                    Mth.lerp(progress, raise, next.raise), Mth.lerp(progress, leftArm, next.leftArm),
                    Mth.lerp(progress, release, next.release),
                    Mth.lerp(progress, formed, next.formed));
        }
    }
}
