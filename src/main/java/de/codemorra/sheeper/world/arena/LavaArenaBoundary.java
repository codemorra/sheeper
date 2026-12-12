package de.codemorra.sheeper.world.arena;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;

/**
 * The invisible bounds that keep players and Sheeper mobs inside a placed lava arena (D61): a ceiling at a fixed
 * height above the basin floor and a floor on the bedrock, over the arena's footprint square. A layout enclosed by
 * mountains needs no side bound, because every crest rises above the ceiling; other layouts add one inside the fog of
 * their edge.
 *
 * @param minX the smallest covered block x
 * @param minZ the smallest covered block z
 * @param maxX the largest covered block x
 * @param maxZ the largest covered block z
 * @param bottom the lowest allowed feet height
 * @param ceiling the highest allowed head height
 * @param edge the fog edge in world coordinates, whose side bound encloses the arena; null within mountains
 */
public record LavaArenaBoundary(int minX, int minZ, int maxX, int maxZ, int bottom, int ceiling,
        @Nullable ArenaEdge edge) {
    /** Ceiling height above the origin. Every crest rises above it, so nobody can climb over or see out. */
    static final int CEILING = LavaArenaLayout.FLOOR + 24;
    /** Floor height above the origin: the top face of the bedrock layer. */
    static final int BOTTOM = 1;
    /** Keeps a body that rests exactly against a plane inside despite floating point noise. */
    private static final double TOLERANCE = 1.0E-4D;

    /** Returns the bounds of a lava arena template of the given size placed at the origin. */
    static LavaArenaBoundary of(BlockPos origin, Vec3i size, @Nullable ArenaEdge edge) {
        return new LavaArenaBoundary(origin.getX(), origin.getZ(), origin.getX() + size.getX() - 1,
                origin.getZ() + size.getZ() - 1, origin.getY() + BOTTOM, origin.getY() + CEILING, edge);
    }

    /** Returns whether a horizontal position lies above the arena's footprint. */
    public boolean covers(double x, double z) {
        return x >= minX && x < maxX + 1 && z >= minZ && z < maxZ + 1;
    }

    /** Returns whether a body lies entirely between the floor and the ceiling. */
    public boolean containsHeight(AABB body) {
        return body.minY >= bottom - TOLERANCE && body.maxY <= ceiling + TOLERANCE;
    }

    /**
     * Returns whether a horizontal position lies within the side bound; always true without one. The bound follows
     * whole columns: a column is inside when its center lies within the edge's bound, so walls and checks agree.
     */
    public boolean withinSide(double x, double z) {
        return edge == null || edge.withinBound(Math.floor(x) + 0.5D, Math.floor(z) + 0.5D);
    }

    /** Returns whether a body lies entirely within the side bound, judged by the corners of its base. */
    public boolean containsSide(AABB body) {
        double maxX = body.maxX - TOLERANCE;
        double maxZ = body.maxZ - TOLERANCE;
        double minX = body.minX + TOLERANCE;
        double minZ = body.minZ + TOLERANCE;
        return withinSide(minX, minZ) && withinSide(minX, maxZ) && withinSide(maxX, minZ) && withinSide(maxX, maxZ);
    }
}
