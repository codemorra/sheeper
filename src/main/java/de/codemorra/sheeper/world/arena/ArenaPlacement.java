package de.codemorra.sheeper.world.arena;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/** Places one reusable arena template at a fixed origin in the arena dimension. */
public final class ArenaPlacement {
    private final ArenaTemplate template;
    private final BlockPos origin;
    private final BoundingBox bounds;

    ArenaPlacement(ArenaTemplate template, BlockPos origin) {
        this.template = template;
        this.origin = origin.immutable();
        bounds = BoundingBox.fromCorners(this.origin, this.origin.offset(template.size()).offset(-1, -1, -1));
    }

    /** Returns the player's feet position on the completed arena's arrival platform. */
    public BlockPos arrival() {
        return origin.offset(template.arrival());
    }

    /** Returns whether the block is inside the arena volume, including its shell. */
    public boolean contains(BlockPos pos) {
        return bounds.isInside(pos);
    }

    ArenaAtmosphere atmosphereAt(BlockPos pos) {
        return contains(pos) ? template.atmosphere() : ArenaAtmosphere.NEUTRAL;
    }

    /** Returns whether the entire volume fits inside the one-block arena shell. */
    public boolean containsInterior(AABB volume) {
        return volume.minX >= bounds.minX() + 1 && volume.maxX <= bounds.maxX()
                && volume.minY >= bounds.minY() + 1 && volume.maxY <= bounds.maxY()
                && volume.minZ >= bounds.minZ() + 1 && volume.maxZ <= bounds.maxZ();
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
        ChunkPos firstChunk = new ChunkPos(origin);
        ChunkPos lastChunk = new ChunkPos(SectionPos.blockToSectionCoord(bounds.maxX()),
                SectionPos.blockToSectionCoord(bounds.maxZ()));
        for (int chunkX = firstChunk.x; chunkX <= lastChunk.x; chunkX++) {
            for (int chunkZ = firstChunk.z; chunkZ <= lastChunk.z; chunkZ++) {
                prepareChunk(level, new ChunkPos(chunkX, chunkZ));
            }
        }
    }

    private void prepareChunk(ServerLevel level, ChunkPos chunk) {
        int minX = Math.max(origin.getX(), chunk.getMinBlockX());
        int minZ = Math.max(origin.getZ(), chunk.getMinBlockZ());
        int maxX = Math.min(bounds.maxX(), chunk.getMaxBlockX());
        int maxZ = Math.min(bounds.maxZ(), chunk.getMaxBlockZ());
        BlockPos marker = new BlockPos(minX, origin.getY() - 1, minZ);
        if (level.getBlockState(marker).is(Blocks.BEDROCK)) {
            return;
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = origin.getY(); y <= bounds.maxY(); y++) {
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
