package de.codemorra.sheeper.entity;

import java.util.List;

import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests.Scenario;
import net.minecraft.nbt.CompoundTag;

/** Empty-fight recovery on the combat controller alone, with a boss outside any arena. */
public final class WaterArenaGameTests {
    private WaterArenaGameTests() {
    }

    public static void add(List<Scenario> tests) {
        tests.add(new Scenario("water_empty_grace_return_and_reset", WaterArenaGameTests::recovery));
    }

    private static void recovery(GameTestContext c) {
        var boss = WaterTestScene.boss(c);
        c.set(WaterSheeperConfig.WATER_EMPTY_ARENA_GRACE, 0.3D);
        c.set(WaterSheeperConfig.WATER_EMPTY_ARENA_REGENERATION, 25.0D);
        var player = WaterTestScene.player(c, 13, 1, 10);
        CompoundTag interrupted = new CompoundTag();
        boss.addAdditionalSaveData(interrupted);
        interrupted.getCompound("WaterSpecialAttacks").putInt("BeamCooldown", 400);
        interrupted.getCompound("WaterSpecialAttacks").putInt("MaelstromCooldown", 300);
        interrupted.getCompound("WaterDefaultAttack").putInt("ProjectilePhase", 2);
        boss.readAdditionalSaveData(interrupted);
        WaterArenaCombat combat = new WaterArenaCombat(boss);
        combat.tick(List.of(player));
        boss.setHealth(50);
        WaterTestScene.ticks(5, () -> combat.tick(List.of()));
        c.near(boss.getHealth(), 50, "Grace period must preserve damage");
        combat.tick(List.of(player));
        c.near(boss.getHealth(), 50, "Returning during grace must preserve health");
        WaterTestScene.ticks(6, () -> combat.tick(List.of()));
        c.near(boss.getHealth(), 75, "Empty arena must regenerate after the configured grace");
        WaterTestScene.ticks(19, () -> combat.tick(List.of()));
        c.near(boss.getHealth(), 75, "Regeneration must not run on every tick");
        combat.tick(List.of());
        c.near(boss.getHealth(), boss.getMaxHealth(), "Regeneration must finish at full health");
        CompoundTag special = new CompoundTag();
        boss.addAdditionalSaveData(special);
        c.expect(special.getCompound("WaterSpecialAttacks").getInt("MaelstromCooldown") == -1
                && special.getCompound("WaterSpecialAttacks").getInt("BeamCooldown") == 0
                && special.getCompound("WaterDefaultAttack").getInt("ProjectilePhase") == 0
                && special.getCompound("WaterDefaultAttack").getInt("PhaseTicks") > 0,
                "Full recovery must reset special readiness and the encounter entry pause");
        c.pass();
    }
}
