package de.codemorra.sheeper.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Matrix4f;
import de.codemorra.sheeper.config.SheeperClientConfig;
import de.codemorra.sheeper.world.arena.ArenaAtmosphere;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The rainbow layouts' sky and haze, alike for every element: a dome of rainbow colours that spiral up from the
 * horizon to a pale zenith, fading out towards the horizon so the haze carries the distance, and a haze whose pastel
 * colour runs through the rainbow. Both turn slowly unless {@link SheeperClientConfig#RAINBOW_ANIMATED} stops them.
 */
final class ArenaRainbow {
    // Test values throughout.
    /** Seconds the haze takes to run through the rainbow once, and the dome to turn once. */
    private static final double HAZE_CYCLE_SECONDS = 60;
    private static final double DOME_TURN_SECONDS = 120;
    /** The haze's colour while the animation is off: a soft violet. */
    private static final float STATIC_HUE = 0.8F;
    private static final float HAZE_SATURATION = 0.35F;
    private static final float DOME_SATURATION = 0.6F;
    /** How far the colours turn around the rainbow from the horizon to the zenith, which spirals them upwards. */
    private static final float HUE_RISE = 0.5F;
    /** The dome's strongest alpha, reached this many degrees above the horizon, and its rings and segments. */
    private static final float DOME_ALPHA = 0.55F;
    private static final float FADE_IN_DEGREES = 25;
    private static final int RINGS = 12;
    private static final int SEGMENTS = 48;
    /** Vanilla draws its sky at this distance. */
    private static final float DISTANCE = 100;

    private ArenaRainbow() {
    }

    /** Returns an atmosphere with its haze in the rainbow's current colour. */
    static ArenaAtmosphere animated(ArenaAtmosphere atmosphere, ClientLevel level) {
        float hue = SheeperClientConfig.RAINBOW_ANIMATED.get()
                ? (float) (level.getGameTime() / (HAZE_CYCLE_SECONDS * 20) % 1)
                : STATIC_HUE;
        int rgb = Mth.hsvToRgb(hue, HAZE_SATURATION, 1);
        Vec3 tint = new Vec3((rgb >> 16 & 0xFF) / 255.0, (rgb >> 8 & 0xFF) / 255.0, (rgb & 0xFF) / 255.0);
        return new ArenaAtmosphere(tint, atmosphere.lightTint(), atmosphere.fogDensity(), atmosphere.fogLight(),
                atmosphere.ambientLight());
    }

    /**
     * Draws the rainbow dome over the haze's colour.
     *
     * @param share how far the camera's atmosphere has blended into a rainbow layout's, 0 to 1
     * @param light the factor on the dome's colours, at most 1, as the haze's own light
     * @param partialTick the share of the current tick passed, for a smooth turn
     */
    static void renderSky(ClientLevel level, PoseStack poseStack, float share, float light, float partialTick) {
        float turn = SheeperClientConfig.RAINBOW_ANIMATED.get()
                ? (float) ((level.getGameTime() + partialTick) / (DOME_TURN_SECONDS * 20) % 1)
                : 0;
        Matrix4f pose = poseStack.last().pose();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableTexture();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int ring = 0; ring < RINGS; ring++) {
            for (int segment = 0; segment < SEGMENTS; segment++) {
                vertex(buffer, pose, ring, segment, turn, share, light);
                vertex(buffer, pose, ring + 1, segment, turn, share, light);
                vertex(buffer, pose, ring + 1, segment + 1, turn, share, light);
                vertex(buffer, pose, ring, segment + 1, turn, share, light);
            }
        }
        BufferUploader.drawWithShader(buffer.end());
        RenderSystem.enableTexture();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
    }

    private static void vertex(BufferBuilder buffer, Matrix4f pose, int ring, int segment, float turn, float share,
            float light) {
        float rise = (float) ring / RINGS;
        float elevation = rise * Mth.HALF_PI;
        float around = (float) segment / SEGMENTS;
        float azimuth = around * Mth.TWO_PI;
        float hue = around + HUE_RISE * rise + turn;
        // Paler towards the zenith, where all colours meet.
        int rgb = Mth.hsvToRgb(hue - (float) Math.floor(hue), DOME_SATURATION * (1 - rise * rise), 1);
        float alpha = DOME_ALPHA * share * Math.min(1, elevation * Mth.RAD_TO_DEG / FADE_IN_DEGREES);
        float horizontal = Mth.cos(elevation) * DISTANCE;
        buffer.vertex(pose, Mth.sin(azimuth) * horizontal, Mth.sin(elevation) * DISTANCE,
                Mth.cos(azimuth) * horizontal)
                .color((rgb >> 16 & 0xFF) / 255.0F * light, (rgb >> 8 & 0xFF) / 255.0F * light,
                        (rgb & 0xFF) / 255.0F * light, alpha)
                .endVertex();
    }
}
