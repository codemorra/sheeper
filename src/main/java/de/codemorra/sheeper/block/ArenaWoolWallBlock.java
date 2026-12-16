package de.codemorra.sheeper.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;

/** A wall of {@link ArenaWoolBlock arena wool}, for railings: it never burns, has no item and drops nothing. */
public class ArenaWoolWallBlock extends WallBlock {
    /** @param properties the wall's properties, which must not use a flammable material */
    public ArenaWoolWallBlock(Properties properties) {
        super(properties);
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
