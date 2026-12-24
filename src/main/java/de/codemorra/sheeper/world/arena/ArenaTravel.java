package de.codemorra.sheeper.world.arena;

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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Binds the arena portals of every element to the shared arena lifecycle: entering, leaving and returning visitors. */
public final class ArenaTravel {
    private static final String VISIT = SheeperMod.MODID + ":arena_visit";

    private ArenaTravel() {
    }

    /**
     * Sends a player who touched a portal surface through it: from an Overworld portal into its arena, from an
     * arena's return portal back to the Overworld portal of that arena, whichever portal the player entered through.
     */
    public static void travel(ServerPlayer player, BlockPos contact) {
        if (Level.OVERWORLD.equals(player.getLevel().dimension())) {
            enterArena(player, contact);
        } else if (ArenaProtection.placementAt(player.getLevel(), contact) != null) {
            BlockPos anchor = ArenaSlots.get(player.getLevel()).reservationAt(contact)
                    .map(ArenaSlots.Reservation::portal).orElse(null);
            returnToOverworld(player, anchor);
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
        if (portal == null || !portal.isIntact(source)) {
            return;
        }
        var reservation = slots.reservationForPortal(portal.anchor()).orElse(null);
        if (reservation != null && !reservation.element().equals(portal.element())) {
            return;
        }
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
        if (!isSafeLanding(player, arenas, arrival)) {
            message(player, "blocked");
            return;
        }
        CompoundTag visit = new CompoundTag();
        visit.putLong("Portal", reservation.portal().asLong());
        visit.putUUID("Arena", reservation.id());
        player.getPersistentData().put(VISIT, visit);
        if (!teleport(player, arenas, arrival, placement.arrivalFacing().toYRot(), 0,
                ArenaPortalBlock.Type.byElement(reservation.element()).orElse(null))) {
            player.getPersistentData().remove(VISIT);
            return;
        }
        placement.placeInscription(arenas);
        ArenaLayoutUnlocks.unlock(player, reservation);
        slots.startPreRound(arenas, reservation);
    }

    /**
     * Moves a player within the arena dimension to the arrival in front of an arena's return portal, facing away
     * from it, with the travel sound of the arena's element.
     *
     * @return whether the player has been moved
     */
    static boolean toArrival(ServerPlayer player, ArenaPlacement placement, ArenaSlots.Reservation reservation) {
        return teleport(player, player.getLevel(), Vec3.atBottomCenterOf(placement.arrival()),
                placement.arrivalFacing().toYRot(), 0, ArenaPortalBlock.Type.byElement(reservation.element()).orElse(null));
    }

    /**
     * Returns an arena visitor to the shared portal site, with an Overworld spawn fallback.
     *
     * @return whether the player was in the arena dimension and has been returned
     */
    public static boolean leave(ServerPlayer player) {
        return SheeperArenas.DIMENSION.equals(player.getLevel().dimension()) && returnToOverworld(player);
    }

    private static boolean returnToOverworld(ServerPlayer player) {
        CompoundTag visit = player.getPersistentData().getCompound(VISIT);
        return returnToOverworld(player, visit.contains("Portal", Tag.TAG_LONG) ? BlockPos.of(visit.getLong("Portal")) : null);
    }

    /**
     * Brings a player to the Overworld: in front of the portal's opening if possible, facing away from it, else
     * somewhere around the portal site, else at the world spawn.
     *
     * @param anchor the Overworld portal's anchor, or {@code null} to go straight to the world spawn
     * @return whether the player has been moved
     */
    static boolean returnToOverworld(ServerPlayer player, @Nullable BlockPos anchor) {
        ServerLevel overworld = player.getServer().overworld();
        float yaw = player.getYRot();
        Vec3 arrival = null;
        if (anchor != null && Level.isInSpawnableBounds(anchor)) {
            Landing front = findFrontLanding(player, overworld, anchor);
            if (front != null) {
                arrival = front.point();
                yaw = front.yaw();
            } else {
                arrival = findSafeLanding(player, overworld, anchor.north(), 4);
            }
        }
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
        if (!teleport(player, overworld, arrival, yaw, player.getXRot(), portalType(player, anchor))) {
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
        player.displayClientMessage(Component.translatable("portal.sheeper.travel." + status), true);
    }

    /**
     * Finds a safe spot directly in front of or behind the portal's opening, nearest rows first, at the opening's
     * floor height or one block above or below.
     *
     * @return the spot and the yaw facing away from the portal, or {@code null} if the portal is unknown or both
     *         sides are blocked
     */
    @Nullable
    private static Landing findFrontLanding(ServerPlayer player, ServerLevel overworld, BlockPos anchor) {
        Direction.Axis axis = portalAxis(overworld, anchor);
        if (axis == null) {
            return null;
        }
        Direction.Axis normal = axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        Direction along = Direction.get(Direction.AxisDirection.POSITIVE, axis);
        Direction[] sides = { Direction.get(Direction.AxisDirection.POSITIVE, normal),
                Direction.get(Direction.AxisDirection.NEGATIVE, normal) };
        for (int distance = 1; distance <= 2; distance++) {
            for (Direction side : sides) {
                for (int column = 0; column < 2; column++) {
                    for (int dy : new int[] { 0, 1, -1 }) {
                        Vec3 point = Vec3.atBottomCenterOf(anchor.relative(along, column).relative(side, distance).above(dy));
                        if (isSafeLanding(player, overworld, point)) {
                            return new Landing(point, side.toYRot());
                        }
                    }
                }
            }
        }
        return null;
    }

    /** Reads the portal's axis from its saved structure, which outlives a damaged surface. */
    @Nullable
    private static Direction.Axis portalAxis(ServerLevel overworld, BlockPos anchor) {
        ServerLevel arenas = arenaLevel(overworld);
        ArenaPortals.Structure portal = arenas == null ? null : ArenaSlots.get(arenas).portalStructures().anchor(anchor);
        BlockState state = portal == null ? null : portal.blocks().get(anchor);
        return state != null && state.hasProperty(ArenaPortalBlock.AXIS) ? state.getValue(ArenaPortalBlock.AXIS) : null;
    }

    private record Landing(Vec3 point, float yaw) {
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
        // Check terrain only so players can share the same arrival.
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

    /** Returns the element of the arena behind an Overworld portal, or null once it has no reserved arena. */
    @Nullable
    private static ArenaPortalBlock.Type portalType(ServerPlayer player, @Nullable BlockPos anchor) {
        ServerLevel arenas = player.getServer().getLevel(SheeperArenas.DIMENSION);
        if (anchor == null || arenas == null) {
            return null;
        }
        return ArenaSlots.get(arenas).reservationForPortal(anchor)
                .flatMap(reservation -> ArenaPortalBlock.Type.byElement(reservation.element())).orElse(null);
    }

    /**
     * @param type the element of the portal travelled through, whose sound plays at the arrival; null for a return
     *        without a reserved arena, which sounds like the lava portal
     */
    private static boolean teleport(ServerPlayer player, ServerLevel level, Vec3 point, float yaw, float pitch,
            @Nullable ArenaPortalBlock.Type type) {
        player.teleportTo(level, point.x, point.y, point.z, yaw, pitch);
        if (player.getLevel() != level) {
            return false;
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.hurtMarked = true;
        player.resetFallDistance();
        // Keeps a player who walks straight back into a portal from bouncing between the dimensions. The portal
        // block renews the cooldown while the player stays inside, so only a new step into it travels again.
        player.setPortalCooldown();
        playTravelSound(level, point, type == null ? ArenaPortalBlock.Type.LAVA : type);
        return true;
    }

    /** A dull whoosh of fire, a sharp crack of lightning, or a splash (test values). */
    private static void playTravelSound(ServerLevel level, Vec3 point, ArenaPortalBlock.Type type) {
        switch (type) {
            case LAVA -> level.playSound(null, point.x, point.y, point.z, SoundEvents.FIRECHARGE_USE,
                    SoundSource.PLAYERS, 0.6F, 0.5F);
            case LIGHTNING -> level.playSound(null, point.x, point.y, point.z, SoundEvents.LIGHTNING_BOLT_IMPACT,
                    SoundSource.PLAYERS, 0.5F, 1.3F);
            case WATER -> level.playSound(null, point.x, point.y, point.z, SoundEvents.PLAYER_SPLASH_HIGH_SPEED,
                    SoundSource.PLAYERS, 0.5F, 0.9F);
        }
    }
}
