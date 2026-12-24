package de.codemorra.sheeper.client;

import java.util.List;

import javax.annotation.Nullable;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector4f;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.config.SheeperClientConfig;
import de.codemorra.sheeper.world.arena.ArenaBiomes;
import de.codemorra.sheeper.world.arena.ArenaEdge;
import de.codemorra.sheeper.world.arena.ArenaLightShaft;
import de.codemorra.sheeper.world.arena.ArenaBoundary;
import de.codemorra.sheeper.world.arena.ArenaCave;
import de.codemorra.sheeper.world.arena.ArenaConfinement;
import de.codemorra.sheeper.world.arena.LightningArenaVariant;
import de.codemorra.sheeper.world.arena.LightningArenaWeather;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelLastEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Integrates fog along each visible ray's intersection with an arena or an arena barrier.
 * Scene depth keeps foreground terrain in front of the fog, including when
 * viewing the volume from outside or along its upper boundary.
 */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ArenaFogRenderer {
    /**
     * Fog per block of view distance inside a barrier: one block straight through hides about a fifth. Opacity stays
     * uncapped, because only exponential fog composes seamlessly across the separately drawn columns.
     */
    private static final float BARRIER_DENSITY = 0.22F;
    /** Density factor of a locked barrier's fog (test value). */
    private static final float LOCKED_DENSITY = 2.5F;
    /** How much further a locked barrier's colour moves away from grey (test value). */
    private static final float LOCKED_SATURATION = 1.6F;
    private static final double BARRIER_TIME_WRAP = 24000.0D * 20.0D;
    /**
     * Full fog per block beyond an arena's edge. The fog rises smoothly from nothing at the edge to this density
     * {@link ArenaEdge#FOG_RAMP} blocks further out, which on that way already hides about 99 % of the view; up to
     * {@link ArenaEdge#SEA_BEYOND_FOG}, where the terrain ends, it closes up completely.
     */
    private static final float EDGE_DENSITY = (float) (Math.log(100) / (ArenaEdge.FOG_RAMP / 2));
    /** The edge's fog starts to fade this far below the arena's ceiling: at the basin floor (test value). */
    private static final double EDGE_FADE_BELOW_CEILING = 24.0D;
    /** The edge's fog has faded out completely this high above the arena's ceiling (test value). */
    private static final double EDGE_FADE_ABOVE_CEILING = 40.0D;
    /**
     * The open lava sea's edge fog at the lava: a glowing orange, which turns upwards into the sky's colour over these
     * blocks, so the haze hides where the world ends (test values).
     */
    private static final float[] LAVA_GLOW_TINT = { 0.78F, 0.33F, 0.1F };
    private static final double LAVA_TINT_RAMP = 30.0D;
    /** The lava sea's haze under the cave layout's rock ceiling, darker like the cave (test value). */
    private static final float[] ROOFED_EDGE_TINT = { 0.24F, 0.085F, 0.055F };
    /** Pitch black darkness around a plateau above the void: beyond its edge, above and below. */
    private static final float[] VOID_EDGE_TINT = { 0.0F, 0.0F, 0.0F };
    /** The void's fog closes in overhead from this far above the arena's ceiling. */
    private static final double VOID_FOG_ABOVE_CEILING = 8.0D;
    /** The water rainbow's fog over a shader pack is this opaque at the sight's end, as vanilla's fog nearly is. */
    private static final double RAINBOW_WATER_OPACITY = 0.95D;
    /**
     * The water void's ring closes up completely over its warning part's last blocks, so the drowning part beyond lies
     * in pitch black (test value).
     */
    private static final double RING_CLOSE = 2.0D;
    /** Keeps the void's fog at full strength at every height beyond the edge. */
    private static final double UNFADED = 100000.0D;
    private static final double NOISE_WRAP = 4096.0D;
    /** Full fog per block in the forest's ground mist (test value). */
    private static final float MIST_DENSITY = 0.028F;
    /** The forest's ground mist is full up to this far above the basin floor's height (test value). */
    private static final double MIST_TOP_ABOVE_FLOOR = 1.0D;
    /**
     * Above its full height, the ground mist thins out over these blocks to this share, which it keeps over the
     * valley's highest level, a head's height above its ground (test values).
     */
    private static final double MIST_RAMP = 6.0D;
    private static final float MIST_TOP_SHARE = 0.3F;
    /** From there it fades out to nothing over these blocks, among the trees (test value). */
    private static final double MIST_TOP_FADE = 6.0D;
    /** Full haze per block in the lava mountains' and island's heat haze over the floor (test value). */
    private static final float HEAT_DENSITY = 0.02F;
    /**
     * The heat haze is full up to this far above the basin floor's height, then thins out over the ramp's blocks to
     * the share, and fades out to nothing over the fade's blocks (test values).
     */
    private static final double HEAT_TOP_ABOVE_FLOOR = 1.0D;
    private static final double HEAT_RAMP = 4.0D;
    private static final float HEAT_TOP_SHARE = 0.25F;
    private static final double HEAT_TOP_FADE = 8.0D;
    /** The heat haze's colour: the haze's own colour turned this far towards the lava's glow (test values). */
    private static final float[] HEAT_GLOW = { 0.85F, 0.38F, 0.12F };
    private static final float HEAT_GLOW_SHARE = 0.5F;
    /**
     * In the cave one haze fills the whole height: this share of the full haze over the floor and under the roof, and
     * this share in the middle between them (test values).
     */
    private static final float CAVE_HEAT_EDGE_SHARE = 0.75F;
    private static final float CAVE_HEAT_MIDDLE_SHARE = 0.4F;
    /** Under the roof the haze thickens again from this far below the ceiling over the ramp's blocks (test values). */
    private static final double ROOF_HEAT_DEPTH = 14.0D;
    private static final double ROOF_HEAT_RAMP = 10.0D;
    /** The roof's share starts this small, so its layer has no visible lower bound (test value). */
    private static final float ROOF_HEAT_START_SHARE = 0.02F;
    /** The level of the sea, quicksand or lava below the arena's ceiling, where the edge fog takes their colour. */
    private static final double SEA_BELOW_CEILING = 26.0D;
    /** Blocks above the quicksand over which the edge fog turns from its colour into the haze (test value). */
    private static final double SEA_TINT_RAMP = 16.0D;
    /**
     * The island's edge fog at the sea: its deep blue, darkening under the clouds like the haze, which it turns into
     * upwards over these blocks, as the lava sea's glow does (test values).
     */
    private static final float[] ISLAND_SEA_TINT = { 0.1F, 0.22F, 0.42F };
    private static final double ISLAND_TINT_RAMP = 30.0D;
    /** A still water block's surface above its bottom. */
    private static final double WATER_SURFACE = 8.0D / 9.0D;
    /**
     * The desert's edge fog at the quicksand: its dull olive brown as it lies in the haze, darkening under the clouds
     * like the haze (test values).
     */
    private static final float[] QUICKSAND_TINT = { 0.33F, 0.27F, 0.17F };
    /** Shafts of daylight: their density, a pale, slightly cyan light, and how far below the surface they fade. */
    private static final float SHAFT_DENSITY = 0.06F;
    private static final float[] SHAFT_TINT = { 0.86F, 1.0F, 0.94F };
    private static final double SHAFT_FADE_DEPTH = 18.0D;
    /**
     * The light falls as far from the vertical as the reef's sun stands from the zenith, towards the east, away from
     * that sun in the west; one direction for every shaft, so they all fall in parallel.
     */
    private static final double SHAFT_TILT = Math.toRadians(ArenaSky.sunAngle(ArenaSky.REEF_TIME));
    private static final double SHAFT_AZIMUTH = 0;

    private static ShaderInstance shader;
    private static RenderTarget depthCopy;
    private static boolean capturedDepth;
    /** The scene's depth before the water is drawn, so the island's edge fog reaches through the sea to its floor. */
    private static RenderTarget seaFloorCopy;
    private static boolean capturedSeaFloor;
    /** A framebuffer that only reads OptiFine's scene depth for the sea floor's copy, created on first use. */
    private static int optiFineDepthReader;
    private static FogFrame pendingOptiFineFrame;
    private static float terrainFogStart = Float.MAX_VALUE;
    private static float terrainFogEnd = Float.MAX_VALUE;
    private static FogShape terrainFogShape = FogShape.SPHERE;

    private record FogFrame(ClientLevel level, int depthTexture, Matrix4f inverse,
            Vector4f eye, Vec3 camera, float partialTick, List<ArenaBarrierFog.Column> barriers,
            int seaFloorTexture, Matrix4f view, Matrix4f projection) {
    }

    private ArenaFogRenderer() {
    }

    /** The resource manager owns shader disposal and supplies a replacement after reloads. */
    static void setShader(ShaderInstance loaded) {
        shader = loaded;
    }

    /**
     * Copies opaque scene depth before Fabulous transparency processing can clear
     * the main depth attachment. The copy also avoids reading an attached texture
     * while drawing back into the same framebuffer.
     */
    @SubscribeEvent
    public static void captureDepth(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) {
            captureSeaFloor(event.getCamera());
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        // Vanilla resets the fog after the world layers; barriers fade like the terrain's fog of this frame.
        terrainFogStart = RenderSystem.getShaderFogStart();
        terrainFogEnd = RenderSystem.getShaderFogEnd();
        terrainFogShape = RenderSystem.getShaderFogShape();
        capturedDepth = false;
        Minecraft minecraft = Minecraft.getInstance();
        if (!canRender(minecraft, event.getCamera()) || OptiFineShaderDepth.isActive()) {
            return;
        }
        RenderTarget main = minecraft.getMainRenderTarget();
        if (!main.useDepth) {
            return;
        }
        depthCopy = copyDepth(depthCopy, main);
        capturedDepth = true;
    }

    /**
     * Copies the depth of the opaque and cut-out blocks before the translucent water writes its surface into it, while
     * the player is on the island, whose clear sea would otherwise show its floor's end beyond the edge fog. Under
     * OptiFine's internal shader the copy comes from OptiFine's scene depth, as OptiFine keeps a depth before the water
     * only for packs that read one. Real packs get none: their own depth before the water as well as a copy of ours
     * flickered under the water's surface with Complementary.
     */
    private static void captureSeaFloor(Camera camera) {
        capturedSeaFloor = false;
        Minecraft minecraft = Minecraft.getInstance();
        if (!canRender(minecraft, camera) || !hasClearSea(minecraft.level)) {
            return;
        }
        if (OptiFineShaderDepth.isActive()) {
            int sceneDepth = ShaderPacks.optiFineInternal() ? OptiFineShaderDepth.sceneTexture() : 0;
            capturedSeaFloor = sceneDepth != 0 && copyOptiFineDepth(sceneDepth);
            return;
        }
        RenderTarget main = minecraft.getMainRenderTarget();
        if (!main.useDepth) {
            return;
        }
        seaFloorCopy = copyDepth(seaFloorCopy, main);
        capturedSeaFloor = true;
    }

    /** Copies the main target's depth into a target of its size, created anew when its size changed; returns it. */
    private static RenderTarget copyDepth(@Nullable RenderTarget copy, RenderTarget main) {
        int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int previousDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        try {
            if (copy == null || copy.width != main.width || copy.height != main.height
                    || copy.isStencilEnabled() != main.isStencilEnabled()) {
                if (copy != null) {
                    copy.destroyBuffers();
                }
                copy = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
                if (main.isStencilEnabled()) {
                    copy.enableStencil();
                }
            }
            copy.copyDepthFrom(main);
            return copy;
        } finally {
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);
        }
    }

    /**
     * Copies OptiFine's scene depth texture into the sea floor's copy, sized like it, the way OptiFine itself keeps its
     * depth before the water; returns whether the copy was made.
     */
    private static boolean copyOptiFineDepth(int sceneDepth) {
        int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int previousDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int[] previousViewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, previousViewport);
        try {
            GlStateManager._bindTexture(sceneDepth);
            int width = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
            int height = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            if (width <= 0 || height <= 0) {
                return false;
            }
            if (seaFloorCopy == null || seaFloorCopy.width != width || seaFloorCopy.height != height) {
                if (seaFloorCopy != null) {
                    seaFloorCopy.destroyBuffers();
                }
                // Creating the target binds and clears its own framebuffer and sets the viewport; both are restored.
                seaFloorCopy = new TextureTarget(width, height, true, Minecraft.ON_OSX);
            }
            if (optiFineDepthReader == 0) {
                optiFineDepthReader = GlStateManager.glGenFramebuffers();
            }
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, optiFineDepthReader);
            GL30.glFramebufferTexture2D(GL30.GL_READ_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D,
                    sceneDepth, 0);
            try {
                GL11.glReadBuffer(GL11.GL_NONE);
                if (GL30.glCheckFramebufferStatus(GL30.GL_READ_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) {
                    return false;
                }
                GlStateManager._bindTexture(seaFloorCopy.getDepthTextureId());
                GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
                return true;
            } finally {
                // OptiFine recreates its textures on resize; the reader must not keep a deleted one attached.
                GL30.glFramebufferTexture2D(GL30.GL_READ_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, 0,
                        0);
            }
        } finally {
            GlStateManager._bindTexture(previousTexture);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);
            GlStateManager._viewport(previousViewport[0], previousViewport[1], previousViewport[2],
                    previousViewport[3]);
        }
    }

    /** Returns whether the player is in a lightning island's arena, whose edge lies in a clear sea. */
    private static boolean hasClearSea(ClientLevel level) {
        ArenaBoundary boundary = edgeBoundary(level);
        return boundary != null && !boundary.voidEdge()
                && LightningArenaWeather.clientLayout() == LightningArenaVariant.ISLAND;
    }

    /**
     * Runs after the vanilla world layers and captures the world camera for
     * OptiFine, whose final composite runs later in GameRenderer.
     */
    @SuppressWarnings("removal")
    @SubscribeEvent
    public static void render(RenderLevelLastEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (shader == null || minecraft.level == null) {
            return;
        }
        Camera camera = minecraft.gameRenderer.getMainCamera();
        boolean optiFine = OptiFineShaderDepth.isActive();
        if (optiFine ? !canRender(minecraft, camera) : !capturedDepth) {
            return;
        }
        capturedDepth = false;
        int depthTexture = optiFine ? OptiFineShaderDepth.sceneTexture() : depthCopy.getDepthTextureId();
        // Without a copy before the water, as under real shader packs, the fog ends at the sea's surface.
        int seaFloorTexture = capturedSeaFloor ? seaFloorCopy.getDepthTextureId() : depthTexture;
        capturedSeaFloor = false;
        if (depthTexture == 0) {
            return;
        }
        Matrix4f inverse = event.getProjectionMatrix().copy();
        inverse.multiply(event.getPoseStack().last().pose());
        if (!inverse.invert()) {
            return;
        }
        // The perspective center maps to clip (0, 0, z, 0). Inverting it
        // includes view bobbing and hurt transforms folded into the projection.
        Vector4f eye = new Vector4f(0, 0, 1, 0);
        eye.transform(inverse);
        if (Math.abs(eye.w()) < 1.0E-6F) {
            return;
        }
        eye.mul(1.0F / eye.w());
        var frame = new FogFrame(minecraft.level, depthTexture, inverse, eye, camera.getPosition(),
                event.getPartialTick(), ArenaBarrierFog.take(), seaFloorTexture,
                event.getPoseStack().last().pose().copy(), event.getProjectionMatrix().copy());
        if (optiFine) {
            pendingOptiFineFrame = frame;
        } else {
            draw(minecraft, frame);
        }
    }

    /** Blends over OptiFine's final composite while the HUD is still clear. */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void beforeHud(RenderGuiEvent.Pre event) {
        drawPendingOptiFineFrame(Minecraft.getInstance());
    }

    /** With F1 active Forge skips the HUD event, but the world is still ready before the final screen blit. */
    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.START) {
            ArenaBarrierFade.update();
        }
        if (event.phase == TickEvent.Phase.END && minecraft.options.hideGui && minecraft.screen == null) {
            drawPendingOptiFineFrame(minecraft);
        }
        pendingOptiFineFrame = null;
        if (event.phase == TickEvent.Phase.END) {
            // Barriers mark themselves anew in every frame; marks of a frame without fog must not linger.
            ArenaBarrierFog.clear();
        }
    }

    private static void drawPendingOptiFineFrame(Minecraft minecraft) {
        FogFrame frame = pendingOptiFineFrame;
        pendingOptiFineFrame = null;
        if (frame != null && shader != null && minecraft.level == frame.level()) {
            draw(minecraft, frame);
        }
    }

    private static boolean canRender(Minecraft minecraft, Camera camera) {
        ClientLevel level = minecraft.level;
        return level != null && shader != null && canBlendFog(camera)
                && (!ArenaBarrierFog.isEmpty() || edgeBoundary(level) != null || mistBoundary(level) != null
                        || heatBoundary(level) != null
                        || ArenaSky.overPack()
                        || rainbowWaterOverPack(level, camera)
                        || !lightShafts(level).isEmpty()
                        || SheeperClientConfig.LIGHTNING_FOG_INTENSITY.get() > 0
                        && !LightningWeatherVisuals.visibleArenas(level).isEmpty());
    }

    /** Preserves vision restrictions and the appearance of non-water fluids. */
    private static boolean canBlendFog(Camera camera) {
        if (camera.getEntity() instanceof LivingEntity living
                && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) {
            return false;
        }
        FogType type = camera.getFluidInCamera();
        return type == FogType.NONE || type == FogType.WATER;
    }

    private static void draw(Minecraft minecraft, FogFrame frame) {
        shader.getUniform("InverseViewProjection").set(frame.inverse());
        shader.getUniform("RayOrigin").set(frame.eye().x(), frame.eye().y(), frame.eye().z());
        shader.setSampler("SceneDepth", frame.depthTexture());
        shader.setSampler("SeaFloorDepth", frame.seaFloorTexture());
        ShaderInstance previous = RenderSystem.getShader();
        minecraft.getMainRenderTarget().bindWrite(false);
        // Under the fog, as the vanilla sky lies under it.
        ArenaSky.renderOverPack(frame.level(), minecraft.gameRenderer.getMainCamera(), frame.view(),
                frame.projection(), frame.depthTexture(), frame.partialTick());
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(() -> shader);
        try {
            shader.getUniform("FogVolumeShape").set(0.0F);
            shader.getUniform("FogSwirl").set(0.0F);
            double renderDistance = minecraft.options.getEffectiveRenderDistance() * 16.0D;
            double time = frame.level().getGameTime() + (double) frame.partialTick();
            double stormIntensity = SheeperClientConfig.LIGHTNING_FOG_INTENSITY.get();
            if (stormIntensity > 0) {
                shader.getUniform("FogDensity").set((float) (0.031 * stormIntensity));
                for (var arena : LightningWeatherVisuals.visibleArenas(frame.level())) {
                    // Keep distant lightning readable through the storm, and fade as the arena drains.
                    float tint = arena.rodDarknessAt(time);
                    float rodColor = LightningWeatherVisuals.ROD_FOG_COLOR;
                    shader.getUniform("ArenaFogTint").set(Mth.lerp(tint, 0.08F, rodColor),
                            Mth.lerp(tint, 0.10F, rodColor), Mth.lerp(tint, 0.14F, rodColor),
                            0.72F * arena.opacityAt(time));
                    drawVolume(frame.camera(), renderDistance, arena.center(), arena.radiusAt(time), arena.minimumY(),
                            arena.maximumY());
                }
            }
            drawRainbowWater(frame);
            drawEdge(frame);
            drawMist(frame, time);
            drawHeatHaze(frame, time);
            drawLightShafts(frame, time);
            drawBarriers(frame, time);
        } finally {
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.setShader(() -> previous);
        }
    }

    /**
     * Returns whether the water rainbow's fog is due over a shader pack's image: while a real pack is in use and the
     * camera is under water in the water rainbow, where the pack draws its own water fog in its own colour.
     */
    private static boolean rainbowWaterOverPack(ClientLevel level, Camera camera) {
        return ShaderPacks.inUse() && camera.getFluidInCamera() == FogType.WATER
                && SheeperArenas.DIMENSION.equals(level.dimension())
                && level.getBiome(new BlockPos(camera.getPosition())).is(ArenaBiomes.WATER_RAINBOW);
    }

    /**
     * Lays the water rainbow's fog in its changing colour over a shader pack's image, thickening with the distance as
     * the fog does without packs, to near opacity at the sight's end.
     */
    private static void drawRainbowWater(FogFrame frame) {
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        float[] color = rainbowWaterOverPack(frame.level(), camera)
                ? WaterArenaSight.rainbowFogColor(frame.level()) : null;
        if (color == null) {
            return;
        }
        float reach = (float) UNFADED;
        shader.getUniform("FogVolumeShape").set(3.0F);
        shader.getUniform("FogSwirl").set(0.0F);
        shader.getUniform("FogDensity").set((float) (Math.log(1 / (1 - RAINBOW_WATER_OPACITY))
                / WaterArenaSight.SIGHT));
        shader.getUniform("ArenaFogTint").set(color[0], color[1], color[2], 1.0F);
        // Even all around the camera: a box beyond every view, without a ramp, top fade or edge.
        shader.getUniform("FogBoxMin").set(-reach, -reach, -reach);
        shader.getUniform("FogBoxMax").set(reach, reach, reach);
        shader.getUniform("FogFade").set(1.0F, 1.0F);
        shader.getUniform("FogLimits").set(0.0F, 1.0F, 0.0F, 0.0F);
        shader.getUniform("FogPolarC").set(0.0F, 0.0F, 0.0F);
        drawScreenQuad();
    }

    /** Draws the fog beyond the edge of the lava arena the player is in, if its layout has one. */
    private static void drawEdge(FogFrame frame) {
        ArenaBoundary boundary = edgeBoundary(frame.level());
        if (boundary == null) {
            return;
        }
        ArenaEdge edge = boundary.edge();
        Vec3 camera = frame.camera();
        boolean ring = boundary.waterRing();
        boolean dark = boundary.voidEdge() || ring;
        // A lightning arena's or the open lava sea's edge takes the haze's colour, which follows the layout and the
        // weather, and is the sky's colour.
        ArenaSky.Dome dome = dark ? null : ArenaSky.dome(LightningArenaWeather.clientLayout());
        // Under an open sky the fog above the ground's colours takes the sky dome's horizon, so it runs out into the
        // dome without a band.
        float[] tint = dark ? VOID_EDGE_TINT : dome != null ? dome.horizon()
                : boundary.roofed() && LightningArenaWeather.clientLayout() == null ? ROOFED_EDGE_TINT
                : ArenaDimensionEffects.fogColor();
        shader.getUniform("FogVolumeShape").set(2.0F);
        shader.getUniform("FogSwirl").set(0.0F);
        shader.getUniform("FogDensity").set(EDGE_DENSITY);
        // Under the clouds a lightning arena's edge darkens, with the sea's or quicksand's colour at its bottom.
        float light = !dark && LightningArenaWeather.clientLayout() != null
                ? LightningArenaWeatherVisuals.edgeLight(frame.level()) : 1;
        shader.getUniform("ArenaFogTint").set(tint[0] * light, tint[1] * light, tint[2] * light, 1.0F);
        LightningArenaVariant layout = LightningArenaWeather.clientLayout();
        double sea = boundary.ceiling() - SEA_BELOW_CEILING - camera.y;
        if (dark) {
            shader.getUniform("FogTintBlend").set(0.0F, 0.0F);
        } else if (layout == LightningArenaVariant.ISLAND) {
            // Above the sea the fog keeps its deep blue, fading slowly into the sky.
            shader.getUniform("FogLowTint").set(ISLAND_SEA_TINT[0] * light, ISLAND_SEA_TINT[1] * light,
                    ISLAND_SEA_TINT[2] * light);
            shader.getUniform("FogTintBlend").set((float) sea, (float) (sea + ISLAND_TINT_RAMP));
        } else if (layout == LightningArenaVariant.DESERT) {
            // At the quicksand the fog continues its colour, turning quickly into the haze above it.
            shader.getUniform("FogLowTint").set(QUICKSAND_TINT[0] * light, QUICKSAND_TINT[1] * light,
                    QUICKSAND_TINT[2] * light);
            shader.getUniform("FogTintBlend").set((float) sea, (float) (sea + SEA_TINT_RAMP));
        } else if (layout == null && !boundary.roofed()) {
            // Above the lava the fog glows like it, fading slowly into the sky.
            shader.getUniform("FogLowTint").set(LAVA_GLOW_TINT[0], LAVA_GLOW_TINT[1], LAVA_GLOW_TINT[2]);
            shader.getUniform("FogTintBlend").set((float) sea, (float) (sea + LAVA_TINT_RAMP));
        } else {
            shader.getUniform("FogTintBlend").set(0.0F, 0.0F);
        }
        setEdgeCurve(edge, camera);
        // The water void's ring reaches below its floor too, so nothing clips its fog from below.
        float floor = ring ? (float) -UNFADED : (float) (boundary.bottom() - 1 - camera.y);
        // The island's sea is clear: where the view ends on its surface, the fog goes on through it to its floor.
        shader.getUniform("FogHeights").set(floor, layout == LightningArenaVariant.ISLAND && !dark
                ? (float) (sea + WATER_SURFACE) : floor);
        shader.getUniform("FogRamp").set((float) (ring ? ArenaBoundary.WARNING_RING - RING_CLOSE
                : ArenaEdge.FOG_RAMP));
        // Up to where the terrain ends the fog closes up completely; the water void's ring at its drowning part.
        shader.getUniform("FogEnd").set((float) (ring ? ArenaBoundary.WARNING_RING : ArenaEdge.SEA_BEYOND_FOG));
        shader.getUniform("FogLimitClose").set(ring ? (float) ArenaBoundary.WARNING_RING : 0.0F);
        // Under an open sky the fog leaves the sky above the horizon and its clouds clear (D181); from below the
        // sea's surface the water's end could show up there, so it stays.
        shader.getUniform("FogOpenSky").set(dark || boundary.roofed() ? 0.0F : 1.0F, (float) sea);
        // The portal hall lies in the ring, but stays clear of it.
        setShelter(ring ? ArenaCave.client() : null, camera);
        if (ring) {
            // Darkness all around: darkening into black over the warning part beyond the circle, below the floor and
            // above the ceiling, each the ring's width inside the barriers.
            shader.getUniform("FogFade").set((float) UNFADED, (float) (UNFADED + 1));
            shader.getUniform("FogLimits").set((float) (boundary.bottom() + ArenaBoundary.WATER_RING - camera.y),
                    (float) (ArenaBoundary.WARNING_RING - RING_CLOSE),
                    (float) (boundary.ceiling() - ArenaBoundary.WATER_RING - camera.y),
                    (float) (ArenaBoundary.WARNING_RING - RING_CLOSE));
        } else if (dark) {
            // Darkness all around: unfaded beyond the edge, closing in overhead and below the plateau.
            shader.getUniform("FogFade").set((float) UNFADED, (float) (UNFADED + 1));
            shader.getUniform("FogLimits").set((float) (boundary.originY() - camera.y), (float) ArenaEdge.FOG_RAMP,
                    (float) (boundary.ceiling() + VOID_FOG_ABOVE_CEILING - camera.y), (float) ArenaEdge.FOG_RAMP);
        } else {
            shader.getUniform("FogFade").set((float) (boundary.ceiling() - EDGE_FADE_BELOW_CEILING - camera.y),
                    (float) (boundary.ceiling() + EDGE_FADE_ABOVE_CEILING - camera.y));
            shader.getUniform("FogLimits").set(0.0F, 0.0F, 0.0F, 0.0F);
        }
        drawScreenQuad();
    }

    /**
     * Draws the forest's ground mist in the haze's colour: densest in the low parts of the valley, thin on its highest
     * level.
     */
    private static void drawMist(FogFrame frame, double time) {
        ArenaBoundary boundary = mistBoundary(frame.level());
        double intensity = SheeperClientConfig.LIGHTNING_HAZE_INTENSITY.get();
        float mist = LightningArenaWeatherVisuals.groundMist(frame.level());
        if (boundary == null || intensity <= 0 || mist <= 0) {
            return;
        }
        Vec3 camera = frame.camera();
        float[] tint = ArenaDimensionEffects.fogColor();
        double floor = boundary.ceiling() - EDGE_FADE_BELOW_CEILING;
        shader.getUniform("FogVolumeShape").set(3.0F);
        shader.getUniform("FogSwirl").set(1.0F);
        shader.getUniform("FogDensity").set((float) (MIST_DENSITY * intensity));
        shader.getUniform("FogPolarC").set(0.0F, 0.0F, 0.0F);
        shader.getUniform("ArenaFogTint").set(tint[0], tint[1], tint[2], 1.0F);
        shader.getUniform("FogTime").set((float) (time % BARRIER_TIME_WRAP / 20.0D));
        shader.getUniform("NoiseOrigin").set((float) (camera.x % NOISE_WRAP), (float) (camera.y % NOISE_WRAP),
                (float) (camera.z % NOISE_WRAP));
        shader.getUniform("FogBoxMin").set((float) (boundary.minX() - camera.x),
                (float) (boundary.originY() - camera.y), (float) (boundary.minZ() - camera.z));
        double thinned = floor + MIST_TOP_ABOVE_FLOOR + MIST_RAMP;
        shader.getUniform("FogBoxMax").set((float) (boundary.maxX() + 1 - camera.x),
                (float) (thinned + MIST_TOP_FADE - camera.y), (float) (boundary.maxZ() + 1 - camera.z));
        shader.getUniform("FogLimits").set((float) (floor + MIST_TOP_ABOVE_FLOOR - camera.y), (float) MIST_RAMP,
                (float) (thinned - camera.y), (float) MIST_TOP_FADE);
        shader.getUniform("FogFade").set(mist, MIST_TOP_SHARE);
        drawScreenQuad();
    }

    /**
     * Draws the heat haze over the floor of the lava mountains, island and cave: glowing towards the lava's colour, full
     * close over the floor and its lava, thinning out above, drifting in swirls. In the cave it fills the whole height,
     * thinner in the middle than over the floor and under the roof. The edge's fog in the cave's openings lies beyond
     * the arena's bounds.
     */
    private static void drawHeatHaze(FogFrame frame, double time) {
        ArenaBoundary boundary = heatBoundary(frame.level());
        double intensity = SheeperClientConfig.LAVA_FOG_INTENSITY.get();
        if (boundary == null || intensity <= 0) {
            return;
        }
        Vec3 camera = frame.camera();
        float[] fog = ArenaDimensionEffects.fogColor();
        double floor = boundary.ceiling() - EDGE_FADE_BELOW_CEILING;
        double full = floor + HEAT_TOP_ABOVE_FLOOR;
        double thinned = full + HEAT_RAMP;
        shader.getUniform("FogVolumeShape").set(3.0F);
        shader.getUniform("FogSwirl").set(1.0F);
        shader.getUniform("FogDensity").set((float) (HEAT_DENSITY * intensity));
        shader.getUniform("ArenaFogTint").set(Mth.lerp(HEAT_GLOW_SHARE, fog[0], HEAT_GLOW[0]),
                Mth.lerp(HEAT_GLOW_SHARE, fog[1], HEAT_GLOW[1]), Mth.lerp(HEAT_GLOW_SHARE, fog[2], HEAT_GLOW[2]),
                1.0F);
        shader.getUniform("FogTime").set((float) (time % BARRIER_TIME_WRAP / 20.0D));
        shader.getUniform("NoiseOrigin").set((float) (camera.x % NOISE_WRAP), (float) (camera.y % NOISE_WRAP),
                (float) (camera.z % NOISE_WRAP));
        shader.getUniform("FogBoxMin").set((float) (boundary.minX() - camera.x),
                (float) (boundary.originY() - camera.y), (float) (boundary.minZ() - camera.z));
        // Inside the edge only: beyond it, as in the cave's side passages, the edge's own fog takes over.
        if (boundary.edge() != null) {
            setEdgeCurve(boundary.edge(), camera);
        } else {
            shader.getUniform("FogPolarC").set(0.0F, 0.0F, 0.0F);
        }
        boolean cave = boundary.roofed();
        // In the cave the floor's haze keeps the middle's share up to the roof, which ends the rays itself.
        shader.getUniform("FogBoxMax").set((float) (boundary.maxX() + 1 - camera.x),
                (float) ((cave ? boundary.ceiling() : thinned + HEAT_TOP_FADE) - camera.y),
                (float) (boundary.maxZ() + 1 - camera.z));
        shader.getUniform("FogLimits").set((float) (full - camera.y), (float) HEAT_RAMP, (float) (thinned - camera.y),
                cave ? 0.0F : (float) HEAT_TOP_FADE);
        shader.getUniform("FogFade").set(cave ? CAVE_HEAT_EDGE_SHARE : 1.0F,
                cave ? CAVE_HEAT_MIDDLE_SHARE / CAVE_HEAT_EDGE_SHARE : HEAT_TOP_SHARE);
        drawScreenQuad();
        if (cave) {
            // Thickening upwards on top of the middle's share, up to the share over the floor under the roof.
            double start = boundary.ceiling() - ROOF_HEAT_DEPTH;
            shader.getUniform("FogBoxMin").set((float) (boundary.minX() - camera.x), (float) (start - camera.y),
                    (float) (boundary.minZ() - camera.z));
            shader.getUniform("FogBoxMax").set((float) (boundary.maxX() + 1 - camera.x),
                    (float) (boundary.ceiling() - camera.y), (float) (boundary.maxZ() + 1 - camera.z));
            shader.getUniform("FogLimits").set((float) (start - camera.y), (float) ROOF_HEAT_RAMP, 0.0F, 0.0F);
            shader.getUniform("FogFade").set(ROOF_HEAT_START_SHARE,
                    (CAVE_HEAT_EDGE_SHARE - CAVE_HEAT_MIDDLE_SHARE) / ROOF_HEAT_START_SHARE);
            drawScreenQuad();
        }
    }

    /** Keeps the fog drawn next out of a portal cave, or lets it lie everywhere without one. */
    private static void setShelter(@Nullable ArenaCave cave, Vec3 camera) {
        if (cave == null) {
            shader.getUniform("FogShelterMin").set(0.0F, 0.0F, 0.0F);
            shader.getUniform("FogShelterMax").set(0.0F, 0.0F, 0.0F);
            return;
        }
        shader.getUniform("FogShelterMin").set((float) (cave.minX() - camera.x), (float) (cave.minY() - camera.y),
                (float) (cave.minZ() - camera.z));
        shader.getUniform("FogShelterMax").set((float) (cave.maxX() + 1 - camera.x),
                (float) (cave.maxY() + 1 - camera.y), (float) (cave.maxZ() + 1 - camera.z));
    }

    /** Sets the edge's curve around its centre, relative to the camera. */
    private static void setEdgeCurve(ArenaEdge edge, Vec3 camera) {
        shader.getUniform("FogCylinder").set((float) (edge.centerX() - camera.x), (float) (edge.centerZ() - camera.z),
                0.0F);
        double[] radius = edge.coefficients();
        shader.getUniform("FogPolarA").set((float) radius[0], (float) radius[1], (float) radius[2], (float) radius[3]);
        shader.getUniform("FogPolarB").set((float) radius[4], (float) radius[5], (float) radius[6], (float) radius[7]);
        shader.getUniform("FogPolarC").set((float) radius[8], (float) edge.minRadius(), (float) edge.maxRadius());
    }

    /** Draws the shafts of daylight through the roof of the arena the player is in, in streaks drifting slowly. */
    private static void drawLightShafts(FogFrame frame, double time) {
        List<ArenaLightShaft> shafts = lightShafts(frame.level());
        double intensity = SheeperClientConfig.WATER_HAZE_INTENSITY.get();
        if (shafts.isEmpty() || intensity <= 0) {
            return;
        }
        Vec3 camera = frame.camera();
        double shift = Math.tan(SHAFT_TILT);
        // Without a terrain fog the shafts stay visible as far as they reach.
        boolean fogged = terrainFogEnd > terrainFogStart && terrainFogEnd < Float.MAX_VALUE;
        shader.getUniform("FogVolumeShape").set(4.0F);
        shader.getUniform("FogSwirl").set(1.0F);
        shader.getUniform("FogDensity").set((float) (SHAFT_DENSITY * intensity));
        shader.getUniform("ArenaFogTint").set(SHAFT_TINT[0], SHAFT_TINT[1], SHAFT_TINT[2], 1.0F);
        shader.getUniform("FogTime").set((float) (time % BARRIER_TIME_WRAP / 20.0D));
        shader.getUniform("FogBoxMax").set((float) SHAFT_FADE_DEPTH, 0.0F, 0.0F);
        shader.getUniform("FogLimits").set(fogged ? terrainFogStart : (float) UNFADED,
                fogged ? terrainFogEnd : (float) (UNFADED + 1), 0.0F, 0.0F);
        // The shafts know no walls: one slanting towards the entrance would go on inside the portal cave.
        setShelter(ArenaCave.client(), camera);
        for (ArenaLightShaft shaft : shafts) {
            shader.getUniform("FogCylinder").set((float) (shaft.x() - camera.x), (float) (shaft.z() - camera.z),
                    (float) shaft.radius());
            shader.getUniform("FogHeights").set((float) (shaft.bottom() - camera.y), (float) (shaft.top() - camera.y));
            shader.getUniform("FogBoxMin").set((float) (shift * Math.cos(SHAFT_AZIMUTH)),
                    (float) (shift * Math.sin(SHAFT_AZIMUTH)), (float) (shaft.surface() - camera.y));
            drawScreenQuad();
        }
    }

    /**
     * Returns the light shafts of the arena the player is in, or none outside the arena dimension and where the client
     * config hides them, by default while a shader pack draws its own.
     */
    private static List<ArenaLightShaft> lightShafts(ClientLevel level) {
        boolean shown = switch (SheeperClientConfig.WATER_LIGHT_SHAFTS.get()) {
            case ON -> true;
            case OFF -> false;
            case AUTO -> !ShaderPacks.inUse();
        };
        return shown && SheeperArenas.DIMENSION.equals(level.dimension()) ? ArenaLightShaft.client() : List.of();
    }

    /** Returns the boundary of the forest the player is in, whose valley has ground mist, or null elsewhere. */
    @Nullable
    private static ArenaBoundary mistBoundary(ClientLevel level) {
        ArenaBoundary boundary = ArenaConfinement.clientBoundary();
        return boundary != null && SheeperArenas.DIMENSION.equals(level.dimension())
                && LightningArenaWeather.clientLayout() == LightningArenaVariant.FOREST ? boundary : null;
    }

    /** Returns the boundary of the lava mountains, island or cave the player is in, which have heat haze, or null. */
    @Nullable
    private static ArenaBoundary heatBoundary(ClientLevel level) {
        ArenaBoundary boundary = ArenaConfinement.clientBoundary();
        if (boundary == null || !SheeperArenas.DIMENSION.equals(level.dimension())
                || LightningArenaWeather.clientLayout() != null || boundary.voidEdge() || boundary.waterRing()) {
            return null;
        }
        Holder<Biome> biome = level.getBiome(Minecraft.getInstance().gameRenderer.getMainCamera().getBlockPosition());
        return ArenaBiomes.isWater(biome) || ArenaBiomes.isRainbow(biome) ? null : boundary;
    }

    @Nullable
    private static ArenaBoundary edgeBoundary(ClientLevel level) {
        ArenaBoundary boundary = ArenaConfinement.clientBoundary();
        return boundary != null && boundary.edge() != null && SheeperArenas.DIMENSION.equals(level.dimension())
                ? boundary : null;
    }

    /**
     * Draws each barrier column as a box of moving fog. The fog is dense enough that a 1-block barrier reads as a
     * veil, and fills the view of a player standing inside it.
     */
    private static void drawBarriers(FogFrame frame, double time) {
        if (frame.barriers().isEmpty()) {
            return;
        }
        Vec3 camera = frame.camera();
        shader.getUniform("FogVolumeShape").set(1.0F);
        shader.getUniform("FogSwirl").set(1.0F);
        // Seconds, wrapped so the float keeps enough precision for a smooth drift.
        shader.getUniform("FogTime").set((float) (time % BARRIER_TIME_WRAP / 20.0D));
        // The noise is anchored in the world; a wrapped camera position keeps its float precision.
        shader.getUniform("NoiseOrigin").set((float) (camera.x % NOISE_WRAP), (float) (camera.y % NOISE_WRAP),
                (float) (camera.z % NOISE_WRAP));
        // A locked fight's barriers stand out: denser and more saturated in their element's colour. The fade eases
        // building up, locking and dissolving.
        float locked = ArenaBarrierFade.locked();
        float density = ArenaBarrierFade.shown() * Mth.lerp(locked, 1.0F, LOCKED_DENSITY);
        float saturation = Mth.lerp(locked, 1.0F, LOCKED_SATURATION);
        for (var column : frame.barriers()) {
            float visibility = terrainFogVisibility(column, camera);
            if (visibility <= 0.0F) {
                continue;
            }
            var element = column.element();
            float grey = (element.red() + element.green() + element.blue()) / 3;
            shader.getUniform("FogDensity").set(BARRIER_DENSITY * element.density() * density);
            shader.getUniform("ArenaFogTint").set(saturate(element.red(), grey, saturation),
                    saturate(element.green(), grey, saturation), saturate(element.blue(), grey, saturation),
                    visibility);
            shader.getUniform("FogBoxMin").set((float) (column.x() - camera.x), (float) (column.bottom() - camera.y),
                    (float) (column.z() - camera.z));
            shader.getUniform("FogBoxMax").set((float) (column.x() + 1 - camera.x),
                    (float) (column.top() + 1 - camera.y), (float) (column.z() + 1 - camera.z));
            drawScreenQuad();
        }
    }

    private static float saturate(float channel, float grey, float factor) {
        return Mth.clamp(grey + (channel - grey) * factor, 0.0F, 1.0F);
    }

    /**
     * Returns how much of a barrier column the terrain fog leaves visible, from 1 before the fog starts to 0 where it
     * hides the terrain, so a barrier fades out together with the cave behind it.
     */
    private static float terrainFogVisibility(ArenaBarrierFog.Column column, Vec3 camera) {
        if (terrainFogEnd <= terrainFogStart) {
            return terrainFogEnd < Float.MAX_VALUE ? 0.0F : 1.0F;
        }
        double dx = column.x() + 0.5D - camera.x;
        double dz = column.z() + 0.5D - camera.z;
        double distance;
        if (terrainFogShape == FogShape.CYLINDER) {
            distance = Math.hypot(dx, dz);
        } else {
            double dy = Mth.clamp(camera.y, column.bottom(), column.top() + 1.0D) - camera.y;
            distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
        return 1.0F - Mth.clamp((float) ((distance - terrainFogStart) / (terrainFogEnd - terrainFogStart)), 0.0F, 1.0F);
    }

    /** Projects one bounded fog cylinder using camera-relative coordinates to retain world precision. */
    private static void drawVolume(Vec3 camera, double renderDistance, BlockPos center, double radius,
            double minimumY, double ceilingY) {
        double x = center.getX() + 0.5D - camera.x;
        double z = center.getZ() + 0.5D - camera.z;
        if (radius <= 0 || Math.hypot(x, z) - radius > renderDistance) {
            return;
        }
        shader.getUniform("FogCylinder").set((float) x, (float) z, (float) radius);
        shader.getUniform("FogHeights").set((float) (minimumY - camera.y), (float) (ceilingY - camera.y));
        drawScreenQuad();
    }

    /** Runs the fog shader over the whole screen; the shader discards pixels whose rays miss the volume. */
    private static void drawScreenQuad() {
        var vertices = Tesselator.getInstance().getBuilder();
        vertices.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        vertices.vertex(-1, -1, 0).uv(0, 0).endVertex();
        vertices.vertex(1, -1, 0).uv(1, 0).endVertex();
        vertices.vertex(1, 1, 0).uv(1, 1).endVertex();
        vertices.vertex(-1, 1, 0).uv(0, 1).endVertex();
        BufferUploader.drawWithShader(vertices.end());
    }

    /** Releases the temporary GPU target when leaving a world. */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END && Minecraft.getInstance().level == null
                && (depthCopy != null || seaFloorCopy != null)) {
            releaseDepth();
        }
    }

    private static void releaseDepth() {
        if (depthCopy != null) {
            depthCopy.destroyBuffers();
            depthCopy = null;
        }
        if (seaFloorCopy != null) {
            seaFloorCopy.destroyBuffers();
            seaFloorCopy = null;
        }
        capturedDepth = false;
        capturedSeaFloor = false;
    }
}
