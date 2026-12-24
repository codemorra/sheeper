package de.codemorra.sheeper.entity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What the vortex does to the players in the fight area while Leviaram appears in it: it fills their air once, pulls
 * them to the middle around obstacles, turns them around the boss and finally pushes them out. Nothing of it hurts.
 * Nobody is moved into the portal cave or the water void's ring, and whoever is stuck stays there. Creative players and
 * spectators are left alone. Server only.
 */
final class WaterVortexCarry {
    /** Distance from the axis at which players circle, at least and beside a larger boss, in blocks. */
    private static final double CIRCLE_RADIUS = 4;
    private static final double BOSS_GAP = 2.5;
    /** Players this much farther from the axis than their circle are already part of it. */
    private static final double CIRCLE_MARGIN = 2;
    /** Turn per tick in radians, about 2.5 seconds for a full circle, in the vortex's direction. */
    private static final double TURN = 0.125;
    /** Fastest pull in blocks per tick; only the farthest ways through the largest arenas need it. */
    private static final double MAX_PULL = 2.5;
    /** Ticks over which the pull grows to its full speed. */
    private static final int PULL_EASE_TICKS = 10;
    /** Shortest time for the rest of the way, so that nobody is thrown into the circle. */
    private static final int MIN_PULL_TICKS = 6;
    /** Detours that the remaining distance does not show. */
    private static final double DETOUR = 1.15;
    /** Distance from the axis to which the pushback carries, its fastest speed, and its share of the way per tick. */
    private static final double PUSH_DISTANCE = 12;
    private static final double MAX_PUSH = 1.8;
    private static final double PUSH_SHARE = 0.3;
    private static final double PUSH_LIFT = 0.1;
    /** Cells ahead on the way to which a player may take a shortcut. */
    private static final int SHORTCUT_CELLS = 32;
    private static final double SAMPLE_STEP = 0.5;
    /** Height of a cell's point above its floor, so that a player does not catch on every edge. */
    private static final double CLEARANCE = 0.1;
    /** Least ticks between two searches for a player's way. */
    private static final int SEARCH_INTERVAL = 5;

    /** A player's way to the middle, cell by cell, and the tick of its search. */
    private record Way(List<BlockPos> cells, int searchedAt) {
    }

    private final LeviaramEntity boss;
    private final Map<UUID, Way> ways = new HashMap<>();
    private final Set<UUID> refilled = new HashSet<>();

    WaterVortexCarry(LeviaramEntity boss) {
        this.boss = boss;
    }

    /** Fills the air of everyone in the fight area who has not had this yet. */
    void refillAir() {
        for (ServerPlayer player : players()) {
            if (refilled.add(player.getUUID())) {
                player.setAirSupply(player.getMaxAirSupply());
            }
        }
    }

    /**
     * Pulls everyone toward the middle and turns those who are there around the boss.
     *
     * @param elapsed ticks since the pull began
     * @param remaining ticks until everyone should be there
     */
    void pull(int elapsed, int remaining) {
        Vec3 axis = boss.position();
        double circle = Math.max(CIRCLE_RADIUS, boss.getBbWidth() / 2 + BOSS_GAP);
        for (ServerPlayer player : players()) {
            player.stopRiding();
            Vec3 offset = player.position().subtract(axis);
            if (offset.horizontalDistance() <= circle + CIRCLE_MARGIN && Math.abs(offset.y) <= circle) {
                ways.remove(player.getUUID());
                move(player, circling(offset, circle));
                continue;
            }
            Vec3 aim = aim(player, axis, circle);
            if (aim == null) {
                continue;
            }
            Vec3 way = aim.subtract(player.position());
            double left = way.length() + Math.max(0, aim.distanceTo(axis) - circle) * DETOUR;
            double speed = Math.min(MAX_PULL, left / Math.max(MIN_PULL_TICKS, remaining))
                    * Math.min(1, (elapsed + 1.0) / PULL_EASE_TICKS);
            move(player, way.normalize().scale(Math.min(speed, way.length())));
        }
    }

    /** Carries everyone near the middle outward. */
    void push() {
        ways.clear();
        Vec3 axis = boss.position();
        for (ServerPlayer player : players()) {
            Vec3 offset = player.position().subtract(axis);
            double distance = offset.horizontalDistance();
            if (distance >= PUSH_DISTANCE) {
                continue;
            }
            Vec3 outward = distance < 1.0E-4 ? new Vec3(1, 0, 0)
                    : new Vec3(offset.x / distance, 0, offset.z / distance);
            Vec3 motion = outward.scale(Math.min(MAX_PUSH, (PUSH_DISTANCE - distance) * PUSH_SHARE));
            if (boss.admitsCarriedBody(player.getBoundingBox().move(motion))) {
                move(player, motion.add(0, PUSH_LIFT, 0));
            }
        }
    }

