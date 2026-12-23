package de.codemorra.sheeper.entity;

import javax.annotation.Nullable;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Moves Leviaram's upper body: it leans with the swimming speed, turns to the target of an attack while the tail keeps
 * following the swimming direction, throws with the left arm and aims or raises the trident with the right one. In the
 * maelstrom the whole body lies level and swims in a circle around the boss's position, dives head first and stands up
 * at the trident it has rammed into the ground. A dead body goes limp and settles level on the ground. Server and
 * client each run it on the same synchronized state, so attacks leave from where the client draws hand and trident.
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

    /** How the maelstrom ends; synchronized by its order. */
    enum Dive {
        NONE,
        /** The body tips over in the circle's center and shoots down. */
        DIVING,
        /** The trident sticks in the ground while the body stands up beside it. */
        PLANTED
    }

    /** Ticks the boss takes to tip over before it shoots down. */
    static final int TIP_OVER_TICKS = 8;
    /** Ticks the boss takes to pull its trident out of the ground. */
    static final int PULL_OUT_TICKS = 5;
    /** Length of the warning before each throw. */
    static final int DRAW_TICKS = 8;
    /** Horizontal speed in blocks per tick at which the upper body leans fully; about half the default circling. */
    private static final double FULL_LEAN_SPEED = 0.08;
    private static final float FULL_LEAN = 30 * Mth.DEG_TO_RAD;
    /** Vertical speed in blocks per tick at which the body stretches or lowers itself fully. */
    private static final double FULL_CLIMB_SPEED = 0.1;
    /** Share of the lean that full upward swimming takes away, and that full downward swimming adds. */
    private static final float CLIMB_STRETCH = 0.7F;
    private static final float DESCENT_LEAN = 0.45F;
    /** Share of the chest's lean that comes from the bend above the belly; the belly itself leans by the rest. */
    private static final float BEND_SHARE = 0.6F;
    /** Share of the remaining lean change applied per tick. */
    private static final float LEAN_SMOOTHING = 0.2F;
    /** The same while the boss slows down; it keeps the lean through the short stops between two waypoints. */
    private static final float LEAN_RETURN_SMOOTHING = 0.06F;
    private static final float CLIMB_SMOOTHING = 0.12F;
    private static final float TURN_SMOOTHING = 0.4F;
    /** Steepest angle at which arms and trident follow a target above or below. */
    private static final float MAX_PITCH = 70 * Mth.DEG_TO_RAD;
    /** Height of the shoulders relative to the main hitbox. */
    private static final double SHOULDER_HEIGHT = 0.6;
    /** Share of an arm's way into or out of its attack pose per tick. */
    private static final float ARM_STEP = 0.2F;
    private static final float RELEASE_STEP = 1 / 3F;
    /** Share of the way into the maelstrom's circle per tick, back upright if it breaks off, and up after the dive. */
    private static final float LIE_DOWN_STEP = 1 / 15F;
    private static final float BREAK_OFF_STEP = 1 / 6F;
    private static final float STAND_UP_STEP = 1 / 12F;
    /** Speed in blocks per tick above which the boss still falls; clients see the impact before the last fall. */
    private static final double FALLING_SPEED = 0.05;
    /** How far the waist rises until the level body lies at half the hitbox's height, in model units. */
    private static final float LEVEL_RISE = 10.4F;
    /** How far the circling body rolls into the curve, its back toward the center. */
    private static final float CIRCLE_BANK = 55 * Mth.DEG_TO_RAD;
    /** The right arm of the upright body holding the planted trident, and the resulting place of the grip. */
    private static final float PLANTED_ARM = -1.92F;
    private static final float PLANTED_GRIP_REACH = -LeviaramPose.GRIP_Y * Mth.sin(PLANTED_ARM);
    /** Height of the planted trident's grip above the ground; its prongs stick 5 units deep. */
    private static final float PLANTED_GRIP_HEIGHT = LeviaramPose.TRIDENT_LENGTH - 5;
    /** Share of the remaining change of the circle's radius applied per tick. */
    private static final float RADIUS_SMOOTHING = 0.15F;
    /** Length of the torso at size 1, which cuts across the circle instead of standing off it. */
    private static final double TORSO_LENGTH = 14 / 16.0;
    private static final double MAX_TORSO_ANGLE = 35;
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
    /** Lean of the dead chest in open water, and the world tilt of the trident slipping forward in its hand. */
    private static final float SLUMPED_LEAN = 1.15F;
    private static final float SLUMPED_TRIDENT = 2.3F;
    /** Height of the waist of the body lying on the ground, in model units; one horn sinks in slightly. */
    private static final float LYING_RISE = 4.75F;
    /** Angles at which arms and trident of the lying body reach down to the ground. */
    private static final float LYING_ARM = -0.3F;
    private static final float LYING_TRIDENT = 0.08F;
    /** How far the lying left arm is spread to its side. */
    private static final float LYING_LEFT_SPREAD = 55 * Mth.DEG_TO_RAD;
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
    /** The maelstrom's rotation in degrees over all turns, one tick ago and now. */
    private float previousSpin;
    private float spin;
    /** Radius in blocks of the maelstrom's circle, one tick ago and now. */
    private float previousRadius;
    private float radius;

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
        tickSpin();
        boolean throwing = stance == Stance.DRAW || followThroughTicks > 0;
        float leftArm = approach(current.leftArm, throwing, ARM_STEP);
        current = new Motion(lean(), climb(), turn, pitch(current.pitch, aim), pitch(current.strikePitch, strikeAim),
                current.focus + ((aim == null ? 0 : 1) - current.focus) * TURN_SMOOTHING,
                approach(current.beam, stance == Stance.BEAM, ARM_STEP),
                approach(current.raise, boss.isHoldingWaterOrb(), ARM_STEP), leftArm,
                released && leftArm > 0 ? Math.min(1, current.release + RELEASE_STEP) : 0,
                stance == Stance.DRAW ? Math.min(1, current.formed + 1F / DRAW_TICKS) : 0,
                tickMaelstrom(current.maelstrom), boss.getCollapse());
    }

    /** Lies down to circle, tips over for the dive and stands up once the trident sticks in the ground. */
    private MaelstromMotion tickMaelstrom(MaelstromMotion motion) {
        boolean active = boss.isAlive() && !boss.isInBubbleForm();
        Dive state = active ? boss.getDive() : Dive.NONE;
        boolean diving = state == Dive.DIVING
                || state == Dive.PLANTED && boss.yo - boss.getY() > FALLING_SPEED;
        boolean lying = diving || active && state == Dive.NONE && boss.isMaelstromSpinning();
        float upStep = state == Dive.PLANTED ? STAND_UP_STEP : BREAK_OFF_STEP;
        boolean planted = state != Dive.NONE;
        return new MaelstromMotion(approach(motion.flat, lying, lying ? LIE_DOWN_STEP : upStep),
                approach(motion.dive, diving, diving ? 1F / TIP_OVER_TICKS : upStep),
                approach(motion.planted, planted, planted ? 1F / TIP_OVER_TICKS : 1F / PULL_OUT_TICKS),
                planted ? (float) (boss.getY() - boss.groundBelow().y) * 16 / boss.getSizeMultiplier() : 0);
    }

    /** Follows the maelstrom's rotation; once that ends, the body turns back the short way instead of jumping. */
    private void tickSpin() {
        previousSpin = spin;
        previousRadius = radius;
        if (boss.isMaelstromSpinning()) {
            spin = boss.getMaelstromRotation();
            radius += (boss.getMaelstromRadius() - radius) * RADIUS_SMOOTHING;
        } else if (spin != 0) {
            float rest = Mth.wrapDegrees(spin);
            previousSpin -= spin - rest;
            spin = Math.abs(rest) < 1 ? 0 : rest * (1 - TURN_SMOOTHING);
        }
    }

    /** @return whether the body keeps upright whatever its speed: dead, in bubble form and during the maelstrom */
    private boolean isUpright() {
        return !boss.isAlive() || boss.isInBubbleForm() || boss.isMaelstromSpinning();
    }

    /** Leans with the horizontal swimming speed; upright when still. */
    private float lean() {
        boolean upright = isUpright();
        float target = upright ? 0 : (float) Math.min(1,
                Math.hypot(boss.getX() - boss.xo, boss.getZ() - boss.zo) / FULL_LEAN_SPEED);
        return current.lean + (target - current.lean)
                * (upright || target > current.lean ? LEAN_SMOOTHING : LEAN_RETURN_SMOOTHING);
    }

    /** Follows the vertical swimming speed. */
    private float climb() {
        float target = isUpright() || boss.getDive() != Dive.NONE ? 0
                : (float) Mth.clamp((boss.getY() - boss.yo) / FULL_CLIMB_SPEED, -1, 1);
        return current.climb + (target - current.climb) * CLIMB_SMOOTHING;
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

    /** @return whether an arm, the trident, the level or the dead body reaches beyond the carried pose */
    boolean isReaching() {
        return strikeTicks > 0 || current.beam > 0 || current.raise > 0 || current.leftArm > 0
                || current.maelstrom.flat > 0 || current.maelstrom.planted > 0 || current.collapse.slump() > 0;
    }

    /**
     * @param partialTick interpolation fraction
     * @return the maelstrom's turn of the whole body in degrees of yaw, which grows as it circles
     */
    float getSpin(float partialTick) {
        return Mth.lerp(partialTick, previousSpin, spin);
    }

    /**
     * @param partialTick interpolation fraction
     * @return the current radius in blocks of the maelstrom's circle, 0 while the boss stands upright in its center
     */
    float getCircleRadius(float partialTick) {
        return Mth.lerp(partialTick, previousRadius, radius)
                * ease(Mth.lerp(partialTick, previous.maelstrom.flat, current.maelstrom.flat))
                * (1 - ease(Mth.lerp(partialTick, previous.maelstrom.dive, current.maelstrom.dive)));
    }

    /**
     * The torso turns from the circle's course toward the center, so that both waist and neck lie on the circle.
     *
     * @param partialTick interpolation fraction
     * @return the yaw in degrees in which the waist moves along the maelstrom's circle
     */
    float getCircleCourse(float partialTick) {
        double half = TORSO_LENGTH * boss.getSizeMultiplier() / 2;
        double turn = Math.asin(Math.min(1, half / Math.max(half, getCircleRadius(partialTick))));
        return boss.getUpperBodyYaw(partialTick) - (float) Math.min(MAX_TORSO_ANGLE, turn * Mth.RAD_TO_DEG);
    }

    /**
     * @param partialTick interpolation fraction
     * @return where circle and dive have carried the drawn waist horizontally, relative to the boss's position
     */
    Vec3 getMaelstromOffset(float partialTick) {
        double reach = pose(partialTick).maelstrom().reach() / 16 * boss.getSizeMultiplier();
        // The boss circles to its right, so the center lies there.
        return Vec3.directionFromRotation(0, getCircleCourse(partialTick) - 90).scale(getCircleRadius(partialTick))
                .add(Vec3.directionFromRotation(0, boss.getUpperBodyYaw(partialTick)).scale(reach));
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
        return compose(new Motion(0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, MaelstromMotion.NONE,
                LeviaramPose.Collapse.NONE), 0, 0)
                .tridentTip(Vec3.ZERO, 0, boss.getSizeMultiplier()).y;
    }

    private LeviaramPose aimedPose(Vec3 feet, Vec3 aim) {
        return compose(new Motion(0, 0, 0, pitchTo(feet, aim), 0, 1, 1, 0, 1, 0, 1, MaelstromMotion.NONE,
                LeviaramPose.Collapse.NONE), 0, 0);
    }

    /** Turns the motion's progress values into the angles of torso, arms and trident. */
    private static LeviaramPose compose(Motion motion, float strike, float thrust) {
        // Turned to the side or back, the torso leans less or backward, as the body still swims its own way.
        float lean = motion.climb > 0 ? motion.lean * (1 - CLIMB_STRETCH * motion.climb)
                : motion.lean - DESCENT_LEAN * motion.climb;
        float waist = Mth.lerp(strike, lean * FULL_LEAN * Mth.cos(motion.turn * Mth.DEG_TO_RAD),
                Mth.lerp(thrust, DRAWN_LEAN, THRUST_LEAN));
        float slump = ease(motion.collapse.slump());
        float lying = ease(motion.collapse.lying());
        waist = Mth.lerp(lying, Mth.lerp(slump, waist, SLUMPED_LEAN), Mth.HALF_PI);
        float flat = ease(motion.maelstrom.flat);
        float dive = ease(motion.maelstrom.dive);
        float planted = ease(motion.maelstrom.planted);
        // The maelstrom's geometry hangs on a straight torso.
        float bend = waist * BEND_SHARE * (1 - flat) * (1 - dive) * (1 - planted) * (1 - lying);
        waist = Mth.lerp(flat, waist, Mth.HALF_PI) + dive * Mth.HALF_PI;
        float carryingArm = Mth.lerp(planted * Mth.clamp(1 - waist / Mth.PI, 0, 1), HOLDING_ARM, PLANTED_ARM);
        // Head down as well as upright, the planted trident points straight down.
        float carriedTrident = Mth.lerp(planted, TRIDENT_TILT, Mth.PI - waist);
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
        LeviaramPose.Maelstrom maelstrom = composeMaelstrom(waist, carryingArm, flat, dive, planted,
                motion.maelstrom.drop);
        // Limp arms hang straight down from the leaning chest; on the ground they lie beside it.
        float limpArm = Mth.lerp(lying, -waist, LYING_ARM);
        float limpTrident = Mth.lerp(lying, SLUMPED_TRIDENT - waist, LYING_TRIDENT);
        return new LeviaramPose(waist, bend, motion.climb, motion.turn, motion.focus, motion.pitch,
                Math.max(rightAim, slump),
                Mth.lerp(slump, Mth.lerp(rightAim, carryingArm, rightArm), limpArm),
                Mth.lerp(slump, Mth.lerp(rightAim, carriedTrident, trident), limpTrident),
                Math.max(leftAim, slump), Mth.lerp(slump, leftAim * leftArm, limpArm),
                Mth.lerp(slump, leftAim * (1 - ease(motion.release)) * DRAWN_LEFT_SPREAD, lying * LYING_LEFT_SPREAD),
                new LeviaramPose.Maelstrom(maelstrom.tilt() + lying, maelstrom.bank(),
                        maelstrom.rise() + lying * LYING_RISE, maelstrom.reach(), maelstrom.planted()),
                new LeviaramPose.Collapse(slump, lying));
    }

    /**
     * Places the body in the maelstrom. While the trident is planted, the body hangs on its grip: it stops above the
     * ground as soon as the trident sticks, and swings upright around a trident that stays where it is.
     */
    private static LeviaramPose.Maelstrom composeMaelstrom(float waist, float arm, float flat, float dive,
            float planted, float drop) {
        float cos = Mth.cos(waist);
        float sin = Mth.sin(waist);
        float down = LeviaramPose.SHOULDER_Y + LeviaramPose.GRIP_Y * Mth.cos(arm);
        float back = LeviaramPose.GRIP_Y * Mth.sin(arm);
        float gripReach = -down * sin - back * cos;
        float gripHeight = back * sin - down * cos;
        float level = flat * LEVEL_RISE;
        return new LeviaramPose.Maelstrom(flat + dive, flat * (1 - dive) * CIRCLE_BANK,
                Mth.lerp(planted, level, Math.max(level, PLANTED_GRIP_HEIGHT - gripHeight - drop)),
                planted * (PLANTED_GRIP_REACH - gripReach), planted);
    }

    private static float ease(float progress) {
        float clamped = Mth.clamp(progress, 0, 1);
        return clamped * clamped * (3 - 2 * clamped);
    }

    /**
     * The smoothed movements at the end of a tick: lean from 0 (upright) to 1 (full), climb from -1 (down)
     * to 1 (up), turn in degrees, both pitches in radians, and the progress of the other movements from 0 to 1.
     */
    private record Motion(float lean, float climb, float turn, float pitch, float strikePitch, float focus, float beam,
            float raise, float leftArm, float release, float formed, MaelstromMotion maelstrom,
            LeviaramPose.Collapse collapse) {
        static final Motion REST = new Motion(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, MaelstromMotion.NONE,
                LeviaramPose.Collapse.NONE);

        Motion withTurn(float changed) {
            return new Motion(lean, climb, changed, pitch, strikePitch, focus, beam, raise, leftArm, release, formed,
                    maelstrom, collapse);
        }

        Motion lerp(Motion next, float progress) {
            return new Motion(Mth.lerp(progress, lean, next.lean), Mth.lerp(progress, climb, next.climb),
                    Mth.lerp(progress, turn, next.turn),
                    Mth.lerp(progress, pitch, next.pitch), Mth.lerp(progress, strikePitch, next.strikePitch),
                    Mth.lerp(progress, focus, next.focus), Mth.lerp(progress, beam, next.beam),
                    Mth.lerp(progress, raise, next.raise), Mth.lerp(progress, leftArm, next.leftArm),
                    Mth.lerp(progress, release, next.release),
                    Mth.lerp(progress, formed, next.formed), maelstrom.lerp(next.maelstrom, progress),
                    new LeviaramPose.Collapse(Mth.lerp(progress, collapse.slump(), next.collapse.slump()),
                            Mth.lerp(progress, collapse.lying(), next.collapse.lying())));
        }
    }

    /**
     * The maelstrom's part of the movements: the progress from 0 to 1 of lying down, tipping over and holding the
     * trident to be planted, and the height of the boss's feet above the ground during the dive in model units.
     */
    private record MaelstromMotion(float flat, float dive, float planted, float drop) {
        static final MaelstromMotion NONE = new MaelstromMotion(0, 0, 0, 0);

        MaelstromMotion lerp(MaelstromMotion next, float progress) {
            return new MaelstromMotion(Mth.lerp(progress, flat, next.flat), Mth.lerp(progress, dive, next.dive),
                    Mth.lerp(progress, planted, next.planted), Mth.lerp(progress, drop, next.drop));
        }
    }
}
