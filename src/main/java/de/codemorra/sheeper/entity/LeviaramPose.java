package de.codemorra.sheeper.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Leviaram's upper body at one moment. The model draws it, and the attacks take their origins from it, so shots and
 * beams start where the picture shows them. Angles are in radians unless noted; arm angles are measured against the
 * torso, 0 hanging down and negative raised forward.
 *
 * @param waist forward lean of the torso
 * @param turn yaw of the upper body in degrees on top of the body's yaw
 * @param focus how far the head follows the aim instead of looking around, 0 to 1
 * @param pitch direction of the aim below the horizontal
 * @param rightAim how far the right arm has left its swimming pose, 0 to 1
 * @param rightArm angle of the right arm
 * @param trident tilt of the trident, 0 upright and a quarter turn pointing forward
 * @param leftAim how far the left arm has left its swimming pose, 0 to 1
 * @param leftArm angle of the left arm
 * @param leftSpread how far the left arm is spread to its side
 */
public record LeviaramPose(float waist, float turn, float focus, float pitch, float rightAim, float rightArm,
        float trident, float leftAim, float leftArm, float leftSpread) {
    /** Joints of the model in its units of 1/16 block; y points down, the shoulders are measured from the waist. */
    public static final float SHOULDER_X = 4.5F;
    public static final float SHOULDER_Y = -13;
    /** The trident's grip in the hand, measured from the shoulder of a hanging arm. */
    public static final float GRIP_X = 1.25F;
    public static final float GRIP_Y = 7.8F;
    /** From the grip to the point of the trident's middle prong. */
    private static final float TRIDENT_LENGTH = 21;
    /** The end of the left arm, measured from its shoulder. */
    private static final float HAND_Y = 9;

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

    /** Applies the lean about the waist, which lies at the boss's feet, then turns the point with the body. */
    private Vec3 place(Vec3 feet, float yaw, float size, float left, float down, float back) {
        float cos = Mth.cos(waist);
        float sin = Mth.sin(waist);
        double scale = size / 16;
        return feet.add(Vec3.directionFromRotation(0, yaw - 90).scale(left * scale))
                .add(Vec3.directionFromRotation(0, yaw).scale(-(down * sin + back * cos) * scale))
                .add(0, -(down * cos - back * sin) * scale, 0);
    }
}
