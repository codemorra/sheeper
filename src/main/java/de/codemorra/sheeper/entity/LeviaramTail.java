package de.codemorra.sheeper.entity;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Leviaram's tail: a chain of segments that continues the torso downward from the waist. Each segment is dragged by
 * the one before it and sinks back below it, so the tail hangs in a slight curve while the boss is still and sweeps
 * backward as it swims; near the ground it bends along it. In a tail spin it coils to one side and then sweeps once
 * around the body. In the maelstrom it lies along the circle the body swims and trails its dive. Each side computes its
 * own chain from the positions it sees; the chain settles within about a second, so a client that starts tracking the
 * boss soon shows the server's posture. A dead boss's tail hangs and comes to lie on the ground by the same rules.
 * After spawn, load or bubble form the tail starts hanging down. Lengths below are at size 1 and scale with the boss.
 */
final class LeviaramTail {
    static final int SEGMENTS = 5;
    /** Length of a segment; five segments make a tail of about 1.3 blocks. */
    static final double LENGTH = 0.26;
    /**
     * Widths of the first and the last segment; the first is just narrower than the torso's waist (7/16), the last
     * narrow enough that the tail does not look cut off.
     */
    private static final double FRONT_WIDTH = 0.42;
    private static final double TIP_WIDTH = 0.12;
    /** Depth of a segment relative to its width, as at the torso's waist. */
    private static final double DEPTH_RATIO = 5.0 / 7;
    /** Smallest segment hitbox, so the thin end stays hittable; neighbouring hitboxes overlap. */
    private static final double MINIMUM_HITBOX = 0.4;
    /** Height above the feet where the tail begins, inside the torso so that bends show no gap. */
    private static final double WAIST_HEIGHT = 0.1;
    /** How strongly a segment sinks below the one before it per tick, relative to its length. */
    private static final double DOWN_PULL = 0.17;
    /** How strongly a segment turns behind the body per tick, relative to its length; curves the hanging tail. */
    private static final double BACK_PULL = 0.05;
    /** How strongly the tail winds from side to side during an evasion, relative to a segment's length. */
    private static final double SLITHER_PULL = 0.5;
    /** Side, in degrees from behind the body, to which the tail coils before a spin and from which it sweeps. */
    private static final float COIL_ANGLE = -70;
    /** Share of the remaining way into the coil covered per tick; the tail is nearly there when the sweep starts. */
    private static final double COIL_SMOOTHING = 0.5;
    /** Ticks by which each segment follows the one before it in the sweep. */
    private static final double SWEEP_LAG = 0.4;
    /** How much further each segment is raised than the one before it in coil and sweep, up to level. */
    private static final double SWEEP_LIFT = 30 * Mth.DEG_TO_RAD;
    /** Largest bend of each segment along the maelstrom's circle, and how far the tip winds about it, in degrees. */
    private static final double MAX_CIRCLE_BEND = 25;
    private static final double CIRCLE_WINDING = 15;
    /** Largest bend between neighbouring segments, and between the vertical and the first one, in open water. */
    private static final double MAX_BEND = 30 * Mth.DEG_TO_RAD;
    /** Steps and limit, from straight down, of the search for a direction clear of the ground. */
    private static final double LIFT_STEP = 10 * Mth.DEG_TO_RAD;
    private static final double MAX_LIFT = 150 * Mth.DEG_TO_RAD;
    /** Halvings of the last lift step; coarser directions would make a tail on the ground tremble. */
    private static final int LIFT_REFINEMENTS = 5;
    private static final Vec3 DOWN = new Vec3(0, -1, 0);

    private final LeviaramEntity boss;
    private final LeviaramPart[] parts = new LeviaramPart[SEGMENTS];
    /** The segments' ends from the waist to the tip, now and one tick ago; null until the tail is placed. */
    private Vec3[] joints;
    private Vec3[] previousJoints;
    private float placedSize;
    /** Ticks since the boss began its tail spin, 0 without one. */
    private int spinTicks;

    LeviaramTail(LeviaramEntity boss) {
        this.boss = boss;
        for (int index = 0; index < SEGMENTS; index++) {
            parts[index] = new LeviaramPart(boss, index, hitboxWidth(index, 1));
        }
    }

    LeviaramPart[] parts() {
        return parts;
    }

    /**
     * @param index segment index, 0 at the waist
     * @return the segment's drawn width at size 1
     */
    static double width(int index) {
        return Mth.lerp(index / (double) (SEGMENTS - 1), FRONT_WIDTH, TIP_WIDTH);
    }

    /**
     * @param index segment index, 0 at the waist
     * @return the segment's drawn depth, from its front to its back, at size 1
     */
    static double depth(int index) {
        return width(index) * DEPTH_RATIO;
    }

    private static float hitboxWidth(int index, float size) {
        return (float) (Math.max(width(index), MINIMUM_HITBOX) * size);
    }

