package de.codemorra.sheeper.world.arena;

import javax.annotation.Nullable;

import de.codemorra.sheeper.block.PortalInscriptionBlock;
import de.codemorra.sheeper.registry.ModBlocks;
import java.util.Arrays;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The materials of a {@link PortalTemple} as {@link PortalTempleBlocks} places them. Where a palette is given, each
 * block picks from it by its position, so a block listed twice is twice as common.
 *
 * @param masonry the walls
 * @param band the walls' highest course, below the ceiling
 * @param floor the floor beside the aisle
 * @param aisle the floor along the middle of the rooms
 * @param belowFloor the blocks below the floor, or null for the layout's own rock
 * @param ceiling the ceilings
 * @param pilaster the pilasters and the pier's edges
 * @param capital a pilaster's lowest and highest block
 * @param stairs the flights of stairs, the step to the portal, the edge of its alcove and fallen pieces
 * @param slab fallen pieces and the worn floor
 * @param candles the candles in the niches
 * @param backdrop the wall right behind the portal, dark and plain, as it shows through the portal's surface
 * @param floorCover a flat cover in patches on the floor, or null
 * @param wallCover vines or another cover with a property per face, in patches on the walls, or null
 * @param ceilingCover what hangs from the ceiling in patches, one block long, or null
 * @param rainbow whether arena wool, its stairs and its slabs in the layout's colour patches take the place of every
 *        block but the candles and the backdrop, with the pilasters in rainbow bands
 * @param inscription the material and damage of the tablet on the pier
 */
record PortalTempleStyle(Block[] masonry, Block band, Block[] floor, Block[] aisle, @Nullable Block belowFloor,
        Block[] ceiling, Block pilaster, Block capital, Block stairs, Block slab, Block[] candles,
        Block backdrop, @Nullable Block floorCover, @Nullable Block wallCover, @Nullable BlockState ceilingCover,
        boolean rainbow, PortalInscriptionBlock.Style inscription) {
    /**
     * The void layouts' temple: broken deepslate bricks and tiles with chiseled pilasters and purple candles, without
     * any obsidian. Any element's void layout may use it, so it holds nothing typical of one.
     */
    static final PortalTempleStyle VOID = new PortalTempleStyle(
            new Block[] { Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS,
                    Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS,
                    Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES },
            Blocks.POLISHED_DEEPSLATE,
            new Block[] { Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_BRICKS,
                    Blocks.COBBLED_DEEPSLATE },
            new Block[] { Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE,
                    Blocks.CRACKED_DEEPSLATE_TILES },
            null, new Block[] { Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES },
            Blocks.CHISELED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_BRICK_STAIRS,
            Blocks.DEEPSLATE_BRICK_SLAB, new Block[] { Blocks.PURPLE_CANDLE }, Blocks.POLISHED_BLACKSTONE, null, null,
            null, PortalInscriptionBlock.Style.VOID);
    /**
     * The rainbow layouts' temple, all of arena wool with candles in every colour of the rainbow. Any element's rainbow
     * layout may use it, so it holds nothing typical of one. The wool given here stands for the patches.
     */
    static final PortalTempleStyle RAINBOW = new PortalTempleStyle(new Block[] { white() }, white(),
            new Block[] { white() }, new Block[] { white() }, white(), new Block[] { white() }, white(), white(),
            ModBlocks.getArenaWoolStairs(DyeColor.WHITE), ModBlocks.getArenaWoolSlab(DyeColor.WHITE),
            Arrays.stream(ArenaColors.RAINBOW).map(ArenaColors::candle).toArray(Block[]::new),
            ArenaColors.wool(DyeColor.BLACK), null, null, null, true, PortalInscriptionBlock.Style.RAINBOW);

    PortalTempleStyle(Block[] masonry, Block band, Block[] floor, Block[] aisle, @Nullable Block belowFloor,
            Block[] ceiling, Block pilaster, Block capital, Block stairs, Block slab, Block[] candles,
            Block backdrop, @Nullable Block floorCover, @Nullable Block wallCover, @Nullable BlockState ceilingCover,
            PortalInscriptionBlock.Style inscription) {
        this(masonry, band, floor, aisle, belowFloor, ceiling, pilaster, capital, stairs, slab, candles, backdrop,
                floorCover, wallCover, ceilingCover, false, inscription);
    }

    private static Block white() {
        return ArenaColors.wool(DyeColor.WHITE);
    }
}
