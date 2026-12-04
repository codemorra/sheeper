package de.codemorra.sheeper.world.arena;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/** Describes reusable terrain in coordinates relative to the arena's minimum corner. */
interface ArenaTemplate {
    /** Identifies the template independently of its seed and area. */
    ResourceLocation id();

    /** Returns the number of blocks on each axis. */
    Vec3i size();

    /** Returns the relative position of the arriving player's feet. */
    BlockPos arrival();

    /** Returns the atmosphere within the placed arena. */
    default ArenaAtmosphere atmosphere() {
        return ArenaAtmosphere.NEUTRAL;
    }

    default boolean containsColumn(int x, int z) {
        return x >= 0 && z >= 0 && x < size().getX() && z < size().getZ();
    }

    default boolean isInsideShell(int x, int z) {
        return x > 0 && z > 0 && x < size().getX() - 1 && z < size().getZ() - 1;
    }

    /** Returns the block state at an in-bounds template position. */
    BlockState blockAt(int x, int y, int z);
}
