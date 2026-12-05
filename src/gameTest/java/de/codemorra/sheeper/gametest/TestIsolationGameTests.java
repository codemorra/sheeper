package de.codemorra.sheeper.gametest;

import java.util.List;

import net.minecraft.server.level.ServerLevel;

/** Guards that a finished scene leaves nothing behind that a later test could observe. */
final class TestIsolationGameTests {
    private TestIsolationGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("gametest_close_restores_weather",
                TestIsolationGameTests::closeRestoresWeather).in(GameTestGroup.GENERAL));
    }

    private static void closeRestoresWeather(GameTestContext context) {
        ServerLevel level = context.level;
        var data = level.getServer().getWorldData().overworldData();
        int clearTime = data.getClearWeatherTime();
        int rainTime = data.getRainTime();
        int thunderTime = data.getThunderTime();
        boolean raining = data.isRaining();
        boolean thundering = data.isThundering();
        float rainLevel = level.getRainLevel(1);
        float thunderLevel = level.getThunderLevel(1);

        // Distinct values, so that the check cannot pass because the storm matched the world's weather.
        level.setWeatherParameters(4321, 4322, !raining, !thundering);
        level.setRainLevel(rainLevel == 1 ? 0 : 1);
        level.setThunderLevel(thunderLevel == 1 ? 0 : 1);
        context.expect(data.getRainTime() == 4322 && data.isRaining() != raining && level.getRainLevel(1) != rainLevel,
                "The scene must have changed the weather before it is closed");

        // Failure paths close the scene the same way as a passing test does.
        context.close();
        context.expect(data.getClearWeatherTime() == clearTime && data.getRainTime() == rainTime
                && data.getThunderTime() == thunderTime && data.isRaining() == raining
                && data.isThundering() == thundering,
                "Closing the scene must restore the weather settings");
        context.expect(level.getRainLevel(1) == rainLevel && level.getThunderLevel(1) == thunderLevel,
                "Closing the scene must restore rain and thunder strength");
        context.pass();
    }
}
