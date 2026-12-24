package de.codemorra.sheeper.world.arena;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The water of one water arena as a boss's fight area: its center, its radius, its surface and which cells a boss may
 * swim in. The whole arena is the fight area; only the boss's own movement is limited to the water.
 */
public final class ArenaWaterBody {
    private final ServerLevel level;
    private final ArenaPlacement placement;
    private final WaterArenaTemplate template;
    private final Vec3 center;
    private final int surface;
    private final int bottom;
    // Measured on first use: a scan of the surface layer, which spawn checks do not need.
    private double radius = Double.NaN;

    private ArenaWaterBody(ServerLevel level, ArenaPlacement placement, WaterArenaTemplate template) {
        this.level = level;
        this.placement = placement;
        this.template = template;
        BlockPos origin = placement.origin();
        center = Vec3.atBottomCenterOf(origin.offset(template.center()));
        surface = origin.getY() + template.surface();
        bottom = origin.getY() + template.lowestWater();
    }

    /**
     * Returns the water of the ready water arena that contains a position.
     *
     * @return the water body, or null outside a ready water arena
     */
    @Nullable
    public static ArenaWaterBody at(ServerLevel level, BlockPos pos) {
        if (!SheeperArenas.DIMENSION.equals(level.dimension())) {
            return null;
        }
        ArenaSlots slots = ArenaSlots.get(level);
        ArenaPlacement placement = slots.reservationAt(pos).flatMap(slots::readyPlacement).orElse(null);
        return placement != null && placement.template() instanceof WaterArenaTemplate template
                ? new ArenaWaterBody(level, placement, template) : null;
    }

    /**
     * Returns the middle of the layout's central clearing: the reef's coral ring, the hall's fountain, the grotto's
     * boulder ring, the void's open clearing. The maelstrom turns around it. Its height is the lifted basin's floor
     * level, which is not the clearing's floor in every layout: in the reef it is the water's top block.
     */
    public Vec3 center() {
        return center;
    }

    /** Returns the horizontal radius of the boss's home zone around {@link #center()}: the layout's middle clearing. */
    public double homeRadius() {
        return template.homeRadius();
    }

    /**
     * Returns the largest horizontal distance from the center to a water cell of the surface layer where mobs may be,
     * in blocks.
     */
    public double radius() {
        if (Double.isNaN(radius)) {
            BlockPos origin = placement.origin();
            double radiusSquared = 0;
            BlockPos.MutableBlockPos cell = new BlockPos.MutableBlockPos();
            for (int x = 0; x < template.size().getX(); x++) {
                for (int z = 0; z < template.size().getZ(); z++) {
                    cell.set(origin.getX() + x, surface, origin.getZ() + z);
                    if (template.holdsMobs(x, z) && placement.contains(cell)
                            && level.getFluidState(cell).is(FluidTags.WATER)) {
                        double dx = cell.getX() + 0.5 - center.x;
                        double dz = cell.getZ() + 0.5 - center.z;
                        radiusSquared = Math.max(radiusSquared, dx * dx + dz * dz);
                    }
                }
            }
            radius = Math.sqrt(radiusSquared);
        }
        return radius;
    }

    /** Returns the y of the water surface: the top face of the highest water blocks. */
    public double surfaceY() {
        return surface + 1.0;
    }

    /** Returns the y of the deepest water block, the lowest feet height of a body in the arena. */
    public int bottomY() {
        return bottom;
    }

    /**
     * Returns whether a boss may occupy a cell: loaded water inside the arena, where mobs may be (outside the water
     * void's ring) and outside the portal cave.
     */
    public boolean isSwimCell(BlockPos cell) {
        return level.isLoaded(cell) && placement.contains(cell) && placement.holdsMobs(cell.getX() + 0.5,
                cell.getZ() + 0.5) && !isBehindBarrier(Vec3.atCenterOf(cell))
                && level.getFluidState(cell).is(FluidTags.WATER);
    }

    /** Returns whether a body lies within the arena's bounds. */
    public boolean containsBody(AABB body) {
        return placement.containsBody(body);
    }