    /** Moves the chain after the waist and places every segment on it. Call once per tick after the boss has moved. */
    void tick() {
        spinTicks = boss.isTailSpinning() ? spinTicks + 1 : 0;
        float size = boss.getSizeMultiplier();
        double length = LENGTH * size;
        LeviaramPose pose = boss.getUpperBodyPose(1);
        float tilt = pose.maelstrom().tilt();
        // Out of the torso: straight down, or behind the body circling and diving in the maelstrom.
        Vec3 axis = tilted(boss.getUpperBodyYaw(1) + 180, tilt);
        Vec3 waist = boss.position().add(boss.getMaelstromOffset(1)).add(0, pose.maelstrom().rise() / 16 * size, 0)
                .subtract(axis.scale(WAIST_HEIGHT * size));
        boolean hidden = boss.isInBubbleForm();
        boolean snap = joints == null || hidden || size != placedSize;
        if (snap) {
            joints = new Vec3[SEGMENTS + 1];
            for (int index = 0; index <= SEGMENTS; index++) {
                joints[index] = waist.subtract(0, index * length, 0);
            }
            for (int index = 0; index < SEGMENTS; index++) {
                parts[index].resize(hitboxWidth(index, size));
            }
            placedSize = size;
        }
        Vec3[] moved = new Vec3[SEGMENTS + 1];
        moved[0] = waist;
        Vec3 back = Vec3.directionFromRotation(0, boss.yBodyRot).reverse();
        Vec3 pull = DOWN.scale(DOWN_PULL).add(back.scale(BACK_PULL));
        Vec3 side = Vec3.directionFromRotation(0, boss.yBodyRot + 90);
        Vec3 previous = axis;
        for (int index = 0; index < SEGMENTS; index++) {
            Vec3 dragged = joints[index + 1].subtract(moved[index]).normalize().add(pull);
            if (boss.isEvading()) {
                // The game time keeps the wave alike on both sides.
                dragged = dragged.add(side.scale(SLITHER_PULL * Math.sin(boss.level.getGameTime() * 0.9 - index)));
            }
            dragged = dragged.normalize();
            if (isSweeping()) {
                dragged = spinDirection(index);
            } else if (spinTicks > 0 && spinTicks <= LeviaramPushback.WIND_UP_TICKS) {
                dragged = dragged.lerp(spinDirection(index), COIL_SMOOTHING).normalize();
            } else if (tilt > 0 && boss.isAlive()) {
                dragged = dragged.lerp(circleDirection(index, tilt, length), pose.maelstrom().level()).normalize();
            }
            Vec3 direction = clearOfGround(moved[index], limitBend(previous, dragged), back, length,
                    depth(index) * size / 2);
            moved[index + 1] = moved[index].add(direction.scale(length));
            previous = direction;
            Vec3 center = moved[index].lerp(moved[index + 1], 0.5);
            boolean attached = index <= boss.getLastAttachedSegment();
            place(parts[index], center, snap, !hidden && attached && isOpenWater(center));
        }
        previousJoints = snap ? moved : joints;
        joints = moved;
    }

    /** @return whether the tail sweeps around the body now, after its wind-up */
    boolean isSweeping() {
        return spinTicks > LeviaramPushback.WIND_UP_TICKS
                && spinTicks <= LeviaramPushback.WIND_UP_TICKS + LeviaramPushback.SPIN_TICKS;
    }

    /**
     * @param partialTick interpolation fraction
     * @return how far the tail's front has turned around the body in its spin, 0 to 360 degrees of yaw
     */
    float getSpinAngle(float partialTick) {
        return spinTicks == 0 ? 0 : spinAngle(0, spinTicks - 1 + partialTick);
    }

    private static float spinAngle(int index, float ticks) {
        double duration = LeviaramPushback.SPIN_TICKS - (SEGMENTS - 1) * SWEEP_LAG;
        double progress = (ticks - LeviaramPushback.WIND_UP_TICKS - index * SWEEP_LAG) / duration;
        return 360 * (float) Mth.clamp(progress, 0, 1);
    }

    /** Returns a segment's direction in coil and sweep: raised toward the tip and trailing behind the front. */
    private Vec3 spinDirection(int index) {
        float yaw = boss.yBodyRot + 180 + COIL_ANGLE + spinAngle(index, spinTicks);
        return fromDown(Vec3.directionFromRotation(0, yaw), Math.min(SWEEP_LIFT * (index + 1), Math.PI / 2));
    }

    /** Returns a segment's direction in the maelstrom: back along the circle on which the body swims, or its dive. */
    private Vec3 circleDirection(int index, float tilt, double length) {
        LeviaramPosture posture = boss.posture();
        double bend = Math.min(MAX_CIRCLE_BEND,
                length / Math.max(length, posture.getCircleRadius(1)) * Mth.RAD_TO_DEG);
        // The game time keeps the winding alike on both sides.
        double winding = CIRCLE_WINDING * (index + 1) / SEGMENTS * Math.sin(boss.level.getGameTime() * 0.6 - index);
        return tilted(posture.getCircleCourse(1) + 180 - (index + 0.5) * bend + winding, tilt);
    }

