package de.codemorra.sheeper.entity;

import java.util.List;

import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.GameTestGroup;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import de.codemorra.sheeper.gametest.TestPlayer;
import de.codemorra.sheeper.registry.ModEntities;
import de.codemorra.sheeper.world.arena.ArenaSizeLimits;
import de.codemorra.sheeper.world.arena.ArenaSlotGameTests;
import de.codemorra.sheeper.world.arena.ArenaSlots;
import de.codemorra.sheeper.world.arena.LavaArenaSettings;
import de.codemorra.sheeper.world.arena.LavaArenaVariant;
import de.codemorra.sheeper.world.arena.LavaTerrain;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Covers the server-side effects of hazardous Lava Sheeper sparks without relying on random rolls. */
public final class LavaSparkGameTests {
    private static final Vec3 EAST = new Vec3(1.0D, 0.0D, 0.0D);
    private static final Vec3 DOWN = new Vec3(0.0D, -1.0D, 0.0D);

    private LavaSparkGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("lava_sparks_player_hits", LavaSparkGameTests::playerHits));
        tests.add(new SheeperGameTests.Scenario("lava_sparks_block_ignition", LavaSparkGameTests::blockIgnition));
        tests.add(new SheeperGameTests.Scenario("lava_sparks_arena_protection", LavaSparkGameTests::arenaProtection)
                .in(GameTestGroup.ARENA));
        tests.add(new SheeperGameTests.Scenario("lava_sparks_emission_limits", 150, LavaSparkGameTests::emissionLimits));
    }

    private static void playerHits(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.set(LavaSheeperConfig.SPARK_RANGE_BLOCKS, 3.0D);
        context.set(LavaSheeperConfig.MOB_IGNITE_SECONDS, 2.0D);
        context.rule(GameRules.RULE_MOBGRIEFING, false);
        var lava = idleSparker(context);

        TestPlayer hit = context.player(8, 1, 4);
        Vec3 chest = hit.position().add(-2.0D, 1.4D, 0.0D);
        fly(lava, lava.sparks().launch(chest, EAST));
        context.expect(hit.getRemainingFireTicks() == 40, "A spark hit must ignite the player for the configured time");
        context.near(hit.getHealth(), hit.getMaxHealth(), "Sparks must not deal direct damage");

        TestPlayer nearby = context.player(8, 1, 8);
        fly(lava, lava.sparks().launch(nearby.position().add(-2.0D, 1.4D, 1.5D), EAST));
        context.expect(nearby.getRemainingFireTicks() <= 0, "Standing close to a spark's path must not ignite the player");

        TestPlayer distant = context.player(8, 1, 12);
        context.set(LavaSheeperConfig.SPARK_RANGE_BLOCKS, 1.0D);
        fly(lava, lava.sparks().launch(distant.position().add(-2.0D, 1.4D, 0.0D), EAST));
        context.expect(distant.getRemainingFireTicks() <= 0, "A spark must burn out at its configured range");
        context.set(LavaSheeperConfig.SPARK_RANGE_BLOCKS, 3.0D);

        TestPlayer sheltered = context.player(8, 1, 16);
        context.setBlock(7, 1, 16, Blocks.STONE);
        context.setBlock(7, 2, 16, Blocks.STONE);
        fly(lava, lava.sparks().launch(sheltered.position().add(-2.0D, 1.4D, 0.0D), EAST));
        context.expect(sheltered.getRemainingFireTicks() <= 0, "A solid block must shield a player from a spark");

        TestPlayer creative = context.player(8, 1, 20);
        creative.setGameMode(GameType.CREATIVE);
        fly(lava, lava.sparks().launch(creative.position().add(-2.0D, 1.4D, 0.0D), EAST));
        context.expect(creative.getRemainingFireTicks() <= 0, "Creative players must not be ignited");

        TestPlayer disabled = context.player(8, 1, 24);
        context.set(LavaSheeperConfig.MOB_IGNITE_SECONDS, 0.0D);
        fly(lava, lava.sparks().launch(disabled.position().add(-2.0D, 1.4D, 0.0D), EAST));
        context.expect(disabled.getRemainingFireTicks() <= 0, "Zero ignition seconds must disable player ignition");
        context.pass();
    }

    private static void blockIgnition(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.set(LavaSheeperConfig.SPARK_RANGE_BLOCKS, 3.0D);
        var lava = idleSparker(context);
        BlockPos floor = context.pos(10, 1, 10);
        context.setBlock(10, 1, 10, Blocks.STONE);
        context.setBlock(12, 1, 10, Blocks.STONE);
        context.setBlock(14, 1, 10, Blocks.STONE);
        context.setBlock(16, 1, 10, Blocks.STONE);

        context.rule(GameRules.RULE_MOBGRIEFING, true);
        context.set(LavaSheeperConfig.SPARK_BLOCK_IGNITE_CHANCE_PERCENT, 0.0D);
        fly(lava, lava.sparks().launch(Vec3.atCenterOf(floor.above(2)), DOWN));
        context.expect(context.level.isEmptyBlock(floor.above()), "Zero block ignition chance must place no fire");

        context.set(LavaSheeperConfig.SPARK_BLOCK_IGNITE_CHANCE_PERCENT, 100.0D);
        fly(lava, lava.sparks().launch(Vec3.atCenterOf(floor.above(2)), DOWN));
        context.expect(context.level.getBlockState(floor.above()).is(Blocks.FIRE)
                && context.level.getBlockState(floor).is(Blocks.STONE),
                "A spark hitting a floor must place fire above it without destroying the block");

        BlockPos second = context.pos(12, 1, 10);
        fly(lava, lava.sparks().launch(Vec3.atCenterOf(second.above(2)), DOWN));
        context.expect(context.level.getBlockState(second.above()).is(Blocks.FIRE), "The ignition roll must be repeatable");

        BlockPos occupied = context.pos(14, 1, 10);
        context.setBlock(14, 2, 10, Blocks.TORCH);
        fly(lava, lava.sparks().launch(Vec3.atCenterOf(occupied.above(2)), DOWN));
        context.expect(context.level.getBlockState(occupied.above()).is(Blocks.TORCH),
                "Fire must only replace air");

        context.rule(GameRules.RULE_MOBGRIEFING, false);
        BlockPos guarded = context.pos(16, 1, 10);
        fly(lava, lava.sparks().launch(Vec3.atCenterOf(guarded.above(2)), DOWN));
        context.expect(context.level.isEmptyBlock(guarded.above()), "Disabled mobGriefing must forbid block ignition");

        // Griefing rules must not stop sparks from igniting players.
        context.set(LavaSheeperConfig.MOB_IGNITE_SECONDS, 1.0D);
        TestPlayer player = context.player(8, 1, 20);
        fly(lava, lava.sparks().launch(player.position().add(-2.0D, 1.4D, 0.0D), EAST));
        context.expect(player.getRemainingFireTicks() == 20, "Players are still ignited when mobGriefing is off");
        context.pass();
    }

    private static void arenaProtection(GameTestContext context) {
        ServerLevel arena = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        context.expect(arena != null, "The arena dimension must be available");
        ArenaSlots slots = ArenaSlots.get(arena);
        var reservation = slots.reserve(arena, context.pos(5, 1, 5),
                new LavaArenaSettings(LavaArenaVariant.MOUNTAINS, LavaTerrain.craterOnly(20)),
                ArenaSizeLimits.MIN_AREA, 7, "").orElseThrow();
        context.rule(GameRules.RULE_MOBGRIEFING, true);
        context.set(LavaSheeperConfig.SPARK_BLOCK_IGNITE_CHANCE_PERCENT, 100.0D);
        context.awaitCondition(1, 200, "the arena instance to be built",
                () -> slots.state(reservation).orElseThrow() == ArenaSlots.State.READY,
                () -> "state " + slots.state(reservation), () -> {
                    BlockPos arrival = ArenaSlotGameTests.arrival(reservation);
                    var lava = ModEntities.LAVA_SHEEPER.get().create(arena);
                    context.expect(lava != null, "The Lava Sheeper must be creatable in the arena");
                    lava.setNoAi(true);
                    fly(lava, lava.sparks().launch(Vec3.atCenterOf(arrival.above(2)), DOWN));
                    context.expect(arena.isEmptyBlock(arrival) && arena.getBlockState(arrival.below()).is(ArenaSlotGameTests.arrivalFloor(reservation)),
                            "Sparks must not place fire on protected arena terrain");
                    context.pass();
                });
    }

    private static void emissionLimits(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.set(LavaSheeperConfig.SPARK_INTERVAL_SECONDS, 0.25D);
        context.set(LavaSheeperConfig.SPARK_HAZARD_CHANCE_PERCENT, 100.0D);
        context.set(LavaSheeperConfig.SPARK_BLOCK_IGNITE_CHANCE_PERCENT, 0.0D);
        var lava = context.spawn(ModEntities.LAVA_SHEEPER.get(), 12, 1, 12);
        int[] peak = {0};
        for (int tick = 1; tick <= 60; tick++) {
            context.at(tick, () -> peak[0] = Math.max(peak[0], lava.sparks().activeCount()));
        }
        context.at(61, () -> {
            context.expect(peak[0] > 0 && peak[0] <= LavaSparks.MAX_ACTIVE,
                    "Hazardous sparks must be emitted and stay below the active limit");
            context.set(LavaSheeperConfig.SPARK_HAZARD_CHANCE_PERCENT, 0.0D);
        });
        for (int tick = 85; tick <= 125; tick += 5) {
            context.at(tick, () -> context.expect(lava.sparks().activeCount() == 0,
                    "Zero hazard chance must stop hazardous sparks and let existing ones end"));
        }
        context.at(126, context::pass);
    }

    private static LavaSheeperEntity idleSparker(GameTestContext context) {
        var lava = context.spawn(ModEntities.LAVA_SHEEPER.get(), 3, 1, 2);
        lava.setNoAi(true);
        return lava;
    }

    /** Steps a spark until it ends; a bound protects against a spark that never finishes. */
    private static void fly(LavaSheeperEntity lava, LavaSparks.Spark spark) {
        int steps = 0;
        while (!lava.sparks().advance(spark) && ++steps < 100) {
            // Each advance is one game tick of flight.
        }
        if (!spark.finished()) {
            throw new AssertionError("A spark must end within its maximum age");
        }
    }
}
