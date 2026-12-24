package de.codemorra.sheeper.world.arena;

import java.util.List;

import javax.annotation.Nullable;

import de.codemorra.sheeper.block.PortalInscriptionBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Places one reusable arena template at a fixed origin in the arena dimension. */
public final class ArenaPlacement {
    private final ArenaTemplate template;
    private final BlockPos origin;
    private final BoundingBox bounds;
    private final ArenaBoundary boundary;
    // Scanned once on first use: the boundary packet asks for it every tick.
    @Nullable
    private ArenaCave cave;
    private boolean caveKnown;
    @Nullable
    private ArenaCave restZone;
    private boolean restZoneKnown;

    ArenaPlacement(ArenaTemplate template, BlockPos origin) {
        this.template = template;
        this.origin = origin.immutable();
        bounds = BoundingBox.fromCorners(this.origin, this.origin.offset(template.size()).offset(-1, -1, -1));
        boundary = template.boundary(this.origin);
    }

    /** Returns the player's feet position in front of the completed arena's return portal. */
    public BlockPos arrival() {
        return origin.offset(template.arrival());
    }

    /** Returns the direction an arriving player faces: towards the way out of the portal cave. */
    public Direction arrivalFacing() {
        return template.arrivalFacing();
    }

    /**
     * Puts up the inscription in the portal cave where it is missing, over whatever grows there. Without its wall, as
     * in an arena that an older version built, it stays away.
     */
    void placeInscription(ServerLevel level) {
        template.inscription().forEach((relative, state) -> {
            BlockPos pos = origin.offset(relative);
            Direction facing = state.getValue(PortalInscriptionBlock.FACING);
            BlockPos wall = pos.relative(facing.getOpposite());
            if (level.getBlockState(pos) != state && level.getBlockState(wall).isFaceSturdy(level, wall, facing)) {
                ArenaProtection.setInfrastructureBlock(level, pos, state,
                        Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        });
    }

    BlockPos origin() {
        return origin;
    }

    ArenaTemplate template() {
        return template;
    }

    /** Returns the lightning layout this arena was built with, or null for an arena of another element. */
    @Nullable
    public LightningArenaVariant lightningLayout() {
        return LightningArenaVariant.byTemplateId(template.id()).orElse(null);
    }

    /** Returns the box around this arena's portal cave, for the client to play it quieter; null without one. */
    @Nullable
    public ArenaCave portalCave() {
        if (!caveKnown) {
            cave = template.portalCave(origin);
            caveKnown = true;
        }
        return cave;
    }

    /** Returns the box around this arena's rest zone, the portal cave behind its barrier; null without one. */
    @Nullable
    public ArenaCave restZone() {
        if (!restZoneKnown) {
            restZone = template.restZone(origin);
            restZoneKnown = true;
        }
        return restZone;
    }

    /** Returns the shafts of daylight through this arena's roof, for the client to draw. */
    public List<ArenaLightShaft> lightShafts() {
        return template.lightShafts(origin);
    }

    /** Returns the invisible bounds that enclose players and Sheeper mobs in this arena. */
    public ArenaBoundary boundary() {
        return boundary;
    }

    /** Measures the occupied columns, including the mountain range. */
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

    /** Returns whether the block is inside the arena volume, including its mountain range. */
    public boolean contains(BlockPos pos) {
        return bounds.isInside(pos) && template.containsColumn(pos.getX() - origin.getX(), pos.getZ() - origin.getZ());
    }

    /**
     * Returns whether a point lies in the arena's fight area: inside the arena volume and not in the portal cave behind
     * its barrier, which is the rest zone.
     */
    public boolean isInFightArea(Vec3 point) {
        ArenaCave rest = restZone();
        return contains(new BlockPos(point)) && (rest == null || rest.distanceTo(point) > 0);
    }

    /** Returns whether the template reserves this position for its entrance and exit access. */
    public boolean protectsEntrance(BlockPos pos) {
        return bounds.isInside(pos) && template.protectsEntrance(pos.getX() - origin.getX(), pos.getY() - origin.getY(),
                pos.getZ() - origin.getZ());
    }

    boolean allowsBossEdit(BlockPos pos) {
        return pos.getY() > bounds.minY() && pos.getY() < bounds.maxY() && !protectsEntrance(pos)
                && template.isInsideShell(pos.getX() - origin.getX(), pos.getZ() - origin.getZ());
    }

    /**
     * Returns whether a body lies between the arena's planes, within its side bound and above its columns, for example
     * after a teleport.
     */
    public boolean containsBody(AABB body) {
        if (!boundary.containsHeight(body) || !boundary.containsSide(body)) {
            return false;
        }
        for (int x = Mth.floor(body.minX); x < Mth.ceil(body.maxX); x++) {
            for (int z = Mth.floor(body.minZ); z < Mth.ceil(body.maxZ); z++) {
                if (!template.containsColumn(x - origin.getX(), z - origin.getZ())) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Returns whether Sheeper mobs may stand above a horizontal position: anywhere except beyond the cliff edge of a
     * layout above the void, so they never fall or follow players onto the rock arch.
     */
    public boolean holdsMobs(double x, double z) {
        return template.holdsMobs(Mth.floor(x) - origin.getX(), Mth.floor(z) - origin.getZ());
    }

    int chunkCount() {
        int rows = SectionPos.blockToSectionCoord(bounds.maxZ()) - SectionPos.blockToSectionCoord(origin.getZ()) + 1;
        return chunkColumns() * rows;
    }

    /**
     * Places one chunk of the template.
     *
     * @return the number of blocks written, which callers use to budget the work of one tick
     */
    int prepareChunk(ServerLevel level, int index) {
        ChunkPos first = new ChunkPos(origin);
        int columns = chunkColumns();
        return prepareChunk(level, new ChunkPos(first.x + index % columns, first.z + index / columns));
    }

    private int chunkColumns() {
        return SectionPos.blockToSectionCoord(bounds.maxX()) - SectionPos.blockToSectionCoord(origin.getX()) + 1;
    }

    private int prepareChunk(ServerLevel level, ChunkPos chunk) {
        int minX = Math.max(origin.getX(), chunk.getMinBlockX());
        int minZ = Math.max(origin.getZ(), chunk.getMinBlockZ());
        int maxX = Math.min(bounds.maxX(), chunk.getMaxBlockX());
        int maxZ = Math.min(bounds.maxZ(), chunk.getMaxBlockZ());
        int markerY = origin.getY() - 1;
        var marker = BlockPos.betweenClosedStream(minX, markerY, minZ, maxX, markerY, maxZ)
                .filter(pos -> template.containsColumn(pos.getX() - origin.getX(), pos.getZ() - origin.getZ()))
                .map(BlockPos::immutable).findFirst().orElse(null);
        if (marker == null || level.getBlockState(marker) == template.chunkMarker()) {
            return 0;
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        int written = 0;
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
                    if (level.getBlockState(pos) != state) {
                        if (!ArenaProtection.setInfrastructureBlock(level, pos, state, flags)) {
                            throw new IllegalStateException("Could not place arena block at " + pos);
                        }
                        written++;
                    }
                }
            }
        }
        var biomes = level.registryAccess().registryOrThrow(Registry.BIOME_REGISTRY);
        ArenaBiomes.fill(level, level.getChunk(chunk.x, chunk.z), (x, y, z, sampler) -> biomes.getHolderOrThrow(
                template.biomeAt(QuartPos.toBlock(x) + 2 - origin.getX(), QuartPos.toBlock(y) + 2 - origin.getY(),
                        QuartPos.toBlock(z) + 2 - origin.getZ())));
        // Write it last so an interrupted placement can retry this chunk.
        if (!ArenaProtection.setInfrastructureBlock(level, marker, template.chunkMarker(), flags)) {
            throw new IllegalStateException("Could not mark arena chunk " + chunk);
        }
        return written + 1;
    }
}