    private List<ServerPlayer> players() {
        return ((ServerLevel) boss.level).players().stream().filter(player -> player.isAlive() && !player.isRemoved()
                && !player.isSpectator() && !player.isCreative() && boss.containsAttackPoint(player.position()))
                .toList();
    }

    private static Vec3 circling(Vec3 offset, double circle) {
        double distance = offset.horizontalDistance();
        double angle = distance < 1.0E-4 ? 0 : Math.atan2(offset.z, offset.x);
        // The distance to the circle closes smoothly, so nobody jerks into it.
        double radius = distance + (circle - distance) * 0.2;
        return new Vec3(Math.cos(angle + TURN) * radius - offset.x, Mth.clamp(-offset.y * 0.15, -0.4, 0.4),
                Math.sin(angle + TURN) * radius - offset.z);
    }

    /** Returns the farthest point of the player's way that is free ahead, or null for a player who is stuck. */
    @Nullable
    private Vec3 aim(ServerPlayer player, Vec3 axis, double circle) {
        Way way = ways.get(player.getUUID());
        Vec3 aim = way == null ? null : shortcut(player, way.cells);
        if (aim == null && (way == null || boss.tickCount - way.searchedAt >= SEARCH_INTERVAL)) {
            way = new Way(WaterVortexPath.find(player.blockPosition(), axis, circle, this::isPassable), boss.tickCount);
            ways.put(player.getUUID(), way);
            aim = shortcut(player, way.cells);
            if (aim == null && !way.cells.isEmpty()) {
                // Beside an edge even the first cell may look blocked; its middle frees the player.
                aim = point(way.cells.get(0));
            }
        }
        return aim;
    }

    /** Finds the farthest cell ahead that the player reaches in a straight line and drops the ones before it. */
    @Nullable
    private Vec3 shortcut(ServerPlayer player, List<BlockPos> cells) {
        for (int index = Math.min(SHORTCUT_CELLS, cells.size()) - 1; index >= 0; index = index == 0 ? -1 : index / 2) {
            Vec3 point = point(cells.get(index));
            if (point.distanceToSqr(player.position()) > 0.01 && isFree(player, point)) {
                cells.subList(0, index).clear();
                return point;
            }
        }
        return null;
    }

    private static Vec3 point(BlockPos cell) {
        return Vec3.atBottomCenterOf(cell).add(0, CLEARANCE, 0);
    }

    private boolean isFree(ServerPlayer player, Vec3 point) {
        Vec3 way = point.subtract(player.position());
        AABB body = player.getBoundingBox().deflate(0.01);
        int samples = Mth.ceil(way.length() / SAMPLE_STEP);
        for (int sample = 1; sample <= samples; sample++) {
            AABB moved = body.move(way.scale((double) sample / samples));
            if (!WaterAttackBlocks.chunksLoaded((ServerLevel) boss.level, moved)
                    || boss.level.getBlockCollisions(player, moved).iterator().hasNext()) {
                return false;
            }
        }
        return true;
    }

    /** Returns whether a standing player fits into a cell of the fight area; forbidden parts are only left. */
    private boolean isPassable(BlockPos from, BlockPos to) {
        return isOpen(to) && isOpen(to.above()) && boss.containsAttackPoint(Vec3.atBottomCenterOf(to))
                && (boss.admitsCarriedBody(body(to)) || !boss.admitsCarriedBody(body(from)));
    }

    private boolean isOpen(BlockPos cell) {
        return WaterAttackBlocks.isLoaded((ServerLevel) boss.level, cell)
                && boss.level.getBlockState(cell).getCollisionShape(boss.level, cell).isEmpty();
    }

    private static AABB body(BlockPos cell) {
        Vec3 feet = Vec3.atBottomCenterOf(cell);
        return new AABB(feet.x - 0.3, feet.y, feet.z - 0.3, feet.x + 0.3, feet.y + 1.8, feet.z + 0.3);
    }

    private static void move(ServerPlayer player, Vec3 motion) {
        player.stopFallFlying();
        player.fallDistance = 0;
        WaterImpulse.apply(player, motion);
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        player.hurtMarked = false;
    }
}
