package de.codemorra.sheeper.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.world.arena.ArenaBiomes;
import de.codemorra.sheeper.world.arena.ArenaCave;
import de.codemorra.sheeper.world.arena.ArenaConfinement;
import de.codemorra.sheeper.world.arena.LightningArenaVariant;
import de.codemorra.sheeper.world.arena.LightningArenaWeather;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The soundscape of the arena the camera is in, from vanilla sounds only: quiet loops that follow the listener and
 * single sounds now and then around the camera, in the ambient sound category, quieter in the portal cave. Lava
 * arenas take theirs from their biomes, apart from the void; the lightning layouts share one biome, so theirs come
 * from here, and fade as the weather takes over. The void sounds the same for lava and lightning. The rainbow layouts
 * of all three elements have no ambience but their melody ({@link RainbowMusic}), which the weather does not mask, and
 * not even vanilla's underwater sounds.
 * Water arenas sound by layout under the water, alike above it, and only of muffled water in the portal room.
 */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ArenaAmbience {
    /** Share of the soundscape that the full weather masks, so rain, wind and thunder carry the storm. */
    private static final float STORM_MASK = 0.7F;
    /** Share of the soundscape left in the portal cave, reached over this many blocks into it (test values). */
    private static final float CAVE_SHARE = 0.3F;
    private static final double CAVE_FADE = 4;

    /** A sound played over and over, at this volume and pitch. */
    private record Loop(SoundEvent sound, float volume, float pitch) {
    }

    /**
     * A sound played now and then: with this chance per tick, at this volume, at a pitch up to the spread around its
     * own, within this horizontal distance of the camera. Sounds up to full volume fade out 16 blocks away, so the
     * distance stays well below that.
     */
    private record Addition(SoundEvent sound, float chance, float volume, float pitch, float pitchSpread,
            double distance) {
    }

    /**
     * The loops and single sounds of an arena or a part of it, and the loops that only the portal cave plays, in
     * place of the rest that it mutes.
     */
    private record Soundscape(List<Loop> loops, List<Addition> additions, List<Loop> caveLoops) {
        static final Soundscape NONE = new Soundscape(List.of(), List.of());

        Soundscape(List<Loop> loops, List<Addition> additions) {
            this(loops, additions, List.of());
        }
    }

    // Test values throughout.
    /** Forest: a light breeze; no birds, as vanilla has none. */
    private static final Soundscape FOREST = new Soundscape(
            List.of(new Loop(SoundEvents.ELYTRA_FLYING, 0.05F, 0.4F)), List.of());
    /** Island: a sea breeze. */
    private static final Soundscape ISLAND = new Soundscape(
            List.of(new Loop(SoundEvents.ELYTRA_FLYING, 0.07F, 0.5F)), List.of());
    /** Desert: a dry, steady wind. */
    private static final Soundscape DESERT = new Soundscape(
            List.of(new Loop(SoundEvents.ELYTRA_FLYING, 0.1F, 0.6F)), List.of());
    /**
     * Void, of lava, lightning and water alike: silence, without the element's own sounds, broken now and then by an eerie
     * cave sound; the weather stages bring their own sounds.
     */
    private static final Soundscape VOID = new Soundscape(List.of(),
            List.of(new Addition(SoundEvents.AMBIENT_CAVE, 0.0025F, 0.5F, 0.9F, 0.15F, 10)));

    /** Water arenas: in the portal room only the water's muffled rush, as heard through the rock. */
    private static final List<Loop> WATER_CAVE = List.of(new Loop(SoundEvents.AMBIENT_UNDERWATER_LOOP, 0.12F, 0.6F));
    /** Above the water of every layout: drops falling into it and water lapping at the walls. */
    private static final List<Addition> ABOVE_WATER = List.of(
            new Addition(SoundEvents.POINTED_DRIPSTONE_DRIP_WATER_INTO_CAULDRON, 0.015F, 0.3F, 1.0F, 0.2F, 10),
            new Addition(SoundEvents.WATER_AMBIENT, 0.02F, 0.2F, 0.8F, 0.15F, 10));
    /** Reef under water: a soft ripple of the current, on top of vanilla's underwater sounds. */
    private static final Soundscape REEF_UNDER = new Soundscape(List.of(),
            List.of(new Addition(SoundEvents.WATER_AMBIENT, 0.01F, 0.25F, 0.6F, 0.1F, 8)), WATER_CAVE);
    /** Reef above the water: the wind through the roof's holes. */
    private static final Soundscape REEF_ABOVE = new Soundscape(
            List.of(new Loop(SoundEvents.ELYTRA_FLYING, 0.04F, 0.45F)), ABOVE_WATER, WATER_CAVE);
    /** Sunken hall under water: a metal groan now and then. */
    private static final Soundscape HALL_UNDER = new Soundscape(List.of(),
            List.of(new Addition(SoundEvents.IRON_DOOR_CLOSE, 0.0015F, 0.2F, 0.5F, 0.1F, 10)), WATER_CAVE);
    /** Grotto under water: a hollow rumble now and then. */
    private static final Soundscape GROTTO_UNDER = new Soundscape(List.of(),
            List.of(new Addition(SoundEvents.AMBIENT_CAVE, 0.0015F, 0.35F, 0.5F, 0.1F, 10)), WATER_CAVE);
    private static final Soundscape WATER_ABOVE = new Soundscape(List.of(), ABOVE_WATER, WATER_CAVE);

    /** What vanilla plays under water in every biome: a rush, and now and then a single sound, some of them eerie. */
    private static final Set<ResourceLocation> VANILLA_UNDERWATER = Set.of(
            SoundEvents.AMBIENT_UNDERWATER_LOOP.getLocation(),
            SoundEvents.AMBIENT_UNDERWATER_LOOP_ADDITIONS.getLocation(),
            SoundEvents.AMBIENT_UNDERWATER_LOOP_ADDITIONS_RARE.getLocation(),
            SoundEvents.AMBIENT_UNDERWATER_LOOP_ADDITIONS_ULTRA_RARE.getLocation());

    private static final Map<Loop, LoopSound> PLAYING = new HashMap<>();

    private ArenaAmbience() {
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || minecraft.isPaused()) {
            return;
        }
        ClientLevel level = minecraft.level;
        Soundscape soundscape = Soundscape.NONE;
        float strength = 0;
        float inCave = 0;
        Camera camera = minecraft.gameRenderer.getMainCamera();
        Vec3 position = camera.getPosition();
        boolean rainbow = false;
        if (level != null && SheeperArenas.DIMENSION.equals(level.dimension())
                && ArenaConfinement.clientBoundary() != null) {
            LightningArenaVariant layout = LightningArenaWeather.clientLayout();
            Holder<Biome> biome = level.getBiome(new BlockPos(position));
            if (ArenaBiomes.isRainbow(biome)) {
                rainbow = true;
            } else if (layout != null) {
                soundscape = lightning(layout);
                strength = 1 - STORM_MASK * LightningArenaWeatherVisuals.storminess(level);
            } else if (biome.is(ArenaBiomes.LAVA_VOID) || biome.is(ArenaBiomes.WATER_VOID)) {
                soundscape = VOID;
                strength = 1;
            } else if (ArenaBiomes.isWater(biome)) {
                soundscape = water(biome, camera.getFluidInCamera() == FogType.WATER);
                strength = 1;
            }
            inCave = inCave(position);
            strength *= 1 - (1 - CAVE_SHARE) * inCave;
        }
        updateLoops(minecraft, soundscape, strength, inCave);
        RainbowMusic.tick(minecraft, rainbow, inCave, camera.getFluidInCamera() == FogType.WATER);
        if (level != null && strength > 0) {
            playAdditions(level, position, soundscape, strength);
        }
    }

    /** Keeps vanilla's underwater sounds out of the rainbow layouts; the sounds of diving in and out stay. */
    @SubscribeEvent
    public static void muteUnderwater(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        LocalPlayer player = Minecraft.getInstance().player;
        if (sound != null && player != null && VANILLA_UNDERWATER.contains(sound.getLocation())
                && ArenaBiomes.isRainbow(player.level.getBiome(player.blockPosition()))) {
            event.setSound(null);
        }
    }

    /** Returns how far the camera is inside the portal cave: 1 inside, fading to 0 over the fade beyond its box. */
    private static float inCave(Vec3 camera) {
        ArenaCave cave = ArenaCave.client();
        return cave == null ? 0 : (float) (1 - Math.min(1, cave.distanceTo(camera) / CAVE_FADE));
    }

    /** Returns the water layout's soundscape under or above the water; the biome tells the layout. */
    private static Soundscape water(Holder<Biome> biome, boolean underWater) {
        if (biome.is(ArenaBiomes.WATER)) {
            return underWater ? REEF_UNDER : REEF_ABOVE;
        }
        if (!underWater) {
            return WATER_ABOVE;
        }
        return biome.is(ArenaBiomes.WATER_HALL) ? HALL_UNDER : GROTTO_UNDER;
    }

    private static Soundscape lightning(LightningArenaVariant layout) {
        return switch (layout) {
            case FOREST -> FOREST;
            case ISLAND -> ISLAND;
            case DESERT -> DESERT;
            case VOID -> VOID;
            // Its biome gives it the rainbow's music instead.
            case RAINBOW -> Soundscape.NONE;
        };
    }

    /**
     * Fades the soundscape's loops to their volume, its cave loops as far as the camera is in the cave, and every
     * other loop out, starting loops that are missing.
     */
    private static void updateLoops(Minecraft minecraft, Soundscape soundscape, float strength, float inCave) {
        PLAYING.values().removeIf(sound -> sound.isStopped() || !minecraft.getSoundManager().isActive(sound));
        for (LoopSound sound : PLAYING.values()) {
            sound.targetVolume = 0;
        }
        for (Loop loop : soundscape.loops()) {
            play(minecraft, loop, loop.volume() * strength);
        }
        for (Loop loop : soundscape.caveLoops()) {
            play(minecraft, loop, loop.volume() * inCave);
        }
    }

    private static void play(Minecraft minecraft, Loop loop, float volume) {
        LoopSound sound = PLAYING.get(loop);
        if (sound == null && volume > 0.005F) {
            sound = new LoopSound(loop);
            PLAYING.put(loop, sound);
            minecraft.getSoundManager().play(sound);
        }
        if (sound != null) {
            sound.targetVolume = volume;
        }
    }

    private static void playAdditions(ClientLevel level, Vec3 camera, Soundscape soundscape, float strength) {
        RandomSource random = level.random;
        for (Addition addition : soundscape.additions()) {
            if (random.nextFloat() >= addition.chance()) {
                continue;
            }
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = random.nextDouble() * addition.distance();
            float pitch = addition.pitch() + (random.nextFloat() * 2 - 1) * addition.pitchSpread();
            level.playLocalSound(camera.x + Math.cos(angle) * distance, camera.y + random.nextInt(5) - 2,
                    camera.z + Math.sin(angle) * distance, addition.sound(), SoundSource.AMBIENT,
                    addition.volume() * strength, pitch, false);
        }
    }

    /** A loop that follows the listener and glides to its target volume, stopping once silent. */
    private static final class LoopSound extends AbstractTickableSoundInstance {
        private float targetVolume;

        private LoopSound(Loop loop) {
            super(loop.sound(), SoundSource.AMBIENT, RandomSource.create());
            looping = true;
            relative = true;
            volume = 0;
            pitch = loop.pitch();
            attenuation = SoundInstance.Attenuation.NONE;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            volume = Mth.lerp(0.05F, volume, targetVolume);
            if (targetVolume == 0 && volume < 0.002F) {
                stop();
            }
        }
    }
}
