package de.codemorra.sheeper.world.arena;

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
 * @param rainbow whether arena wool in the rainbow's colours takes the place of the masonry, in bands by height, and of
 *        the floor, white with coloured spots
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
     * The rainbow layouts' shared hall: walls of arena wool in one-block rainbow bands, red at the bottom, between
     * white bands, a white floor with coloured spots, a white ceiling, quartz pillars and fire.
     */
    static final PortalHallStyle RAINBOW = new PortalHallStyle(new Block[] { white() }, white(), white(), white(),
            white(), white(), Blocks.QUARTZ_PILLAR.defaultBlockState(), Blocks.WALL_TORCH, Blocks.LANTERN,
            Blocks.QUARTZ_SLAB, true);

    /**
     * Returns a wall block between the bands.
     *
     * @param height the block's height above the hall's floor, from 1
     * @param roll a stable pseudo-random value for the block
     */
    Block wall(int height, long roll) {
        return rainbow ? ArenaColors.wool(ArenaColors.band(height - 1, 1)) : masonry[(int) (roll % masonry.length)];
    }

    /**
     * Returns a block of the hall's floor.
     *
     * @param colorSeed the layout's colour seed
     * @param cracked whether the floor is cracked there, unless the style is the rainbow's
     */
    Block floor(long colorSeed, int x, int y, int z, boolean cracked) {
        if (rainbow) {
            return ArenaColors.wool(ArenaColors.spotted(colorSeed, x, y, z));
        }
        return cracked ? crackedFloor : floor;
    }

    private static Block white() {
        return ArenaColors.wool(DyeColor.WHITE);
    }

    private static BlockState basalt() {
        return Blocks.POLISHED_BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
    }
}
