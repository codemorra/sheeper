package de.codemorra.sheeper.world.arena;

import java.util.List;

import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

/** Checks that a lava arena's chunks carry its biomes, and with them its atmosphere, only while the arena exists. */
public final class LavaArenaBiomeGameTests {
    private static final int BUILD_DEADLINE = 200;
    private static final int CLEANUP_DEADLINE = 600;

    private LavaArenaBiomeGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("lava_arena_biomes_follow_build_and_cleanup", 640,
                LavaArenaBiomeGameTests::biomes));
    }

    private static void biomes(GameTestContext context) {
        ServerLevel level = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(level);
        var reservation = slots.reserveLava(level, context.pos(5, 1, 5), LavaArenaVariant.MOUNTAINS, ArenaSizeLimits.MIN_AREA,
                LavaTerrain.craterOnly(20), 61, "").orElseThrow();
        context.awaitCondition(1, BUILD_DEADLINE, "the arena to be built",
                () -> slots.state(reservation).orElseThrow() == ArenaSlots.State.READY,
                () -> "state " + slots.state(reservation), () -> {
            BlockPos cave = ArenaSlotGameTests.arrival(reservation);
            BlockPos lake = reservation.origin().offset(new LavaArenaTemplate(LavaArenaVariant.MOUNTAINS, reservation.targetArea(),
                    reservation.terrain(), reservation.seed()).center()).above(4);
            expectBiome(context, level, cave, ArenaBiomes.LAVA_CAVE, ArenaAtmosphere.LAVA_CAVE,
                    "The portal cave must carry the cave biome");
            expectBiome(context, level, lake, ArenaBiomes.LAVA, ArenaAtmosphere.LAVA,
                    "The air above the crater lake must carry the arena biome");

            context.expect(slots.requestCleanup(level, reservation), "The arena must accept the cleanup request");
            context.awaitCondition(context.tick() + 1, CLEANUP_DEADLINE, "the cleanup to release the slot",
                    () -> slots.state(reservation).isEmpty(), () -> "state " + slots.state(reservation), () -> {
                expectBiome(context, level, cave, Biomes.THE_VOID, ArenaAtmosphere.NEUTRAL,
                        "The former cave must fall back to the dimension's biome");
                expectBiome(context, level, lake, Biomes.THE_VOID, ArenaAtmosphere.NEUTRAL,
                        "The former crater must fall back to the dimension's biome");
                context.pass();
            });
        });
    }

    /**
     * Reads the exact biome cell from the chunk itself: without the fuzzy offset of {@code Level.getBiome}, and never
     * from the generator, which an unloaded chunk would fall back to.
     */
    private static void expectBiome(GameTestContext context, ServerLevel level, BlockPos pos,
            ResourceKey<Biome> expected, ArenaAtmosphere atmosphere, String message) {
        Holder<Biome> biome = level.getChunkAt(pos).getNoiseBiome(QuartPos.fromBlock(pos.getX()),
                QuartPos.fromBlock(pos.getY()), QuartPos.fromBlock(pos.getZ()));
        context.expect(biome.is(expected), message + ": expected " + expected.location() + " at " + pos.toShortString()
                + ", was " + biome.unwrapKey().map(key -> key.location().toString()).orElse("unregistered"));
        context.expect(ArenaAtmosphere.of(biome).equals(atmosphere),
                "The biome " + expected.location() + " must select its atmosphere, was " + ArenaAtmosphere.of(biome));
    }
}
