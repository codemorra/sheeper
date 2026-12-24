package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import javax.annotation.Nullable;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.entity.WaterSheeperEntity;
import de.codemorra.sheeper.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Runs the {@link ArenaPreRound} of water arenas: spreads the Water Sheepers, follows them and brings the boss. */
final class ArenaPreRounds {
    /** Smallest distance of a new mob from the portal cave, in blocks. */
    private static final double CAVE_DISTANCE = 16;
    /** Free places compared for every mob; the one farthest from the others wins. */
    private static final int CANDIDATES = 12;
    private static final int MAX_DRAWS = 5000;
    /** Ticks until the boss tries again to come after it found no place. */
    private static final int BOSS_RETRY_TICKS = 5 * 20;
    /** Loads the arena's center for the boss while every player is far away; expires by itself. */
    private static final TicketType<ChunkPos> BOSS_TICKET = TicketType.create("sheeper_arena_boss",
            Comparator.comparingLong(ChunkPos::toLong), BOSS_RETRY_TICKS);
    private static final int BOSS_TICKET_RADIUS = 3;

    private ArenaPreRounds() {
    }

    /**
     * Draws the round of a fresh arena.
     *
     * @return the round, or null for an element whose arenas have none
     */
    @Nullable
    static ArenaPreRound create(ResourceLocation element, ArenaPlacement placement, RandomSource random) {
        if (!WaterArenaSettings.ELEMENT.equals(element)) {
            return null;
        }
        int count = WaterSheeperConfig.WATER_PRE_ROUND_MOB_COUNT.get();
        List<BlockPos> places = places((WaterArenaTemplate) placement.template(), placement, count, random);
        if (places.size() < count) {
            SheeperMod.LOGGER.warn("Only {} of {} Water Sheepers fit into the arena at {}", places.size(), count,
                    placement.origin());
        }
        return ArenaPreRound.of(places);
    }

    /**
     * Draws places all over the arena's water, far from each other. They come from the template, because most of the
     * arena's chunks are not loaded when its first player arrives.
     */
    private static List<BlockPos> places(WaterArenaTemplate template, ArenaPlacement placement, int count,
            RandomSource random) {
        List<BlockPos> places = new ArrayList<>();
        BlockPos best = null;
        double bestDistance = -1;
        int candidates = 0;
        for (int draw = 0; draw < MAX_DRAWS && places.size() < count; draw++) {
            BlockPos place = place(template, placement, random);
            if (place == null) {
                continue;
            }
            double distance = places.stream().mapToDouble(place::distSqr).min().orElse(0);
            if (distance > bestDistance) {
                best = place;
                bestDistance = distance;
            }
            if (++candidates == CANDIDATES) {
                places.add(best);
                bestDistance = -1;
                candidates = 0;
            }
        }
        return places;
    }

    /** Returns a random feet position in a random column of the water, or null if the drawn column has no room. */
    @Nullable
    private static BlockPos place(WaterArenaTemplate template, ArenaPlacement placement, RandomSource random) {
        int x = random.nextInt(template.size().getX());
        int z = random.nextInt(template.size().getZ());
        if (!template.containsColumn(x, z) || !template.holdsMobs(x, z)) {
            return null;
        }
        // Water open up to the surface, or below a cave's hanging roof the water around half the depth: nobody appears in
        // a closed pocket.
        int top = template.surface();
        if (!isOpenWater(template.blockAt(x, top, z))) {
            top = (template.surface() + template.lowestWater()) / 2;
            if (!isOpenWater(template.blockAt(x, top, z))) {
                return null;
            }
            while (isOpenWater(template.blockAt(x, top + 1, z))) {
                top++;
            }
        }
        int height = 1;
        while (isOpenWater(template.blockAt(x, top - height, z))) {
            height++;
        }
        if (height < 2) {
            return null;
        }
        // The body is two blocks high.
        BlockPos place = placement.origin().offset(x, top - 1 - random.nextInt(height - 1), z);
        ArenaCave cave = placement.portalCave();
        return cave == null || cave.distanceTo(Vec3.atBottomCenterOf(place)) >= CAVE_DISTANCE ? place : null;
    }

