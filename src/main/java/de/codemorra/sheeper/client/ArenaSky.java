package de.codemorra.sheeper.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import de.codemorra.sheeper.util.ResourceLocations;
import de.codemorra.sheeper.world.arena.ArenaConfinement;
import de.codemorra.sheeper.world.arena.LightningArenaVariant;
import de.codemorra.sheeper.world.arena.LightningArenaWeather;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;

/**
 * What is drawn into the arena dimension's empty sky: the rainbow layouts' dome and sheep sun, drawn by
 * {@link ArenaRainbow}, and the sun of the lightning arenas: on the island the vanilla sun disc in a soft halo, in the
 * forest and the desert only a diffuse glow, as through a cloud or haze cover. These suns stand still away from the
 * zenith and fade as clouds or a sandstorm cover the sky; the void has none.
 */
final class ArenaSky {
    private static final ResourceLocation SUN = ResourceLocations.create("minecraft", "textures/environment/sun.png");
    /** Vanilla draws its sky at this distance and its sun this large. */
    private static final float DISTANCE = 100;
    private static final float SUN_SIZE = 30;
    private static final int GLOW_SEGMENTS = 48;

    /**
     * Where the sun stands, in degrees from the zenith and around the vertical, whether its disc shows, and its glow:
     * radius at the sky's distance and colour with its alpha at the centre.
     */
    private record Sun(float zenith, float azimuth, boolean disc, float glowRadius, float red, float green, float blue,
            float alpha) {
    }

    // Test values throughout.
    private static final Sun ISLAND = new Sun(40, 210, true, 60, 1.0F, 0.97F, 0.88F, 0.25F);
    private static final Sun FOREST = new Sun(30, 210, false, 90, 1.0F, 0.98F, 0.92F, 0.3F);
    private static final Sun DESERT = new Sun(30, 210, false, 90, 1.0F, 0.94F, 0.82F, 0.35F);

    private ArenaSky() {
    }

    static void render(ClientLevel level, PoseStack poseStack, Camera camera, float partialTick) {
        LightningArenaVariant layout = ArenaConfinement.clientBoundary() == null ? null
                : LightningArenaWeather.clientLayout();
        if (camera.getFluidInCamera() != FogType.NONE) {
            return;
        }
        float rainbow = ArenaDimensionEffects.rainbow();
        if (rainbow > 0.01F) {
            float share = rainbow;
            double light = ArenaDimensionEffects.fogLight();
            if (layout == LightningArenaVariant.RAINBOW) {
                // The lightning rainbow's sky stays behind its clouds, which alone darken it by covering it.
                light = ArenaDimensionEffects.skyLight();
            } else if (layout != null) {
                // Clouds and sandstorms cover it as they cover the sun.
                share *= LightningArenaWeatherVisuals.clearSky(level);
            }
            ArenaRainbow.renderSky(level, poseStack, share, (float) Math.min(1, light), partialTick);
        }
        if (layout == null) {
            return;
        }
        Sun sun = switch (layout) {
            case ISLAND -> ISLAND;
            case FOREST -> FOREST;
            case DESERT -> DESERT;
            // The rainbow's sheep sun stands in the rainbow sky instead.
            case VOID, RAINBOW -> null;
        };
        float clear = LightningArenaWeatherVisuals.clearSky(level);
        if (sun == null || clear <= 0.01F) {
            return;
        }
        poseStack.pushPose();
        poseStack.mulPose(Vector3f.YP.rotationDegrees(sun.azimuth()));
        poseStack.mulPose(Vector3f.XP.rotationDegrees(sun.zenith()));
        Matrix4f pose = poseStack.last().pose();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        // Added onto the sky, as vanilla adds its sun.
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        drawGlow(buffer, pose, sun, clear);
        if (sun.disc()) {
            RenderSystem.enableTexture();
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0, SUN);
            RenderSystem.setShaderColor(1, 1, 1, clear);
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            buffer.vertex(pose, -SUN_SIZE, DISTANCE, -SUN_SIZE).uv(0, 0).endVertex();
            buffer.vertex(pose, SUN_SIZE, DISTANCE, -SUN_SIZE).uv(1, 0).endVertex();
            buffer.vertex(pose, SUN_SIZE, DISTANCE, SUN_SIZE).uv(1, 1).endVertex();
            buffer.vertex(pose, -SUN_SIZE, DISTANCE, SUN_SIZE).uv(0, 1).endVertex();
            BufferUploader.drawWithShader(buffer.end());
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
        RenderSystem.enableTexture();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        poseStack.popPose();
    }

    /** A disc around the sun, brightest at its centre and fading out linearly to its rim. */
    private static void drawGlow(BufferBuilder buffer, Matrix4f pose, Sun sun, float clear) {
        RenderSystem.disableTexture();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        buffer.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
        buffer.vertex(pose, 0, DISTANCE, 0).color(sun.red(), sun.green(), sun.blue(), sun.alpha() * clear)
                .endVertex();
        for (int i = 0; i <= GLOW_SEGMENTS; i++) {
            float angle = i * Mth.TWO_PI / GLOW_SEGMENTS;
            buffer.vertex(pose, Mth.cos(angle) * sun.glowRadius(), DISTANCE, Mth.sin(angle) * sun.glowRadius())
                    .color(sun.red(), sun.green(), sun.blue(), 0).endVertex();
        }
        BufferUploader.drawWithShader(buffer.end());
    }
}
