package de.codemorra.sheeper.world.arena;

import java.util.Optional;
import javax.annotation.Nullable;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.entity.AbyssSheeperEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

/**
 * Keeps bosses inside arenas of their element: a boss that joins a ready arena without an encounter starts that
 * arena's encounter, every other boss is refused. A boss loaded from disk stays only as its arena's encounter boss.
 */
public final class ArenaBosses {
    private ArenaBosses() {
    }

    /** Returns the element whose arenas a boss belongs to, or null for entities this rule does not cover. */
    @Nullable
    public static ResourceLocation element(Entity entity) {
        return entity instanceof AbyssSheeperEntity ? WaterArenaSettings.ELEMENT : null;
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
        if (slots.encounter(reservation.get()).isPresent()) {
            return "the arena already has an encounter";
        }
        return null;
    }

    /**
     * Returns whether a boss body may be placed at a position of its arena: inside the arena's boundary, outside its
     * portal cave and entirely in water, without block collisions.
     */
    public static boolean fitsInWater(ServerLevel level, Entity boss, AABB body) {
        if (!SheeperArenas.DIMENSION.equals(level.dimension())) {
            return false;
        }
        ArenaSlots slots = ArenaSlots.get(level);
        ArenaPlacement placement = slots.reservationAt(new BlockPos(body.getCenter()))
                .flatMap(slots::readyPlacement).orElse(null);
        if (placement == null || !placement.containsBody(body) || insideCave(placement.portalCave(), body)) {
            return false;
        }
        for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(body.minX), Mth.floor(body.minY), Mth.floor(body.minZ),
                Mth.ceil(body.maxX) - 1, Mth.ceil(body.maxY) - 1, Mth.ceil(body.maxZ) - 1)) {
            if (!level.isLoaded(pos) || !level.getFluidState(pos).is(FluidTags.WATER)) {
                return false;
            }
        }
        return !level.getBlockCollisions(boss, body).iterator().hasNext();
    }

    private static boolean insideCave(@Nullable ArenaCave cave, AABB body) {
        return cave != null && body.intersects(cave.minX(), cave.minY(), cave.minZ(), cave.maxX() + 1,
                cave.maxY() + 1, cave.maxZ() + 1);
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
