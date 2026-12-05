package de.codemorra.sheeper.gametest;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.FlatLevelSource;

/** Guards the controlled world that every GameTest scene is built in. */
final class TestWorldGameTests {
    private TestWorldGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        // The world definition comes from the generated server.properties of the run. Natural terrain
        // would carve scenes into caves and let gravel, sand and water fall into them.
        tests.add(new SheeperGameTests.Scenario("gametest_world_is_controlled_flat_world", TestWorldGameTests::flatWorld)
                .in(GameTestGroup.GENERAL));
    }

    private static void flatWorld(GameTestContext context) {
        var server = context.level.getServer();
        var settings = server.getWorldData().worldGenSettings();
        ChunkGenerator generator = server.overworld().getChunkSource().getGenerator();
        context.expect(generator instanceof FlatLevelSource, "The GameTest overworld must be a flat world, got " + generator);
        context.expect(settings.seed() == 0L && !settings.generateStructures(),
                "The GameTest world must use seed 0 without structures, got seed " + settings.seed()
                        + " and structures " + settings.generateStructures());

        // Outside the cleared scene area only the flat layers may exist.
        BlockPos column = context.pos(12, 0, -10);
        List<Block> blocks = new ArrayList<>();
        for (int y = context.level.getMinBuildHeight(); y < context.level.getMaxBuildHeight(); y++) {
            var state = context.level.getBlockState(new BlockPos(column.getX(), y, column.getZ()));
            if (!state.isAir()) {
                blocks.add(state.getBlock());
            }
        }
        context.expect(blocks.equals(List.of(Blocks.BEDROCK, Blocks.DIRT, Blocks.DIRT, Blocks.GRASS_BLOCK)),
                "Beside the scene the world must consist of the default flat layers, got " + blocks);
        context.pass();
    }
}
