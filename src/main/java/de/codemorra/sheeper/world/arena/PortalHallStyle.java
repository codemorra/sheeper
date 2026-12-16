package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The materials of a built portal hall as {@link BasinArenaTemplate#hallRock} and {@link BasinArenaTemplate#hallAir}
 * place it: walls of masonry with a band every few blocks above the floor, a floor with some cracked blocks, a ceiling,
 * pillars against the hall's side walls with wall torches, lanterns on chains before the portal and rubble along the
 * walls.
 *
 * @param masonry the walls' blocks between their bands, picked per block
 * @param band the band along the walls
 * @param floor the floor's block
 * @param crackedFloor the floor's cracked block in places
 * @param belowFloor the blocks below the floor
 * @param ceiling the ceiling's block
 * @param pillar the pillars against the hall's side walls
 * @param wallTorch the wall torches on the pillars' inner faces
 * @param lantern the lanterns hanging on chains before the portal
 * @param rubble the rubble, a bottom slab, along the walls
 * @param rainbow whether arena wool and its slabs in the layout's colour patches take the place of every block of the
 *        hall's rock, its pillars and its rubble
 */
record PortalHallStyle(Block[] masonry, Block band, Block floor, Block crackedFloor, Block belowFloor, Block ceiling,
        BlockState pillar, Block wallTorch, Block lantern, Block rubble, boolean rainbow) {
    PortalHallStyle(Block[] masonry, Block band, Block floor, Block crackedFloor, Block belowFloor, Block ceiling,
            BlockState pillar, Block wallTorch, Block lantern, Block rubble) {
        this(masonry, band, floor, crackedFloor, belowFloor, ceiling, pillar, wallTorch, lantern, rubble, false);
    }

    /**
     * A shrine of deepslate: bricks, partly cracked, and some tiles with bands of polished deepslate, a polished floor
     * with cracked tiles, a tiled ceiling, chiseled pillars and soul fire. The lightning void's and the lava void's hall.
     */
    static final PortalHallStyle DEEPSLATE = new PortalHallStyle(
            new Block[] { Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS,
                    Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES },
            Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE, Blocks.CRACKED_DEEPSLATE_TILES,
            Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILES, Blocks.CHISELED_DEEPSLATE.defaultBlockState(),
            Blocks.SOUL_WALL_TORCH, Blocks.SOUL_LANTERN, Blocks.COBBLED_DEEPSLATE_SLAB);
    /**
     * A hall of polished blackstone bricks, partly cracked, with bands of chiseled polished blackstone, a polished
     * blackstone floor with smooth basalt, polished basalt pillars and fire: the lava mountains' and island's hall.
     */
    static final PortalHallStyle BLACKSTONE = new PortalHallStyle(
            new Block[] { Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS,
                    Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS },
            Blocks.CHISELED_POLISHED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE, Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE,
            Blocks.POLISHED_BLACKSTONE, basalt(), Blocks.WALL_TORCH, Blocks.LANTERN, Blocks.BLACKSTONE_SLAB);
    /**
     * A hall of deepslate and blackstone bricks, some cracked, with bands of polished deepslate, a tiled floor and
     * ceiling, polished basalt pillars and fire: the lava cave's hall.
     */
    static final PortalHallStyle DEEPSLATE_BLACKSTONE = new PortalHallStyle(
            new Block[] { Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS,
                    Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS,
                    Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS },
            Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES, Blocks.DEEPSLATE,
            Blocks.DEEPSLATE_TILES, basalt(), Blocks.WALL_TORCH, Blocks.LANTERN, Blocks.COBBLED_DEEPSLATE_SLAB);

    /**
     * The rainbow layouts' shared hall, all of arena wool in the layout's colour patches: walls, bands, floor, ceiling
     * and pillars, rubble of wool slabs; lanterns and fire as usual. The blocks given here stand for the patches.
     */
    static final PortalHallStyle RAINBOW = new PortalHallStyle(new Block[] { white() }, white(), white(), white(),
            white(), white(), white().defaultBlockState(), Blocks.WALL_TORCH, Blocks.LANTERN,
            ModBlocks.getArenaWoolSlab(DyeColor.WHITE), true);

    private static Block white() {
        return ArenaColors.wool(DyeColor.WHITE);
    }

    private static BlockState basalt() {
        return Blocks.POLISHED_BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
    }
}
