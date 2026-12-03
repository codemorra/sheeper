package de.codemorra.sheeper.gametest;

import java.util.List;

import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;

/** Covers the arena dimension and repeated preparation with mob griefing disabled. */
final class LavaArenaGameTests {
    private LavaArenaGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("lava_arena_prepares_once_in_void", LavaArenaGameTests::prepareArena));
    }

    private static void prepareArena(GameTestContext context) {
        ServerLevel level = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        context.expect(level != null, "The Sheeper datapack dimension must be available");
        context.expect(!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING),
                "The arena should be tested with mob griefing disabled");

        var arena = SheeperArenas.LAVA;
        arena.prepare(level);
        BlockPos arrival = arena.arrival();
        context.expect(level.getBlockState(arrival.below()).is(Blocks.STONE)
                && level.isEmptyBlock(arrival) && level.isEmptyBlock(arrival.above()),
                "The arrival platform must have a safe floor and room to stand");
        context.expect(level.getFluidState(new BlockPos(12, 99, 15)).is(Fluids.LAVA)
                && level.getFluidState(new BlockPos(35, 99, 32)).is(Fluids.LAVA),
                "Both basins must contain vanilla lava");
        context.expect(level.getBlockState(new BlockPos(15, 100, 23)).is(Blocks.MAGMA_BLOCK)
                && level.getBlockState(new BlockPos(1, 105, 24)).is(Blocks.BASALT),
                "The floor must contain magma and the rim must rise above the basin");
        context.expect(level.getBlockState(new BlockPos(0, 105, 24)).is(Blocks.BARRIER)
                && level.getBlockState(new BlockPos(24, 119, 24)).is(Blocks.BARRIER)
                && level.getBlockState(new BlockPos(24, 96, 24)).is(Blocks.BEDROCK),
                "The sides, roof and foundation must enclose the arena");
        int minY = level.getMinBuildHeight();
        int maxY = level.getMaxBuildHeight() - 1;
        context.expect(level.getChunk(-1, 1).isYSpaceEmpty(minY, maxY)
                && level.getChunk(3, 1).isYSpaceEmpty(minY, maxY), "Chunks outside the arena must remain empty");

        BlockPos platform = arrival.below();
        level.setBlockAndUpdate(platform, Blocks.BASALT.defaultBlockState());
        try {
            arena.prepare(level);
            context.expect(level.getBlockState(platform).is(Blocks.BASALT),
                    "Repeated preparation must preserve a completed chunk");
        } finally {
            level.setBlockAndUpdate(platform, Blocks.STONE.defaultBlockState());
        }
        context.pass();
    }
}
