package de.codemorra.sheeper.world.arena;

import java.util.Comparator;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.entity.PartEntity;

/** Removes one released arena without having to reconstruct its template. */
final class ArenaCleanup {
    // Load both terrain and entities without activating the chunk's normal simulation.
    private static final int TICKET_RADIUS = 0;
    private static final TicketType<ChunkPos> TICKET = TicketType.create("sheeper_arena_cleanup",
            Comparator.comparingLong(ChunkPos::toLong), 10);
    private static final int REMOVE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private final ChunkPos first;
    private final ChunkPos last;
    private final int columns;
    private final int chunks;
    private int cursor;
    private int progress;
    private boolean changed;

    ArenaCleanup(BoundingBox footprint) {
        // Include an empty ring for fluids or entities displaced beyond the shell.
        first = new ChunkPos(SectionPos.blockToSectionCoord(footprint.minX()) - 1,
                SectionPos.blockToSectionCoord(footprint.minZ()) - 1);
        last = new ChunkPos(SectionPos.blockToSectionCoord(footprint.maxX()) + 1,
                SectionPos.blockToSectionCoord(footprint.maxZ()) + 1);
        columns = last.x - first.x + 1;
        chunks = columns * (last.z - first.z + 1);
    }

    boolean hasPlayers(ServerLevel level) {
        return level.players().stream().anyMatch(player -> contains(player.chunkPosition())
                || contains(player.getRootVehicle().chunkPosition()));
    }

    private boolean contains(ChunkPos chunk) {
        return chunk.x >= first.x && chunk.x <= last.x && chunk.z >= first.z && chunk.z <= last.z;
    }

    int progress() {
        return progress;
    }

    void restartPass() {
        cursor = 0;
        changed = false;
    }

    boolean advance(ServerLevel level, int limit) {
        var source = level.getChunkSource();
        int end = Math.min(cursor + limit, chunks);
        for (int i = cursor; i < end; i++) {
            ChunkPos pos = chunkAt(i);
            source.addRegionTicket(TICKET, pos, TICKET_RADIUS, pos);
        }
        while (cursor < end) {
            ChunkPos pos = chunkAt(cursor);
            LevelChunk chunk = source.getChunkNow(pos.x, pos.z);
            if (chunk == null || !level.areEntitiesLoaded(pos.toLong())) {
                break;
            }
            changed |= clear(level, chunk);
            source.removeRegionTicket(TICKET, pos, TICKET_RADIUS, pos);
            cursor++;
            progress++;
        }
        // A still ticking neighbor can spill fluid or move entities into a cleared chunk.
        // Require an entire pass without finding anything left to remove.
        if (cursor == chunks && changed) {
            restartPass();
        }
        return cursor == chunks;
    }

    private ChunkPos chunkAt(int index) {
        return new ChunkPos(first.x + index % columns, first.z + index / columns);
    }

    private static boolean clear(ServerLevel level, LevelChunk chunk) {
        ChunkPos pos = chunk.getPos();
        BoundingBox bounds = new BoundingBox(pos.getMinBlockX(), level.getMinBuildHeight(), pos.getMinBlockZ(),
                pos.getMaxBlockX(), level.getMaxBuildHeight() - 1, pos.getMaxBlockZ());
        boolean removedBlocks = false;
        for (int index = 0; index < chunk.getSectionsCount(); index++) {
            if (chunk.getSection(index).hasOnlyAir()) {
                continue;
            }
            int y = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(index));
            for (BlockPos block : BlockPos.betweenClosed(bounds.minX(), y, bounds.minZ(),
                    bounds.maxX(), y + 15, bounds.maxZ())) {
                if (chunk.getBlockState(block).isAir()) {
                    continue;
                }
                if (!ArenaProtection.setInfrastructureBlock(level, block, Blocks.AIR.defaultBlockState(), REMOVE_FLAGS)) {
                    throw new IllegalStateException("Could not clear arena block at " + block);
                }
                removedBlocks = true;
            }
        }

        // Border chunks may still carry serialized ticks that have never been unpacked.
        chunk.unpackTicks(level.getGameTime());
        boolean removedTicks = chunk.getBlockTicks().count() > 0 || chunk.getFluidTicks().count() > 0;
        level.getBlockTicks().clearArea(bounds);
        level.getFluidTicks().clearArea(bounds);
        level.clearBlockEvents(bounds);
        if (removedTicks) {
            chunk.setUnsaved(true);
        }

        // Back to the dimension's own biome, so no arena atmosphere outlives its arena.
        ArenaBiomes.fill(level, chunk, level.getChunkSource().getGenerator().getBiomeSource());

        // Remove entities after blocks so drops from removed containers are included.
        AABB volume = new AABB(bounds.minX(), Level.MIN_ENTITY_SPAWN_Y, bounds.minZ(),
                bounds.maxX() + 1, Level.MAX_ENTITY_SPAWN_Y, bounds.maxZ() + 1);
        var entities = level.getEntities((Entity) null, volume, entity -> !(entity instanceof Player)
                && !(entity instanceof PartEntity<?>)
                && entity.chunkPosition().equals(pos));
        entities.forEach(Entity::discard);
        return removedBlocks || removedTicks || !entities.isEmpty();
    }
}
