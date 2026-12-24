package de.codemorra.sheeper.client;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.config.SheeperClientConfig;
import de.codemorra.sheeper.world.arena.ArenaAtmosphere;
import de.codemorra.sheeper.world.arena.ArenaBiomes;
import de.codemorra.sheeper.world.arena.ArenaBoundary;
import de.codemorra.sheeper.world.arena.ArenaCave;
import de.codemorra.sheeper.world.arena.ArenaConfinement;
import de.codemorra.sheeper.world.arena.LightningArenaVariant;
import de.codemorra.sheeper.world.arena.LightningArenaWeather;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Provides the arena dimension's lighting and fog: neutral outside the arenas, tinted and hazy according to the
 * {@link ArenaAtmosphere} of the biome at the camera inside them.
 */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ArenaDimensionEffects extends DimensionSpecialEffects {
    private static final Vector3f WHITE = new Vector3f(1, 1, 1);
    /** Share of the remaining way to the camera's atmosphere per tick: about one second to 90 %. */
    private static final double ATMOSPHERE_BLEND = 0.1D;
    /** Where the full haze becomes opaque; it starts at a tenth of that distance. */
    private static final float HAZE_DISTANCE = 160.0F;
    private static final float HAZE_START = 0.1F;
    /**
     * Vanilla clouds float this high over every arena: above the highest block any arena template reaches (placed at
     * y 96, 80 blocks high plus at most 32 of water) and the edge's fog, about as far above the arenas' floors as the
     * overworld's clouds above its sea.
     */
    private static final float CLOUD_HEIGHT = 232;

    /**
     * The ambient light in the water arenas' portal temples, which their candles light; more in the rainbow layout, so
     * it stays cheerful (test values).
     */
    private static final double TEMPLE_LIGHT = 0.08;
    private static final double RAINBOW_TEMPLE_LIGHT = 0.3;
    /**
     * The camera counts as inside a temple from this height above its lowest floor block's bottom: below the eyes of a
     * sneaking visitor on its worn floor, above those of someone swimming beside the reef's mouth, where the temple's
     * box covers water.
     */
    private static final double TEMPLE_EYE_HEIGHT = 1.5;

    /** Blended over time, so crossing into or out of an arena or its cave never switches colours abruptly. */
    private static ArenaAtmosphere atmosphere = ArenaAtmosphere.NEUTRAL;
    private static ClientLevel atmosphereLevel;
    /** How far the atmosphere has blended into a rainbow layout's, so the rainbow sky fades in and out with it. */
    private static float rainbow;
    /** The atmosphere's fog light without the weather, blended alike, for the sky above the clouds. */
    private static double skyLight = 1;
    /** The last computed fog colour; fog volumes take it, so they show the same weather and layout as the haze. */
    private static float[] fogColor = { 0.5F, 0.5F, 0.5F };
    /** The terrain's haze while the clouds are drawn with their own, or null outside that. */
    private static float[] hazeBeforeClouds;
    private static FogShape hazeShapeBeforeClouds = FogShape.SPHERE;

    public ArenaDimensionEffects() {
        super(CLOUD_HEIGHT, false, SkyType.NONE, false, false);
    }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) {
        return color;
    }

    @Override
    public boolean isFoggyAt(int x, int z) {
        return false;
    }

    /**
     * Draws the rainbow layouts' sky and the lightning arenas' sun or glow; the dimension has no sky of its own beyond
     * the fog's colour.
     */
    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, PoseStack poseStack, Camera camera,
            Matrix4f projectionMatrix, boolean isFoggy, Runnable setupFog) {
        ArenaSky.render(level, poseStack, camera, partialTick);
        return false;
    }

    /**
     * Lets vanilla draw its clouds only over an arena with an open sky (D181), lit like the arena: tinted by its light
     * and, in a lightning arena, darkened as the weather darkens the haze. The game's cloud option applies as usual.
     */
    @Override
    public boolean renderClouds(ClientLevel level, int ticks, float partialTick, PoseStack poseStack, double camX,
            double camY, double camZ, Matrix4f projectionMatrix) {
        // The lava's skies stay without clouds: over a shader pack their dome hides the pack's clouds anyway.
        // The lightning arenas' cloud cover takes the vanilla clouds' place as it gathers; the rainbow layouts' sky
        // shows no clouds.
        float shown = (1 - LightningArenaWeatherVisuals.cloudCover(level)) * (1 - rainbow);
        if (!hasOpenSky(level) || ArenaSky.lavaSky() || shown <= 0.01F) {
            return true;
        }
        // The terrain's haze, which vanilla also lays over the clouds, measures only the horizontal distance and would
        // leave only the clouds right above the arena: the clouds fade out as far away as in the overworld instead.
        // renderSnowAndRain, which vanilla calls right after the clouds, restores the haze.
        float renderDistance = Minecraft.getInstance().gameRenderer.getRenderDistance();
        hazeBeforeClouds = new float[] { RenderSystem.getShaderFogStart(), RenderSystem.getShaderFogEnd() };
        hazeShapeBeforeClouds = RenderSystem.getShaderFogShape();
        RenderSystem.setShaderFogStart(renderDistance - Mth.clamp(renderDistance / 10, 4, 64));
        RenderSystem.setShaderFogEnd(renderDistance);
        RenderSystem.setShaderFogShape(FogShape.CYLINDER);
        Vec3 light = atmosphere.lightTint();
        // The weather's dimming alone: the haze's light against the same light without the weather.
        float weather = skyLight > 0 ? (float) Math.min(1, atmosphere.fogLight() / skyLight) : 1;
        // Vanilla draws its clouds blended, with the shader colour as left, and resets it to white afterwards.
        RenderSystem.setShaderColor((float) light.x * weather, (float) light.y * weather, (float) light.z * weather,
                shown);
        return false;
    }

    /**
     * Returns whether the camera's arena has an open sky: the lava mountains, island and rainbow, the lightning layouts
     * but the void, and the reef; not the void, cave and closed water layouts, and nowhere outside an arena.
     */
    static boolean hasOpenSky(ClientLevel level) {
        ArenaBoundary boundary = ArenaConfinement.clientBoundary();
        if (!SheeperArenas.DIMENSION.equals(level.dimension()) || boundary == null || boundary.voidEdge()
                || boundary.roofed() || boundary.waterRing()) {
            return false;
        }
        LightningArenaVariant layout = LightningArenaWeather.clientLayout();
        if (layout != null) {
            return layout != LightningArenaVariant.VOID;
        }
        Holder<Biome> biome = level.getBiome(Minecraft.getInstance().gameRenderer.getMainCamera().getBlockPosition());
        // Of the water layouts only the reef's roof opens to the sky.
        return !ArenaBiomes.isWater(biome) || biome.is(ArenaBiomes.WATER);
    }

    @Override
    public boolean renderSnowAndRain(ClientLevel level, int ticks, float partialTick, LightTexture lightTexture,
            double cameraX, double cameraY, double cameraZ) {
        if (hazeBeforeClouds != null) {
            RenderSystem.setShaderFogStart(hazeBeforeClouds[0]);
            RenderSystem.setShaderFogEnd(hazeBeforeClouds[1]);
            RenderSystem.setShaderFogShape(hazeShapeBeforeClouds);
            hazeBeforeClouds = null;
        }
        return true;
    }

    @Override
    public boolean tickRain(ClientLevel level, int ticks, Camera camera) {
        return true;
    }

    @Override
    public void adjustLightmapColors(ClientLevel level, float partialTick, float skyDarken, float blockLightFlicker,
            float skyLight, int blockLightLevel, int skyLightLevel, Vector3f colors) {
        // Add constant ambient light while retaining vanilla block light and player effects.
        colors.lerp(WHITE, (float) atmosphere.ambientLight());
        Vec3 tint = atmosphere.lightTint();
        colors.mul((float) tint.x, (float) tint.y, (float) tint.z);
    }

    @SubscribeEvent
    public static void updateAtmosphere(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        boolean inArenas = level != null && SheeperArenas.DIMENSION.equals(level.dimension());
        BlockPos camera = minecraft.gameRenderer.getMainCamera().getBlockPosition();
        ArenaAtmosphere target = inArenas ? SheeperArenas.atmosphereAt(level, camera) : ArenaAtmosphere.NEUTRAL;
        ArenaBoundary boundary = ArenaConfinement.clientBoundary();
        LightningArenaVariant layout = inArenas && boundary != null ? LightningArenaWeather.clientLayout() : null;
        if (layout != null) {
            // All lightning layouts share one biome; the layout comes with the boundary. Also past the edge.
            target = ArenaAtmosphere.lightning(layout);
        } else if (inArenas && boundary != null && boundary.voidEdge() && target != ArenaAtmosphere.LAVA_CAVE) {
            // Outside the cave an arena above the void is dark, also past its edge, where no arena biome is written.
            target = ArenaAtmosphere.LAVA_VOID;
        } else if (inArenas && boundary != null && boundary.roofed() && target != ArenaAtmosphere.LAVA_CAVE) {
            // Under the cave layout's rock ceiling, also past its edge, the arena is darker outside the portal cave.
            target = ArenaAtmosphere.LAVA_ROOFED;
        }
        boolean rainbowTarget = target == ArenaAtmosphere.RAINBOW;
        if (rainbowTarget) {
            target = ArenaRainbow.animated(target, level);
        }
        double skyTarget = target.fogLight();
        target = LightningArenaWeatherVisuals.weathered(target);
        if (layout != null) {
            target = configured(target, SheeperClientConfig.LIGHTNING_TINT_STRENGTH.get(),
                    SheeperClientConfig.LIGHTNING_HAZE_INTENSITY.get());
        } else if (inArenas && ArenaBiomes.isWater(level.getBiome(camera))) {
            target = configured(target, SheeperClientConfig.WATER_TINT_STRENGTH.get(),
                    SheeperClientConfig.WATER_HAZE_INTENSITY.get());
            if (isInTemple(minecraft.gameRenderer.getMainCamera().getPosition())) {
                target = target.withAmbientLight(rainbowTarget ? RAINBOW_TEMPLE_LIGHT : TEMPLE_LIGHT);
            }
        } else {
            target = configured(target, SheeperClientConfig.LAVA_TINT_STRENGTH.get(),
                    SheeperClientConfig.LAVA_FOG_INTENSITY.get());
        }
        // A new level is entered through a loading screen, so it starts with its own atmosphere.
        atmosphere = level == atmosphereLevel ? atmosphere.lerp(target, ATMOSPHERE_BLEND) : target;
        skyLight = level == atmosphereLevel ? skyLight + (skyTarget - skyLight) * ATMOSPHERE_BLEND : skyTarget;
        float rainbowShare = rainbowTarget ? 1 : 0;
        rainbow = level == atmosphereLevel ? rainbow + (rainbowShare - rainbow) * (float) ATMOSPHERE_BLEND
                : rainbowShare;
        atmosphereLevel = level;
    }

    private static boolean isInTemple(Vec3 camera) {
        ArenaCave cave = ArenaCave.client();
        return cave != null && cave.distanceTo(camera) <= 0 && camera.y >= cave.minY() + TEMPLE_EYE_HEIGHT;
    }

    @SubscribeEvent
    public static void applyHaze(ViewportEvent.RenderFog event) {
        ClientLevel level = Minecraft.getInstance().level;
        float density = (float) atmosphere.fogDensity();
        if (level == null || !SheeperArenas.DIMENSION.equals(level.dimension()) || density <= 0
                || event.getMode() != FogRenderer.FogMode.FOG_TERRAIN || event.getType() != FogType.NONE) {
            return;
        }
        // Approaches the vanilla fog continuously as the density fades towards 0.
        float far = Math.min(event.getFarPlaneDistance(), HAZE_DISTANCE / density);
        event.setFarPlaneDistance(far);
        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), far * HAZE_START));
        event.setCanceled(true);
    }

    /**
     * Applies the client settings of the arena's element: scales the tints' distance from white by the tint strength
     * and the haze by the density multiplier.
     */
    private static ArenaAtmosphere configured(ArenaAtmosphere atmosphere, double tintStrength, double hazeDensity) {
        return new ArenaAtmosphere(tinted(atmosphere.fogTint(), tintStrength),
                tinted(atmosphere.lightTint(), tintStrength), atmosphere.fogDensity() * hazeDensity,
                atmosphere.fogLight(), atmosphere.ambientLight());
    }

    private static Vec3 tinted(Vec3 tint, double strength) {
        return new Vec3(channel(tint.x, strength), channel(tint.y, strength), channel(tint.z, strength));
    }

    private static double channel(double tint, double strength) {
        return Math.max(0, 1 + (tint - 1) * strength);
    }

    @SubscribeEvent
    public static void applyLocalFog(ViewportEvent.ComputeFogColor event) {
        ClientLevel level = Minecraft.getInstance().level;
        Camera camera = event.getCamera();
        if (level == null || !SheeperArenas.DIMENSION.equals(level.dimension())
                || camera.getFluidInCamera() != FogType.NONE) {
            return;
        }

        Vec3 tint = atmosphere.fogTint();
        float brightness = event.getRed() * 0.2126F + event.getGreen() * 0.7152F + event.getBlue() * 0.0722F;
        float light = brightness * (float) atmosphere.fogLight();
        // A light above 1 brightens dim fog, but no channel goes past its maximum of 1.
        event.setRed(Math.min(1, light * (float) tint.x));
        event.setGreen(Math.min(1, light * (float) tint.y));
        event.setBlue(Math.min(1, light * (float) tint.z));
        fogColor = new float[] { event.getRed(), event.getGreen(), event.getBlue() };
    }

    /** Returns how far the atmosphere has blended into a rainbow layout's, from 0 outside them to 1. */
    static float rainbow() {
        return rainbow;
    }

    /** Returns the current atmosphere's factor on the fog colour, so the fog under water darkens with the haze. */
    static double fogLight() {
        return atmosphere.fogLight();
    }

    /**
     * Returns the current atmosphere's fog light without the weather's dimming, for a sky that the clouds darken by
     * covering it.
     */
    static double skyLight() {
        return skyLight;
    }

    /** Returns the arena dimension's fog colour of the last frame, so fog volumes blend into the haze. */
    static float[] fogColor() {
        return fogColor;
    }
}
