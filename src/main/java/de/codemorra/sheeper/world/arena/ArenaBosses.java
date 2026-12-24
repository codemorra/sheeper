package de.codemorra.sheeper.world.arena;

import java.util.Optional;
import javax.annotation.Nullable;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.entity.LeviaramEntity;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Keeps bosses inside arenas of their element: a boss that joins a ready arena without a living boss starts that
 * arena's encounter, also in the return window after a victory; every other boss is refused. A boss loaded from disk
 * stays only as its arena's encounter boss.
 */
public final class ArenaBosses {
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
     * Decides whether a boss may join the level. Refusals are logged with their reason.
     *
     * @param loadedFromDisk whether the boss comes from a saved chunk rather than a summon or spawn
     * @return true for entities this rule does not cover and for admitted bosses
     */
    public static boolean admits(ServerLevel level, Entity boss, boolean loadedFromDisk) {
        ResourceLocation element = element(boss);
        if (element == null) {
            return true;
        }
        String refusal = refusal(level, boss, element, loadedFromDisk);
        if (refusal != null) {
            SheeperMod.LOGGER.info("Removed boss {} ({}) at {}: {}", boss.getUUID(),
                    boss.getType().getDescriptionId(), boss.blockPosition(), refusal);
            return false;
        }
        return true;
    }

    @Nullable
    private static String refusal(ServerLevel level, Entity boss, ResourceLocation element, boolean loadedFromDisk) {
        if (!SheeperArenas.DIMENSION.equals(level.dimension())) {
            return "bosses exist only in arenas of their element";
        }
        ArenaSlots slots = ArenaSlots.get(level);
        if (!slots.isReadable()) {
            // Unreadable arena data must not destroy saved bosses; new ones have no arena to bind to.
            return loadedFromDisk ? null : "the arena data is unreadable";
        }
        if (slots.isActiveBoss(boss.getUUID())) {
            return null;
        }
        if (loadedFromDisk) {
            return "it is not the encounter boss of an arena";
        }
        Optional<ArenaSlots.Reservation> reservation = slots.reservationAt(boss.blockPosition());
        if (reservation.isEmpty()) {
            return "outside every arena";
        }
        if (!element.equals(reservation.get().element())) {
            return "in an arena of another element";
        }
        if (slots.readyPlacement(reservation.get()).isEmpty()) {
            return "the arena is not ready";
        }
        ArenaEncounter.Phase phase = slots.encounter(reservation.get()).map(ArenaEncounter::phase).orElse(null);
        if (phase == ArenaEncounter.Phase.ACTIVE) {
            return "the arena's boss still lives";
        }
        // During the return window after a victory a new boss starts the next encounter.
        return phase == null || phase == ArenaEncounter.Phase.VICTORY ? null : "the arena is collapsing";
    }

    /**
     * Finds where a newly joined boss fits in its arena's water: its own position, else straight below it, so a
     * summon near the surface lowers the body into the water.
     *
     * @return the feet position, or null when no position in that column fits
     */
    @Nullable
    public static Vec3 placeInWater(ServerLevel level, Entity boss) {
        ArenaWaterBody water = ArenaWaterBody.at(level, boss.blockPosition());
        if (water == null) {
            return null;
        }
        Vec3 position = boss.position();
        for (double drop = 0; position.y - drop >= water.bottomY(); drop += 0.5) {
            Vec3 candidate = position.subtract(0, drop, 0);
            if (water.fits(boss, boss.getBoundingBox().move(candidate.subtract(position)))) {
                return candidate;
            }
        }
        return null;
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
     * Starts the encounter of the arena the boss stands in, or confirms it when the boss already is its boss. Call
     * once the boss is part of the level.
     *
     * @return whether the boss is its arena's encounter boss afterwards
     */
    public static boolean bind(ServerLevel level, LivingEntity boss) {
        if (!SheeperArenas.DIMENSION.equals(level.dimension())) {
            return false;
        }
        ArenaSlots slots = ArenaSlots.get(level);
        return slots.reservationAt(boss.blockPosition())
                .filter(reservation -> reservation.element().equals(element(boss)))
                .map(reservation -> slots.startEncounter(level, reservation, boss)).orElse(false);
    }
}
