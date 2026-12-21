package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.block.ArenaBarrierBlock;
import de.codemorra.sheeper.network.ArenaBoundaryPacket;
import de.codemorra.sheeper.network.ModNetwork;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Keeps players and Sheeper mobs between the invisible floor and ceiling of their arena (D61), like the planes
 * of a water arena, and within the side bound of the island. Above the void Sheeper mobs stop at the cliff edge, while
 * players may fall. Projectiles and all other entities pass freely. Clients predict the stop, but vanilla ignores vertical deviations in reported player positions, so the
 * server also returns a player who crossed a bound.
 */
public final class ArenaConfinement {
    /** Covers the step-up attempt that collision resolution makes with the same shapes. */
    private static final double STEP_MARGIN = 2;
    /** Longer jumps come from commands or portals, which must not be undone. */
    private static final double MAX_CORRECTION_SQR = 64;

    @Nullable
    private static volatile ArenaBoundary client;
    private static volatile boolean clientEntryClosed;
    /** Players this close to a barrier, in blocks along each axis, are warned before leaving the fight. */
    private static final int WARNING_DISTANCE = 3;
    private static final int WARNING_INTERVAL_TICKS = 20;
    // Server thread only. A respawned or reconnected player is a new object and receives a fresh packet.
    private static final Map<ServerPlayer, ArenaBoundaryPacket> SENT = new WeakHashMap<>();
    // Server thread only: the last position of each confined player whose body was between the planes.
    private static final Map<ServerPlayer, Vec3> LAST_INSIDE = new WeakHashMap<>();

    private ArenaConfinement() {
    }

    /** Sends the player's current boundary whenever it differs from the last one that player received. */
    public static void synchronize(ServerPlayer player) {
        ArenaBoundaryPacket packet = ArenaBoundaryPacket.capture(player);
        if (!packet.equals(SENT.get(player))) {
            SENT.put(player, packet);
            ModNetwork.sendArenaBoundary(player, packet);
        }
    }

    /**
     * Returns a player who crossed a plane since the last check to the last position between the planes. A player
     * who arrives from above, for example after flying up in creative mode, stays free until going below the ceiling.
     */
    public static void enforce(ServerPlayer player) {
        ArenaBoundary boundary = boundary(player);
        if (boundary == null) {
            LAST_INSIDE.remove(player);
            return;
        }
        if (boundary.containsHeight(player.getBoundingBox()) && boundary.containsSide(player.getBoundingBox())) {
            LAST_INSIDE.put(player, player.position());
            return;
        }
        Vec3 last = LAST_INSIDE.remove(player);
        if (last != null && last.distanceToSqr(player.position()) <= MAX_CORRECTION_SQR) {
            player.connection.teleport(last.x, last.y, last.z, player.getYRot(), player.getXRot());
            LAST_INSIDE.put(player, last);
        }
    }

    /**
     * Returns a player who is shut out of their arena's fight but stands in its fight area, for example after an ender
     * pearl, a command or a login at a saved position, to the arrival in front of the return portal.
     */
    public static void returnShutOut(ServerPlayer player) {
        if (!player.isAlive() || !ArenaProtection.isEntryClosedTo(player)) {
            return;
        }
        ArenaPlacement placement = ArenaProtection.placementAt(player.getLevel(), player.blockPosition());
        if (placement != null && placement.isInFightArea(player.position())) {
            Vec3 arrival = Vec3.atBottomCenterOf(placement.arrival());
            player.connection.teleport(arrival.x, arrival.y, arrival.z, placement.arrivalFacing().toYRot(), 0);
            LAST_INSIDE.remove(player);
        }
    }

    /**
     * Warns a participant near the barrier on the fight side that leaving shuts them out of the running fight, and
     * the last participant that the boss then recovers with entry closed to everyone. Repeated each second while it
     * applies, so the action bar keeps showing it.
     */
    public static void warnBeforeLeaving(ServerPlayer player) {
        if (player.tickCount % WARNING_INTERVAL_TICKS != 0 || !player.isAlive() || player.isCreative()
                || player.isSpectator() || !SheeperArenas.DIMENSION.equals(player.getLevel().dimension())) {
            return;
        }
        ServerLevel level = player.getLevel();
        ArenaEntry entry = ArenaSlots.get(level).entryAt(player.blockPosition()).orElse(null);
        ArenaPlacement placement = ArenaProtection.placementAt(level, player.blockPosition());
        if (entry == null || placement == null || !entry.isParticipant(player.getUUID())
                || !placement.isInFightArea(player.position()) || !isNearBarrier(level, player)) {
            return;
        }
        String warning = entry.isLastParticipant(player.getUUID()) ? "boss_recovers" : "locked_out";
        player.displayClientMessage(Component.translatable("arena.sheeper.leave." + warning), true);
    }

