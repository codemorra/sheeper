package de.codemorra.sheeper.client;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.function.Consumer;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.network.LightningWeatherPacket;
import de.codemorra.sheeper.util.ResourceLocations;
import de.codemorra.sheeper.world.LightningArenaBoundaryDrag;
import de.codemorra.sheeper.world.LightningWindField;
import de.codemorra.sheeper.world.LightningWindGust;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Local storm clouds, wind and rain, independent of boss render distance.
 */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class LightningWeatherVisuals {
    static final float ROD_FOG_COLOR = 0.025F;
    /** The rain's pale blue. */
    private static final float[] RAIN_COLOR = { 0.79F, 0.86F, 1 };
    /**
     * The rainbow layout's coloured rain (test values): blocks along the diagonal for one cycle of hues, so that
     * neighbouring cells share a colour instead of blending to grey, and its opacity relative to the plain rain.
     */
    private static final double RAINBOW_RAIN_CYCLE_BLOCKS = 48;
    private static final float RAINBOW_RAIN_OPACITY = 1.8F;
    private static final ResourceLocation RAIN = ResourceLocations.create("minecraft",
            "textures/environment/rain.png");
    /** The rain texture's drops in white, so that the vertex colour alone tints the rainbow layout's rain. */
    private static final ResourceLocation WHITE_RAIN = ResourceLocations.create(SheeperMod.MODID, "white_rain");
    private static boolean whiteRainFailed;
    private static final int CLOUD_SEGMENTS = 48;
    private static final int CLOUD_RINGS = 10;
    /** Upper bounds on a large cloud bank's mesh, which otherwise gets finer with its radius. */
    private static final int MAX_CLOUD_SEGMENTS = 160;
    private static final int MAX_CLOUD_RINGS = 48;
    /** The boss storm's bluish grey; a factor per channel on the cloud's shade. */
    static final float[] STORM_CLOUD_COLOR = { 0.8F, 0.92F, 1.15F };
    private static final int RAIN_SPACING = 2;
    private static ClientLevel snapshotLevel;
    private static List<LightningWeatherPacket.Arena> arenas = List.of();
    private static final LightningWindLines WIND_LINES = new LightningWindLines();
    private static List<LightningWindField> winds = List.of();
    private static long lastSnapshot;
    private static float weatherGain = 1;

    private LightningWeatherVisuals() {
    }

    public static void receive(LightningWeatherPacket packet) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && packet.dimension().equals(level.dimension().location())) {
            if (snapshotLevel != level) {
                WIND_LINES.clear();
            }
            snapshotLevel = level;
            arenas = packet.arenas();
            winds = packet.winds();
            lastSnapshot = level.getGameTime();
            LightningArenaBoundaryDrag.receive(packet.boundarySlowdownWidth(), packet.boundarySlowdownStrength());
        }
    }

    /** @return current storm snapshots for local movement prediction */
    public static List<LightningWeatherPacket.Arena> visibleArenas(Level level) {
        return hasSnapshot(level) ? arenas : List.of();
    }

    /** @return the wind fields shared by rendering and client movement prediction */
    public static List<LightningWindField> windFields(Level level) {
        return hasSnapshot(level) ? winds : List.of();
    }

    public static float intensity(Level level, BlockPos pos) {
        return intensity(level, pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
    }

    private static float intensity(Level level, double x, double y, double z) {
        if (!hasSnapshot(level)) {
            return 0;
        }
        float value = 0;
        for (var arena : arenas) {
            value = Math.max(value, arena.intensityAt(level.getGameTime(), x, y, z));
        }
        return value;
    }

    private static boolean hasSnapshot(Level level) {
        return level == snapshotLevel && !arenas.isEmpty() && level.getGameTime() - lastSnapshot <= 60;
    }

    /** Changes the distance fog color inside the arena without adjusting the fog range or lightmap. */
    @SubscribeEvent
    public static void tintRodFog(ViewportEvent.ComputeFogColor event) {
        ClientLevel level = Minecraft.getInstance().level;
        var camera = event.getCamera();
        if (level == null || !hasSnapshot(level) || camera.getFluidInCamera() != FogType.NONE) {
            return;
        }
        double time = level.getGameTime() + event.getPartialTick();
        Vec3 eye = camera.getPosition();
        float tint = 0;
        for (var arena : arenas) {
            tint = Math.max(tint, arena.rodDarknessAt(time) * localStormShade(arena, time, eye));
        }
        if (tint > 0) {
            event.setRed(Mth.lerp(tint, event.getRed(), ROD_FOG_COLOR));
            event.setGreen(Mth.lerp(tint, event.getGreen(), ROD_FOG_COLOR));
            event.setBlue(Mth.lerp(tint, event.getBlue(), ROD_FOG_COLOR));
        }
    }

    /**
     * Reduces the lightmap's skylight for a camera in the storm or under a lightning arena's clouded weather while
     * leaving block light to vanilla.
     */
    public static float stormSkylight(float vanilla, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        var viewer = mc.getCameraEntity();
        if (level == null || viewer == null || vanilla <= 0.32F || level.getSkyFlashTime() > 0) {
            return vanilla;
        }
        float shade = LightningArenaWeatherVisuals.skyShade(level);
        if (hasSnapshot(level)) {
            Vec3 eye = viewer.getEyePosition(partialTick);
            double time = level.getGameTime() + (double) partialTick;
            for (var arena : arenas) {
                shade = Math.max(shade, localStormShade(arena, time, eye));
            }
        }
        return Mth.lerp(shade, vanilla, 0.32F);
    }

    /** Blends at the open floor and ceiling as well as at the moving storm front. */
    private static float localStormShade(LightningWeatherPacket.Arena arena, double time, Vec3 eye) {
        double verticalInset = Math.min(eye.y - arena.minimumY(), arena.maximumY() - eye.y);
        float verticalBlend = (float) Mth.clamp(verticalInset / 2, 0, 1);
        return arena.intensityAt(time, eye.x, eye.y, eye.z) * verticalBlend;
    }

    static boolean hasEffects(ClientLevel level) {
        return hasSnapshot(level);
    }

    static void draw(ClientLevel level, Vec3 camera, float partialTick, boolean includeRain) {
        if (!hasEffects(level)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        double time = level.getGameTime() + (double) partialTick;
        double viewDistance = mc.options.getEffectiveRenderDistance() * 16.0;
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);

        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (var arena : arenas) {
            if (visible(arena, camera, time, viewDistance)) {
                drawClouds(buffer, arena, camera, time, arena.opacityAt(time), STORM_CLOUD_COLOR);
                WIND_LINES.drawFront(buffer, level, arena, camera, time);
                WIND_LINES.drawBoundary(buffer, level, arena, camera, time);
            }
        }
        for (LightningWindField field : winds) {
            WIND_LINES.draw(buffer, level, field, camera, time);
            for (LightningWindGust gust : field.gusts()) {
                drawGust(buffer, level, field, gust, camera, time);
            }
        }
        Tesselator.getInstance().end();

        if (includeRain) {
            drawRainColumns(mc, level, camera, time, viewDistance);
        }
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    /** Draws the arena's world-anchored rain with the active shaderpack's weather program. */
    static boolean drawShaderRain(ClientLevel level, Vec3 camera, float partialTick) {
        if (!hasEffects(level)) {
            return false;
        }
        Minecraft minecraft = Minecraft.getInstance();
        double time = level.getGameTime() + (double) partialTick;
        double viewDistance = minecraft.options.getEffectiveRenderDistance() * 16.0;
        return OptiFineWeather.draw(() -> drawRainColumns(minecraft, level, camera, time, viewDistance));
    }

    private static void drawRainColumns(Minecraft minecraft, ClientLevel level, Vec3 camera, double time,
            double viewDistance) {
        drawRainPass(minecraft, false, buffer -> {
            for (var arena : arenas) {
                if (visible(arena, camera, time, viewDistance)) {
                    drawRain(buffer, level, arena, camera, time, 1, Double.POSITIVE_INFINITY, false);
                }
            }
        });
    }

    /** Uses the same vertex layout and texture as Minecraft's weather pass. */
    /**
     * Draws rain quads in the particle format with the rain texture and the light map.
     *
     * @param white whether to use the rain texture's drops in white, for rain tinted by its vertex colour alone
     * @param rain adds the quads to the buffer
     */
    static void drawRainPass(Minecraft minecraft, boolean white, Consumer<BufferBuilder> rain) {
        var lightmap = minecraft.gameRenderer.lightTexture();
        lightmap.turnOnLightLayer();
        try {
            RenderSystem.setShader(GameRenderer::getParticleShader);
            RenderSystem.setShaderTexture(0, white ? whiteRain(minecraft) : RAIN);
            Tesselator tesselator = Tesselator.getInstance();
            BufferBuilder buffer = tesselator.getBuilder();
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
            rain.accept(buffer);
            tesselator.end();
        } finally {
            lightmap.turnOffLightLayer();
        }
    }

    /**
     * Returns the rain texture with its drops turned white, made once from the current rain texture so that resource
     * packs apply; the plain rain texture if it cannot be read.
     */
    private static ResourceLocation whiteRain(Minecraft minecraft) {
        var textures = minecraft.getTextureManager();
        if (whiteRainFailed) {
            return RAIN;
        }
        if (textures.getTexture(WHITE_RAIN, null) != null) {
            return WHITE_RAIN;
        }
        var resource = minecraft.getResourceManager().getResource(RAIN);
        if (resource.isEmpty()) {
            SheeperMod.LOGGER.warn("Rain texture {} not found; the rainbow rain stays blue", RAIN);
            whiteRainFailed = true;
            return RAIN;
        }
        try (InputStream stream = resource.get().open()) {
            NativeImage image = NativeImage.read(stream);
            for (int x = 0; x < image.getWidth(); x++) {
                for (int y = 0; y < image.getHeight(); y++) {
                    // Keeps each pixel's alpha and makes its colour white (the pixels are ABGR).
                    image.setPixelRGBA(x, y, image.getPixelRGBA(x, y) | 0x00FFFFFF);
                }
            }
            textures.register(WHITE_RAIN, new DynamicTexture(image));
        } catch (IOException e) {
            SheeperMod.LOGGER.warn("Could not read rain texture {}; the rainbow rain stays blue", RAIN, e);
            whiteRainFailed = true;
            return RAIN;
        }
        return WHITE_RAIN;
    }

    private static boolean visible(LightningWeatherPacket.Arena arena, Vec3 camera, double time, double viewDistance) {
        Vec3 center = Vec3.atBottomCenterOf(arena.center());
        double radius = arena.radiusAt(time);
        return radius >= 0.1
                && Math.hypot(center.x - camera.x, center.z - camera.z) <= radius + viewDistance;
    }

    /** Draws staggered translucent ribbons above the ground. */
    private static void drawGust(BufferBuilder buffer, ClientLevel level, LightningWindField field,
            LightningWindGust gust, Vec3 camera, double time) {
        float opacity = gust.opacityAt(time);
        Vec3 center = gust.centerAt(field, time);
        if (opacity <= 0 || camera.distanceToSqr(center) > 48 * 48) {
            return;
        }
        int ribbons = switch (gust.size()) {
            case MEDIUM -> 3;
            case LARGE -> 4;
        };
        Vec3 direction = field.directionAt(time);
        float crestOpacity = opacity * (0.22F + (ribbons - 2) * 0.08F);
        double separation = gust.wakeLength(time) * 0.75 / (ribbons - 1);
        for (int ribbon = 0; ribbon < ribbons; ribbon++) {
            Vec3 crest = center.subtract(direction.scale(ribbon * separation));
            drawGustRibbon(buffer, level, field, gust, camera, crest, direction, ribbon, crestOpacity, time);
        }
    }

    /** Breaks the ribbon at terrain changes and fades its edges into the rain. */
    private static void drawGustRibbon(BufferBuilder buffer, ClientLevel level, LightningWindField field,
            LightningWindGust gust, Vec3 camera, Vec3 crest, Vec3 direction, int ribbon, float opacity, double time) {
        Vec3 side = new Vec3(-direction.z, 0, direction.x);
        double width = gust.width() * (1 - ribbon * 0.13);
        double halfHeight = 0.058 + width * 0.012;
        double baseHeight = 0.36 + ribbon * 0.40;
        Vec3 previous = null;
        float previousAlpha = 0;
        for (int index = 0; index <= 12; index++) {
            double across = index / 6.0 - 1;
            Vec3 sample = crest.add(side.scale(across * width / 2))
                    .add(direction.scale(gust.bend(across) + ribbon * 0.075 * Math.sin(across * 4)));
            double floor = gust.groundAt(level, field, sample);
            double height = floor + baseHeight + 0.14 * Math.cos(across * 4.2 + ribbon * 0.6);
            float intensity = field.arena().intensityAt(time, sample.x, height + halfHeight, sample.z);
            if (!Double.isFinite(height) || intensity <= 0) {
                previous = null;
                continue;
            }
            BlockPos pos = new BlockPos(sample.x, height, sample.z);
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                previous = null;
                continue;
            }
            Vec3 point = new Vec3(sample.x, height, sample.z).subtract(camera);
            float alpha = opacity * intensity * (float) ((1 - across * across) * (1 - ribbon * 0.10));
            if (previous != null && Math.abs(previous.y - point.y) < 0.7) {
                gustVertex(buffer, previous, -halfHeight, 0);
                gustVertex(buffer, point, -halfHeight, 0);
                gustVertex(buffer, point, 0, alpha);
                gustVertex(buffer, previous, 0, previousAlpha);
                gustVertex(buffer, previous, 0, previousAlpha);
                gustVertex(buffer, point, 0, alpha);
                gustVertex(buffer, point, halfHeight, 0);
                gustVertex(buffer, previous, halfHeight, 0);
            }
            previous = point;
            previousAlpha = alpha;
        }
    }

    private static void gustVertex(BufferBuilder buffer, Vec3 point, double height, float alpha) {
        buffer.vertex((float) point.x, (float) (point.y + height), (float) point.z)
                .color(0.76F, 0.84F, 0.91F, alpha).endVertex();
    }

    /**
     * Draws a closed, flattened cloud bank. Rings meet around its curved sides
     * so the underside and top stay connected from every viewing height.
     */
    static void drawClouds(BufferBuilder buffer, LightningWeatherPacket.Arena arena,
            Vec3 camera, double time, float stormOpacity, float[] color) {
        double halfHeight = arena.cloudHalfHeight();
        Vec3 center = new Vec3(arena.center().getX() + 0.5, arena.cloudCenterY(),
                arena.center().getZ() + 0.5).subtract(camera);
        double radius = arena.radiusAt(time);
        // Shading is only sampled at the vertices: long faces on a wide bank would show the rings' spokes as a fan.
        int rings = Mth.clamp(Mth.ceil(radius / 3), CLOUD_RINGS, MAX_CLOUD_RINGS);
        int segments = Mth.clamp(Mth.ceil(Math.PI * 2 * radius / 5), CLOUD_SEGMENTS, MAX_CLOUD_SEGMENTS);
        for (int ring = 0; ring < rings; ring++) {
            double upper = Math.PI * (0.5 - (double) ring / rings);
            double lower = Math.PI * (0.5 - (double) (ring + 1) / rings);
            double upperRadius = radius * Math.cos(upper);
            double lowerRadius = radius * Math.cos(lower);
            double upperHeight = Math.sin(upper);
            double lowerHeight = Math.sin(lower);
            for (int segment = 0; segment < segments; segment++) {
                double a = Math.PI * 2 * segment / segments;
                double b = Math.PI * 2 * (segment + 1) / segments;
                cloudVertex(buffer, center, upperRadius, a, upperHeight, halfHeight, time, stormOpacity, color);
                cloudVertex(buffer, center, lowerRadius, a, lowerHeight, halfHeight, time, stormOpacity, color);
                cloudVertex(buffer, center, lowerRadius, b, lowerHeight, halfHeight, time, stormOpacity, color);
                cloudVertex(buffer, center, upperRadius, b, upperHeight, halfHeight, time, stormOpacity, color);
            }
        }
    }

    private static void cloudVertex(BufferBuilder buffer, Vec3 center,
            double radius, double angle, double height, double halfHeight, double time, float stormOpacity,
            float[] color) {
        double x = Math.cos(angle) * radius;
        double z = Math.sin(angle) * radius;
        double variation = LightningWeatherPacket.Arena.cloudVariation(x, z, time);
        double y = center.y + halfHeight * (variation * 0.5 + height * (1 + variation * 0.2));
        float shade = (float) (0.23 + variation * 0.06 + height * 0.05);
        float opacity = (float) (0.56 + variation * 0.09 + Math.abs(height) * 0.14) * stormOpacity;
        buffer.vertex((float) (center.x + x), (float) y, (float) (center.z + z))
                .color(shade * color[0], shade * color[1], shade * color[2], opacity).endVertex();
    }

    /**
     * Distributes rain between the terrain and the cloud bank. Each cell has a fixed
     * offset and orientation to break up straight sightlines through the rain.
     *
     * @param gain factor on the rain's opacity
     * @param reach horizontal distance from the camera beyond which no rain is drawn
     * @param colourful whether the rain shows rainbow bands across the arena, as in the rainbow layout, instead of
     *        the rain's pale blue
     */
    static void drawRain(BufferBuilder buffer, ClientLevel level, LightningWeatherPacket.Arena arena, Vec3 camera,
            double time, float gain, double reach, boolean colourful) {
        double radius = arena.radiusAt(time);
        double centerX = arena.center().getX() + 0.5;
        double centerZ = arena.center().getZ() + 0.5;
        int extent = Mth.ceil(radius / RAIN_SPACING + 0.5);
        int minX = (int) Math.max(-extent, Math.floor((camera.x - reach - centerX) / RAIN_SPACING));
        int maxX = (int) Math.min(extent, Math.ceil((camera.x + reach - centerX) / RAIN_SPACING));
        int minZ = (int) Math.max(-extent, Math.floor((camera.z - reach - centerZ) / RAIN_SPACING));
        int maxZ = (int) Math.min(extent, Math.ceil((camera.z + reach - centerZ) / RAIN_SPACING));
        for (int dx = minX; dx <= maxX; dx++) {
            for (int dz = minZ; dz <= maxZ; dz++) {
                int cellX = arena.center().getX() + dx * RAIN_SPACING;
                int cellZ = arena.center().getZ() + dz * RAIN_SPACING;
                long pattern = RandomSupport.mixStafford13(BlockPos.asLong(cellX, 0, cellZ));
                double x = cellX + 0.5 + (rainVariation(pattern) - 0.5) * 1.8;
                double z = cellZ + 0.5 + (rainVariation(pattern >>> 8) - 0.5) * 1.8;
                float strength = arena.columnIntensityAt(time, x, z);
                int blockX = Mth.floor(x);
                int blockZ = Mth.floor(z);
                if (strength <= 0 || !level.getChunkSource().hasChunk(blockX >> 4, blockZ >> 4)) {
                    continue;
                }
                double top = arena.cloudStrikeY(x, z, time);
                int floor = Math.max(arena.minimumY(), level.getHeight(Heightmap.Types.MOTION_BLOCKING, blockX, blockZ));
                if (floor >= top) {
                    continue;
                }

                float alpha = Math.min(1, strength * 0.40F * gain * (colourful ? RAINBOW_RAIN_OPACITY : 1));
                int light = LevelRenderer.getLightColor(level, new BlockPos(blockX, floor, blockZ));
                double edge = radius - Math.hypot(x - centerX, z - centerZ);
                double halfWidth = Math.min(0.85, edge);
                double downwind = Math.min((top - floor) * 0.20, edge - halfWidth);
                float scroll = (float) (time % 800) * 0.12F + rainVariation(pattern >>> 16);
                float bottomV = floor * 0.25F + scroll;
                float topV = (float) top * 0.25F + scroll;
                double angle = rainVariation(pattern >>> 24) * Math.PI / 2;
                double wx = Math.cos(angle) * halfWidth;
                double wz = Math.sin(angle) * halfWidth;
                float[] color = colourful ? rainbowRain(x, z) : RAIN_COLOR;
                // Crossed vertical planes are visible from both sides and do not rotate with the camera.
                rainPlane(buffer, x - camera.x, z - camera.z, floor - camera.y, top - camera.y,
                        downwind, wx, wz, bottomV, topV, alpha, light, color);
                rainPlane(buffer, x - camera.x, z - camera.z, floor - camera.y, top - camera.y,
                        downwind, -wz, wx, bottomV, topV, alpha, light, color);
            }
        }
    }

    /** Extracts one independent fraction from the cell's stable hash. */
    private static float rainVariation(long bits) {
        return (bits & 255) / 256.0F;
    }

    private static void rainPlane(BufferBuilder buffer, double x, double z, double bottom,
            double top, double slant, double wx, double wz, float bottomV, float topV, float alpha, int light,
            float[] color) {
        double topX = x - slant * 0.91;
        double topZ = z - slant * 0.41;
        rainVertex(buffer, topX - wx, top, topZ - wz, 0, topV, alpha, light, color);
        rainVertex(buffer, topX + wx, top, topZ + wz, 1, topV, alpha, light, color);
        rainVertex(buffer, x + wx, bottom, z + wz, 1, bottomV, alpha, light, color);
        rainVertex(buffer, x - wx, bottom, z - wz, 0, bottomV, alpha, light, color);
    }

    private static void rainVertex(BufferBuilder buffer, double x, double y, double z,
            float u, float v, float alpha, int light, float[] color) {
        buffer.vertex((float) x, (float) y, (float) z)
                .uv(u, v).color(color[0], color[1], color[2], alpha).uv2(light).endVertex();
    }

    /** Returns the fully saturated rainbow hue of rain at a position, in bands across the arena. */
    private static float[] rainbowRain(double x, double z) {
        float hue = (float) Mth.frac((x + z) / RAINBOW_RAIN_CYCLE_BLOCKS);
        int rgb = Mth.hsvToRgb(hue, 1, 1);
        return new float[] { (rgb >> 16 & 0xFF) / 255.0F, (rgb >> 8 & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F };
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.level == null || mc.isPaused()) {
            return;
        }
        ClientLevel level = mc.level;
        if (!hasSnapshot(level)) {
            WIND_LINES.clear();
            weatherGain = 1;
            return;
        }
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        updateQuietWeather(level, camera);
        WIND_LINES.tick(level, arenas, winds, camera);
        float strength = intensity(level, camera.x, camera.y, camera.z);
        // Splashes are also visible from outside, unlike the listener-local rain sound.
        for (int index = 0; index < 20; index++) {
            int x = Mth.floor(camera.x) + level.random.nextInt(25) - 12;
            int z = Mth.floor(camera.z) + level.random.nextInt(25) - 12;
            if (!level.getChunkSource().hasChunk(x >> 4, z >> 4)) {
                continue;
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            if (Math.abs(y - camera.y) < 12
                    && level.random.nextFloat() < intensity(level, x + 0.5, y + 0.1, z + 0.5)) {
                level.addParticle(ParticleTypes.RAIN, x + level.random.nextDouble(), y + 0.1D,
                        z + level.random.nextDouble(), 0, 0, 0);
            }
        }
        if (strength > 0.1F && level.getGameTime() % 30 == 0) {
            boolean sheltered = !level.canSeeSky(new BlockPos(camera));
            level.playLocalSound(camera.x, camera.y, camera.z,
                    sheltered ? SoundEvents.WEATHER_RAIN_ABOVE : SoundEvents.WEATHER_RAIN,
                    SoundSource.WEATHER, strength * (sheltered ? 0.2F : 0.4F), sheltered ? 0.5F : 1.0F, false);
        }
    }

    /** Lowers ongoing rain and thunder without restarting either sample. */
    private static void updateQuietWeather(ClientLevel level, Vec3 camera) {
        long time = level.getGameTime();
        float target = 1;
        for (var arena : arenas) {
            if (arena.quiet() && arena.intensityAt(time, camera.x, camera.y, camera.z) > 0) {
                target = Math.min(target, arena.weatherGainAt(time));
            }
        }
        weatherGain = Mth.approach(weatherGain, target, 0.25F);
    }

    @SubscribeEvent
    public static void adjustWeatherVolume(PlaySoundEvent event) {
        var sound = event.getSound();
        if (sound != null && sound.getSource() == SoundSource.WEATHER && !(sound instanceof StormWeatherSound)) {
            var location = sound.getLocation();
            if (location.equals(SoundEvents.WEATHER_RAIN.getLocation())
                    || location.equals(SoundEvents.WEATHER_RAIN_ABOVE.getLocation())
                    || location.equals(SoundEvents.LIGHTNING_BOLT_THUNDER.getLocation())) {
                event.setSound(new StormWeatherSound(sound));
            }
        }
    }

    /** Lets the sound engine update the volume of a weather sample already in progress. */
    private static final class StormWeatherSound extends SimpleSoundInstance implements TickableSoundInstance {
        private final SoundInstance original;

        StormWeatherSound(SoundInstance sound) {
            super(sound.getLocation(), sound.getSource(), 1, 1, RandomSource.create(),
                    sound.isLooping(), sound.getDelay(), sound.getAttenuation(), sound.getX(), sound.getY(), sound.getZ(),
                    sound.isRelative());
            original = sound;
        }

        @Override
        public WeighedSoundEvents resolve(SoundManager manager) {
            // Forge fires PlaySoundEvent before Minecraft picks the actual sound sample.
            WeighedSoundEvents event = original.resolve(manager);
            sound = original.getSound();
            return event;
        }

        @Override
        public float getVolume() {
            return original.getVolume() * weatherGain;
        }

        @Override
        public float getPitch() {
            return original.getPitch();
        }

        @Override
        public void tick() {
            // The engine samples getVolume after each tick, including during the calm phase.
        }

        @Override
        public boolean isStopped() {
            return false;
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        arenas = List.of();
        winds = List.of();
        WIND_LINES.clear();
        snapshotLevel = null;
        weatherGain = 1;
    }
}
