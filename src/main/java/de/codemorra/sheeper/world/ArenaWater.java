package de.codemorra.sheeper.world;

import de.codemorra.sheeper.world.arena.WaterArenaAir;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Water cell checks shared by the water attacks and their particles, and the coremod hooks that let
 * {@link WaterArenaAir} decide air loss and vent lift in the water arenas.
 */
public final class ArenaWater {
    private ArenaWater() {
    }

    /**
     * Checks terrain clearance without requiring a fluid block. Non-colliding plants and attachments count as open;
     * solid shapes and other fluids do not.
     */
    public static boolean isOpenCell(Level level, BlockPos pos) {
        var state = level.getBlockState(pos);
        var fluid = state.getFluidState();
        return (fluid.isEmpty() || fluid.is(FluidTags.WATER))
                && state.getCollisionShape(level, pos).isEmpty();
    }

    /** Checks the free part of a block at a bubble's or wave's point. */
    public static boolean isClearWaterPoint(Level level, Vec3 point) {
        return isClearWaterColumn(level, point, point.y);
    }

    /** Checks vertical travel against collision shapes, including thin blocks between particle ticks. */
    public static boolean isClearWaterColumn(Level level, Vec3 point, double previousY) {
        double low = Math.min(previousY, point.y);
        double high = Math.max(previousY, point.y);
        BlockPos pos = new BlockPos(point.x, low, point.z);
        double x = point.x - pos.getX();
        double z = point.z - pos.getZ();
        for (int y = pos.getY(); y <= Math.floor(high); y++) {
            BlockPos cell = pos.atY(y);
            var state = level.getBlockState(cell);
            var fluid = state.getFluidState();
            if (!fluid.isEmpty() && !fluid.is(FluidTags.WATER)) {
                return false;
            }
            var shape = state.getCollisionShape(level, cell);
            if (shape.isEmpty()) {
                continue;
            }
            for (var box : shape.toAabbs()) {
                if (x >= box.minX && x < box.maxX && z >= box.minZ && z < box.maxZ
                        && high >= y + box.minY && low < y + box.maxY) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Coremod hook after vanilla's air loss: in the water arenas of the arena dimension {@link WaterArenaAir} decides,
     * elsewhere the vanilla result stays.
     */
    public static int adjustAirLoss(int vanilla, LivingEntity entity) {
        return entity instanceof Player player && WaterArenaAir.applies(player)
                ? WaterArenaAir.airAfterLoss(vanilla, player) : vanilla;
    }

    /**
     * Coremod hook after water drag: lifts players above the air vents of the water arenas ({@link WaterArenaAir})
     * without replacing input or knockback.
     */
    public static Vec3 applyAirVentLift(Vec3 movement, LivingEntity entity) {
        return entity instanceof Player player && WaterArenaAir.applies(player)
                ? WaterArenaAir.lifted(movement, player) : movement;
    }
}
