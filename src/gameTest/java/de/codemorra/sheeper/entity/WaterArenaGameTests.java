package de.codemorra.sheeper.entity;

import java.util.List;

import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests.Scenario;
import net.minecraft.nbt.CompoundTag;

/** Recovery once every fighter has left, on the combat controller alone, with a boss outside any arena. */
public final class WaterArenaGameTests {
    private WaterArenaGameTests() {
    }

    public static void add(List<Scenario> tests) {
        tests.add(new Scenario("water_recovery_heals_at_once_and_resets", WaterArenaGameTests::recovery));
    }

    private static void recovery(GameTestContext c) {
        var boss = WaterTestScene.boss(c);
        c.set(WaterSheeperConfig.WATER_EMPTY_ARENA_REGENERATION, 25.0D);
        var player = WaterTestScene.player(c, 13, 1, 10);
        CompoundTag interrupted = new CompoundTag();
        boss.addAdditionalSaveData(interrupted);
        interrupted.getCompound("WaterSpecialAttacks").putInt("MineCooldown", 400);
        interrupted.getCompound("WaterSpecialAttacks").putInt("MaelstromCooldown", 300);
        interrupted.getCompound("WaterDefaultAttack").putString("Phase", "SHOTS");
        interrupted.getCompound("WaterDefaultAttack").putInt("AttacksLeft", 2);
        boss.readAdditionalSaveData(interrupted);
        WaterArenaCombat combat = new WaterArenaCombat(boss);
        combat.tick(List.of(player));
        boss.setHealth(50);
        combat.tick(List.of());
        c.near(boss.getHealth(), 75, "Recovery must start as soon as every fighter has left");
        WaterTestScene.ticks(19, () -> combat.tick(List.of()));
        c.near(boss.getHealth(), 75, "Regeneration must not run on every tick");
        combat.tick(List.of());
        c.near(boss.getHealth(), boss.getMaxHealth(), "Regeneration must finish at full health");
        CompoundTag special = new CompoundTag();
        boss.addAdditionalSaveData(special);
        c.expect(special.getCompound("WaterSpecialAttacks").getInt("MaelstromCooldown") == -1
                && special.getCompound("WaterSpecialAttacks").getInt("MineCooldown") == 0
                && special.getCompound("WaterDefaultAttack").getString("Phase").equals("ENTRY")
                && special.getCompound("WaterDefaultAttack").getInt("AttacksLeft") == 0
                && special.getCompound("WaterDefaultAttack").getInt("PhaseTicks") > 0,
                "Full recovery must reset special readiness and the encounter entry pause");
        c.pass();
    }
}
