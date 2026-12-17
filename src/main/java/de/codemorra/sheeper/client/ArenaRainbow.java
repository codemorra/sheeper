package de.codemorra.sheeper.client;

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
import de.codemorra.sheeper.config.SheeperClientConfig;
import de.codemorra.sheeper.util.ResourceLocations;
import de.codemorra.sheeper.world.arena.ArenaAtmosphere;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;

/**
 * The rainbow layouts' sky and haze, alike for every element: a dome of liquid colour streaks that keep reshaping, as
 * swirled paint, fading out towards the horizon so the haze carries the distance; a glowing sheep's head as the sun,
 * its wool changing colour like a jeb_ sheep's; and a haze whose pastel colour runs through the rainbow. All of it moves unless
 * {@link SheeperClientConfig#RAINBOW_ANIMATED} stops it.
 */
final class ArenaRainbow {
    // Test values throughout.
    /** Seconds the haze takes to run through the rainbow once. */
    private static final double HAZE_CYCLE_SECONDS = 60;
    /** The haze's colour while the animation is off: a soft violet. */
    private static final float STATIC_HUE = 0.8F;
    private static final float HAZE_SATURATION = 0.35F;
    /**
     * The water fog of the water arena's rainbow layout: seconds per run through the rainbow, its saturation, stronger
     * than the haze's, and its colour while the animation is off, the biome's blue.
     */
    private static final double WATER_FOG_CYCLE_SECONDS = 40;
    private static final float WATER_FOG_SATURATION = 0.55F;
    private static final float STATIC_WATER_FOG_HUE = 0.62F;
    /** The streaks' colours, in the rainbow's order, and their saturation. */
    private static final float[] HUES = { 0.0F, 0.07F, 0.15F, 0.3F, 0.5F, 0.6F, 0.72F, 0.8F, 0.9F };
    private static final float DOME_SATURATION = 0.7F;
    /**
     * The colour noise: lattice cells per sky radius, how far the warp displaces it, how fast both flow in cells per
     * second, and how many colours one noise unit spans.
     */
    private static final float NOISE_SCALE = 2.2F;
    private static final float WARP = 1.6F;
    private static final float FLOW = 0.05F;
    private static final float COLOR_SPREAD = 2.5F;
    /** Half the share of each colour band over which it blends into the next one: small for crisp edges. */
    private static final float EDGE = 0.12F;
    /** The dome's strongest alpha, reached this many degrees above the horizon, and its rings and segments. */
    private static final float DOME_ALPHA = 0.8F;
    private static final float FADE_IN_DEGREES = 20;
    private static final int RINGS = 48;
    private static final int SEGMENTS = 96;
    /** Vanilla draws its sky at this distance. */
    private static final float DISTANCE = 100;
    /** The dome's corners and their colours, kept between frames; only the render thread draws the sky. */
    private static final float[][] DOME_X = new float[RINGS + 1][SEGMENTS + 1];
    private static final float[][] DOME_Y = new float[RINGS + 1][SEGMENTS + 1];
    private static final float[][] DOME_Z = new float[RINGS + 1][SEGMENTS + 1];
    private static final int[][] DOME_COLOR = new int[RINGS + 1][SEGMENTS + 1];
    private static final float[] DOME_ALPHA_BY_RING = new float[RINGS + 1];

    /** The sun, a sheep's head: where it stands in degrees, the face's half size and the wool's around it. */
    private static final ResourceLocation SHEEP = ResourceLocations.create("minecraft",
            "textures/entity/sheep/sheep.png");
    private static final ResourceLocation FUR = ResourceLocations.create("minecraft",
            "textures/entity/sheep/sheep_fur.png");
    private static final float SUN_ZENITH = 35;
    private static final float SUN_AZIMUTH = 210;
    private static final float FACE_SIZE = 12.6F;
    private static final float WOOL_SIZE = 18.9F;
    /** The sun's glow: its radius at the sky's distance and its warm white colour with its alpha at the centre. */
    private static final float GLOW_RADIUS = 50;
    private static final float GLOW_ALPHA = 0.5F;
    private static final int GLOW_SEGMENTS = 48;
    /** Ticks per wool colour, as a jeb_ sheep changes them. */
    private static final int TICKS_PER_COLOR = 25;
    /** Vanilla's sky shaders, drawing only where a shader pack's scene depth shows sky; null until loaded. */
    @Nullable
    private static ShaderInstance overPackColorShader;
    @Nullable
    private static ShaderInstance overPackTexShader;
    /** The scene depth while the sky is drawn over a shader pack's image, 0 while it is drawn into the vanilla sky. */
    private static int overPackDepth;

