package de.codemorra.sheeper.entity;


import javax.annotation.Nullable;

import de.codemorra.sheeper.world.ArenaWater;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Block checks shared by the water attacks: line of sight and cover, without loading terrain. Arena blocks are
 * protected, so attacks stop at every block, leaves included.
 */
final class WaterAttackBlocks {
    private WaterAttackBlocks() {
    }

    /** Clips a beam at the first block in its way. */
    static BlockHitResult clipBeam(LeviaramEntity boss, Vec3 start, Vec3 end) {
        return boss.level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss));
    }

    /**
     * Follows a beam only as far as its chunks are loaded, instead of letting a long collision ray load terrain, and
     * within the fight area (arena edge, portal cave). The beam also crosses the water surface.
     *
     * @param direction the beam's unit direction
     * @param length the beam's full length
     * @return the point where the beam ends before any terrain shortens it
     */
    static Vec3 loadedTip(LeviaramEntity boss, Vec3 start, Vec3 direction, double length) {
        Vec3 end = start;
        for (double distance = Math.min(0.5D, length); distance <= length; distance += 0.5D) {
            Vec3 candidate = start.add(direction.scale(distance));
            if (!isSegmentLoaded(boss, end, candidate) || !boss.containsAttackPoint(candidate)) {
                return end;
            }
            end = candidate;
        }
        Vec3 tip = start.add(direction.scale(length));
        return isSegmentLoaded(boss, end, tip) && boss.containsAttackPoint(tip) ? tip : end;
    }

    /** Checks every chunk touched by one short ray step; at chunk corners both adjacent columns must be loaded. */
    private static boolean isSegmentLoaded(LeviaramEntity boss, Vec3 from, Vec3 to) {
        return chunksLoaded((ServerLevel) boss.level, new AABB(from, to));
    }

    /** Returns the point of a segment nearest to another point. */
    static Vec3 nearestOnSegment(Vec3 start, Vec3 end, Vec3 point) {
        Vec3 segment = end.subtract(start);
        double lengthSquared = segment.lengthSqr();
        double fraction = lengthSquared < 1.0E-8D ? 0
                : Mth.clamp(point.subtract(start).dot(segment) / lengthSquared, 0, 1);
        return start.add(segment.scale(fraction));
    }

    /** Returns the point of a player's body nearest to another point. */
    static Vec3 nearestBodyPoint(Vec3 point, ServerPlayer player) {
        AABB box = player.getBoundingBox();
        return new Vec3(Mth.clamp(point.x, box.minX, box.maxX), Mth.clamp(point.y, box.minY, box.maxY),
                Mth.clamp(point.z, box.minZ, box.maxZ));
    }

    /** Traces blast cover only through terrain the server already has loaded. */
    @Nullable
    static BlockHitResult clipLoaded(LeviaramEntity boss, ServerLevel level, Vec3 start, Vec3 end) {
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
