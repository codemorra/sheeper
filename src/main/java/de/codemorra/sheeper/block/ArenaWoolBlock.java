package de.codemorra.sheeper.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Wool that arena templates build with: it looks and sounds like vanilla wool of its colour but never burns, so lava
 * and lightning beside it cannot set an arena on fire. It has no item and drops nothing.
 */
public class ArenaWoolBlock extends Block {
    private final DyeColor color;

    /**
     * @param properties the block's properties, which must not use a flammable material
     * @param color the wool's colour
     */
    public ArenaWoolBlock(Properties properties, DyeColor color) {
        super(properties);
        this.color = color;
    }

    /** Returns the wool's colour. */
    public DyeColor color() {
        return color;
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 0;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 0;
    }
}
