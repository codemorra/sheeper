package de.codemorra.sheeper.client;

import java.util.function.Supplier;

import javax.annotation.Nullable;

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
import de.codemorra.sheeper.world.arena.ArenaBiomes;
import de.codemorra.sheeper.world.arena.ArenaBoundary;
import de.codemorra.sheeper.world.arena.ArenaConfinement;
import de.codemorra.sheeper.world.arena.LightningArenaVariant;
import de.codemorra.sheeper.world.arena.LightningArenaWeather;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.material.FogType;

/**
 * What is drawn into the arena dimension's empty sky: the rainbow layouts' dome and sheep sun, drawn by
 * {@link ArenaRainbow}, and the sun of the lightning arenas: on the island the vanilla sun disc in a soft halo, in the
 * forest and the desert only a diffuse glow, as through a cloud or haze cover. These suns stand still away from the
 * zenith and fade as clouds or a sandstorm cover the sky; the void has none. Under every open sky but the rainbow
 * layouts' a dome runs from the fog's colour at the horizon to a deeper colour overhead, so the sky is not one flat
 * colour.
 */
final class ArenaSky {
    private static final ResourceLocation SUN = ResourceLocations.create("minecraft", "textures/environment/sun.png");
    /** Vanilla draws its sky at this distance and its sun this large. */
    private static final float DISTANCE = 100;
    private static final float SUN_SIZE = 30;
    private static final int GLOW_SEGMENTS = 48;
    /**
     * The dome's colour overhead as a share of the fog's colour per channel, reached along a curve over the elevation
     * (test values): deeper blue over the island, a darker sand over the desert.
     */
    private static final float[] ISLAND_ZENITH = { 0.55F, 0.7F, 0.95F };
    private static final float[] DESERT_ZENITH = { 0.8F, 0.76F, 0.7F };
    /** Over the forest a clearer blue than its grey haze, over the reef a deeper sea blue (test values). */
    private static final float[] FOREST_ZENITH = { 0.62F, 0.74F, 0.95F };
    private static final float[] REEF_ZENITH = { 0.6F, 0.8F, 0.95F };
    /**
     * Over the lava sea the sky glows: at the horizon the fog's colour turned this far towards the lava's glow,
     * overhead this far and brightened by the factor (test values).
     */
    private static final float[] LAVA_GLOW = { 0.78F, 0.33F, 0.1F };
    private static final float LAVA_HORIZON_GLOW = 0.6F;
    private static final float LAVA_ZENITH_GLOW = 0.3F;
    private static final float LAVA_ZENITH_BRIGHTNESS = 1.25F;
    /** Over the lava mountains the same glow, but fainter (test values). */
    private static final float MOUNTAINS_HORIZON_GLOW = 0.3F;
    private static final float MOUNTAINS_ZENITH_GLOW = 0.15F;
    private static final float MOUNTAINS_ZENITH_BRIGHTNESS = 1.15F;
    private static final float ZENITH_CURVE = 0.6F;
    /**
     * Over the lava mountains and sea the dome covers a shader pack's sky with this opacity; the pack's own clouds go
     * under, the vanilla clouds stay in front (test value).
     */
    private static final float PACK_OPACITY = 0.6F;
    /** Over the desert the bright band above the horizon stays narrower (test value). */
    private static final float DESERT_ZENITH_CURVE = 0.4F;
    /** The dome reaches this far below the horizon in degrees, where the edge's fog covers its rim. */
    private static final float DOME_BELOW = 20;
    private static final int DOME_SEGMENTS = 32;
    private static final int DOME_RINGS = 8;

    /** The time of day of every rainbow layout, whose sheep stands where vanilla's sun stands then (about 15:25). */
    static final long RAINBOW_TIME = 9412;

    /**
     * A sun: the time of day at which it stands where vanilla's sun stands then, on its path from east to west, and
     * which shader packs are given for their light and shadows (D186); whether its disc shows; and its glow: radius
     * at the sky's distance and colour with its alpha at the centre.
     */
    private record Sun(long time, boolean disc, float glowRadius, float red, float green, float blue, float alpha) {
    }

    // Test values throughout. A clear, slightly cool morning sun at 9:00, in the east.
    private static final Sun ISLAND = new Sun(3000, true, 60, 1.0F, 0.98F, 0.92F, 0.25F);
    /** At 14:00, high in the west and slightly warm. */
    private static final Sun FOREST = new Sun(8000, true, 90, 1.0F, 0.97F, 0.9F, 0.3F);
    /** At about 15:25, golden. */
    private static final Sun DESERT = new Sun(RAINBOW_TIME, true, 90, 1.0F, 0.94F, 0.82F, 0.35F);
    /** The reef's time of day, 16:00, whose sun also slants its light shafts. */
    static final long REEF_TIME = 10000;
    /** At 16:00, lower and warmer, seen through the reef's roof. */
    private static final Sun REEF = new Sun(REEF_TIME, true, 60, 1.0F, 0.9F, 0.74F, 0.3F);

