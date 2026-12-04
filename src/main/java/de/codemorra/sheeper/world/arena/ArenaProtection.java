package de.codemorra.sheeper.world.arena;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Resolves arena protection and authorizes individual server-side terrain changes. */
public final class ArenaProtection {
    private static final ThreadLocal<Write> AUTHORIZED_WRITE = new ThreadLocal<>();

    private ArenaProtection() {
    }

    /** Returns the instance containing this block, including the fixed test arena when present. */
    @Nullable
    public static ArenaPlacement placementAt(ServerLevel level, BlockPos pos) {
        if (!SheeperArenas.DIMENSION.equals(level.dimension())) {
            return null;
        }
        ArenaPlacement placement = ArenaSlots.get(level).placementAt(pos);
        if (placement == null && SheeperArenas.isNearLavaPrototype(pos)) {
            placement = SheeperArenas.existingLava(level);
        }
        return placement != null && placement.contains(pos) ? placement : null;
    }

    /** Returns whether normal game interactions must preserve this position. */
    public static boolean protects(Level level, BlockPos pos) {
        if (!SheeperArenas.DIMENSION.equals(level.dimension())) {
            return false;
        }
        return (level instanceof ServerLevel serverLevel && ArenaSlots.get(serverLevel).protects(pos))
                || (SheeperArenas.isNearLavaPrototype(pos) && SheeperArenas.protectsLavaPosition(level, pos));
    }

    /**
     * Applies one intentional edit from an encounter in its own ready arena.
     * The shell and entrance volume are reserved even for boss mechanics.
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
