package de.codemorra.sheeper.entity;


import javax.annotation.Nullable;

import de.codemorra.sheeper.world.ArenaWater;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Block checks shared by the water attacks: line of sight and cover, without loading terrain. Arena blocks are
 * protected, so attacks stop at every block, leaves included.
 */
final class WaterAttackBlocks {
    private WaterAttackBlocks() {
    }

    /** Checks the boss's sight to a target through terrain. */
    static boolean hasLineOfSight(AbyssSheeperEntity boss, Entity target) {
        if (boss.level != target.level || boss.getEyePosition().distanceToSqr(target.getEyePosition()) > 128 * 128) {
            return false;
        }
        return boss.level.clip(new ClipContext(boss.getEyePosition(), target.getEyePosition(),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss)).getType() == HitResult.Type.MISS;
    }

    /** Clips a beam at the first block in its way. */
    static BlockHitResult clipBeam(AbyssSheeperEntity boss, Vec3 start, Vec3 end) {
        return boss.level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss));
    }

    /** Traces blast cover only through terrain the server already has loaded. */
    @Nullable
    static BlockHitResult clipLoaded(AbyssSheeperEntity boss, ServerLevel level, Vec3 start, Vec3 end) {
        return chunksLoaded(level, new AABB(start, end))
                ? level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss))
                : null;
    }

    /** Returns whether a point lies in water, free of block collision and other fluids. */
    static boolean isClearWater(Level level, Vec3 point) {
        return level.getFluidState(new BlockPos(point)).is(FluidTags.WATER) && ArenaWater.isClearWaterPoint(level, point);
    }

    /** Checks a position's chunk without loading or generating terrain. */
    static boolean isLoaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()),
                SectionPos.blockToSectionCoord(pos.getZ())) != null;
    }

    /** Checks the bounding chunks without loading or generating terrain. */
    static boolean chunksLoaded(ServerLevel level, AABB bounds) {
        for (int x = Mth.floor(bounds.minX) >> 4; x <= Mth.floor(bounds.maxX) >> 4; x++) {
            for (int z = Mth.floor(bounds.minZ) >> 4; z <= Mth.floor(bounds.maxZ) >> 4; z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) {
                    return false;
                }
            }
        }
        return true;
    }
}
