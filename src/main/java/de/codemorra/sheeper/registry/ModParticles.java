package de.codemorra.sheeper.registry;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.particle.MaelstromWaveOptions;
import de.codemorra.sheeper.particle.WaterMineWaveOptions;
import com.mojang.serialization.Codec;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Registers particle types on both sides; rendering providers remain
 * client-only.
 */
public final class ModParticles {
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister
            .create(ForgeRegistries.PARTICLE_TYPES, SheeperMod.MODID);

    public static final RegistryObject<SimpleParticleType> MUTTON_CLOUD = PARTICLES.register("mutton_cloud",
            () -> new SimpleParticleType(false));

    /** A bubble of a boss's effects or an air vent, which takes its colour from the arena's layout. */
    public static final RegistryObject<SimpleParticleType> ARENA_BUBBLE = PARTICLES.register("arena_bubble",
            () -> new SimpleParticleType(false));

    /** The same for a bubble that keeps rising through the water, as in vanilla's bubble columns. */
    public static final RegistryObject<SimpleParticleType> ARENA_BUBBLE_COLUMN = PARTICLES.register(
            "arena_bubble_column", () -> new SimpleParticleType(false));

    /** A bubble that alone shows where a boss is, so it ignores the particle setting and shows past 32 blocks. */
    public static final RegistryObject<SimpleParticleType> BUBBLE_FORM = PARTICLES.register("bubble_form",
            () -> new SimpleParticleType(true));

    public static final RegistryObject<SimpleParticleType> WATER_MINE = PARTICLES.register("water_mine",
            () -> new SimpleParticleType(false));

    public static final RegistryObject<ParticleType<WaterMineWaveOptions>> WATER_MINE_WAVE = PARTICLES.register(
            "water_mine_wave", () -> new ParticleType<WaterMineWaveOptions>(false, WaterMineWaveOptions.DESERIALIZER) {
                @Override
                public Codec<WaterMineWaveOptions> codec() {
                    return WaterMineWaveOptions.CODEC;
                }
            });

    public static final RegistryObject<ParticleType<MaelstromWaveOptions>> MAELSTROM_WAVE = PARTICLES.register(
            "maelstrom_wave", () -> new ParticleType<MaelstromWaveOptions>(false, MaelstromWaveOptions.DESERIALIZER) {
                @Override
                public Codec<MaelstromWaveOptions> codec() {
                    return MaelstromWaveOptions.CODEC;
                }
            });

    public static final RegistryObject<SimpleParticleType> LIGHTNING_SURFACE_SPARK = PARTICLES.register(
            "lightning_surface_spark", () -> new SimpleParticleType(false));

    /** The dark violet ash drifting through both void arenas, carried by their biomes. */
    public static final RegistryObject<SimpleParticleType> VOID_ASH = PARTICLES.register("void_ash",
            () -> new SimpleParticleType(false));

    private ModParticles() {
    }

    /** Connects particle registration to the mod event bus during construction. */
    public static void register(IEventBus eventBus) {
        PARTICLES.register(eventBus);
    }
}
