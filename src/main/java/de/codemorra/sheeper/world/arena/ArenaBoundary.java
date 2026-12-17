package de.codemorra.sheeper.world.arena;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The invisible bounds that keep players and Sheeper mobs inside a placed arena (D61): a ceiling at a fixed
 * height above the basin floor and a floor on the bedrock, over the arena's footprint square. A layout enclosed by
 * mountains needs no side bound, because every crest rises above the ceiling; the island adds one inside the fog of
 * its edge. Above the void the edge only carries the fog, and the floor is open, so whoever goes over the cliff falls.
 * Sheeper mobs stop at the cliff edge by a separate check on the server, see {@link ArenaPlacement#holdsMobs}.
 *
 * @param minX the smallest covered block x
 * @param minZ the smallest covered block z
 * @param maxX the largest covered block x
 * @param maxZ the largest covered block z
 * @param bottom the lowest allowed feet height; {@link #OPEN_BOTTOM} above the void
 * @param ceiling the highest allowed head height
 * @param edge the fog edge in world coordinates; null within mountains
 * @param voidEdge whether the edge borders the void: it then carries black fog all around but no side bound
 * @param roofed whether a rock ceiling covers the arena, as in the cave layout, which keeps it darker
 * @param waterRing whether a ring of water {@link #WATER_RING} blocks wide surrounds the arena beyond its edge, above
 *        its ceiling and below its floor, inside barriers that stand at the bounds (D178): darkening into pitch black over
 *        its first {@link #WARNING_RING} blocks, drowning beyond; it then sets no side bound
 */
public record ArenaBoundary(int minX, int minZ, int maxX, int maxZ, int bottom, int ceiling,
        @Nullable ArenaEdge edge, boolean voidEdge, boolean roofed, boolean waterRing) {
    /** Width of the water void's ring of water beyond its edge, above and below. */
    public static final int WATER_RING = 15;
    /** Width of the ring's inner part, which only darkens into black; beyond it players drown. */
    public static final int WARNING_RING = 10;
    /** Ceiling height above the origin. Every crest rises above it, so nobody can climb over or see out. */
    static final int CEILING = LavaArenaLayout.FLOOR + 24;
    /** Floor height above the origin: the top face of the bedrock layer. */
    static final int BOTTOM = 1;
    /** Feet height that no body reaches, so nothing stops a fall into the void. */
    public static final int OPEN_BOTTOM = -(1 << 20);
    /** Keeps a body that rests exactly against a plane inside despite floating point noise. */
    private static final double TOLERANCE = 1.0E-4D;

    /** Bounds without a ring of water. */
    public ArenaBoundary(int minX, int minZ, int maxX, int maxZ, int bottom, int ceiling, @Nullable ArenaEdge edge,
            boolean voidEdge, boolean roofed) {
        this(minX, minZ, maxX, maxZ, bottom, ceiling, edge, voidEdge, roofed, false);
    }

    /**
     * Returns the bounds of a lava arena template of the given size placed at the origin.
     *
     * @param edge the fog edge in world coordinates, or null within mountains
     * @param voidEdge whether the edge borders the void, which leaves the floor open and sets no side bound
     * @param roofed whether a rock ceiling covers the arena
     */
    static ArenaBoundary of(BlockPos origin, Vec3i size, @Nullable ArenaEdge edge, boolean voidEdge,
            boolean roofed) {
        return new ArenaBoundary(origin.getX(), origin.getZ(), origin.getX() + size.getX() - 1,
                origin.getZ() + size.getZ() - 1, voidEdge ? OPEN_BOTTOM : origin.getY() + BOTTOM,
                origin.getY() + CEILING, edge, voidEdge, roofed);
    }

    /** Returns the y of the arena's origin: its bedrock layer, or the lowest points of a plateau above the void. */
    public int originY() {
        return ceiling - CEILING;
    }

    /** Returns whether the arena has a side bound: an edge that does not border the void. */
    public boolean hasSideBound() {
        return edge != null && !voidEdge && !waterRing;
    }

    /**
     * Returns how far a point lies in the ring of water: beyond the edge, below the arena's floor or above its
     * ceiling, whichever is furthest; 0 inside the arena or without a ring. The arena's floor and ceiling lie the
     * ring's width inside the bounds.
     *
     * @param point the point, such as a player's eyes
     * @param shelter a box where the ring does not reach, such as the portal hall, or null
     */
    public double ringDepth(Vec3 point, @Nullable ArenaCave shelter) {
        if (!waterRing || edge == null || shelter != null && shelter.distanceTo(point) <= 0) {
            return 0;
        }
        double side = Math.max(0, edge.distance(point.x, point.z));
        double below = bottom + WATER_RING - point.y;
        double above = point.y - (ceiling - WATER_RING);
        return Math.max(side, Math.max(0, Math.max(below, above)));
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
        return !hasSideBound() || edge.withinBound(Math.floor(x) + 0.5D, Math.floor(z) + 0.5D);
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
