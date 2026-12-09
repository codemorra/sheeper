package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** The shared dimension that holds every arena instance. */
public final class SheeperArenas {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registry.DIMENSION_REGISTRY,
            ResourceLocations.create(SheeperMod.MODID, "arenas"));

    private SheeperArenas() {
    }

    /**
     * Resolves the local atmosphere for a camera position in the arena dimension from the biome there, which the
     * server writes into each arena's chunks.
     *
     * @param level the arena dimension
     * @param pos the camera position
     * @return the atmosphere at that position
     */
    public static ArenaAtmosphere atmosphereAt(Level level, BlockPos pos) {
        return ArenaAtmosphere.of(level.getBiome(pos));
    }
}
