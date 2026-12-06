package de.codemorra.sheeper.world.arena;

import java.util.LinkedHashMap;
import java.util.Map;

import javax.annotation.Nullable;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Binds the prototype Lava portal to the shared arena lifecycle. */
public final class LavaArenaPortal {
    private static final String VISIT = SheeperMod.MODID + ":arena_visit";
    private static final int PLACEMENT_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private LavaArenaPortal() {
    }

    /** Creates and registers an Overworld prototype with all of its frame blocks. */
    public static boolean placeEntrance(ServerLevel level, BlockPos base) {
        ServerLevel arenas = arenaLevel(level);
        if (!Level.OVERWORLD.equals(level.dimension()) || arenas == null) {
            return false;
        }
        ArenaSlots slots = ArenaSlots.get(arenas);
        ArenaPortals catalog = slots.portalStructures();
        ArenaPortals.Structure existing = catalog.anchor(base);
        if (existing != null) {
            return existing.isIntact(level);
        }
        ArenaPortals.Structure portal = structure(base);
        if (!fits(level, portal) || !catalog.add(portal)) {
            return false;
        }
        try {
            // Record membership first so a partially written structure can be retired after a crash.
            catalog.markForValidation(arenas, slots, portal);
        } catch (IllegalStateException failure) {
            catalog.remove(portal);
            throw failure;
        }
        return placeBlocks(level, portal);
    }

    /** Places the prototype return portal in its protected arena entrance. */
    public static boolean place(ServerLevel level, BlockPos base) {
        ArenaPortals.Structure portal = structure(base);
        return SheeperArenas.DIMENSION.equals(level.dimension()) && fits(level, portal) && placeBlocks(level, portal);
    }

