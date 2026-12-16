package de.codemorra.sheeper.world.arena;

import javax.annotation.Nullable;

import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Harmless strikes of a lightning arena's storm stage, only outside the playable area: on the forest's peaks and the
 * rainbow's wall, in the desert's quicksand beyond its side bound and into the void beyond the plateau's edge. The
 * island gets none, because its boss will strike into the sea. Strikes inside the arena come only from the boss fight.
 */
final class LightningArenaStrikes {
    /** Chance per tick of a strike while players are in the arena: one every eight seconds on average (test value). */
    private static final float CHANCE_PER_TICK = 1 / 160.0F;
    /** Random columns tried per strike; an arena with too few fitting columns simply strikes less often. */
    private static final int ATTEMPTS = 24;
    /** Height of a strike into the void below the plateau's lowest points, so it vanishes into the nothing. */
    private static final int VOID_DEPTH = 12;

    private LightningArenaStrikes() {
    }

    /** Strikes now and then outside the playable area of an arena in the storm stage. */
    static void tick(ServerLevel level, ArenaPlacement placement) {
        LightningArenaVariant layout = placement.lightningLayout();
        if (layout == null || layout == LightningArenaVariant.ISLAND
                || level.random.nextFloat() >= CHANCE_PER_TICK) {
            return;
        }
        BlockPos target = target(level, placement, layout);
        LightningBolt bolt = target == null ? null : EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            // Visual only: it neither burns nor damages; the client plays its thunder like that of a real bolt.
            bolt.moveTo(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D);
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
    }

    /** Picks a loaded column outside the playable area, or null if none was found this time. */
    @Nullable
    private static BlockPos target(ServerLevel level, ArenaPlacement placement, LightningArenaVariant layout) {
        ArenaBoundary boundary = placement.boundary();
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            int x = boundary.minX() + level.random.nextInt(boundary.maxX() - boundary.minX() + 1);
            int z = boundary.minZ() + level.random.nextInt(boundary.maxZ() - boundary.minZ() + 1);
            if (!level.hasChunk(x >> 4, z >> 4)) {
                continue;
            }
            int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            boolean fits = switch (layout) {
                // Only the peaks rise above the arena's ceiling, out of every player's reach.
                case FOREST -> top > boundary.ceiling();
                case DESERT -> !boundary.withinSide(x, z) && isQuicksand(level, new BlockPos(x, top - 1, z));
                case VOID -> top <= level.getMinBuildHeight() && !placement.holdsMobs(x, z);
                case ISLAND -> false;
                // The wall's crest rises above the ceiling; the barrier above the plateaus reaches it, so only a
                // column higher than that is wall.
                case RAINBOW -> top > boundary.ceiling() + 1;
            };
            if (fits) {
                return new BlockPos(x, layout == LightningArenaVariant.VOID ? boundary.originY() - VOID_DEPTH : top, z);
            }
        }
        return null;
    }

    private static boolean isQuicksand(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.is(ModBlocks.QUICKSAND.get()) || state.is(ModBlocks.QUICKSAND_SLAB.get());
    }
}