    private ArenaRainbow() {
    }

    static void setOverPackColorShader(ShaderInstance shader) {
        overPackColorShader = shader;
    }

    static void setOverPackTexShader(ShaderInstance shader) {
        overPackTexShader = shader;
    }

    /**
     * Returns whether the rainbow sky is drawn over a shader pack's finished image instead of into the vanilla sky: a
     * pack draws its own sky over the vanilla sky's colours and gives a textured sun, as the sheep's head, a glow of its
     * own.
     */
    static boolean drawnOverPack() {
        return ShaderPacks.inUse() && overPackColorShader != null && overPackTexShader != null;
    }

    /**
     * Draws the sky as {@link #renderSky}, but over a shader pack's finished image and only where its scene depth shows
     * nothing but sky.
     *
     * @param sceneDepth the shader pack's scene depth texture
     */
    static void renderSkyOverPack(ClientLevel level, PoseStack poseStack, float share, float light, float partialTick,
            int sceneDepth) {
        overPackDepth = sceneDepth;
        try {
            drawBackdrop(poseStack.last().pose(), share);
            renderSky(level, poseStack, share, light, partialTick);
        } finally {
            overPackDepth = 0;
        }
    }

    /**
     * Covers the pack's sky with the haze's colour, which the vanilla sky is cleared to and the dome's translucent
     * colours lie on: a cube around the camera at the sky's distance.
     */
    private static void drawBackdrop(Matrix4f pose, float share) {
        float[] fog = ArenaDimensionEffects.fogColor();
        RenderSystem.disableTexture();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(ArenaRainbow::colorShader);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        float[][] corners = { { -1, -1 }, { 1, -1 }, { 1, 1 }, { -1, 1 } };
        for (int axis = 0; axis < 3; axis++) {
            for (int side = -1; side <= 1; side += 2) {
                for (float[] corner : corners) {
                    float[] position = new float[3];
                    position[axis] = side * DISTANCE;
                    position[(axis + 1) % 3] = corner[0] * DISTANCE;
                    position[(axis + 2) % 3] = corner[1] * DISTANCE;
                    buffer.vertex(pose, position[0], position[1], position[2]).color(fog[0], fog[1], fog[2], share)
                            .endVertex();
                }
            }
        }
        BufferUploader.drawWithShader(buffer.end());
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        RenderSystem.enableTexture();
    }

    /**
     * Returns the colour shader that draws only where a shader pack's scene depth shows sky; only while
     * {@link #drawnOverPack} holds.
     */
    static ShaderInstance skyOnlyColorShader(int sceneDepth) {
        overPackColorShader.setSampler("SceneDepth", sceneDepth);
        return overPackColorShader;
    }

    private static ShaderInstance colorShader() {
        return overPackShader(overPackColorShader, GameRenderer.getPositionColorShader());
    }

    private static ShaderInstance texShader() {
        return overPackShader(overPackTexShader, GameRenderer.getPositionTexShader());
    }