    private ArenaSky() {
    }

    static void render(ClientLevel level, PoseStack poseStack, Camera camera, float partialTick) {
        LightningArenaVariant layout = layout();
        if (camera.getFluidInCamera() != FogType.NONE) {
            return;
        }
        Dome dome = dome(layout);
        if (dome != null) {
            drawDome(poseStack.last().pose(), dome, 1, GameRenderer::getPositionColorShader);
        }
        if (ArenaDimensionEffects.rainbow() > 0.01F && !ArenaRainbow.drawnOverPack()) {
            renderRainbow(level, poseStack, layout, partialTick, 0);
        }
        Sun sun = sun(level, layout);
        float clear = LightningArenaWeatherVisuals.clearSky(level);
        if (sun == null || clear <= 0.01F) {
            return;
        }
        poseStack.pushPose();
        turnToSun(poseStack, sun.time());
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

    /**
     * Turns the pose to where vanilla's sun stands at a time of day, as vanilla turns its sky: what is drawn straight up
     * from there stands at the sun.
     */
    static void turnToSun(PoseStack poseStack, long time) {
        poseStack.mulPose(Vector3f.YP.rotationDegrees(-90));
        poseStack.mulPose(Vector3f.XP.rotationDegrees((float) sunAngle(time)));
    }

    /**
     * Returns how far vanilla's sun has turned from the zenith at a time of day, in degrees: from 0 at noon towards the
     * west in the afternoon, and towards 360 in the morning, as vanilla's DimensionType.timeOfDay gives it.
     */
    static double sunAngle(long time) {
        double day = Mth.frac(time / 24000.0D - 0.25D);
        double eased = 0.5D - Math.cos(day * Math.PI) / 2.0D;
        return (day * 2.0D + eased) / 3.0D * 360;
    }

    /**
     * Returns the time of day of the sky at the camera, which a shader pack is given: the rainbow layouts' or the
     * sun's, or -1 where no sun shines.
     */
    static long sunTime(ClientLevel level) {
        LightningArenaVariant layout = layout();
        if (layout == LightningArenaVariant.RAINBOW || layout == null && ArenaBiomes.isRainbow(
                level.getBiome(Minecraft.getInstance().gameRenderer.getMainCamera().getBlockPosition()))) {
            return RAINBOW_TIME;
        }
        Sun sun = sun(level, layout);
        return sun == null ? -1 : sun.time();
    }

    /** Returns the sun over the camera's arena, or null where none shines or the rainbow's sheep stands instead. */
    @Nullable
    private static Sun sun(ClientLevel level, @Nullable LightningArenaVariant layout) {
        if (layout == null) {
            return dome(null) != null && level.getBiome(Minecraft.getInstance().gameRenderer.getMainCamera()
                    .getBlockPosition()).is(ArenaBiomes.WATER) ? REEF : null;
        }
        return switch (layout) {
            case ISLAND -> ISLAND;
            case FOREST -> FOREST;
            case DESERT -> DESERT;
            case VOID, RAINBOW -> null;
        };
    }

    @Nullable
    private static LightningArenaVariant layout() {
        return ArenaConfinement.clientBoundary() == null ? null : LightningArenaWeather.clientLayout();
    }

    /**
     * Draws the rainbow sky, in the vanilla sky or, with a scene depth, over a shader pack's finished image.
     *
     * @param overPackDepth the shader pack's scene depth texture, or 0 to draw into the vanilla sky
     */
    private static void renderRainbow(ClientLevel level, PoseStack poseStack, @Nullable LightningArenaVariant layout,
            float partialTick, int overPackDepth) {
        float share = ArenaDimensionEffects.rainbow();
        double light = ArenaDimensionEffects.fogLight();
        if (layout == LightningArenaVariant.RAINBOW) {
            // The lightning rainbow's sky stays behind its clouds, which alone darken it by covering it.
            light = ArenaDimensionEffects.skyLight();
        } else if (layout != null) {
            // Clouds and sandstorms cover it as they cover the sun.
            share *= LightningArenaWeatherVisuals.clearSky(level);
        }
        float clampedLight = (float) Math.min(1, light);
        if (overPackDepth == 0) {
            ArenaRainbow.renderSky(level, poseStack, share, clampedLight, partialTick);
        } else {
            ArenaRainbow.renderSkyOverPack(level, poseStack, share, clampedLight, partialTick, overPackDepth);
        }
    }

    /** Returns whether the rainbow sky is due over a shader pack's finished image in this frame. */
    private static boolean rainbowOverPack() {
        return ArenaRainbow.drawnOverPack() && ArenaDimensionEffects.rainbow() > 0.01F;
    }

    /**
     * Returns whether the lava mountains' or sea's dome covers a shader pack's sky in this frame. The pack builds its
     * sky for a blue overworld and turns the lava's colours grey and brown, so the dome is laid over its finished image;
     * the pack's clouds leave no depth to tell them from the sky and go under with it.
     */
    private static boolean lavaDomeOverPack() {
        return ArenaRainbow.drawnOverPack() && lavaSky();
    }

    /** Returns whether the camera is under the lava mountains' or sea's open sky, which shows no clouds. */
    static boolean lavaSky() {
        ClientLevel level = Minecraft.getInstance().level;
        return level != null && layout() == null && dome(null) != null && !ArenaBiomes.isWater(
                level.getBiome(Minecraft.getInstance().gameRenderer.getMainCamera().getBlockPosition()));
    }

    /**
     * Returns how far a lightning layout's dome covers a shader pack's sky in this frame, from 0 to 1: as far as the
     * cloud cover has gathered, so the pack's sky, sun and depthless clouds fade into the darkened dome; 0 where the
     * layout has no dome.
     */
    private static float weatherDomeOverPack() {
        ClientLevel level = Minecraft.getInstance().level;
        LightningArenaVariant layout = layout();
        if (!ArenaRainbow.drawnOverPack() || level == null || layout == null || dome(layout) == null) {
            return 0;
        }
        return LightningArenaWeatherVisuals.cloudCover(level);
    }

    /** Returns whether anything of the arena's sky is due over a shader pack's finished image in this frame. */
    static boolean overPack() {
        return rainbowOverPack() || lavaDomeOverPack() || weatherDomeOverPack() > 0.01F;
    }

    /**
     * Draws what is due of the arena's sky over a shader pack's finished image, where its scene depth shows nothing
     * but sky, with the world's camera of that frame: the rainbow sky, the lava's dome, or a lightning layout's dome as
     * far as its cloud cover has gathered.
     *
     * @param view the camera's rotation, as the sky is drawn with it
     * @param projection the world's projection
     * @param sceneDepth the shader pack's scene depth texture
     */
    static void renderOverPack(ClientLevel level, Camera camera, Matrix4f view, Matrix4f projection,
            int sceneDepth, float partialTick) {
        if (!overPack() || camera.getFluidInCamera() != FogType.NONE) {
            return;
        }
        Matrix4f previousProjection = RenderSystem.getProjectionMatrix();
        PoseStack modelView = RenderSystem.getModelViewStack();
        modelView.pushPose();
        modelView.setIdentity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(projection);
        RenderSystem.disableDepthTest();
        try {
            PoseStack poseStack = new PoseStack();
            poseStack.last().pose().multiply(view);
            LightningArenaVariant layout = layout();
            if (rainbowOverPack()) {
                renderRainbow(level, poseStack, layout, partialTick, sceneDepth);
            } else {
                drawDome(poseStack.last().pose(), dome(layout),
                        layout == null ? PACK_OPACITY : weatherDomeOverPack(),
                        () -> ArenaRainbow.skyOnlyColorShader(sceneDepth));
            }
        } finally {
            RenderSystem.setProjectionMatrix(previousProjection);
            modelView.popPose();
            RenderSystem.applyModelViewMatrix();
        }
    }

    /**
     * The sky dome's colours at the horizon and overhead, and the curve's exponent over the elevation: the smaller, the
     * sooner the sky darkens above the horizon.
     */
    record Dome(float[] horizon, float[] zenith, float curve) {
    }

    /**
     * Returns the sky dome of the arena the player is in, or null where none is drawn: under a closed or dark sky and
     * in the rainbow layouts. Where the arena has a fog edge, its horizon is also the colour of the edge's fog above the
     * ground's own colours, so the fog runs out into the dome without a band.
     *
     * @param layout the lightning arena's layout, or null in other arenas
     */
    static Dome dome(LightningArenaVariant layout) {
        ClientLevel level = Minecraft.getInstance().level;
        ArenaBoundary boundary = ArenaConfinement.clientBoundary();
        if (level == null || !ArenaDimensionEffects.hasOpenSky(level)) {
            return null;
        }
        float[] fog = ArenaDimensionEffects.fogColor();
        if (layout == null) {
            Holder<Biome> biome = level
                    .getBiome(Minecraft.getInstance().gameRenderer.getMainCamera().getBlockPosition());
            if (ArenaBiomes.isRainbow(biome)) {
                return null;
            }
            if (ArenaBiomes.isWater(biome)) {
                return shaded(fog, REEF_ZENITH, ZENITH_CURVE);
            }
            return boundary.edge() != null ? glowing(fog, LAVA_HORIZON_GLOW, LAVA_ZENITH_GLOW, LAVA_ZENITH_BRIGHTNESS)
                    : glowing(fog, MOUNTAINS_HORIZON_GLOW, MOUNTAINS_ZENITH_GLOW, MOUNTAINS_ZENITH_BRIGHTNESS);
        }
        return switch (layout) {
            case ISLAND -> shaded(fog, ISLAND_ZENITH, ZENITH_CURVE);
            case DESERT -> shaded(fog, DESERT_ZENITH, DESERT_ZENITH_CURVE);
            case FOREST -> shaded(fog, FOREST_ZENITH, ZENITH_CURVE);
            default -> null;
        };
    }

    /** A dome from the fog's colour at the horizon to a share of it per channel overhead. */
    private static Dome shaded(float[] fog, float[] zenithShare, float curve) {
        return new Dome(fog.clone(),
                new float[] { fog[0] * zenithShare[0], fog[1] * zenithShare[1], fog[2] * zenithShare[2] }, curve);
    }

    /** A dome over lava: the fog's colour turned towards the lava's glow, overhead less but brightened. */
    private static Dome glowing(float[] fog, float horizonGlow, float zenithGlow, float zenithBrightness) {
        float[] zenith = mix(fog, LAVA_GLOW, zenithGlow);
        for (int i = 0; i < 3; i++) {
            zenith[i] = Math.min(1, zenith[i] * zenithBrightness);
        }
        return new Dome(mix(fog, LAVA_GLOW, horizonGlow), zenith, ZENITH_CURVE);
    }

    private static float[] mix(float[] from, float[] to, float share) {
        return new float[] { Mth.lerp(share, from[0], to[0]), Mth.lerp(share, from[1], to[1]),
                Mth.lerp(share, from[2], to[2]) };
    }

    /**
     * Draws the dome from below the horizon up to the zenith, opaque or laid over what lies beneath with the given
     * opacity.
     *
     * @param shader the colour shader to draw with
     */
    private static void drawDome(Matrix4f pose, Dome dome, float opacity, Supplier<ShaderInstance> shader) {
        RenderSystem.depthMask(false);
        if (opacity < 1) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
        } else {
            RenderSystem.disableBlend();
        }
        RenderSystem.disableTexture();
        // Seen from inside, whichever way its strip winds.
        RenderSystem.disableCull();
        RenderSystem.setShader(shader);
        // Its own colours only, whatever colour earlier sky or fog drawing left set.
        RenderSystem.setShaderColor(1, 1, 1, 1);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (int ring = 0; ring < DOME_RINGS; ring++) {
            float low = elevation(ring);
            float high = elevation(ring + 1);
            for (int i = 0; i <= DOME_SEGMENTS; i++) {
                float angle = i * Mth.TWO_PI / DOME_SEGMENTS;
                // Degenerate joins keep one strip across the rings.
                if (ring > 0 && i == 0) {
                    domeVertex(buffer, pose, low, angle, dome, opacity);
                }
                domeVertex(buffer, pose, low, angle, dome, opacity);
                domeVertex(buffer, pose, high, angle, dome, opacity);
                if (ring < DOME_RINGS - 1 && i == DOME_SEGMENTS) {
                    domeVertex(buffer, pose, high, angle, dome, opacity);
                }
            }
        }
        BufferUploader.drawWithShader(buffer.end());
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.enableTexture();
        RenderSystem.depthMask(true);
    }

    /** Returns a ring's elevation in radians: the lowest below the horizon, the others spread up to the zenith. */
    private static float elevation(int ring) {
        if (ring == 0) {
            return -DOME_BELOW * Mth.DEG_TO_RAD;
        }
        return (ring - 1) / (float) (DOME_RINGS - 1) * Mth.HALF_PI;
    }

    private static void domeVertex(BufferBuilder buffer, Matrix4f pose, float elevation, float angle, Dome dome,
            float opacity) {
        float up = (float) Math.pow(Math.max(0, Mth.sin(elevation)), dome.curve());
        float horizontal = Mth.cos(elevation) * DISTANCE;
        buffer.vertex(pose, Mth.cos(angle) * horizontal, Mth.sin(elevation) * DISTANCE, Mth.sin(angle) * horizontal)
                .color(Mth.lerp(up, dome.horizon()[0], dome.zenith()[0]),
                        Mth.lerp(up, dome.horizon()[1], dome.zenith()[1]),
                        Mth.lerp(up, dome.horizon()[2], dome.zenith()[2]), opacity)
                .endVertex();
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
