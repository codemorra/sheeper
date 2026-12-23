package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * The biomes of arena instances. Clients derive each arena's atmosphere from them; outside an arena the chunks keep
 * the dimension's own biome.
 */
public final class ArenaBiomes {
    public static final ResourceKey<Biome> LAVA = key("lava_arena");
    public static final ResourceKey<Biome> LAVA_CAVE = key("lava_arena_cave");
    /** The cave layout under its rock ceiling: grey ash and a duller rumble. */
    public static final ResourceKey<Biome> LAVA_ROOFED = key("lava_arena_roofed");
    /**
     * The void layout's plateau: a thin dark violet ash rain, as on the lightning void's plateau; the silence both voids
     * share comes from the client.
     */
    public static final ResourceKey<Biome> LAVA_VOID = key("lava_arena_void");
    /** The lightning arena's alpine valley: sunny, with the sounds of an ordinary forest. */
    public static final ResourceKey<Biome> LIGHTNING = key("lightning_arena");
    /**
     * The lightning arena's devastated plateau above the void: grass with a dark brownish tone, dark foliage, dark
     * water (test values) and the dark violet ash rain of the lava void.
     */
    public static final ResourceKey<Biome> LIGHTNING_VOID = key("lightning_arena_void");
    /** The water arena's reef: clear blue-green water, as in a warm ocean (test values). */
    public static final ResourceKey<Biome> WATER = key("water_arena");
    /** The water arena's sunken hall: dimmer, greenish water (test values). */
    public static final ResourceKey<Biome> WATER_HALL = key("water_arena_hall");
    /** The water arena's grotto: dark blue water, lit only by its glowing blocks (test values). */
    public static final ResourceKey<Biome> WATER_GROTTO = key("water_arena_grotto");
    /**
     * The water arena's void: water dark almost to black, without biome sounds, as the voids share theirs from the
     * client (test values).
     */
    public static final ResourceKey<Biome> WATER_VOID = key("water_arena_void");
    /**
     * The lava arena's rainbow layout: no biome sounds, as the rainbow layouts share theirs from the client; the
     * client animates the sky and haze of all three.
     */
    public static final ResourceKey<Biome> LAVA_RAINBOW = key("lava_arena_rainbow");
    /** The lightning arena's rainbow layout: bright blue water, with rain for the weather stages (test values). */
    public static final ResourceKey<Biome> LIGHTNING_RAINBOW = key("lightning_arena_rainbow");
    /** The water arena's rainbow layout: water a little more colourful than the grotto's (test values). */
    public static final ResourceKey<Biome> WATER_RAINBOW = key("water_arena_rainbow");

    private ArenaBiomes() {
    }

    /** Returns whether a biome belongs to a water arena, in any of its layouts. */
    public static boolean isWater(Holder<Biome> biome) {
        return biome.is(WATER) || biome.is(WATER_HALL) || biome.is(WATER_GROTTO) || biome.is(WATER_RAINBOW)
                || biome.is(WATER_VOID);
    }

    /** Returns whether a biome belongs to a rainbow layout, of any element. */
    public static boolean isRainbow(Holder<Biome> biome) {
        return biome.is(LAVA_RAINBOW) || biome.is(LIGHTNING_RAINBOW) || biome.is(WATER_RAINBOW);
    }

    /** Returns whether a biome belongs to a void layout, of any element. */
    public static boolean isVoid(Holder<Biome> biome) {
        return biome.is(LAVA_VOID) || biome.is(LIGHTNING_VOID) || biome.is(WATER_VOID);
    }

    private static ResourceKey<Biome> key(String path) {
        return ResourceKey.create(Registry.BIOME_REGISTRY, ResourceLocations.create(SheeperMod.MODID, path));
    }

    /**
     * Replaces every biome of a loaded chunk and resends the chunk to players that already track it, because 1.19.2
     * has no packet that updates biomes alone.
     *
     * @param level the arena dimension
     * @param chunk the chunk to change
     * @param biomes resolves the biome per 4×4×4 cell
     */
    static void fill(ServerLevel level, LevelChunk chunk, BiomeResolver biomes) {
        chunk.fillBiomesFromNoise(biomes, level.getChunkSource().randomState().sampler());
        chunk.setUnsaved(true);
        var players = level.getChunkSource().chunkMap.getPlayers(chunk.getPos(), false);
        if (!players.isEmpty()) {
            var packet = new ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), null, null, true);
            players.forEach(player -> player.connection.send(packet));
        }
    }
}