    private static ShaderInstance overPackShader(@Nullable ShaderInstance overPack, ShaderInstance vanilla) {
        if (overPackDepth == 0 || overPack == null) {
            return vanilla;
        }
        overPack.setSampler("SceneDepth", overPackDepth);
        return overPack;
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

    /** Returns the water fog's colour in the water arena's rainbow layout, as RGB at full brightness. */
    static int waterFog(ClientLevel level) {
        float hue = SheeperClientConfig.RAINBOW_ANIMATED.get()
                ? (float) (level.getGameTime() / (WATER_FOG_CYCLE_SECONDS * 20) % 1)
                : STATIC_WATER_FOG_HUE;
        return Mth.hsvToRgb(hue, WATER_FOG_SATURATION, 1);
    }

    /**
     * Draws the colour dome over the haze's colour, then the sheep sun.
     *
     * @param share how far the camera's atmosphere has blended into a rainbow layout's, times the clear sky's share
     * @param light the factor on the dome's colours, at most 1, as the haze's own light
     * @param partialTick the share of the current tick passed, for smooth motion
     */
    static void renderSky(ClientLevel level, PoseStack poseStack, float share, float light, float partialTick) {
        float ticks = SheeperClientConfig.RAINBOW_ANIMATED.get() ? (level.getGameTime() % 2_400_000L) + partialTick
                : 0;
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        drawDome(poseStack.last().pose(), ticks / 20 * FLOW, share, light);
        drawSheep(poseStack, ticks, share, light);
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
    }

    private static void drawDome(Matrix4f pose, float flow, float share, float light) {
        // Each corner once per frame; the quads share them.
        float[][] x = DOME_X;
        float[][] y = DOME_Y;
        float[][] z = DOME_Z;
        int[][] color = DOME_COLOR;
        float[] alpha = DOME_ALPHA_BY_RING;
        for (int ring = 0; ring <= RINGS; ring++) {
            float elevation = (float) ring / RINGS * Mth.HALF_PI;
            alpha[ring] = DOME_ALPHA * share * Math.min(1, elevation * Mth.RAD_TO_DEG / FADE_IN_DEGREES);
            for (int segment = 0; segment <= SEGMENTS; segment++) {
                float azimuth = (float) segment / SEGMENTS * Mth.TWO_PI;
                float dx = Mth.cos(elevation) * Mth.sin(azimuth);
                float dy = Mth.sin(elevation);
                float dz = Mth.cos(elevation) * Mth.cos(azimuth);
                x[ring][segment] = dx * DISTANCE;
                y[ring][segment] = dy * DISTANCE;
                z[ring][segment] = dz * DISTANCE;
                // The seam's last segment repeats the first, so the dome closes without a step in colour.
                color[ring][segment] = segment == SEGMENTS ? color[ring][0] : streak(dx, dy, dz, flow);
            }
        }
        RenderSystem.disableTexture();
        RenderSystem.setShader(ArenaRainbow::colorShader);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int ring = 0; ring < RINGS; ring++) {
            for (int segment = 0; segment < SEGMENTS; segment++) {
                for (int[] corner : new int[][] { { 0, 0 }, { 1, 0 }, { 1, 1 }, { 0, 1 } }) {
                    int r = ring + corner[0];
                    int s = segment + corner[1];
                    int rgb = color[r][s];
                    buffer.vertex(pose, x[r][s], y[r][s], z[r][s]).color((rgb >> 16 & 0xFF) / 255.0F * light,
                            (rgb >> 8 & 0xFF) / 255.0F * light, (rgb & 0xFF) / 255.0F * light, alpha[r]).endVertex();
                }
            }
        }
        BufferUploader.drawWithShader(buffer.end());
        RenderSystem.enableTexture();
    }

    /**
     * Returns the colour of the streaks in a direction: noise warped by noise, both drifting with the flow, so the
     * streaks swirl and reshape; its value picks a band of colours with short blends between them.
     */
    private static int streak(float dx, float dy, float dz, float flow) {
        float px = dx * NOISE_SCALE;
        float py = dy * NOISE_SCALE;
        float pz = dz * NOISE_SCALE;
        float wx = noise(px + flow, py, pz - flow, 11);
        float wy = noise(px, py - flow, pz + flow, 23);
        float wz = noise(px - flow, py + flow, pz, 37);
        float value = noise(px + WARP * wx, py + WARP * wy + flow, pz + WARP * wz, 53);
        float position = value * COLOR_SPREAD * HUES.length;
        int band = Mth.floor(position);
        float within = position - band;
        // Flat inside a band, a short blend at its edge.
        float blend = Mth.clamp((within - (1 - EDGE)) / EDGE, 0, 1);
        blend = blend * blend * (3 - 2 * blend);
        float from = HUES[Math.floorMod(band, HUES.length)];
        float to = HUES[Math.floorMod(band + 1, HUES.length)];
        int a = Mth.hsvToRgb(from, DOME_SATURATION, 1);
        int b = Mth.hsvToRgb(to, DOME_SATURATION, 1);
        return mix(a, b, blend);
    }

    private static int mix(int a, int b, float t) {
        int red = Math.round(Mth.lerp(t, a >> 16 & 0xFF, b >> 16 & 0xFF));
        int green = Math.round(Mth.lerp(t, a >> 8 & 0xFF, b >> 8 & 0xFF));
        int blue = Math.round(Mth.lerp(t, a & 0xFF, b & 0xFF));
        return red << 16 | green << 8 | blue;
    }

    /** Smooth three-dimensional value noise in [0, 1). */
    private static float noise(float x, float y, float z, int salt) {
        int x0 = Mth.floor(x);
        int y0 = Mth.floor(y);
        int z0 = Mth.floor(z);
        float fx = smooth(x - x0);
        float fy = smooth(y - y0);
        float fz = smooth(z - z0);
        float bottom = Mth.lerp(fz, Mth.lerp(fx, corner(x0, y0, z0, salt), corner(x0 + 1, y0, z0, salt)),
                Mth.lerp(fx, corner(x0, y0, z0 + 1, salt), corner(x0 + 1, y0, z0 + 1, salt)));
        float top = Mth.lerp(fz, Mth.lerp(fx, corner(x0, y0 + 1, z0, salt), corner(x0 + 1, y0 + 1, z0, salt)),
                Mth.lerp(fx, corner(x0, y0 + 1, z0 + 1, salt), corner(x0 + 1, y0 + 1, z0 + 1, salt)));
        return Mth.lerp(fy, bottom, top);
    }

