package de.codemorra.sheeper.world.arena;

import javax.annotation.Nullable;

import net.minecraft.world.level.block.Block;

/**
 * The materials of a {@link PortalTemple} as {@link PortalTempleBlocks} places them. Where a palette is given, each
 * block picks from it by its position, so a block listed twice is twice as common.
 *
 * @param masonry the walls
 * @param band the walls' highest course, below the ceiling
 * @param floor the floor beside the aisle
 * @param aisle the floor along the middle of the rooms
 * @param belowFloor the blocks below the floor
 * @param ceiling the ceilings
 * @param pilaster the pilasters and the pier's edges
 * @param capital a pilaster's lowest and highest block
 * @param stairs the flights of stairs, the step to the portal, the edge of its alcove and fallen pieces
 * @param slab fallen pieces and the worn floor
 * @param candles the candles in the niches
 * @param floorCover a flat cover in patches on the floor, or null
 * @param wallCover vines or another cover with a property per face, in patches on the walls, or null
 * @param ceilingCover what hangs from the ceiling in patches, one block long, or null
 */
record PortalTempleStyle(Block[] masonry, Block band, Block[] floor, Block[] aisle, Block belowFloor, Block[] ceiling,
        Block pilaster, Block capital, Block stairs, Block slab, Block[] candles, @Nullable Block floorCover,
        @Nullable Block wallCover, @Nullable Block ceilingCover) {
}
