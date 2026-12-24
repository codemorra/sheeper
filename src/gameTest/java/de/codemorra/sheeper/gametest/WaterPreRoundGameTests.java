package de.codemorra.sheeper.gametest;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.entity.LeviaramEntity;
import de.codemorra.sheeper.entity.WaterSheeperEntity;
import de.codemorra.sheeper.registry.ModEntities;
import de.codemorra.sheeper.registry.ModItems;
import de.codemorra.sheeper.world.arena.ArenaEncounter;
import de.codemorra.sheeper.world.arena.ArenaPreRound;
import de.codemorra.sheeper.world.arena.ArenaSlots;
import de.codemorra.sheeper.world.arena.ArenaTravel;
import de.codemorra.sheeper.world.arena.ArenaWaterBody;
import de.codemorra.sheeper.world.arena.PortalFrame;
import de.codemorra.sheeper.world.arena.SavedArenaSlots;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/** Covers the round of Water Sheepers that a fresh water arena starts with, from the first arrival to its boss. */
final class WaterPreRoundGameTests {
    private static final int MOBS = 3;
    /** Latest scene tick by which the visitor must be in the built arena and every mob must have appeared. */
    private static final int ARRIVAL_DEADLINE = 240;
    /** Time in which a mob that vanished without dying must have been counted. */
    private static final int VANISHED_TICKS = 100;
    /** Time without players in which the boss must not come. */
    private static final int EMPTY_TICKS = 20;
    /** Time a portal cooldown, a transfer or the boss's arrival may take. */
    private static final int TRANSFER_TICKS = 60;
    /** Smallest distance of a new mob from the arrival: that from the portal cave, less what it may have swum. */
    private static final double ARRIVAL_DISTANCE = 12;
    /** Time in which every mob must appear once the arena's chunks are loaded. */
    private static final int LOAD_TICKS = 100;
    /**
     * Keeps the whole arena active, since the test server only simulates a player's own chunk; expires by itself if the
     * scene fails.
     */
    private static final TicketType<ChunkPos> ARENA_TICKET = TicketType.create("sheeper_test_arena",
            Comparator.comparingLong(ChunkPos::toLong), 500);
    private static final int ARENA_TICKET_RADIUS = 8;