    /**
     * Returns whether a boss body fits here: within the arena's bounds, every cell it touches a swim cell, and no
     * block collision.
     */
    public boolean fits(Entity boss, AABB body) {
        if (!containsBody(body)) {
            return false;
        }
        for (BlockPos cell : BlockPos.betweenClosed(Mth.floor(body.minX), Mth.floor(body.minY), Mth.floor(body.minZ),
                Mth.ceil(body.maxX) - 1, Mth.ceil(body.maxY) - 1, Mth.ceil(body.maxZ) - 1)) {
            if (!isSwimCell(cell)) {
                return false;
            }
        }
        return !level.getBlockCollisions(boss, body).iterator().hasNext();
    }

    /**
     * Finds the position nearest to a boss where its body {@link #fits}: its own, else in whole blocks around it, the
     * lower one of equally near ones. Searches the arena's loaded water in growing cubes and stops once no farther cube
     * can hold a nearer position.
     *
     * @return the feet position, or null when the body fits nowhere
     */
    @Nullable
    public Vec3 nearestFit(Entity boss) {
        Vec3 from = boss.position();
        AABB body = boss.getBoundingBox();
        if (fits(boss, body)) {
            return from;
        }
        BlockPos start = boss.blockPosition();
        BlockPos min = placement.origin();
        BlockPos max = min.offset(template.size());
        int lowest = bottom - start.getY();
        int highest = surface - start.getY();
        int reach = Math.max(Math.max(Math.abs(lowest), Math.abs(highest)),
                Math.max(Math.max(start.getX() - min.getX(), max.getX() - start.getX()),
                        Math.max(start.getZ() - min.getZ(), max.getZ() - start.getZ())));
        BlockPos best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (int cube = 1; cube <= reach && cube * cube <= bestDistance; cube++) {
            for (int dx = -cube; dx <= cube; dx++) {
                for (int dz = -cube; dz <= cube; dz++) {
                    // Beside the cube's side faces only its bottom and top layer are new.
                    int step = Math.max(Math.abs(dx), Math.abs(dz)) == cube ? 1 : 2 * cube;
                    if (step > 1 && -cube < lowest && cube > highest
                            || !placement.holdsMobs(start.getX() + dx + 0.5, start.getZ() + dz + 0.5)) {
                        continue;
                    }
                    for (int dy = -cube; dy <= cube; dy += step) {
                        int distance = dx * dx + dy * dy + dz * dz;
                        if (dy < lowest || dy > highest || distance > bestDistance
                                || distance == bestDistance && dy >= best.getY()
                                || !isSwimCell(start.offset(dx, dy, dz)) || !fits(boss, body.move(dx, dy, dz))) {
                            continue;
                        }
                        best = new BlockPos(dx, dy, dz);
                        bestDistance = distance;
                    }
                }
            }
        }
        return best == null ? null : from.add(best.getX(), best.getY(), best.getZ());
    }

    /**
     * Returns whether a point belongs to the fight area: anywhere in the arena, also above the water and in the water
     * void's ring, except the portal cave behind the barrier.
     */
    public boolean isInFightArea(Vec3 point) {
        return placement.isInFightArea(point);
    }

    /** Returns whether a point lies in the fight area of a ready water arena. */
    public static boolean isInFightArea(ServerLevel level, Vec3 point) {
        ArenaWaterBody body = at(level, new BlockPos(point));
        return body != null && body.isInFightArea(point);
    }

    /**
     * Returns whether a player's body may be carried to a place: not into the portal cave and not into the water
     * void's ring. Every corner of the body is checked.
     */
    public boolean admitsCarriedBody(AABB body) {
        ArenaCave cave = placement.portalCave();
        for (double x : new double[] { body.minX, body.maxX }) {
            for (double y : new double[] { body.minY, body.maxY }) {
                for (double z : new double[] { body.minZ, body.maxZ }) {
                    Vec3 corner = new Vec3(x, y, z);
                    if (cave != null && cave.distanceTo(corner) <= 0
                            || placement.boundary().ringDepth(corner, cave) > 0) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Returns whether a point lies in the portal cave behind the barrier, where players are safe. */
    public boolean isBehindBarrier(Vec3 point) {
        ArenaCave cave = placement.portalCave();
        return cave != null && cave.distanceTo(point) <= 0;
    }
}
