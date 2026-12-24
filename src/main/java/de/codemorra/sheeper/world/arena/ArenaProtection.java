package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.block.ArenaBarrierBlock;
import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Resolves arena protection and authorizes individual server-side terrain changes. */
public final class ArenaProtection {
    private static final ThreadLocal<Write> AUTHORIZED_WRITE = new ThreadLocal<>();

    private ArenaProtection() {
    }

    /** Returns the arena instance containing this block. */
    @Nullable
    public static ArenaPlacement placementAt(ServerLevel level, BlockPos pos) {
        if (!SheeperArenas.DIMENSION.equals(level.dimension())) {
            return null;
        }
        return ArenaSlots.get(level).placementAt(pos);
    }

    /** Returns the weather stage of the arena a placement in the arena dimension belongs to. */
    public static LightningArenaWeather weather(ServerLevel level, ArenaPlacement placement) {
        return ArenaSlots.get(level).weather(placement);
    }

    /** Returns the vortex of the arena a placement in the arena dimension belongs to, or null without one. */
    @Nullable
    public static ArenaVortex vortex(ServerLevel level, ArenaPlacement placement) {
        return ArenaSlots.get(level).vortex(level, placement);
    }

    /**
     * Returns whether the fight of the arena the player is in is closed to them: entry is locked and they are not
     * admitted. Creative and spectating players are never shut out.
     */
    public static boolean isEntryClosedTo(ServerPlayer player) {
        ServerLevel level = player.getLevel();
        return !player.isCreative() && !player.isSpectator() && SheeperArenas.DIMENSION.equals(level.dimension())
                && ArenaSlots.get(level).entryAt(player.blockPosition())
                        .filter(entry -> entry.isClosedTo(player.getUUID())).isPresent();
    }

    /**
     * Returns how the barriers of the arena a placement in the arena dimension belongs to look to a player: the usual
     * fog only to players who may still join the fight, the locked look to its participants and everyone shut out.
     */
    public static ArenaBarrierBlock.Visibility barrierVisibility(ServerPlayer player, ArenaPlacement placement) {
        return ArenaSlots.get(player.getLevel()).barrierVisibility(placement, player.getUUID());
    }

    /** Returns the arena above the void around this position, also outside the arena volume. */
    @Nullable
    public static ArenaPlacement voidPlacementAround(ServerLevel level, BlockPos pos) {
        if (!SheeperArenas.DIMENSION.equals(level.dimension())) {
            return null;
        }
        return ArenaSlots.get(level).voidPlacementAround(pos);
    }

    /**
     * Returns whether normal game interactions must preserve this position. Only the server knows the
     * instance bounds, so a client level never reports protection.
     */
    public static boolean protects(Level level, BlockPos pos) {
        return SheeperArenas.DIMENSION.equals(level.dimension()) && level instanceof ServerLevel serverLevel
                && ArenaSlots.get(serverLevel).protects(pos);
    }

    /**
     * Applies one intentional edit from an encounter in its own ready arena.
     * The outermost mountain columns and the entrance volume are reserved even for boss mechanics.
     *
     * @return whether the block state changed
     */
    public static boolean setBossBlock(ServerLevel level, ArenaSlots.Reservation reservation, BlockPos pos,
            BlockState state) {
        if (!level.getServer().isSameThread() || !SheeperArenas.DIMENSION.equals(level.dimension())) {
            return false;
        }
        return ArenaSlots.get(level).readyPlacement(reservation).filter(placement -> placement.allowsBossEdit(pos))
                .map(placement -> setInfrastructureBlock(level, pos, state,
                        Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE))
                .orElse(false);
    }

    static boolean setInfrastructureBlock(ServerLevel level, BlockPos pos, BlockState state, int flags) {
        Write previous = AUTHORIZED_WRITE.get();
        AUTHORIZED_WRITE.set(new Write(level, pos.immutable(), state));
        try {
            return level.setBlock(pos, state, flags);
        } finally {
            if (previous == null) {
                AUTHORIZED_WRITE.remove();
            } else {
                AUTHORIZED_WRITE.set(previous);
            }
        }
    }

    /** Coremod hook for vanilla block changes, including changes with no Forge interaction event. */
    public static boolean deniesBlockWrite(Level level, BlockPos pos, @Nullable BlockState state) {
        if (!(level instanceof ServerLevel serverLevel)
                || (!SheeperArenas.DIMENSION.equals(level.dimension()) && !Level.OVERWORLD.equals(level.dimension()))) {
            return false;
        }
        Write write = AUTHORIZED_WRITE.get();
        if (write != null && write.level() == serverLevel && write.pos().equals(pos) && write.state() == state) {
            // Consume the permission before vanilla calls block callbacks.
            AUTHORIZED_WRITE.remove();
            return false;
        }
        return Level.OVERWORLD.equals(level.dimension()) ? ArenaPortals.deniesWrite(serverLevel, pos, state)
                : ArenaSlots.get(serverLevel).protects(pos);
    }

    private record Write(ServerLevel level, BlockPos pos, BlockState state) {
    }
}
