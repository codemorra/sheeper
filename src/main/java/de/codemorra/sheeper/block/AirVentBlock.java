package de.codemorra.sheeper.block;

import org.jetbrains.annotations.Nullable;

import de.codemorra.sheeper.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * An air vent buried at the bottom of a water arena, under its floor: it looks like sand, should a low floor ever
 * bare it. Bubbles rise from the floor above it all the time; a player in the water column above that floor regains
 * air and rises gently ({@code WaterArenaAir}). Only arena templates place it.
 */
public final class AirVentBlock extends BaseEntityBlock {
    public AirVentBlock(Properties properties) {
        super(properties);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AirVentBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        // The server needs no ticks: refilling and lifting follow the blocks, which both sides know.
        return level.isClientSide ? createTickerHelper(type, ModBlockEntities.AIR_VENT.get(), AirVentBlockEntity::clientTick)
                : null;
    }
}
