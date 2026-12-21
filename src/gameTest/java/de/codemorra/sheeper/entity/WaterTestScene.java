package de.codemorra.sheeper.entity;

import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.TestPlayer;
import de.codemorra.sheeper.registry.ModEntities;
import net.minecraft.world.Difficulty;

/** Small flat-world fixtures; every balance-sensitive assertion uses scene values. */
final class WaterTestScene {
    private WaterTestScene() {
    }

    static AbyssSheeperEntity boss(GameTestContext context) {
        return boss(context, 10);
    }

    static AbyssSheeperEntity boss(GameTestContext context, int x) {
        context.difficulty(Difficulty.NORMAL);
        context.set(WaterSheeperConfig.WATER_SIZE, 1.0D);
        context.set(WaterSheeperConfig.WATER_MAX_HEALTH, 100.0D);
        context.set(WaterSheeperConfig.WATER_PROXIMITY_PUSH_RADIUS, 0.0D);
        context.set(WaterSheeperConfig.WATER_CLOSE_RANGE_DISTANCE, 3.0D);
        context.set(WaterSheeperConfig.WATER_CLOSE_RANGE_STOP_DISTANCE, 1.0D);
        var boss = context.spawn(ModEntities.ABYSS_SHEEPER.get(), x, 1, 10);
        boss.setNoAi(true);
        boss.tick();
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
