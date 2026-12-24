package de.codemorra.sheeper.world.arena;

import java.util.Locale;
import java.util.Optional;
import javax.annotation.Nullable;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.entity.LeviaramEntity;
import de.codemorra.sheeper.registry.ModEntities;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Keeps bosses inside arenas of their element: a boss that joins a ready arena without a living boss starts that
 * arena's encounter, also in the return window after a victory; every other boss is refused. A boss loaded from disk
 * stays only as its arena's encounter boss.
 */
public final class ArenaBosses {
    /** Operators this close to a refused boss, in blocks, are told the reason. */
    private static final double REPORT_DISTANCE = 64;
    /** The permission level of vanilla's {@code /summon}. */
    private static final int REPORT_PERMISSION = 2;

    /** Why a boss may not stay; the chat text of each is {@code arena.sheeper.boss_refused.<name in lower case>}. */
    private enum Refusal {
        NOT_IN_ITS_ARENA, DATA_UNREADABLE, ARENA_NOT_READY, PORTAL_HALL, BOSS_LIVES, COLLAPSING, NO_ROOM,
        /** Only for a boss loaded from disk, which is never reported in the chat. */
        NOT_ENCOUNTER_BOSS
    }

    private ArenaBosses() {
    }

    /** Returns the element whose arenas a boss belongs to, or null for entities this rule does not cover. */
    @Nullable
    public static ResourceLocation element(Entity entity) {
        return entity instanceof LeviaramEntity ? WaterArenaSettings.ELEMENT : null;
    }

    /**
     * Returns whether the boss of an arena of this element recovers once every fighter has left; only then does entry
     * lock until its full recovery.
     */
    static boolean recovers(ResourceLocation element) {
        return WaterArenaSettings.ELEMENT.equals(element) && WaterSheeperConfig.WATER_EMPTY_ARENA_RECOVERY_ENABLED.get();
    }

    /**
     * Decides whether a boss may join the level. Refusals are logged with their reason, those of new bosses also told
     * to nearby operators.
     *
     * @param loadedFromDisk whether the boss comes from a saved chunk rather than a summon or spawn
     * @return true for entities this rule does not cover and for admitted bosses
     */
    public static boolean admits(ServerLevel level, Entity boss, boolean loadedFromDisk) {
        ResourceLocation element = element(boss);
        if (element == null) {
            return true;
        }
        Refusal refusal = refusal(level, boss, element, loadedFromDisk);
        if (refusal == null) {
            return true;
        }
        log(boss, refusal);
        if (!loadedFromDisk) {
            tellOperators(level, boss, refusal);
        }
        return false;
    }

    private static void log(Entity boss, Refusal refusal) {
        SheeperMod.LOGGER.info("Removed boss {} ({}) at {}: {}", boss.getUUID(), boss.getType().getDescriptionId(),
                boss.blockPosition(), refusal);
    }

    /**
     * Tells operators near a refused boss the reason, once the running command is done: the summon command reports a
     * success even then, and the reason should follow that line.
     */
    private static void tellOperators(ServerLevel level, Entity boss, Refusal refusal) {
        Component message = Component.translatable("arena.sheeper.boss_refused", boss.getDisplayName(),
                Component.translatable("arena.sheeper.boss_refused." + refusal.name().toLowerCase(Locale.ROOT)))
                .withStyle(ChatFormatting.RED);
        MinecraftServer server = level.getServer();
        // Queued rather than executed: on the server thread, execute may run the task at once.
        server.tell(new TickTask(server.getTickCount(), () -> {
            for (ServerPlayer player : level.players()) {
                if (player.hasPermissions(REPORT_PERMISSION) && player.closerThan(boss, REPORT_DISTANCE)) {
                    player.sendSystemMessage(message);
                }
            }
        }));
    }

    @Nullable
    private static Refusal refusal(ServerLevel level, Entity boss, ResourceLocation element, boolean loadedFromDisk) {
        if (!SheeperArenas.DIMENSION.equals(level.dimension())) {
            return Refusal.NOT_IN_ITS_ARENA;
        }
        ArenaSlots slots = ArenaSlots.get(level);
        if (!slots.isReadable()) {
            // Unreadable arena data must not destroy saved bosses; new ones have no arena to bind to.
            return loadedFromDisk ? null : Refusal.DATA_UNREADABLE;
        }
        if (slots.isActiveBoss(boss.getUUID())) {
            return null;
        }
        if (loadedFromDisk) {
            return Refusal.NOT_ENCOUNTER_BOSS;
        }
        Optional<ArenaSlots.Reservation> reservation = slots.reservationAt(boss.blockPosition());
        if (reservation.isEmpty() || !element.equals(reservation.get().element())) {
            return Refusal.NOT_IN_ITS_ARENA;
        }
        Optional<ArenaPlacement> placement = slots.readyPlacement(reservation.get());
        if (placement.isEmpty()) {
            return Refusal.ARENA_NOT_READY;
        }
        if (!placement.get().isInFightArea(boss.position())) {
            return Refusal.PORTAL_HALL;
        }
        ArenaEncounter.Phase phase = slots.encounter(reservation.get()).map(ArenaEncounter::phase).orElse(null);
        if (phase == ArenaEncounter.Phase.ACTIVE) {
            return Refusal.BOSS_LIVES;
        }
        // During the return window after a victory a new boss starts the next encounter.
        return phase == null || phase == ArenaEncounter.Phase.VICTORY ? null : Refusal.COLLAPSING;
    }

