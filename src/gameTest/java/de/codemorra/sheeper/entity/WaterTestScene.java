package de.codemorra.sheeper.entity;

import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.TestPlayer;
import de.codemorra.sheeper.registry.ModEntities;
import net.minecraft.world.Difficulty;

/** Flat-world fixtures for the controller tests; every balance-sensitive assertion uses scene values. */
final class WaterTestScene {
    private WaterTestScene() {
    }

    /**
     * Creates a boss that never joins the level: bosses exist only in arenas of their element, and the controller
     * tests using it need no arena.
     */
    static AbyssSheeperEntity boss(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.set(WaterSheeperConfig.WATER_SIZE, 1.0D);
        context.set(WaterSheeperConfig.WATER_MAX_HEALTH, 100.0D);
        context.set(WaterSheeperConfig.WATER_PROXIMITY_PUSH_RADIUS, 0.0D);
        context.set(WaterSheeperConfig.WATER_CLOSE_RANGE_DISTANCE, 3.0D);
        context.set(WaterSheeperConfig.WATER_CLOSE_RANGE_STOP_DISTANCE, 1.0D);
        var boss = ModEntities.ABYSS_SHEEPER.get().create(context.level);
        boss.setNoAi(true);
        boss.setPos(context.point(10, 1, 10));
        return boss;
    }

    static TestPlayer player(GameTestContext context, int x, int y, int z) {
        return context.player(x, y, z);
    }

    static void ticks(int count, Runnable action) {
        for (int tick = 0; tick < count; tick++) {
            action.run();
        }
    }
}