    private static ArenaPortals.Structure structure(BlockPos base) {
        Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(base.west(), base.east().above(2))) {
            Block block = pos.getX() == base.getX() && pos.getY() < base.getY() + 2
                    ? ModBlocks.ARENA_PORTAL.get() : Blocks.POLISHED_BLACKSTONE_BRICKS;
            blocks.put(pos.immutable(), block.defaultBlockState());
        }
        return new ArenaPortals.Structure(base, ArenaSlots.LAVA, blocks);
    }

    private static boolean fits(ServerLevel level, ArenaPortals.Structure portal) {
        if (!hasSafeFloor(level, portal.anchor().below())) {
            return false;
        }
        return portal.blocks().entrySet().stream().allMatch(entry -> {
            BlockPos pos = entry.getKey();
            if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)) {
                return false;
            }
            BlockState current = level.getBlockState(pos);
            return current.isAir() || current == entry.getValue();
        });
    }

    private static boolean placeBlocks(ServerLevel level, ArenaPortals.Structure portal) {
        for (var entry : portal.blocks().entrySet()) {
            if (level.getBlockState(entry.getKey()) != entry.getValue()
                    && !ArenaProtection.setInfrastructureBlock(level, entry.getKey(), entry.getValue(), PLACEMENT_FLAGS)) {
                return false;
            }
        }
        return true;
    }

    /** Routes a player after contact with an opening block. */
    public static void travel(ServerPlayer player, BlockPos contact) {
        ServerLevel source = player.getLevel();
        if (Level.OVERWORLD.equals(source.dimension())) {
            enterArena(player, contact);
        } else if (SheeperArenas.DIMENSION.equals(source.dimension())) {
            ArenaPlacement placement = ArenaProtection.placementAt(source, contact);
            if (placement != null) {
                BlockPos exit = placement.arrival().south(3);
                if (contact.equals(exit) || contact.equals(exit.above())) {
                    leave(player);
                }
            }
        }
    }

    private static void enterArena(ServerPlayer player, BlockPos contact) {
        ServerLevel source = player.getLevel();
        ServerLevel arenas = arenaLevel(source);
        if (arenas == null) {
            message(player, "unavailable");
            return;
        }
        ArenaSlots slots = ArenaSlots.get(arenas);
        ArenaPortals catalog = slots.portalStructures();
        ArenaPortals.Structure portal = catalog.at(contact);
        if (portal == null || !portal.element().equals(ArenaSlots.LAVA) || !portal.isIntact(source)) {
            return;
        }
        var reservation = slots.reserveLavaPortal(arenas, portal.anchor()).orElse(null);
        if (reservation == null) {
            message(player, "unavailable");
        } else if (slots.state(reservation).orElseThrow() == ArenaSlots.State.BUILDING) {
            if (catalog.waiting().put(player.getUUID(), contact.immutable()) == null) {
                message(player, "building");
            }
        } else {
            arrive(player, arenas, slots, reservation);
        }
    }

    private static void arrive(ServerPlayer player, ServerLevel arenas, ArenaSlots slots,
            ArenaSlots.Reservation reservation) {
        ArenaPlacement placement = slots.readyPlacement(reservation).orElse(null);
        if (placement == null) {
            return;
        }
        if (slots.hasVictory(reservation)) {
            message(player, "encounter_over");
            player.setPortalCooldown();
            return;
        }
        Vec3 arrival = Vec3.atBottomCenterOf(placement.arrival());
        if (!isSafeLanding(player, arenas, arrival) || !place(arenas, placement.arrival().south(3))) {
            message(player, "blocked");
            return;
        }
        CompoundTag visit = new CompoundTag();
        visit.putLong("Portal", reservation.portal().asLong());
        visit.putUUID("Arena", reservation.id());
        player.getPersistentData().put(VISIT, visit);
        if (!teleport(player, arenas, arrival)) {
            player.getPersistentData().remove(VISIT);
        }
    }

    /** Returns an arena visitor to the shared portal site, with an Overworld spawn fallback. */
    public static boolean leave(ServerPlayer player) {
        return SheeperArenas.DIMENSION.equals(player.getLevel().dimension()) && returnToOverworld(player);
    }

    private static boolean returnToOverworld(ServerPlayer player) {
        CompoundTag visit = player.getPersistentData().getCompound(VISIT);
        return returnToOverworld(player, visit.contains("Portal", Tag.TAG_LONG) ? BlockPos.of(visit.getLong("Portal")) : null);
    }

    static boolean returnToOverworld(ServerPlayer player, @Nullable BlockPos anchor) {
        ServerLevel overworld = player.getServer().overworld();
        Vec3 arrival = anchor != null && Level.isInSpawnableBounds(anchor)
                ? findSafeLanding(player, overworld, anchor.north(), 4) : null;
        if (arrival == null) {
            BlockPos sharedSpawn = overworld.getSharedSpawnPos();
            BlockPos insideBorder = overworld.getWorldBorder().clampToBounds(sharedSpawn.getX(), sharedSpawn.getY(),
                    sharedSpawn.getZ());
            BlockPos spawn = overworld.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    insideBorder);
            arrival = findSafeLanding(player, overworld, spawn, 16);
            if (arrival == null) {
                arrival = createFallbackLanding(player, overworld, insideBorder);
            }
        }
        if (arrival == null) {
            message(player, "no_safe_return");
            return false;
        }
        if (!teleport(player, overworld, arrival)) {
            return false;
        }
        player.getPersistentData().remove(VISIT);
        return true;
    }

    /** Returns offline visitors when their original encounter or reservation has ended. */
    public static void onLogin(ServerPlayer player) {
        ServerLevel level = player.getLevel();
        if (!SheeperArenas.DIMENSION.equals(level.dimension())) {
            player.getPersistentData().remove(VISIT);
            return;
        }
        CompoundTag visit = player.getPersistentData().getCompound(VISIT);
        ArenaSlots slots = ArenaSlots.get(level);
        BlockPos anchor = BlockPos.of(visit.getLong("Portal"));
        ArenaPortals.Structure portal = slots.portalStructures().anchor(anchor);
        var reservation = slots.reservationForPortal(anchor).orElse(null);
        if (!slots.isReadable() || portal == null || reservation == null || !visit.hasUUID("Arena")
                || !reservation.id().equals(visit.getUUID("Arena")) || !slots.containsPlayer(reservation, player)
                || slots.hasVictory(reservation) || !portal.isIntact(player.getServer().overworld())) {
            returnToOverworld(player);
        }
    }

    /** Preserves the return site while vanilla creates the replacement player after death. */
    public static void copyVisitOnDeath(ServerPlayer original, ServerPlayer replacement) {
        if (SheeperArenas.DIMENSION.equals(original.getLevel().dimension())) {
            CompoundTag visit = original.getPersistentData().getCompound(VISIT);
            replacement.getPersistentData().put(VISIT, visit.copy());
        }
    }

    /** Resolves the arena visit once vanilla has completed respawning the player. */
    public static void onRespawn(ServerPlayer player) {
        if (player.getPersistentData().contains(VISIT)) {
            returnToOverworld(player);
        }
    }

    /** Advances pending visitors and retires damaged portal structures in loaded chunks. */
    public static void tick(ServerLevel overworld) {
        ServerLevel arenas = arenaLevel(overworld);
        if (arenas == null) {
            return;
        }
        ArenaSlots slots = ArenaSlots.get(arenas);
        ArenaPortals catalog = slots.portalStructures();
        if (!slots.isReadable()) {
            return;
        }
        var waiting = catalog.waiting().entrySet().iterator();
        while (waiting.hasNext()) {
            var entry = waiting.next();
            ServerPlayer player = overworld.getServer().getPlayerList().getPlayer(entry.getKey());
            ArenaPortals.Structure portal = catalog.at(entry.getValue());
            if (player == null || !player.isAlive() || player.isSpectator() || player.isPassenger()
                    || player.isVehicle() || player.getLevel() != overworld || portal == null
                    || !ArenaPortalBlock.touches(player, entry.getValue()) || !portal.isIntact(overworld)) {
                waiting.remove();
                continue;
            }
            var reservation = slots.reservationForPortal(portal.anchor()).orElse(null);
            if (reservation == null || slots.state(reservation).orElseThrow() != ArenaSlots.State.BUILDING) {
                waiting.remove();
                if (reservation != null) {
                    arrive(player, arenas, slots, reservation);
                }
            }
        }
        catalog.validate(overworld, arenas, slots);
    }

    private static ServerLevel arenaLevel(ServerLevel level) {
        return level.getServer().getLevel(SheeperArenas.DIMENSION);
    }

    private static void message(ServerPlayer player, String status) {
        player.displayClientMessage(Component.translatable("portal.sheeper.lava." + status), true);
    }

    private static Vec3 findSafeLanding(ServerPlayer player, ServerLevel level, BlockPos center, int radius) {
        return BlockPos.findClosestMatch(center, radius, 4, pos -> isSafeLanding(player, level, Vec3.atBottomCenterOf(pos)))
                .map(Vec3::atBottomCenterOf).orElse(null);
    }

    private static Vec3 createFallbackLanding(ServerPlayer player, ServerLevel level, BlockPos spawn) {
        // A void or obstructed spawn can need a floor. Only add one in an otherwise empty column.
        BlockPos high = new BlockPos(spawn.getX(), level.getMaxBuildHeight() - 4, spawn.getZ());
        return BlockPos.findClosestMatch(high, 8, 1, pos -> {
            Vec3 feet = Vec3.atBottomCenterOf(pos);
            var body = player.getDimensions(Pose.STANDING).makeBoundingBox(feet);
            return isWithinBorder(level, body) && level.isInWorldBounds(pos.above())
                    && level.isEmptyBlock(pos.below()) && level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above())
                    && !level.getBlockCollisions(player, body).iterator().hasNext();
        }).filter(pos -> level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState()))
                .map(Vec3::atBottomCenterOf).filter(point -> isSafeLanding(player, level, point)).orElse(null);
    }

    private static boolean isSafeLanding(ServerPlayer player, ServerLevel level, Vec3 point) {
        var body = player.getDimensions(Pose.STANDING).makeBoundingBox(point);
        if (!level.isInWorldBounds(new BlockPos(point.x, body.maxY, point.z))
                || !isWithinBorder(level, body)
                || !hasSafeFloor(level, new BlockPos(point.x, point.y - 0.01, point.z))) {
            return false;
        }
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(body.minX, body.minY, body.minZ),
                new BlockPos(body.maxX, body.maxY, body.maxZ))) {
            BlockState state = level.getBlockState(pos);
            if (state.is(BlockTags.FIRE) || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.SWEET_BERRY_BUSH)
                    || state.is(Blocks.WITHER_ROSE) || state.is(ModBlocks.ARENA_PORTAL.get())) {
                return false;
            }
        }
        // Check terrain only so players can share the same arrival platform.
        return !level.getBlockCollisions(player, body).iterator().hasNext() && !level.containsAnyLiquid(body);
    }

    private static boolean isWithinBorder(ServerLevel level, AABB body) {
        var border = level.getWorldBorder();
        return body.minX >= border.getMinX() && body.maxX <= border.getMaxX()
                && body.minZ >= border.getMinZ() && body.maxZ <= border.getMaxZ();
    }

    private static boolean hasSafeFloor(ServerLevel level, BlockPos floor) {
        BlockState state = level.getBlockState(floor);
        return !state.is(Blocks.MAGMA_BLOCK) && !state.is(BlockTags.CAMPFIRES)
                && state.isFaceSturdy(level, floor, Direction.UP);
    }

    private static boolean teleport(ServerPlayer player, ServerLevel level, Vec3 point) {
        player.teleportTo(level, point.x, point.y, point.z, player.getYRot(), player.getXRot());
        if (player.getLevel() != level) {
            return false;
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.hurtMarked = true;
        player.resetFallDistance();
        player.setPortalCooldown();
        level.playSound(null, point.x, point.y, point.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.6F, 0.5F);
        return true;
    }
}
