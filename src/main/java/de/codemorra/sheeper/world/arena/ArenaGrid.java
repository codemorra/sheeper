package de.codemorra.sheeper.world.arena;

import java.util.Collection;
import java.util.Optional;

import net.minecraft.util.Mth;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Allocates chunk-aligned cells with clear space between their arena footprints. */
final class ArenaGrid {
    // Two buffers keep footprints at least 32 chunks apart, the maximum view distance.
    static final int BUFFER = 256;
    private static final int CHUNK_SIZE = 16;

    private ArenaGrid() {
    }

    static Optional<Cell> find(WorldBorder border, int maximumHalfSpan, Collection<Cell> occupied) {
        int halfSize = Mth.positiveCeilDiv(maximumHalfSpan + 1 + BUFFER, CHUNK_SIZE) * CHUNK_SIZE;
        int spacing = halfSize * 2;
        int firstX = firstCenter(border.getMinX(), halfSize, spacing);
        int firstZ = firstCenter(border.getMinZ(), halfSize, spacing);
        int lastX = (int) Math.floor(border.getMaxX()) - halfSize;
        int lastZ = (int) Math.floor(border.getMaxZ()) - halfSize;
        if (firstX > lastX || firstZ > lastZ) {
            return Optional.empty();
        }
        for (int z = firstZ; z <= lastZ; z += spacing) {
            for (int x = firstX; x <= lastX; x += spacing) {
                Cell candidate = new Cell(x, z, halfSize);
                // Saved cells may use a different spacing from the current generator.
                if (occupied.stream().noneMatch(candidate::overlaps)) {
                    return Optional.of(candidate);
                }
            }
        }
        return Optional.empty();
    }

    // Cells tile from edge 0, so a mirrored grid in the negative area would keep the same distance to them.
    private static int firstCenter(double borderMin, int halfSize, int spacing) {
        int edge = Math.max(0, (int) Math.ceil(borderMin));
        return halfSize + Mth.positiveCeilDiv(edge, spacing) * spacing;
    }

    /** Half-open cell bounds keep touching cells disjoint. */
    record Cell(int x, int z, int halfSize) {
        boolean overlaps(Cell other) {
            return Math.abs(x - other.x) < halfSize + other.halfSize
                    && Math.abs(z - other.z) < halfSize + other.halfSize;
        }

        boolean contains(BoundingBox footprint) {
            return footprint.minX() >= x - halfSize + BUFFER && footprint.maxX() < x + halfSize - BUFFER
                    && footprint.minZ() >= z - halfSize + BUFFER && footprint.maxZ() < z + halfSize - BUFFER;
        }

        boolean fits(WorldBorder border) {
            return x - halfSize >= border.getMinX() && x + halfSize <= border.getMaxX()
                    && z - halfSize >= border.getMinZ() && z + halfSize <= border.getMaxZ();
        }
    }
}
