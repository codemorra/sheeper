package de.codemorra.sheeper.world.arena;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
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
    private final BoundingBox entrance;

    ArenaPlacement(ArenaTemplate template, BlockPos origin) {
        this.template = template;
        this.origin = origin.immutable();
        bounds = BoundingBox.fromCorners(this.origin, this.origin.offset(template.size()).offset(-1, -1, -1));
        BoundingBox localEntrance = template.entranceProtection();
        entrance = localEntrance.moved(origin.getX(), origin.getY(), origin.getZ());
    }

    /** Returns the player's feet position on the completed arena's arrival platform. */
    public BlockPos arrival() {
        return origin.offset(template.arrival());
    }

    BlockPos origin() {
        return origin;
    }

    /** Measures the occupied columns, including the outer ridge and barrier shell. */
    BoundingBox footprint() {
        int minX = bounds.maxX();
        int minZ = bounds.maxZ();
        int maxX = bounds.minX();
        int maxZ = bounds.minZ();
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                if (template.containsColumn(x - origin.getX(), z - origin.getZ())) {
                    minX = Math.min(minX, x);
                    minZ = Math.min(minZ, z);
                    maxX = Math.max(maxX, x);
                    maxZ = Math.max(maxZ, z);
                }
            }
        }
        return new BoundingBox(minX, origin.getY() - 1, minZ, maxX, bounds.maxY(), maxZ);
    }

    /** Returns whether the block is inside the arena volume, including its shell. */
    public boolean contains(BlockPos pos) {
        return bounds.isInside(pos) && template.containsColumn(pos.getX() - origin.getX(), pos.getZ() - origin.getZ());
    }

    /** Returns whether the template reserves this position for its entrance and exit access. */
    public boolean protectsEntrance(BlockPos pos) {
        return entrance.isInside(pos);
    }

    boolean allowsBossEdit(BlockPos pos) {
        return pos.getY() > bounds.minY() && pos.getY() < bounds.maxY() && !protectsEntrance(pos)
                && template.isInsideShell(pos.getX() - origin.getX(), pos.getZ() - origin.getZ());
    }

    ArenaAtmosphere atmosphereAt(BlockPos pos) {
        return contains(pos) ? template.atmosphere() : ArenaAtmosphere.NEUTRAL;
    }

    /** Returns whether the entire volume fits inside the one-block arena shell. */
    public boolean containsInterior(AABB volume) {
        if (!(volume.minX >= bounds.minX() && volume.maxX <= bounds.maxX() + 1
                && volume.minY >= bounds.minY() + 1 && volume.maxY <= bounds.maxY()
                && volume.minZ >= bounds.minZ() && volume.maxZ <= bounds.maxZ() + 1)) {
            return false;
        }
        for (int x = Mth.floor(volume.minX); x < Mth.ceil(volume.maxX); x++) {
            for (int z = Mth.floor(volume.minZ); z < Mth.ceil(volume.maxZ); z++) {
                if (!template.isInsideShell(x - origin.getX(), z - origin.getZ())) {
                    return false;
                }
            }
        }
        return true;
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
        int count = chunkCount();
        for (int index = 0; index < count; index++) {
            prepareChunk(level, index);
        }
    }

    int chunkCount() {
        int rows = SectionPos.blockToSectionCoord(bounds.maxZ()) - SectionPos.blockToSectionCoord(origin.getZ()) + 1;
        return chunkColumns() * rows;
    }

    void prepareChunk(ServerLevel level, int index) {
        ChunkPos first = new ChunkPos(origin);
        int columns = chunkColumns();
        prepareChunk(level, new ChunkPos(first.x + index % columns, first.z + index / columns));
    }

    private int chunkColumns() {
        return SectionPos.blockToSectionCoord(bounds.maxX()) - SectionPos.blockToSectionCoord(origin.getX()) + 1;
    }

    private void prepareChunk(ServerLevel level, ChunkPos chunk) {
        int minX = Math.max(origin.getX(), chunk.getMinBlockX());
        int minZ = Math.max(origin.getZ(), chunk.getMinBlockZ());
        int maxX = Math.min(bounds.maxX(), chunk.getMaxBlockX());
        int maxZ = Math.min(bounds.maxZ(), chunk.getMaxBlockZ());
        int markerY = origin.getY() - 1;
        var marker = BlockPos.betweenClosedStream(minX, markerY, minZ, maxX, markerY, maxZ)
                .filter(pos -> template.containsColumn(pos.getX() - origin.getX(), pos.getZ() - origin.getZ()))
                .map(BlockPos::immutable).findFirst().orElse(null);
        if (marker == null || level.getBlockState(marker).is(Blocks.BEDROCK)) {
            return;
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int localX = x - origin.getX();
                int localZ = z - origin.getZ();
                if (!template.containsColumn(localX, localZ)) {
                    continue;
                }
                for (int y = origin.getY(); y <= bounds.maxY(); y++) {
                    var state = template.blockAt(localX, y - origin.getY(), localZ);
                    pos.set(x, y, z);
                    if (level.getBlockState(pos) != state && !ArenaProtection.setInfrastructureBlock(level, pos, state, flags)) {
                        throw new IllegalStateException("Could not place arena block at " + pos);
                    }
                }
            }
        }
        // Write it last so an interrupted placement can retry this chunk.
        if (!ArenaProtection.setInfrastructureBlock(level, marker, Blocks.BEDROCK.defaultBlockState(), flags)) {
            throw new IllegalStateException("Could not mark arena chunk " + chunk);
        }
    }
}