    private WaterPreRoundGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("water_pre_round_leads_to_leviaram_in_the_reef", 500,
                WaterPreRoundGameTests::preRound));
    }

    private static void preRound(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.fixedArea(ArenaPortalBlock.Type.WATER, 2500);
        context.set(WaterSheeperConfig.WATER_PRE_ROUND_MOB_COUNT, MOBS);
        context.set(WaterSheeperConfig.MOB_PROJECTILE_DAMAGE, 0.0D);
        PortalFrame frame = TestPortals.activateWith(context, 11, 12,
                LavaPortalActivationGameTests.core(ModItems.WATER_CORE.get(), "61@2500@reef@26"));
        Vec3 opening = TestPortals.opening(frame);
        TestPlayer visitor = context.player(context.level, opening);
        ServerLevel arenas = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(arenas);
        var reservation = slots.reservationForPortal(frame.anchor()).orElseThrow();
        ArenaEncounterGameTests.touch(visitor, opening);
        context.awaitCondition(1, ARRIVAL_DEADLINE, "the visitor to enter the arena",
                () -> visitor.getLevel() == arenas, () -> ArenaPortalStates.player("visitor", visitor), () -> {
            context.expect(round(slots, reservation).pending().size() == MOBS,
                    "Water Sheepers must wait for their chunks: " + state(slots, reservation));
            ChunkPos middle = middle(arenas, visitor);
            arenas.getChunkSource().addRegionTicket(ARENA_TICKET, middle, ARENA_TICKET_RADIUS, middle);
            context.awaitCondition(context.tick(), context.tick() + LOAD_TICKS, "every Water Sheeper to appear",
                    () -> round(slots, reservation).alive().size() == MOBS, () -> state(slots, reservation),
                    () -> count(context, arenas, slots, reservation, visitor, opening));
        });
    }

    private static ChunkPos middle(ServerLevel arenas, TestPlayer visitor) {
        return new ChunkPos(new BlockPos(ArenaWaterBody.at(arenas, visitor.blockPosition()).center()));
    }

    /** Lets a second visitor arrive and a Sheeper from outside die, which change nothing, and then one of the round. */
    private static void count(GameTestContext context, ServerLevel arenas, ArenaSlots slots,
            ArenaSlots.Reservation reservation, TestPlayer visitor, Vec3 opening) {
        List<WaterSheeperEntity> mobs = round(slots, reservation).alive().keySet().stream()
                .map(id -> (WaterSheeperEntity) arenas.getEntity(id)).toList();
        ArenaWaterBody water = ArenaWaterBody.at(arenas, visitor.blockPosition());
        for (WaterSheeperEntity mob : mobs) {
            // Stay where they are, so that only the test removes them.
            mob.setNoAi(true);
            context.expect(water.fits(mob, mob.getBoundingBox().deflate(0.01D))
                            && mob.distanceTo(visitor) >= ARRIVAL_DISTANCE,
                    "A Water Sheeper must appear in open water away from the portal cave, was at " + mob.position()
                            + " with the arrival at " + visitor.position());
        }

        TestPlayer second = context.player(context.level, opening);
        ArenaEncounterGameTests.touch(second, opening);
        context.awaitCondition(context.tick(), context.tick() + TRANSFER_TICKS, "a second visitor to arrive",
                () -> second.getLevel() == arenas, () -> ArenaPortalStates.player("second", second), () -> {
            expectRound(context, slots, reservation, MOBS, 0, "A second arrival must not start the round again");
            WaterSheeperEntity stranger = ModEntities.WATER_SHEEPER.get().create(arenas);
            stranger.setPos(mobs.get(0).position());
            context.expect(arenas.addFreshEntity(stranger) && stranger.hurt(DamageSource.OUT_OF_WORLD, 1000),
                    "A Water Sheeper from outside the round must appear and die");
            expectRound(context, slots, reservation, MOBS, 0, "A Water Sheeper from outside must not count");

            CompoundTag killed = mobs.get(0).saveWithoutId(new CompoundTag());
            mobs.get(0).hurt(DamageSource.OUT_OF_WORLD, 1000);
            expectRound(context, slots, reservation, MOBS - 1, 1, "A kill without a player must count");
            restart(context, arenas, reservation, mobs, killed, visitor, second, opening);
        });
    }

    /** Loads the registry and the mobs again as after a restart, whose chunks still hold the killed mob. */
    private static void restart(GameTestContext context, ServerLevel arenas, ArenaSlots.Reservation reservation,
            List<WaterSheeperEntity> mobs, CompoundTag killed, TestPlayer visitor, TestPlayer second, Vec3 opening) {
        ArenaSlots slots = SavedArenaSlots.reload(arenas, checkpoint -> {
        });
        expectRound(context, slots, reservation, MOBS - 1, 1, "A restart must keep the round");
        CompoundTag remaining = mobs.get(1).saveWithoutId(new CompoundTag());
        mobs.get(1).remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        // Its body would keep the saved one out by its ID alone.
        mobs.get(0).discard();
        load(arenas, killed);
        load(arenas, remaining);
        context.expect(arenas.getEntity(mobs.get(0).getUUID()) == null,
                "A killed Water Sheeper must not come back from an older chunk");
        Entity last = arenas.getEntity(mobs.get(1).getUUID());
        context.expect(last != null && last.isAlive(), "A remaining Water Sheeper must come back from its chunk");

        ChunkPos middle = middle(arenas, visitor);
        mobs.get(2).discard();
        context.awaitCondition(context.tick() + 1, context.tick() + VANISHED_TICKS,
                "a vanished Water Sheeper to be counted", () -> round(slots, reservation).gone() == 2,
                () -> state(slots, reservation), () -> {
            context.expect(ArenaTravel.leave(visitor) && ArenaTravel.leave(second), "Both visitors must get out");
            last.hurt(DamageSource.OUT_OF_WORLD, 1000);
            context.expect(round(slots, reservation).isOver(), "The last kill must end the round");
            // From here on the boss has to load the middle of the arena by itself.
            arenas.getChunkSource().removeRegionTicket(ARENA_TICKET, middle, ARENA_TICKET_RADIUS, middle);
            // A fixed period: the boss must not come at any time while nobody is there.
            context.at(context.tick() + EMPTY_TICKS, () -> {
                context.expect(slots.encounter(reservation).isEmpty(), "The boss must wait for a player");
                boss(context, arenas, slots, reservation, visitor, opening);
            });
        });
    }

    private static void boss(GameTestContext context, ServerLevel arenas, ArenaSlots slots,
            ArenaSlots.Reservation reservation, TestPlayer visitor, Vec3 opening) {
        context.awaitCondition(context.tick(), context.tick() + TRANSFER_TICKS, "the portal cooldown to expire",
                () -> !visitor.isOnPortalCooldown(), () -> {
            ArenaEncounterGameTests.touch(visitor, opening);
            context.awaitCondition(context.tick() + 1, context.tick() + TRANSFER_TICKS,
                    "Leviaram to come once a player is back",
                    () -> slots.encounter(reservation).filter(e -> e.phase() == ArenaEncounter.Phase.ACTIVE).isPresent(),
                    () -> ArenaPortalStates.player("visitor", visitor) + ", " + state(slots, reservation), () -> {
                UUID bossId = slots.encounter(reservation).orElseThrow().bossId();
                context.expect(arenas.getEntity(bossId) instanceof LeviaramEntity boss && boss.isAlive()
                                && ArenaWaterBody.at(arenas, boss.blockPosition())
                                        .fits(boss, boss.getBoundingBox().deflate(0.01D)),
                        "The boss must be in the arena's water: " + arenas.getEntity(bossId));
                context.expect(slots.preRound(reservation).isEmpty(), "The boss must end the round for good");
                context.pass();
            });
        });
    }

    private static void load(ServerLevel arenas, CompoundTag saved) {
        WaterSheeperEntity mob = ModEntities.WATER_SHEEPER.get().create(arenas);
        mob.load(saved);
        arenas.addLegacyChunkEntities(Stream.of(mob));
    }

    private static ArenaPreRound round(ArenaSlots slots, ArenaSlots.Reservation reservation) {
        return slots.preRound(reservation).orElseThrow();
    }

    private static void expectRound(GameTestContext context, ArenaSlots slots, ArenaSlots.Reservation reservation,
            int alive, int gone, String message) {
        ArenaPreRound round = round(slots, reservation);
        context.expect(round.total() == MOBS && round.alive().size() == alive && round.gone() == gone,
                message + ": " + state(slots, reservation));
    }

    private static String state(ArenaSlots slots, ArenaSlots.Reservation reservation) {
        return slots.preRound(reservation).map(round -> "round of " + round.total() + ", alive " + round.alive()
                + ", pending " + round.pending()).orElse("no round") + ", encounter " + slots.encounter(reservation);
    }
}
