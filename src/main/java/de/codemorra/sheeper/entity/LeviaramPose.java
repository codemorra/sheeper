package de.codemorra.sheeper.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Leviaram's upper body at one moment. The model draws it, and the attacks take their origins from it, so shots and
 * beams start where the picture shows them; only what the maelstrom adds is left out there, as no attack starts from a
 * hand or the trident during it. Angles are in radians unless noted; arm angles are measured against the
 * torso, 0 hanging down and negative raised forward.
 *
 * @param waist forward lean of the chest, which carries arms and head
 * @param bend how much further the chest leans than the belly, as the torso bends between them
 * @param climb how fast the body swims up, 1 at most, or down, -1 at most
 * @param turn yaw of the upper body in degrees on top of the body's yaw
 * @param focus how far the head follows the aim instead of looking around, 0 to 1
 * @param pitch direction of the aim below the horizontal
 * @param rightAim how far the right arm has left its swimming pose, 0 to 1
 * @param rightArm angle of the right arm
 * @param trident tilt of the trident, 0 upright and a quarter turn pointing forward
 * @param leftAim how far the left arm has left its swimming pose, 0 to 1
 * @param leftArm angle of the left arm
 * @param leftSpread how far the left arm is spread to its side
 * @param maelstrom how the maelstrom moves the whole body
 * @param collapse how far the dying body has collapsed
 */
public record LeviaramPose(float waist, float bend, float climb, float turn, float focus, float pitch, float rightAim,
        float rightArm, float trident, float leftAim, float leftArm, float leftSpread, Maelstrom maelstrom,
        Collapse collapse) {
    /** The body at rest. */
    public static final LeviaramPose REST = new LeviaramPose(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
            Maelstrom.NONE, Collapse.NONE);
    /**
     * Joints of the model in its units of 1/16 block; y points down, the shoulders are measured from the waist of the
     * unbent torso.
     */
    public static final float SHOULDER_X = 5;
    public static final float SHOULDER_Y = -13;
    /** From the waist up to the joint between belly and chest. */
    public static final float BELLY_LENGTH = 7;
    /** The trident's grip in the hand, measured from the shoulder of a hanging arm. */
    public static final float GRIP_X = 1.25F;
    public static final float GRIP_Y = 7.8F;
    /** From the grip to the point of the trident's middle prong. */
    static final float TRIDENT_LENGTH = 21;
    /** The end of the left arm, measured from its shoulder. */
    private static final float HAND_Y = 9;

    /**
     * The whole body in the maelstrom, where it circles level, dives head first and stands up at its planted trident.
     * A dead body lying on the ground is level in the same way.
     *
     * @param tilt quarter turns forward from upright: 1 level, 2 head down; already part of the waist's lean
     * @param bank roll to the right about the swimming direction
     * @param rise how far the waist is above the boss's feet, in model units
     * @param reach how far the waist is in front of the boss's position, in model units
     * @param planted how far the right hand holds the trident as if stuck in the ground, 0 to 1
     */
    public record Maelstrom(float tilt, float bank, float rise, float reach, float planted) {
        static final Maelstrom NONE = new Maelstrom(0, 0, 0, 0, 0);

        /** @return how far the body lies at least level, 0 to 1 */
        public float level() {
            return Math.min(1, tilt);
        }
    }

    /**
     * The dying body, each value from 0 to 1.
     *
     * @param slump how far torso, head and arms have gone limp
     * @param lying how far the body has settled on the ground
     */
    public record Collapse(float slump, float lying) {
        static final Collapse NONE = new Collapse(0, 0);
    }

    /**
     * @param feet the boss's position
     * @param yaw the drawn upper body's yaw in degrees
     * @param size the boss's size
     * @param height distance above the waist along the torso, in model units
     * @return the world position of a point in the middle of the chest or head, also while the body lies level
     */
    Vec3 onTorso(Vec3 feet, float yaw, float size, float height) {
        return place(feet, yaw, size, 0, -height, 0).add(0, maelstrom.rise() * size / 16, 0);
    }

    /**
     * @param feet the boss's position
     * @param yaw the drawn upper body's yaw in degrees
     * @param size the boss's size
     * @return the world position of the trident's tip
     */
    Vec3 tridentTip(Vec3 feet, float yaw, float size) {
        return place(feet, yaw, size, -SHOULDER_X - GRIP_X,
                SHOULDER_Y + GRIP_Y * Mth.cos(rightArm) - TRIDENT_LENGTH * Mth.cos(trident),
                GRIP_Y * Mth.sin(rightArm) - TRIDENT_LENGTH * Mth.sin(trident));
    }

    /**
     * @param feet the boss's position
     * @param yaw the drawn upper body's yaw in degrees
     * @param size the boss's size
     * @return the world position of the left hand
     */
    Vec3 leftHand(Vec3 feet, float yaw, float size) {
        float cos = Mth.cos(leftSpread);
        float sin = Mth.sin(leftSpread);
        float down = HAND_Y * Mth.cos(leftArm);
        return place(feet, yaw, size, SHOULDER_X + GRIP_X * cos + down * sin,
                SHOULDER_Y + down * cos - GRIP_X * sin, HAND_Y * Mth.sin(leftArm));
    }

    /**
     * Leans the chest about its joint and the belly about the waist, which lies at the boss's feet, then turns the
     * point with the body.
     */
    private Vec3 place(Vec3 feet, float yaw, float size, float left, float down, float back) {
        float cos = Mth.cos(waist);
        float sin = Mth.sin(waist);
        float belly = waist - bend;
        float chestDown = down + BELLY_LENGTH;
        float forward = BELLY_LENGTH * Mth.sin(belly) - chestDown * sin - back * cos;
        float up = BELLY_LENGTH * Mth.cos(belly) - chestDown * cos + back * sin;
        double scale = size / 16;
        return feet.add(Vec3.directionFromRotation(0, yaw - 90).scale(left * scale))
                .add(Vec3.directionFromRotation(0, yaw).scale(forward * scale))
                .add(0, up * scale, 0);
    }
}
