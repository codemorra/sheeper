package de.codemorra.sheeper.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;

/** A slab of {@link ArenaWoolBlock arena wool}: it never burns, has no item and drops nothing. */
public class ArenaWoolSlabBlock extends SlabBlock {
    /** @param properties the slab's properties, which must not use a flammable material */
    public ArenaWoolSlabBlock(Properties properties) {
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