    private static boolean isNearBarrier(ServerLevel level, ServerPlayer player) {
        BlockPos feet = player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-WARNING_DISTANCE, -WARNING_DISTANCE, -WARNING_DISTANCE),
                feet.offset(WARNING_DISTANCE, WARNING_DISTANCE, WARNING_DISTANCE))) {
            if (level.getBlockState(pos).is(ModBlocks.ARENA_BARRIER.get())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns whether the arena barriers block a player: the fight of the player's arena is closed to them. The server
     * uses the state last sent to the player, the client the state it received for its own player, so both predict
     * the same collision.
     */
    public static boolean isEntryClosedTo(Player player) {
        if (player.level.isClientSide) {
            return clientEntryClosed;
        }
        ArenaBoundaryPacket sent = player instanceof ServerPlayer server ? SENT.get(server) : null;
        return sent != null && sent.entryClosed();
    }

    /**
     * Returns whether the barriers of the player's arena are hidden, so they do not slow the player either. The
     * server uses the state last sent to the player, the client the state it received, as for {@link
     * #isEntryClosedTo}.
     */
    public static boolean areBarriersHiddenFor(Player player) {
        if (player.level.isClientSide) {
            return ArenaBarrierBlock.clientVisibility() == ArenaBarrierBlock.Visibility.HIDDEN;
        }
        ArenaBoundaryPacket sent = player instanceof ServerPlayer server ? SENT.get(server) : null;
        return sent != null && sent.barriers() == ArenaBarrierBlock.Visibility.HIDDEN;
    }

    /**
     * Stores the local player's boundary for client-side prediction.
     *
     * @param boundary the enclosing planes, or null outside every arena
     * @param entryClosed whether the fight of the enclosing arena is closed to the local player
     */
    public static void receive(@Nullable ArenaBoundary boundary, boolean entryClosed) {
        client = boundary;
        clientEntryClosed = entryClosed;
    }

    /** Returns the local player's current boundary on the client, or null outside every arena. */
    @Nullable
    public static ArenaBoundary clientBoundary() {
        return client;
    }

    /**
     * Returns whether a server-side body would fit inside the arena at the entity's position. Outside every
     * arena any target is allowed.
     */
    public static boolean allows(ServerLevel level, Entity entity, AABB body) {
        ArenaPlacement placement = ArenaProtection.placementAt(level, entity.blockPosition());
        return placement == null || placement.containsBody(body);
    }

    /**
     * {@code Entity.collide} hook: adds the floor and ceiling planes and the side bound's walls that the movement could
     * reach to the collision shapes, on the client for the local player's prediction and on the server for authoritative movement.
     *
     * @param collisions the entity collision shapes vanilla found for the movement
     * @param movement requested displacement before collision resolution
     * @return the original shapes, or a copy that also contains the reachable planes
     */
    public static List<VoxelShape> collisions(List<VoxelShape> collisions, Entity entity, Vec3 movement) {
        ArenaBoundary boundary = boundary(entity);
        AABB body = entity.getBoundingBox();
        // An entity above the ceiling, for example after flying up in creative mode, must not be trapped there.
        if (boundary == null || !boundary.covers(entity.getX(), entity.getZ()) || !boundary.containsHeight(body)) {
            return collisions;
        }
        AABB reach = body.expandTowards(movement).expandTowards(0, STEP_MARGIN, 0);
        List<VoxelShape> result = new ArrayList<>(collisions);
        if (reach.maxY > boundary.ceiling()) {
            // Start at the head if rounding left it a hair above the ceiling, so the body never begins inside.
            double surface = Math.max(boundary.ceiling(), body.maxY);
            result.add(Shapes.box(reach.minX - 1, surface, reach.minZ - 1, reach.maxX + 1, surface + 1, reach.maxZ + 1));
        }
        if (reach.minY < boundary.bottom()) {
            double surface = Math.min(boundary.bottom(), body.minY);
            result.add(Shapes.box(reach.minX - 1, surface - 1, reach.minZ - 1, reach.maxX + 1, surface, reach.maxZ + 1));
        }
        if (boundary.hasSideBound() && boundary.containsSide(body)) {
            // Columns beyond the side bound become walls; a body already outside is left free to return.
            for (int x = Mth.floor(reach.minX) - 1; x <= Mth.floor(reach.maxX) + 1; x++) {
                for (int z = Mth.floor(reach.minZ) - 1; z <= Mth.floor(reach.maxZ) + 1; z++) {
                    if (!boundary.withinSide(x, z)) {
                        result.add(Shapes.box(x, boundary.bottom(), z, x + 1, boundary.ceiling(), z + 1));
                    }
                }
            }
        }
        if (entity.level instanceof ServerLevel level && !(entity instanceof Player)) {
            ArenaPlacement placement = ArenaProtection.placementAt(level, entity.blockPosition());
            // Columns without ground for mobs become walls; a mob already beyond them is left free to return.
            if (placement != null && placement.holdsMobs(entity.getX(), entity.getZ())) {
                for (int x = Mth.floor(reach.minX) - 1; x <= Mth.floor(reach.maxX) + 1; x++) {
                    for (int z = Mth.floor(reach.minZ) - 1; z <= Mth.floor(reach.maxZ) + 1; z++) {
                        if (!placement.holdsMobs(x + 0.5D, z + 0.5D)) {
                            result.add(Shapes.box(x, reach.minY - 1, z, x + 1, reach.maxY + 1, z + 1));
                        }
                    }
                }
            }
        }
        return result.size() == collisions.size() ? collisions : result;
    }

    @Nullable
    private static ArenaBoundary boundary(Entity entity) {
        if (entity.level instanceof ServerLevel level) {
            if (!isConfined(entity)) {
                return null;
            }
            ArenaPlacement placement = ArenaProtection.placementAt(level, entity.blockPosition());
            return placement == null ? null : placement.boundary();
        }
        // Clients simulate only their own player; other entities follow the server.
        return entity instanceof Player && isConfined(entity)
                && SheeperArenas.DIMENSION.equals(entity.level.dimension()) ? client : null;
    }

    private static boolean isConfined(Entity entity) {
        if (entity instanceof Player player) {
            return player.isAlive() && !player.isCreative() && !player.isSpectator();
        }
        return entity instanceof Mob && SheeperMod.MODID.equals(EntityType.getKey(entity.getType()).getNamespace());
    }
}
