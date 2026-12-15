package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.util.ResourceLocations;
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
    /** The void layout's plateau: hardly any ash and the hollow wind of a soul sand valley. */
    public static final ResourceKey<Biome> LAVA_VOID = key("lava_arena_void");
    /** The lightning arena's alpine valley: sunny, with the sounds of an ordinary forest. */
    public static final ResourceKey<Biome> LIGHTNING = key("lightning_arena");
    /**
     * The lightning arena's devastated plateau above the void: grass with a dark brownish tone, dark foliage and dark
     * water (test values).
     */
    public static final ResourceKey<Biome> LIGHTNING_VOID = key("lightning_arena_void");
    /** The water arena: clear blue-green water, as in a warm ocean (test values). */
    public static final ResourceKey<Biome> WATER = key("water_arena");

    private ArenaBiomes() {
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
