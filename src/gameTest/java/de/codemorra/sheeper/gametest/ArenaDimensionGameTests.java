package de.codemorra.sheeper.gametest;

import java.util.List;

import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.LevelEvent;

/** Covers the properties of the shared arena dimension that do not depend on an arena instance. */
final class ArenaDimensionGameTests {
    private ArenaDimensionGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("arena_dimension_stays_dry_during_overworld_storm",
                ArenaDimensionGameTests::neutralDimension));
    }

    private static void neutralDimension(GameTestContext context) {
        ServerLevel overworld = context.level;
        ServerLevel arena = overworld.getServer().getLevel(SheeperArenas.DIMENSION);
        context.expect(arena != null, "The arena dimension must be available");
        var type = arena.dimensionType();
        context.expect(type.effectsLocation().equals(SheeperArenas.DIMENSION.location())
                && !type.hasSkyLight() && type.hasFixedTime() && type.timeOfDay(0) == type.timeOfDay(12000),
                "The arena type must use its own effects and a fixed time without natural skylight");
        // Arena instances are placed far from the origin, so these chunks show the generated terrain.
        int minY = arena.getMinBuildHeight();
        int maxY = arena.getMaxBuildHeight() - 1;
        context.expect(arena.getChunk(-1, 1).isYSpaceEmpty(minY, maxY) && arena.getChunk(3, 1).isYSpaceEmpty(minY, maxY),
                "The arena dimension must generate empty void outside its arenas");

        // The context restores the weather when the scene ends, also after a failure.
        overworld.setWeatherParameters(0, 6000, true, true);
        overworld.setRainLevel(1);
        overworld.setThunderLevel(1);
        // Simulate the weather inherited by a level when vanilla constructs it in a rainy world.
        arena.setRainLevel(1);
        arena.setThunderLevel(1);
        MinecraftForge.EVENT_BUS.post(new LevelEvent.Load(arena));
        context.at(8, () -> {
            context.expect(overworld.isRaining() && overworld.isThundering(),
                    "Changing arena weather must leave the overworld storm active");
            context.expect(arena.getRainLevel(0) == 0 && arena.getRainLevel(1) == 0
                    && arena.getThunderLevel(0) == 0 && arena.getThunderLevel(1) == 0,
                    "The arena must stay dry after loading and ticking during an overworld storm");
            context.pass();
        });
    }
}
