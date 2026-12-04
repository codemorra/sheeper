package de.codemorra.sheeper.world.arena;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.state.BlockState;

/** Describes reusable terrain in coordinates relative to the arena's minimum corner. */
interface ArenaTemplate {
    /** Returns the number of blocks on each axis. */
    Vec3i size();

    /** Returns the relative position of the arriving player's feet. */
    BlockPos arrival();

    /** Returns the atmosphere within the placed arena. */
    default ArenaAtmosphere atmosphere() {
        return ArenaAtmosphere.NEUTRAL;
    }

    /** Returns the block state at an in-bounds template position. */
    BlockState blockAt(int x, int y, int z);
}
