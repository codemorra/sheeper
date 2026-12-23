package de.codemorra.sheeper.client;

import de.codemorra.sheeper.config.SheeperClientConfig;
import de.codemorra.sheeper.world.arena.ArenaLook;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The colours of a boss's attacks and effects, which follow the arena's layout: purple in the void, all colours in the
 * rainbow layout, else the effect's own colour. Colours are red, green and blue from 0 to 1.
 *
 * @param look the look of the layout around the effect
 * @param normal the effect's own colour
 * @param flow how far the rainbow has moved on, in turns; it stands still if the client's settings say so
 */
public record ArenaEffectColors(ArenaLook look, Vec3 normal, double flow) {
    private static final Vec3 VOID = new Vec3(0.66, 0.3, 1);
    private static final Vec3 PALE_VOID = new Vec3(0.86, 0.72, 1);
    private static final float RAINBOW_SATURATION = 0.75F;
    private static final float PALE_SATURATION = 0.35F;
    /** The pale layer's hue while the colours stand still: light blue. */
    private static final double PALE_HUE = 0.55;
    /** Seconds in which the moving rainbow passes a point once. */
    private static final double CYCLE_SECONDS = 4;
    /** Blocks along x or z and upward in which mixed colours pass through the whole rainbow. */
    private static final double MIXED_WIDTH = 10;
    private static final double MIXED_HEIGHT = 6;
    /** The golden ratio's fraction: consecutive numbers get hues far apart. */
    private static final double HUE_STEP = 0.618034;

    /**
     * @param level the client's level
     * @param pos the effect's position
     * @param normal the effect's own colour, for all other layouts
     * @param partialTick interpolation fraction
     * @return the colours at this moment
     */
    public static ArenaEffectColors at(Level level, BlockPos pos, Vec3 normal, float partialTick) {
        double cycle = CYCLE_SECONDS * 20;
        double flow = SheeperClientConfig.RAINBOW_ANIMATED.get()
                ? (level.getGameTime() % (long) cycle + partialTick) / cycle : 0;
        return new ArenaEffectColors(ArenaLook.at(level, pos), normal, flow);
    }

    /**
     * @param number tells effects of the same kind apart
     * @return the lasting colour of a single effect, such as one projectile
     */
    public Vec3 single(int number) {
        return pick(number * HUE_STEP, RAINBOW_SATURATION);
    }

    /**
     * @param place position within the effect in turns of the rainbow, which moves toward higher places
     * @return the colour there now
     */
    public Vec3 flowing(double place) {
        return pick(place - flow, RAINBOW_SATURATION);
    }

    /**
     * @param number tells effects of the same kind apart
     * @return a paler shade of the effect's lasting colour, for an outline that must stand out
     */
    public Vec3 paleSingle(int number) {
        return look == ArenaLook.VOID ? PALE_VOID : pick(number * HUE_STEP, PALE_SATURATION);
    }

    /**
     * @param point a position in the world
     * @return the colour there now, for many small parts that mix all colours; the rainbow runs through the space
     */
    public Vec3 mixed(Vec3 point) {
        return flowing((point.x + point.z) / MIXED_WIDTH + point.y / MIXED_HEIGHT);
    }

    /** @return a pale colour that changes with time, for a thin layer that must not hide the colours below it */
    public Vec3 pale() {
        return pick(PALE_HUE + flow, PALE_SATURATION);
    }

    private Vec3 pick(double hue, float saturation) {
        return switch (look) {
            case NORMAL -> normal;
            case VOID -> VOID;
            case RAINBOW -> {
                int rgb = Mth.hsvToRgb((float) Mth.positiveModulo(hue, 1), saturation, 1);
                yield new Vec3((rgb >> 16 & 0xFF) / 255.0, (rgb >> 8 & 0xFF) / 255.0, (rgb & 0xFF) / 255.0);
            }
        };
    }
}