    private static float corner(int x, int y, int z, int salt) {
        int hash = x * 0x27d4eb2d ^ y * 0x165667b1 ^ z * 0x61c88647 ^ salt * 0x5bd1e995;
        hash = (hash ^ hash >>> 15) * 0x2c1b3c6d;
        hash = (hash ^ hash >>> 12) * 0x297a2d39;
        return ((hash ^ hash >>> 15) >>> 8) / (float) (1 << 24);
    }

    private static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }

    /**
     * Draws the sun: a sheep's face, from the vanilla sheep's head, in a frame of its wool, whose colour changes like a
     * jeb_ sheep's.
     */
    private static void drawSheep(PoseStack poseStack, float ticks, float share, float light) {
        poseStack.pushPose();
        poseStack.mulPose(Vector3f.YP.rotationDegrees(SUN_AZIMUTH));
        poseStack.mulPose(Vector3f.XP.rotationDegrees(SUN_ZENITH));
        Matrix4f pose = poseStack.last().pose();
        drawGlow(pose, share * light);
        RenderSystem.setShader(ArenaRainbow::texShader);
        float[] wool = woolColor(ticks);
        RenderSystem.setShaderTexture(0, FUR);
        RenderSystem.setShaderColor(wool[0] * light, wool[1] * light, wool[2] * light, share);
        // The front of the fur on the head, then the face drawn over it.
        texturedQuad(pose, WOOL_SIZE, 6, 6, 12, 12);
        RenderSystem.setShaderTexture(0, SHEEP);
        RenderSystem.setShaderColor(light, light, light, share);
        texturedQuad(pose, FACE_SIZE, 8, 8, 14, 14);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        poseStack.popPose();
    }

    /** Draws the glow around the sun, added onto the sky as vanilla adds its sun, fading out to its rim. */
    private static void drawGlow(Matrix4f pose, float strength) {
        RenderSystem.disableTexture();
        RenderSystem.setShader(ArenaRainbow::colorShader);
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
        buffer.vertex(pose, 0, DISTANCE, 0).color(1.0F, 0.97F, 0.85F, GLOW_ALPHA * strength).endVertex();
        for (int i = 0; i <= GLOW_SEGMENTS; i++) {
            float angle = i * Mth.TWO_PI / GLOW_SEGMENTS;
            buffer.vertex(pose, Mth.cos(angle) * GLOW_RADIUS, DISTANCE, Mth.sin(angle) * GLOW_RADIUS)
                    .color(1.0F, 0.97F, 0.85F, 0).endVertex();
        }
        BufferUploader.drawWithShader(buffer.end());
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableTexture();
    }

    /** Draws a square facing down from the sky's distance with a region of a 64×32 texture, its top towards the zenith. */
    private static void texturedQuad(Matrix4f pose, float size, int u0, int v0, int u1, int v1) {
        float minU = u0 / 64.0F;
        float maxU = u1 / 64.0F;
        float minV = v0 / 32.0F;
        float maxV = v1 / 32.0F;
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.vertex(pose, -size, DISTANCE, -size).uv(maxU, minV).endVertex();
        buffer.vertex(pose, size, DISTANCE, -size).uv(minU, minV).endVertex();
        buffer.vertex(pose, size, DISTANCE, size).uv(minU, maxV).endVertex();
        buffer.vertex(pose, -size, DISTANCE, size).uv(maxU, maxV).endVertex();
        BufferUploader.drawWithShader(buffer.end());
    }

    /** Returns the wool's colour: blending from dye to dye as a jeb_ sheep's, white while the animation is off. */
    private static float[] woolColor(float ticks) {
        int step = Mth.floor(ticks / TICKS_PER_COLOR);
        float blend = ticks / TICKS_PER_COLOR - step;
        int colors = DyeColor.values().length;
        float[] from = Sheep.getColorArray(DyeColor.byId(Math.floorMod(step, colors)));
        float[] to = Sheep.getColorArray(DyeColor.byId(Math.floorMod(step + 1, colors)));
        return new float[] { Mth.lerp(blend, from[0], to[0]), Mth.lerp(blend, from[1], to[1]),
                Mth.lerp(blend, from[2], to[2]) };
    }
}
