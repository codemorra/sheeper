package de.codemorra.sheeper.world.arena;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Places one reusable arena template at a fixed origin in the arena dimension. */
public final class ArenaPlacement {
    private final ArenaTemplate template;
    private final BlockPos origin;

    ArenaPlacement(ArenaTemplate template, BlockPos origin) {
        this.template = template;
        this.origin = origin.immutable();
    }

    /** Returns the player's feet position on the completed arena's arrival platform. */
    public BlockPos arrival() {
        return origin.offset(template.arrival());
    }

    /**
     * Builds missing arena sections on the server thread before a player arrives.
     * Each completion block is saved in the same chunk as the terrain it marks.
     *
     * @param level the Sheeper arena dimension
     * @throws IllegalArgumentException if the level is outside the arena dimension
     */
    public void prepare(ServerLevel level) {
        if (!level.dimension().equals(SheeperArenas.DIMENSION)) {
            throw new IllegalArgumentException("Arena placement requires the Sheeper dimension");
        }
        Vec3i size = template.size();
        BlockPos last = origin.offset(size.getX() - 1, size.getY() - 1, size.getZ() - 1);
        ChunkPos firstChunk = new ChunkPos(origin);
        ChunkPos lastChunk = new ChunkPos(last);
        for (int chunkX = firstChunk.x; chunkX <= lastChunk.x; chunkX++) {
            for (int chunkZ = firstChunk.z; chunkZ <= lastChunk.z; chunkZ++) {
                prepareChunk(level, new ChunkPos(chunkX, chunkZ), last);
            }
        }
    }

    private void prepareChunk(ServerLevel level, ChunkPos chunk, BlockPos last) {
        int minX = Math.max(origin.getX(), chunk.getMinBlockX());
        int minZ = Math.max(origin.getZ(), chunk.getMinBlockZ());
        int maxX = Math.min(last.getX(), chunk.getMaxBlockX());
        int maxZ = Math.min(last.getZ(), chunk.getMaxBlockZ());
        BlockPos marker = new BlockPos(minX, origin.getY() - 1, minZ);
        if (level.getBlockState(marker).is(Blocks.BEDROCK)) {
            return;
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = origin.getY(); y <= last.getY(); y++) {
                    var state = template.blockAt(x - origin.getX(), y - origin.getY(), z - origin.getZ());
                    pos.set(x, y, z);
                    if (level.getBlockState(pos) != state) {
                        level.setBlock(pos, state, flags);
                    }
                }
            }
        }
        // Write it last so an interrupted placement can retry this chunk.
        level.setBlock(marker, Blocks.BEDROCK.defaultBlockState(), flags);
    }
}
