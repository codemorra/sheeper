package de.codemorra.sheeper.client;

import java.util.Objects;

import javax.annotation.Nullable;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.network.LightningWeatherPacket;
import de.codemorra.sheeper.world.arena.ArenaAtmosphere;
import de.codemorra.sheeper.world.arena.ArenaBoundary;
import de.codemorra.sheeper.world.arena.ArenaConfinement;
import de.codemorra.sheeper.world.arena.LightningArenaVariant;
import de.codemorra.sheeper.world.arena.LightningArenaWeather;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Shows the weather stage of the lightning arena the local player is in with the parts of the boss storm: a cloud
 * cover with darker light and a grey haze, rain and the sound of wind, each with its own strength that blends over
 * about ten seconds. The desert gets an orange sandstorm haze instead of rain, the void neither clouds nor rain. The
 * wind has no lines or gusts here: the boss fight will show them along its own wind direction. The storm stage's
 * strikes come from the server.
 */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class LightningArenaWeatherVisuals {
    /** Share of a part's full strength gained or lost per tick: about ten seconds from none to full. */
    private static final float BLEND_PER_TICK = 1 / 200.0F;
    /** Horizontal distance from the camera within which rain is drawn; the haze hides anything farther. */
    private static final double RAIN_REACH = 48;
    /** Height of the arena's floor level below its ceiling; the sky's snapshot is centred there. */
    private static final int FLOOR_BELOW_CEILING = 24;
    /** Height of the forest's cloud cover above the ceiling: among its higher peaks (test value). */
    private static final int FOREST_CLOUDS_ABOVE_CEILING = 28;
    /** Height of the other layouts' cloud cover above the ceiling (test value). */
    private static final int CLOUDS_ABOVE_CEILING = 8;
    /** The desert's clouds: the storm's grey with a slight beige cast instead of its blue (test values). */
    private static final float[] DESERT_CLOUD_COLOR = { 1.0F, 0.93F, 0.84F };
    /** Share by which the cloud cover darkens the haze's colour in the fog at the arena's edge (test value). */
    private static final float EDGE_CLOUD_SHADE = 0.45F;
    /** Share of the forest's ground mist that the rain takes away; the wind takes the rest (test value). */
    private static final float MIST_LOST_TO_RAIN = 0.6F;
    /** Share by which the cloud cover moves the skylight to the boss storm's darkness (test value). */
    private static final float CLOUD_SHADE = 0.55F;
    /** Share by which the sandstorm moves the skylight to the boss storm's darkness (test value). */
    private static final float SAND_SHADE = 0.2F;
    /** Overcast: a denser, darker grey haze and a slightly cool, dimmer light (test values). */
    private static final ArenaAtmosphere OVERCAST = new ArenaAtmosphere(new Vec3(0.86, 0.9, 0.96),
            new Vec3(0.88, 0.9, 0.95), 0.7, 0.62, 0.2);
    /** Sandstorm: a dense, slightly orange haze and a warmer light (test values). */
    private static final ArenaAtmosphere SANDSTORM = new ArenaAtmosphere(new Vec3(1.0, 0.76, 0.5),
            new Vec3(1.0, 0.92, 0.8), 1.5, 0.85, 0.22);
    private static final float RAIN_VOLUME = 0.4F;
    private static final float WIND_VOLUME = 0.22F;

    private static ClientLevel weatherLevel;
    @Nullable
    private static ArenaBoundary weatherBoundary;
    /** The arena's sky as a boss storm snapshot that is always fully built; null outside every lightning arena. */
    @Nullable
    private static LightningWeatherPacket.Arena sky;
    private static float clouds;
    private static float rain;
    private static float sand;
    private static float wind;
    @Nullable
    private static WindSound windSound;

    private LightningArenaWeatherVisuals() {
    }

    /** The strength of each part for a stage and layout, each 0 or 1. */
    private record Parts(float clouds, float rain, float sand, float wind) {
        static final Parts NONE = new Parts(0, 0, 0, 0);

        static Parts of(@Nullable LightningArenaVariant layout, LightningArenaWeather stage) {
            if (layout == null) {
                return NONE;
            }
            float wind = reached(stage, LightningArenaWeather.WIND);
            return switch (layout) {
                // The void has no clouds to darken and no rain; its boss will skip those stages.
                case VOID -> new Parts(0, 0, 0, wind);
                case DESERT -> new Parts(reached(stage, LightningArenaWeather.DARKENED), 0,
                        reached(stage, LightningArenaWeather.RAIN), wind);
                case FOREST, ISLAND, RAINBOW -> new Parts(reached(stage, LightningArenaWeather.DARKENED),
                        reached(stage, LightningArenaWeather.RAIN), 0, wind);
            };
        }

        private static float reached(LightningArenaWeather stage, LightningArenaWeather from) {
            return stage.compareTo(from) >= 0 ? 1 : 0;
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || minecraft.isPaused()) {
            return;
        }
        ClientLevel level = minecraft.level;
        boolean inArenas = level != null && SheeperArenas.DIMENSION.equals(level.dimension());
        ArenaBoundary boundary = inArenas ? ArenaConfinement.clientBoundary() : null;
        LightningArenaVariant layout = boundary == null ? null : LightningArenaWeather.clientLayout();
        Parts target = Parts.of(layout, LightningArenaWeather.client());
        if (level != weatherLevel || !Objects.equals(boundary, weatherBoundary)) {
            // Entering, leaving or changing arenas shows the new arena's weather at once instead of blending into it.
            weatherLevel = level;
            weatherBoundary = boundary;
            sky = boundary == null || layout == null ? null : skyOver(boundary, layout);
            clouds = target.clouds();
            rain = target.rain();
            sand = target.sand();
            wind = target.wind();
        } else {
            clouds = Mth.approach(clouds, target.clouds(), BLEND_PER_TICK);
            rain = Mth.approach(rain, target.rain(), BLEND_PER_TICK);
            sand = Mth.approach(sand, target.sand(), BLEND_PER_TICK);
            wind = Mth.approach(wind, target.wind(), BLEND_PER_TICK);
        }
        if (inArenas) {
            // Shader packs light the world by the sun and the level's rain and leave the lightmap, which the weather
            // darkens, aside: they see the cloud cover as rain. The server never rains in the arenas, which have no
            // skylight, so the client's level is free to carry it; the arenas' own rain and sky ignore it.
            level.setRainLevel(layout != null && ShaderPacks.inUse() ? clouds : 0);
        }
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        float exposure = sky == null ? 0 : sky.intensityAt(level.getGameTime(), camera.x, camera.y, camera.z);
        WindSound.update(minecraft, wind * exposure * WIND_VOLUME);
        if (sky == null) {
            return;
        }
        tickRain(level, camera, exposure);
    }

    /** Covers the arena's footprint up to its edges, with the clouds above its ceiling, in the forest at its peaks. */
    private static LightningWeatherPacket.Arena skyOver(ArenaBoundary boundary, LightningArenaVariant layout) {
        int ceiling = boundary.ceiling();
        BlockPos center = new BlockPos((boundary.minX() + boundary.maxX()) >> 1, ceiling - FLOOR_BELOW_CEILING,
                (boundary.minZ() + boundary.maxZ()) >> 1);
        double radius = (Math.min(boundary.maxX() - boundary.minX(), boundary.maxZ() - boundary.minZ()) + 1) / 2.0;
        int clouds = ceiling + (layout == LightningArenaVariant.FOREST
                ? FOREST_CLOUDS_ABOVE_CEILING : CLOUDS_ABOVE_CEILING);
        return new LightningWeatherPacket.Arena(center, radius, boundary.originY(), clouds, 0, 0, 0, 0);
    }

    /** Splashes on the ground around the camera and the rain sound, both as strong as the rain. */
    private static void tickRain(ClientLevel level, Vec3 camera, float exposure) {
        if (rain <= 0) {
            return;
        }
        long now = level.getGameTime();
        for (int index = 0; index < 20; index++) {
            int x = Mth.floor(camera.x) + level.random.nextInt(25) - 12;
            int z = Mth.floor(camera.z) + level.random.nextInt(25) - 12;
            if (!level.getChunkSource().hasChunk(x >> 4, z >> 4)) {
                continue;
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            if (Math.abs(y - camera.y) < 12
                    && level.random.nextFloat() < rain * sky.intensityAt(now, x + 0.5, y + 0.1, z + 0.5)) {
                level.addParticle(ParticleTypes.RAIN, x + level.random.nextDouble(), y + 0.1D,
                        z + level.random.nextDouble(), 0, 0, 0);
            }
        }
        float strength = rain * exposure;
        if (strength > 0.1F && now % 30 == 0) {
            boolean sheltered = !level.canSeeSky(new BlockPos(camera));
            level.playLocalSound(camera.x, camera.y, camera.z,
                    sheltered ? SoundEvents.WEATHER_RAIN_ABOVE : SoundEvents.WEATHER_RAIN, SoundSource.WEATHER,
                    strength * (sheltered ? 0.5F : 1) * RAIN_VOLUME, sheltered ? 0.5F : 1.0F, false);
        }
    }

    /**
     * Returns the share by which the weather darkens the skylight, from 0 to 1; caves keep their darkness, because
     * the skylight does not reach them.
     */
    static float skyShade(ClientLevel level) {
        return level == weatherLevel ? clouds * CLOUD_SHADE + sand * SAND_SHADE : 0;
    }

    /**
     * Returns an arena's atmosphere under the current weather: hazier, greyer and dimmer under the clouds, orange and
     * dense in the sandstorm.
     */
    static ArenaAtmosphere weathered(ArenaAtmosphere atmosphere) {
        return atmosphere.lerp(OVERCAST, clouds).lerp(SANDSTORM, sand);
    }

    /**
     * Returns the factor by which the cloud cover darkens the upper fog at the arena's edge, from 1 without clouds; it
     * comes on top of the haze's own darkening, so the edge comes nearer to the dark clouds above it.
     */
    static float edgeLight(ClientLevel level) {
        return level == weatherLevel ? 1 - EDGE_CLOUD_SHADE * clouds : 1;
    }

    /** Returns the share of the forest's ground mist that the weather leaves: less in the rain, none in the wind. */
    static float groundMist(ClientLevel level) {
        return level == weatherLevel ? (1 - MIST_LOST_TO_RAIN * rain) * (1 - wind) : 1;
    }

    /**
     * Returns the height of the cloud cover's animated midline over a column, where its lightning starts.
     *
     * @return the height, or NaN outside every lightning arena with clouds
     */
    public static double cloudStrikeY(ClientLevel level, double x, double z) {
        return level == weatherLevel && sky != null ? sky.cloudStrikeY(x, z, level.getGameTime()) : Double.NaN;
    }

    /** Returns the cloud cover's share, from 0 when sunny to 1 once darkened; 0 outside every lightning arena. */
    static float cloudCover(ClientLevel level) {
        return level == weatherLevel ? clouds : 0;
    }

    /** Returns the share of the sky left clear, from 1 when sunny to 0 under the full cloud cover or sandstorm. */
    static float clearSky(ClientLevel level) {
        return level == weatherLevel ? (1 - clouds) * (1 - sand) : 0;
    }

    /** Returns how far the weather has turned from sunny, from 0 to 1: the strongest of rain, sandstorm and wind. */
    static float storminess(ClientLevel level) {
        return level == weatherLevel ? Math.max(rain, Math.max(sand, wind)) : 0;
    }

    static boolean hasEffects(ClientLevel level) {
        return level == weatherLevel && sky != null && (clouds > 0 || rain > 0);
    }

    /** Draws the clouds and, unless a shader pack draws it in its weather pass, the rain. */
    static void draw(ClientLevel level, Vec3 camera, float partialTick, boolean includeRain) {
        if (!hasEffects(level)) {
            return;
        }
        double time = level.getGameTime() + (double) partialTick;
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        if (clouds > 0) {
            LightningWeatherVisuals.drawClouds(buffer, sky, camera, time, clouds,
                    LightningArenaWeather.clientLayout() == LightningArenaVariant.DESERT
                            ? DESERT_CLOUD_COLOR : LightningWeatherVisuals.STORM_CLOUD_COLOR);
        }
        Tesselator.getInstance().end();
        if (includeRain) {
            drawRain(level, camera, time);
        }
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    /** Draws the rain with the active shader pack's weather program. */
    static boolean drawShaderRain(ClientLevel level, Vec3 camera, float partialTick) {
        if (!hasEffects(level) || rain <= 0) {
            return false;
        }
        double time = level.getGameTime() + (double) partialTick;
        return OptiFineWeather.draw(() -> drawRain(level, camera, time));
    }

    private static void drawRain(ClientLevel level, Vec3 camera, double time) {
        if (rain > 0) {
            boolean colourful = LightningArenaWeather.clientLayout() == LightningArenaVariant.RAINBOW;
            LightningWeatherVisuals.drawRainPass(Minecraft.getInstance(), colourful,
                    buffer -> LightningWeatherVisuals.drawRain(buffer, level, sky, camera, time, rain, RAIN_REACH,
                            colourful));
        }
    }

    /** A wind loop that follows the listener, as loud as the wind where the camera is. */
    private static final class WindSound extends AbstractTickableSoundInstance {
        private float targetVolume;

        private WindSound() {
            super(SoundEvents.ELYTRA_FLYING, SoundSource.WEATHER, RandomSource.create());
            looping = true;
            relative = true;
            volume = 0;
            pitch = 0.55F;
            attenuation = SoundInstance.Attenuation.NONE;
        }

        static void update(Minecraft minecraft, float target) {
            WindSound sound = windSound;
            if (sound != null && (sound.isStopped() || !minecraft.getSoundManager().isActive(sound))) {
                sound = null;
            }
            if (sound == null && target > 0.005F) {
                sound = new WindSound();
                minecraft.getSoundManager().play(sound);
            }
            if (sound != null) {
                sound.targetVolume = target;
            }
            windSound = sound;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            volume = Mth.lerp(0.2F, volume, targetVolume);
            if (targetVolume == 0 && volume < 0.005F) {
                stop();
            }
        }
    }
}
