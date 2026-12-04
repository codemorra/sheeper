package de.codemorra.sheeper.block;

import de.codemorra.sheeper.world.arena.LavaArenaPortal;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.core.BlockPos;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A walk-through opening block for the Lava test portal. */
public final class LavaPortalBlock extends Block {
    private static final VoxelShape SURFACE = box(0, 0, 6, 16, 16, 10);

    public LavaPortalBlock(Properties properties) {
        super(properties);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SURFACE;
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!(level instanceof ServerLevel source) || !(entity instanceof ServerPlayer player)
                || !player.isAlive() || player.isSpectator() || player.isPassenger() || player.isVehicle()
                || !touches(player, pos)
                || (!Level.OVERWORLD.equals(level.dimension()) && !SheeperArenas.DIMENSION.equals(level.dimension()))) {
            return;
        }
        if (player.isOnPortalCooldown()) {
            player.setPortalCooldown();
            return;
        }

        BlockPos portal = pos.immutable();
        // Finish the current movement and collision checks before changing levels.
        var server = source.getServer();
        server.tell(new TickTask(server.getTickCount(), () -> {
            if (player.isAlive() && !player.isOnPortalCooldown() && player.getLevel() == source
                    && source.getBlockState(portal).is(this) && touches(player, portal)) {
                LavaArenaPortal.travel(player, portal);
            }
        }));
    }

    /** Checks whether the player is still inside a queued opening block. */
    public static boolean touches(ServerPlayer player, BlockPos pos) {
        return player.getBoundingBox().intersects(SURFACE.bounds().move(pos));
    }
}