    /** Returns the direction turned by quarters from straight down: at 1 level in the given yaw, at 2 straight up. */
    private static Vec3 tilted(double yaw, float quarters) {
        return fromDown(Vec3.directionFromRotation(0, (float) yaw), quarters * Math.PI / 2);
    }

    /** Turns the direction toward the previous one until the bend between them is allowed. */
    private static Vec3 limitBend(Vec3 previous, Vec3 direction) {
        double along = previous.dot(direction);
        Vec3 across = direction.subtract(previous.scale(along));
        if (along >= Math.cos(MAX_BEND) || across.lengthSqr() < 1.0E-8) {
            return along >= 0 ? direction : previous;
        }
        return previous.scale(Math.cos(MAX_BEND)).add(across.normalize().scale(Math.sin(MAX_BEND)));
    }

    /**
     * Lifts a segment that would reach into the ground just far enough to lie on it. Without a clear direction it
     * keeps its own and is hidden where it lies in rock.
     */
    private Vec3 clearOfGround(Vec3 start, Vec3 direction, Vec3 back, double length, double halfDepth) {
        if (isClear(start, direction, length, halfDepth)) {
            return direction;
        }
        Vec3 level = new Vec3(direction.x, 0, direction.z);
        level = level.length() < 0.1 ? back : level.normalize();
        double blocked = Math.acos(Mth.clamp(-direction.y, -1, 1));
        for (double lifted = blocked + LIFT_STEP; lifted <= MAX_LIFT; lifted += LIFT_STEP) {
            if (isClear(start, fromDown(level, lifted), length, halfDepth)) {
                for (int step = 0; step < LIFT_REFINEMENTS; step++) {
                    double middle = (blocked + lifted) / 2;
                    if (isClear(start, fromDown(level, middle), length, halfDepth)) {
                        lifted = middle;
                    } else {
                        blocked = middle;
                    }
                }
                return fromDown(level, lifted);
            }
            blocked = lifted;
        }
        return direction;
    }

    /** Returns the direction at the angle from straight down toward the level direction. */
    private static Vec3 fromDown(Vec3 level, double angle) {
        return level.scale(Math.sin(angle)).add(0, -Math.cos(angle), 0);
    }

    /** Checks the underside of a segment at its middle and its end. */
    private boolean isClear(Vec3 start, Vec3 direction, double length, double halfDepth) {
        double underside = halfDepth * direction.horizontalDistance();
        return isOpenWater(start.add(direction.scale(length / 2)).subtract(0, underside, 0))
                && isOpenWater(start.add(direction.scale(length)).subtract(0, underside, 0));
    }

    private static void place(LeviaramPart part, Vec3 center, boolean snap, boolean shown) {
        double feetY = center.y - part.getBbHeight() / 2;
        if (snap) {
            part.xo = part.xOld = center.x;
            part.yo = part.yOld = feetY;
            part.zo = part.zOld = center.z;
        } else {
            part.xo = part.xOld = part.getX();
            part.yo = part.yOld = part.getY();
            part.zo = part.zOld = part.getZ();
        }
        part.setPos(center.x, feetY, center.z);
        part.setShown(shown);
    }

    /** A segment shows only in water without collision, so it never sticks out of rock or air. */
    private boolean isOpenWater(Vec3 point) {
        Level level = boss.level;
        BlockPos pos = new BlockPos(point);
        return level.isLoaded(pos) && level.getFluidState(pos).is(FluidTags.WATER)
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /**
     * @param partialTick interpolation fraction
     * @param bodyYaw the drawn body's yaw in degrees, which the segments' width follows
     * @param body the drawn body's place in the maelstrom, whose tilt and roll the tail shares
     * @return the poses of all segments from the waist to the tip, empty before the tail was first placed
     */
    List<TailPose> poses(float partialTick, float bodyYaw, LeviaramPose.Maelstrom body) {
        List<TailPose> poses = new ArrayList<>();
        if (joints == null) {
            return poses;
        }
        Vec3 previous = tilted(bodyYaw + 180, body.tilt()).reverse();
        Vec3 side = Vec3.directionFromRotation(0, bodyYaw + 90);
        Vec3 front = previousJoints[0].lerp(joints[0], partialTick);
        for (int index = 0; index < SEGMENTS; index++) {
            Vec3 end = previousJoints[index + 1].lerp(joints[index + 1], partialTick);
            Vec3 direction = front.subtract(end).normalize();
            side = turnAlong(side, previous, direction);
            if (index == 0) {
                side = side.scale(Math.cos(body.bank())).add(direction.cross(side).scale(Math.sin(body.bank())));
            }
            poses.add(new TailPose(front.lerp(end, 0.5), direction, side));
            previous = direction;
            front = end;
        }
        return poses;
    }

    /** Turns a vector by the shortest rotation between two unit directions, so the tail bends without twisting. */
    private static Vec3 turnAlong(Vec3 vector, Vec3 from, Vec3 to) {
        double cosine = from.dot(to);
        if (cosine < -0.999) {
            return vector;
        }
        Vec3 axis = from.cross(to);
        return vector.scale(cosine).add(axis.cross(vector)).add(axis.scale(axis.dot(vector) / (1 + cosine)));
    }
}
