package de.codemorra.sheeper.client.renderer;

import javax.annotation.Nullable;

import de.codemorra.sheeper.world.arena.LightningArenaVariant;
import de.codemorra.sheeper.world.arena.LightningArenaWeather;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.RandomSupport;

/** Gives every bolt in the lightning rainbow arena its own bright colour of the rainbow. */
final class RainbowLightning {
    /** Saturation of the wide glow and of the narrow core, which stays nearly white (test values). */
    private static final float GLOW_SATURATION = 0.85F;
    private static final float CORE_SATURATION = 0.3F;

    private RainbowLightning() {
    }

    /**
     * Returns a bolt's glow and core colour while the local player is in the lightning rainbow arena.
     *
     * @param bolt the bolt, whose identity fixes its hue for its whole flash
     * @return the glow's and the core's red, green and blue, or null for the lightning's own blue
     */
    @Nullable
    static float[][] colors(Entity bolt) {
        if (LightningArenaWeather.clientLayout() != LightningArenaVariant.RAINBOW) {
            return null;
        }
        long hash = RandomSupport.mixStafford13(bolt.getUUID().getLeastSignificantBits());
        float hue = (hash & 0xFFFF) / 65536.0F;
        return new float[][] { rgb(hue, GLOW_SATURATION), rgb(hue, CORE_SATURATION) };
    }

    private static float[] rgb(float hue, float saturation) {
        int rgb = Mth.hsvToRgb(hue, saturation, 1);
        return new float[] { (rgb >> 16 & 0xFF) / 255.0F, (rgb >> 8 & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F };
    }
}
