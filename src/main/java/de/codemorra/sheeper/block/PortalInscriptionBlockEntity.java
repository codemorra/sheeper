package de.codemorra.sheeper.block;

import de.codemorra.sheeper.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Carries no data. It exists only so the client draws the glowing signs through a block entity renderer. */
public final class PortalInscriptionBlockEntity extends BlockEntity {
    public PortalInscriptionBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PORTAL_INSCRIPTION.get(), pos, state);
    }

    /**
     * Forge's default for a block without collision is an endless box, which vanilla takes for invisible while the
     * player looks exactly level, as everyone does on arrival.
     */
    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition);
    }
}
