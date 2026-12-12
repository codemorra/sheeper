package de.codemorra.sheeper.gametest;

import java.util.List;

import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** Covers what a geyser's eruption does to players standing in its fountain. */
final class LavaGeyserGameTests {
    /** Upward speed in blocks per tick that lifts a player by about 4.5 blocks under vanilla gravity and drag. */
    private static final double LAUNCH_SPEED = 0.858;

    private LavaGeyserGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("lava_geyser_eruption_hurts_and_launches_players",
                LavaGeyserGameTests::eruption));
    }

    private static void eruption(GameTestContext context) {
        // A steady one second rhythm without a warning, so the first eruption comes within two seconds.
        context.set(LavaSheeperConfig.GEYSERS_ENABLED, true);
        context.set(LavaSheeperConfig.GEYSER_MIN_INTERVAL_SECONDS, 1.0D);
        context.set(LavaSheeperConfig.GEYSER_MAX_INTERVAL_SECONDS, 1.0D);
        context.set(LavaSheeperConfig.GEYSER_WARNING_SECONDS, 0.0D);
        context.set(LavaSheeperConfig.GEYSER_ERUPTION_SECONDS, 1.0D);
        context.set(LavaSheeperConfig.GEYSER_DAMAGE, 4.0D);
        context.set(LavaSheeperConfig.GEYSER_LAUNCH_HEIGHT_BLOCKS, 4.5D);
        context.setBlock(4, 1, 8, ModBlocks.GEYSER.get());
        context.setBlock(12, 1, 8, ModBlocks.GEYSER.get());
        TestPlayer exposed = context.player(4, 1, 8);
        TestPlayer resistant = context.player(12, 1, 8);
        resistant.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 400));
        float health = exposed.getHealth();
        context.awaitCondition(1, 60, "both players hit by their geyser",
                () -> exposed.getHealth() < health && resistant.getHealth() < health,
                () -> "exposed " + exposed.getHealth() + ", resistant " + resistant.getHealth(), () -> {
                    context.near(exposed.getHealth(), health - 4.0F, "An eruption deals the configured damage");
                    context.near(resistant.getHealth(), health - 2.0F, "Fire Resistance halves the damage");
                    for (TestPlayer player : List.of(exposed, resistant)) {
                        double launch = player.ownMotion().stream().mapToDouble(ClientboundSetEntityMotionPacket::getYa)
                                .max().orElse(0) / 8000.0D;
                        context.expect(Math.abs(launch - LAUNCH_SPEED) < 0.03,
                                "An eruption launches the player about 4.5 blocks up: expected an upward speed of "
                                        + LAUNCH_SPEED + ", got " + launch);
                    }
                    context.pass();
                });
    }
}
