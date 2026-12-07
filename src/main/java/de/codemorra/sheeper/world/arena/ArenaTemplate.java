package de.codemorra.sheeper.world.arena;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Describes reusable terrain in coordinates relative to the arena's minimum corner. */
interface ArenaTemplate {
    /** Identifies the template independently of its seed and area. */
    ResourceLocation id();

    /** Returns the number of blocks on each axis. */
    Vec3i size();

    /** Returns the relative position of the arriving player's feet. */
    BlockPos arrival();

    /** Returns the relative volume reserved for safe arrival and access to the exit. */
    default BoundingBox entranceProtection() {
        BlockPos arrival = arrival();
        return BoundingBox.fromCorners(arrival.offset(-3, -arrival.getY(), -3),
                arrival.offset(3, size().getY() - arrival.getY() - 1, 4));
    }

    default boolean containsColumn(int x, int z) {
        return x >= 0 && z >= 0 && x < size().getX() && z < size().getZ();
    }

    default boolean isInsideShell(int x, int z) {
        return x > 0 && z > 0 && x < size().getX() - 1 && z < size().getZ() - 1;
    }

    /** Returns the invisible planes that enclose players and Sheeper mobs once the template is placed at the origin. */
    LavaArenaBoundary boundary(BlockPos origin);

    /** Returns the block state at an in-bounds template position. */
    BlockState blockAt(int x, int y, int z);
}
