package de.codemorra.sheeper.block;

import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Stairs of {@link ArenaWoolBlock arena wool}: they never burn, have no item and drop nothing. */
public class ArenaWoolStairBlock extends StairBlock {
    /**
     * @param wool the arena wool of the same colour, whose state the stairs take their behaviour from
     * @param properties the stairs' properties, which must not use a flammable material
     */
    public ArenaWoolStairBlock(Supplier<BlockState> wool, Properties properties) {
        super(wool, properties);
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