    /**
     * Finds where a newly joined boss fits in its arena's water: its own position, else the nearest one around it, so
     * a summon in the air, in rock or close to a wall moves the body into the water beside it.
     *
     * @return the feet position, or null when the boss fits nowhere in the arena
     */
    @Nullable
    private static Vec3 placeInWater(ServerLevel level, Entity boss) {
        ArenaWaterBody water = ArenaWaterBody.at(level, boss.blockPosition());
        return water == null ? null : water.nearestFit(boss);
    }

    /** Returns whether the level is the arena dimension and its saved arena data could not be read. */
    public static boolean isArenaDataUnreadable(ServerLevel level) {
        return SheeperArenas.DIMENSION.equals(level.dimension()) && !ArenaSlots.get(level).isReadable();
    }

    /** Returns whether the entity is the boss of its arena's running encounter. */
    public static boolean isEncounterBoss(ServerLevel level, Entity boss) {
        return SheeperArenas.DIMENSION.equals(level.dimension()) && ArenaSlots.get(level).isActiveBoss(boss.getUUID());
    }

    /**
     * Returns the entry rules of the boss's running encounter.
     *
     * @return the rules, or empty outside the arena dimension and without a running encounter
     */
    public static Optional<ArenaEntry> entry(ServerLevel level, Entity boss) {
        return SheeperArenas.DIMENSION.equals(level.dimension()) ? ArenaSlots.get(level).entry(boss.getUUID())
                : Optional.empty();
    }

    /**
     * Starts the waiting fight of the boss, for example on a player's hit.
     *
     * @return whether the fight started now
     */
    public static boolean startFight(ServerLevel level, Entity boss) {
        return SheeperArenas.DIMENSION.equals(level.dimension()) && ArenaSlots.get(level).startFight(boss.getUUID());
    }

    /**
     * Ends the entry lock after the boss's full recovery in its home zone; refused until the lock's minimum time has
     * passed.
     *
     * @return whether the lock ended now
     */
    public static boolean completeRecovery(ServerLevel level, Entity boss) {
        return SheeperArenas.DIMENSION.equals(level.dimension())
                && ArenaSlots.get(level).completeRecovery(boss.getUUID());
    }

    /**
     * Places a new boss in its arena's water and starts the arena's encounter, or confirms it when the boss already is
     * its boss. Call once the boss is part of the level, and remove a refused one; refusals are reported as in
     * {@link #admits}.
     *
     * @return whether the boss is its arena's encounter boss afterwards
     */
    public static boolean bind(ServerLevel level, LivingEntity boss) {
        if (isEncounterBoss(level, boss)) {
            return true;
        }
        // Checked again since joining: another boss summoned in the same tick may have taken the arena.
        Refusal refusal = refusal(level, boss, element(boss), false);
        if (refusal == null) {
            Vec3 position = placeInWater(level, boss);
            if (position == null) {
                refusal = Refusal.NO_ROOM;
            } else {
                boss.setPos(position);
                refusal = startEncounter(level, boss) ? null : Refusal.ARENA_NOT_READY;
            }
        }
        if (refusal != null) {
            log(boss, refusal);
            tellOperators(level, boss, refusal);
        }
        return refusal == null;
    }

    /**
     * Lets Leviaram appear in its arena after the round of regular mobs, as near to a position as its body fits. Failures
     * are only logged, since nobody has asked for the boss.
     *
     * @param pos a position in the loaded water of a ready water arena
     * @return whether the boss has come and its encounter runs
     */
    static boolean spawnLeviaram(ServerLevel level, BlockPos pos) {
        LeviaramEntity boss = ModEntities.LEVIARAM.get().create(level);
        boss.startAppearance();
        boss.setPos(Vec3.atBottomCenterOf(pos));
        Vec3 position = placeInWater(level, boss);
        Refusal refusal = Refusal.NO_ROOM;
        if (position != null) {
            boss.setPos(position);
            refusal = refusal(level, boss, element(boss), false);
            if (refusal == null && level.addFreshEntity(boss)) {
                if (startEncounter(level, boss)) {
                    return true;
                }
                boss.discard();
            }
        }
        SheeperMod.LOGGER.warn("Leviaram could not come to its arena at {}: {}", pos,
                refusal == null ? "its encounter did not start" : refusal);
        return false;
    }

    private static boolean startEncounter(ServerLevel level, LivingEntity boss) {
        ArenaSlots slots = ArenaSlots.get(level);
        return slots.reservationAt(boss.blockPosition())
                .filter(reservation -> reservation.element().equals(element(boss)))
                .map(reservation -> slots.startEncounter(level, reservation, boss)).orElse(false);
    }
}
