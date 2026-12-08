package de.codemorra.sheeper.block;

import de.codemorra.sheeper.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Carries no data. It exists only so the client renders visible barriers through a block entity renderer, which
 * hands them to the arena fog.
 */
public final class ArenaBarrierBlockEntity extends BlockEntity {
    public ArenaBarrierBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ARENA_BARRIER.get(), pos, state);
    }
}
