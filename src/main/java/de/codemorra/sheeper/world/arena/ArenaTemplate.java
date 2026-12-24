package de.codemorra.sheeper.world.arena;

import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Describes reusable terrain in coordinates relative to the arena's minimum corner. */
interface ArenaTemplate {
    /** Identifies the template independently of its seed and area. */
    ResourceLocation id();

    /** Returns the number of blocks on each axis. */
    Vec3i size();

    /** Returns the relative position that the placement aligns with the center of its grid cell. */
    BlockPos center();

    /** Returns the measured interior area in blocks squared. */
    int area();

    /** Returns the relative position of the arriving player's feet, in front of the return portal. */
    BlockPos arrival();

    /** Returns the horizontal direction an arriving player faces: away from the return portal, towards the exit. */
    Direction arrivalFacing();

    /**
     * Returns whether a relative position belongs to the volume reserved for safe arrival, the return portal and
     * the way between them and the arena, which even boss mechanics must not change.
     */
    boolean protectsEntrance(int x, int y, int z);

    default boolean containsColumn(int x, int z) {
        return x >= 0 && z >= 0 && x < size().getX() && z < size().getZ();
    }

    default boolean isInsideShell(int x, int z) {
        return x > 0 && z > 0 && x < size().getX() - 1 && z < size().getZ() - 1;
    }

    /**
     * Returns the block that marks a placed chunk one block below the origin. It must differ from air and stay
     * hidden: below a floor that rests on bedrock, bedrock does.
     */
    default BlockState chunkMarker() {
        return Blocks.BEDROCK.defaultBlockState();
    }

    /** Returns the invisible planes that enclose players and Sheeper mobs once the template is placed at the origin. */
    ArenaBoundary boundary(BlockPos origin);

    /** Returns the box around the portal cave once the template is placed at the origin, or null without one. */
    @Nullable
    default ArenaCave portalCave(BlockPos origin) {
        return null;
    }

    /**
     * Returns the box around the rest zone once the template is placed at the origin: the part of the portal cave
     * behind its barrier, or null without a cave. The whole portal cave by default.
     */
    @Nullable
    default ArenaCave restZone(BlockPos origin) {
        return portalCave(origin);
    }

    /** Returns the shafts of daylight through the roof once the template is placed at the origin; none by default. */
    default List<ArenaLightShaft> lightShafts(BlockPos origin) {
        return List.of();
    }

    /**
     * Returns whether Sheeper mobs may stand on a column, in template coordinates; true unless the template borders
     * the void there.
     */
    default boolean holdsMobs(int x, int z) {
        return true;
    }

    /** Returns the block state at an in-bounds template position. */
    BlockState blockAt(int x, int y, int z);

    /**
     * Returns the tablet in the portal cave that tells players what to do, by relative position; empty without one. It
     * is not part of the generated arena, which seeds keep forever: the placement puts it up when a player arrives.
     */
    default Map<BlockPos, BlockState> inscription() {
        return Map.of();
    }

    /**
     * Returns the biome at a relative position, which may lie outside the template: the placement writes it into
     * every 4×4×4 biome cell of the arena's chunks, sampled at the cell's center.
     */
    ResourceKey<Biome> biomeAt(int x, int y, int z);
}
