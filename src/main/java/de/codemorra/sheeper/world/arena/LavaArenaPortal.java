package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Builds the prototype portal and routes players between the overworld and the fixed arena. */
public final class LavaArenaPortal {
    private static final String RETURN_POINT = SheeperMod.MODID + ":lava_portal_return";
    private static final BlockPos EXIT = SheeperArenas.LAVA.arrival().south(3);

    private LavaArenaPortal() {
    }

    /**
     * Places or completes a two-block portal framed in polished blackstone.
     * Checks the full opening before changing any blocks.
     *
     * @param level world containing the portal
     * @param base bottom block of the portal opening
     * @return whether the portal has solid footing and fits in the available space
     */
    public static boolean place(ServerLevel level, BlockPos base) {
        if (!hasSafeFloor(level, base.below())) {
            return false;
        }
        BlockPos left = base.west();
        BlockPos right = base.east().above(2);
        for (BlockPos pos : BlockPos.betweenClosed(left, right)) {
            if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)) {
                return false;
            }
            BlockState current = level.getBlockState(pos);
            if (!current.isAir() && current != portalState(base, pos)) {
                return false;
            }
        }
        for (BlockPos pos : BlockPos.betweenClosed(left, right)) {
            BlockState state = portalState(base, pos);
            if (level.getBlockState(pos) != state) {
                level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
        return true;
    }

    private static BlockState portalState(BlockPos base, BlockPos pos) {
        return (pos.getX() == base.getX() && pos.getY() < base.getY() + 2
                ? ModBlocks.LAVA_PORTAL.get() : Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState();
    }

    /** Routes a player after portal contact, keeping the return point in the player's save. */
    public static void travel(ServerPlayer player, Vec3 departure) {
        var dimension = player.getLevel().dimension();
        if (dimension.equals(Level.OVERWORLD)) {
            enterArena(player, departure);
        } else if (dimension.equals(SheeperArenas.DIMENSION)) {
            returnToOverworld(player);
        }
    }

    private static void enterArena(ServerPlayer player, Vec3 departure) {
        ServerLevel destination = player.getLevel().getServer().getLevel(SheeperArenas.DIMENSION);
        if (destination == null) {
            player.displayClientMessage(Component.translatable("portal.sheeper.lava.unavailable"), true);
            return;
        }
        var arena = SheeperArenas.LAVA;
        arena.prepare(destination);
        Vec3 arrival = Vec3.atBottomCenterOf(arena.arrival());
        if (!isSafeLanding(player, destination, arrival) || !place(destination, EXIT)) {
            player.displayClientMessage(Component.translatable("portal.sheeper.lava.blocked"), true);
            return;
        }

        CompoundTag data = player.getPersistentData();
        Tag previous = data.get(RETURN_POINT);
        CompoundTag stored = new CompoundTag();
        stored.putDouble("X", departure.x);
        stored.putDouble("Y", departure.y);
        stored.putDouble("Z", departure.z);
        stored.putFloat("Yaw", player.getYRot());
        stored.putFloat("Pitch", player.getXRot());
        data.put(RETURN_POINT, stored);
        if (!teleport(player, destination, arrival, 0, 0)) {
            if (previous == null) {
                data.remove(RETURN_POINT);
            } else {
                data.put(RETURN_POINT, previous);
            }
        }
    }

    private static void returnToOverworld(ServerPlayer player) {
        ServerLevel overworld = player.getLevel().getServer().overworld();
        CompoundTag data = player.getPersistentData();
        CompoundTag stored = data.getCompound(RETURN_POINT);
        Vec3 arrival = null;
        if (stored.contains("X", Tag.TAG_DOUBLE) && stored.contains("Y", Tag.TAG_DOUBLE)
                && stored.contains("Z", Tag.TAG_DOUBLE)) {
            Vec3 recorded = new Vec3(stored.getDouble("X"), stored.getDouble("Y"), stored.getDouble("Z"));
            if (Double.isFinite(recorded.x) && Double.isFinite(recorded.y) && Double.isFinite(recorded.z)
                    && Level.isInSpawnableBounds(new BlockPos(recorded))) {
                arrival = isSafeLanding(player, overworld, recorded)
                        ? recorded : findSafeLanding(player, overworld, new BlockPos(recorded));
            }
        }
        if (arrival == null) {
            BlockPos spawn = overworld.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    overworld.getSharedSpawnPos());
            arrival = findSafeLanding(player, overworld, spawn);
        }
        if (arrival == null) {
            player.displayClientMessage(Component.translatable("portal.sheeper.lava.no_safe_return"), true);
        } else if (teleport(player, overworld, arrival, stored.getFloat("Yaw"), stored.getFloat("Pitch"))) {
            data.remove(RETURN_POINT);
        }
    }

    private static Vec3 findSafeLanding(ServerPlayer player, ServerLevel level, BlockPos center) {
        return BlockPos.findClosestMatch(center, 4, 4, pos -> isSafeLanding(player, level, Vec3.atBottomCenterOf(pos)))
                .map(Vec3::atBottomCenterOf).orElse(null);
    }

    private static boolean isSafeLanding(ServerPlayer player, ServerLevel level, Vec3 point) {
        var body = player.getDimensions(Pose.STANDING).makeBoundingBox(point);
        if (!level.isInWorldBounds(new BlockPos(point.x, body.maxY, point.z))
                || !level.getWorldBorder().isWithinBounds(body)
                || !hasSafeFloor(level, new BlockPos(point.x, point.y - 0.01, point.z))) {
            return false;
        }
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(body.minX, body.minY, body.minZ),
                new BlockPos(body.maxX, body.maxY, body.maxZ))) {
            BlockState state = level.getBlockState(pos);
            if (state.is(BlockTags.FIRE) || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.SWEET_BERRY_BUSH)
                    || state.is(Blocks.WITHER_ROSE)) {
                return false;
            }
        }
        // Check terrain only so players can share the same arrival platform.
        return !level.getBlockCollisions(player, body).iterator().hasNext() && !level.containsAnyLiquid(body);
    }

    private static boolean hasSafeFloor(ServerLevel level, BlockPos floor) {
        BlockState state = level.getBlockState(floor);
        return !state.is(Blocks.MAGMA_BLOCK) && !state.is(BlockTags.CAMPFIRES)
                && state.isFaceSturdy(level, floor, Direction.UP);
    }

    private static boolean teleport(ServerPlayer player, ServerLevel level, Vec3 point, float yaw, float pitch) {
        player.teleportTo(level, point.x, point.y, point.z, yaw, pitch);
        if (player.getLevel() != level) {
            return false;
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.hurtMarked = true;
        player.resetFallDistance();
        return true;
    }
}
