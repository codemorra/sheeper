package de.codemorra.sheeper.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A vertical cylinder around a block column: the storm walls' slowdown and a water mine's wave are bounded by it.
 *
 * @param center block whose column's middle is the cylinder's axis
 * @param radius horizontal radius from that axis, in blocks
 * @param minimumY lowest block layer inside
 * @param maximumY highest block layer inside; the cylinder ends one block above it
 */
public record VolumeBounds(BlockPos center, double radius, int minimumY, double maximumY) {
    /** Rejects inverted or oversized bounds received over the network. */
    public boolean isValid() {
        return ArenaLimits.isValidRadius(radius)
                && Double.isFinite(maximumY) && minimumY <= maximumY && maximumY - minimumY <= 128
                && minimumY >= -2032 && maximumY <= 2031;
    }

    /** Rejects bounds that are invalid or reach outside a level's build height. */
    public boolean isValidFor(Level level) {
        return isValid() && minimumY >= level.getMinBuildHeight() && maximumY < level.getMaxBuildHeight();
    }

    /** Tests continuous world coordinates without rounding the circular boundary to cells. */
    public boolean contains(Vec3 point) {
        double dx = point.x - center.getX() - 0.5D;
        double dz = point.z - center.getZ() - 0.5D;
        return Math.min(radius - Math.sqrt(dx * dx + dz * dz),
                Math.min(point.y - minimumY, maximumY + 1.0D - point.y)) >= 0;
    }
}
