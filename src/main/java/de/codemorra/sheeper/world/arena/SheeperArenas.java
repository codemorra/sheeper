package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Dimension and fixed arena placements available in the prototype. */
public final class SheeperArenas {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registry.DIMENSION_REGISTRY,
            ResourceLocations.create(SheeperMod.MODID, "arenas"));
    public static final ArenaPlacement LAVA = new ArenaPlacement(new LavaArenaTemplate(), new BlockPos(0, 96, 0));

    private SheeperArenas() {
    }

    /** Resolves the local atmosphere for a camera position in the arena dimension. */
    public static ArenaAtmosphere atmosphereAt(BlockPos pos) {
        return LAVA.atmosphereAt(pos);
    }
}
