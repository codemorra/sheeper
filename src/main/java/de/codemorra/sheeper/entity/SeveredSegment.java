package de.codemorra.sheeper.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * A tail segment that has just been severed, sinking away on the client before it dissolves in bubbles. Purely
 * visual: the segment's part entity is already hidden and cannot be hit.
 *
 * @param index the segment's place from the waist, 0 for the first segment
 * @param pose where the segment was and how it was turned when it came off
 * @param width the segment's drawn width in blocks
 * @param depth the segment's drawn depth in blocks
 * @param length the segment's drawn length in blocks
 * @param startTick the boss's tick count when it came off
 * @param fall how far it sinks in blocks without ground below
 * @param drop how far it sinks in blocks before it rests: {@code fall}, or less where it lands on the ground
 */
public record SeveredSegment(int index, TailPose pose, float width, float depth, float length, int startTick,
        double fall, double drop) {
    /** How long the segment sinks, or rests on the ground, before it is gone. */
    public static final int SINK_TICKS = 60;
    /** Share of the sinking time in which the segment speeds up; water holds it at an even speed afterwards. */
    private static final float SPEED_UP = 0.1F;
    /** Progress from which the segment fades out. */
    private static final float FADE_START = 0.7F;
    /** The tip end tilts down by up to this many degrees while it sinks. */
    private static final float TILT_DEGREES = 35;

    /**
     * @param age ticks since it came off, with the partial tick
     * @return progress from 0 to 1
     */
    public float progress(float age) {
        return Mth.clamp(age / SINK_TICKS, 0, 1);
    }

    /** @return the center after sinking for {@code age} ticks: at an even speed after a short start, until it lands */
    public Vec3 centerAt(float age) {
        float progress = progress(age);
        float sunk = progress < SPEED_UP ? progress * progress / (2 * SPEED_UP) : progress - SPEED_UP / 2;
        return pose.center().subtract(0, Math.min(drop, fall * sunk / (1 - SPEED_UP / 2)), 0);
    }

    /** @return the opacity of the drawn segment: opaque while sinking, fading out in the last part */
    public float opacityAt(float age) {
        float fade = Mth.clamp((progress(age) - FADE_START) / (1 - FADE_START), 0, 1);
        return 1 - fade * fade * (3 - 2 * fade);
    }

    /** @return the tilt of the tip end in degrees */
    public float tiltAt(float age) {
        return TILT_DEGREES * progress(age);
    }
}