    private static boolean isOpenWater(BlockState state) {
        return state.getFluidState().is(FluidTags.WATER)
                && state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
    }

    /**
     * Advances the round of a ready arena by one tick. Once it is over, the boss comes as soon as a player is in
     * the fight area, which ends the round with the start of the encounter.
     *
     * @return whether the round has changes to save
     */
    static boolean tick(ServerLevel level, ArenaSlots slots, ArenaSlots.Reservation reservation, ArenaPreRound round) {
        boolean changed = false;
        for (var mob : round.alive().entrySet()) {
            Entity entity = level.getEntity(mob.getKey());
            if (entity != null && entity.isAlive()) {
                changed |= round.seen(mob.getKey(), entity.blockPosition());
            } else if (isLoaded(level, mob.getValue())) {
                changed |= round.missed(mob.getKey());
            }
        }
        for (BlockPos place : round.pending()) {
            if (isLoaded(level, place)) {
                appear(level, round, place);
                changed = true;
            }
        }
        // The covered area is checked first, so that a visitor of another arena does not restore this one's template.
        if (round.isOver() && level.players().stream().anyMatch(player -> player.isAlive() && !player.isSpectator()
                && reservation.covers(player.blockPosition()) && slots.readyPlacement(reservation)
                        .filter(placement -> placement.isInFightArea(player.position())).isPresent())
                && round.isBossDue()) {
            bringBoss(level, slots, reservation, round);
        }
        return changed;
    }

    /** Returns whether a chunk is active and its saved entities have arrived, so a missing mob really is gone. */
    private static boolean isLoaded(ServerLevel level, BlockPos pos) {
        return level.isPositionEntityTicking(pos) && level.areEntitiesLoaded(ChunkPos.asLong(pos));
    }

    private static void appear(ServerLevel level, ArenaPreRound round, BlockPos place) {
        ArenaWaterBody water = ArenaWaterBody.at(level, place);
        WaterSheeperEntity mob = ModEntities.WATER_SHEEPER.get().create(level);
        Vec3 feet = Vec3.atBottomCenterOf(place);
        mob.moveTo(feet.x, feet.y, feet.z, level.random.nextFloat() * 360, 0);
        Vec3 fit = water == null ? null : water.nearestFit(mob);
        if (fit != null) {
            mob.setPos(fit);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(place), MobSpawnType.EVENT, null, null);
            mob.joinPreRound();
            if (level.addFreshEntity(mob)) {
                round.appeared(place, mob.getUUID(), mob.blockPosition());
                return;
            }
        }
        SheeperMod.LOGGER.warn("A Water Sheeper could not appear at {}; its arena goes on without it", place);
        round.dropped(place);
    }

    /** Returns where the boss appears: halfway up the vortex in the middle of the arena. */
    static BlockPos bossPlace(ArenaPlacement placement) {
        WaterArenaTemplate template = (WaterArenaTemplate) placement.template();
        return placement.origin().offset(template.center().getX(),
                (template.surface() + template.lowestWater()) / 2, template.center().getZ());
    }

    private static void bringBoss(ServerLevel level, ArenaSlots slots, ArenaSlots.Reservation reservation,
            ArenaPreRound round) {
        BlockPos center = bossPlace(slots.readyPlacement(reservation).orElseThrow());
        if (!isLoaded(level, center)) {
            ChunkPos chunk = new ChunkPos(center);
            level.getChunkSource().addRegionTicket(BOSS_TICKET, chunk, BOSS_TICKET_RADIUS, chunk);
            // Far below the ticket's lifetime, so the chunks stay until the boss is there.
            round.delayBoss(BOSS_RETRY_TICKS / 5);
        } else if (!ArenaBosses.spawnLeviaram(level, center)) {
            round.delayBoss(BOSS_RETRY_TICKS);
        }
    }
}
