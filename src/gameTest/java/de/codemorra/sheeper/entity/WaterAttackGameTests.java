package de.codemorra.sheeper.entity;

import java.util.List;

import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests.Scenario;
import de.codemorra.sheeper.gametest.TestPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;

/**
 * Attack scheduling on the controllers alone, with a boss outside any arena: nothing here depends on the arena's
 * geometry; attacks that do need an arena scene.
 */
public final class WaterAttackGameTests {
    private WaterAttackGameTests() {
    }

    public static void add(List<Scenario> tests) {
        tests.add(new Scenario("water_beam_entry_recovery_and_cooldown", WaterAttackGameTests::beamScheduling));
    }

    /** Seed other specials on cooldown to isolate one scheduler choice without random sampling. */
    private static WaterSpecialAttacks specials(AbyssSheeperEntity boss, String ready) {
        WaterSpecialAttacks attacks = new WaterSpecialAttacks(boss);
        CompoundTag state = new CompoundTag();
        state.putInt("MineCooldown", 1000);
        state.putInt("BeamCooldown", ready.equals("beam") ? 0 : 1000);
        state.putInt("MaelstromCooldown", ready.equals("maelstrom") ? -1 : 1000);
        attacks.load(state);
        return attacks;
    }

    private static WaterDefaultAttack completedProjectilePhase(GameTestContext c, AbyssSheeperEntity boss,
            TestPlayer player) {
        c.set(WaterSheeperConfig.WATER_PROJECTILE_DURATION_MIN, 0.1D);
        c.set(WaterSheeperConfig.WATER_PROJECTILE_DURATION_MAX, 0.1D);
        WaterDefaultAttack attack = new WaterDefaultAttack(boss);
        attack.resumeAfterSpecial();
        WaterTestScene.ticks(5, () -> boss.setTarget(attack.tickTarget(List.of(player), true)));
        return attack;
    }

    private static void beamScheduling(GameTestContext c) {
        var boss = WaterTestScene.boss(c);
        c.set(WaterSheeperConfig.WATER_BEAM_PREPARATION, 0.1D);
        c.set(WaterSheeperConfig.WATER_BEAM_DURATION_MIN, 0.5D);
        c.set(WaterSheeperConfig.WATER_BEAM_DURATION_MAX, 0.5D);
        c.set(WaterSheeperConfig.WATER_BEAM_COOLDOWN, 1.4D);
        c.set(WaterSheeperConfig.WATER_BEAM_RECOVERY, 0.2D);
        c.set(WaterSheeperConfig.WATER_MINES_RECOVERY, 0.35D);
        var player = WaterTestScene.player(c, 12, 1, 10);
        WaterDefaultAttack normal = completedProjectilePhase(c, boss, player);
        WaterSpecialAttacks specials = specials(boss, "beam");
        specials.tryStart(normal, player);
        c.expect(!specials.isBeamActive(), "Beam must not start against a melee target");
        player.standAt(c.point(15, 1, 10));
        for (int y = 1; y <= 4; y++) {
            c.setBlock(13, y, 10, Blocks.GLASS);
        }
        normal.tickTarget(List.of(player), true);
        c.set(WaterSheeperConfig.WATER_BEAM_SIGHT_SEARCH, 0.0);
        specials.tryStart(normal, player);
        c.expect(!specials.isSeekingBeamSight() && !specials.isBeamActive(),
                "A disabled search must skip a blocked beam immediately");
        c.set(WaterSheeperConfig.WATER_BEAM_SIGHT_SEARCH, 1.0);
        specials.tryStart(normal, player);
        c.expect(specials.isSeekingBeamSight() && !specials.isBeamActive() && !specials.locksMovement(),
                "Glass cover must delay beam entry while navigation stays available");
        for (int y = 1; y <= 4; y++) {
            c.setBlock(13, y, 10, Blocks.AIR);
        }
        specials.tryStart(normal, player);
        c.expect(specials.isBeamActive() && specials.suppressesDefault() && specials.locksMovement(),
                "A clear beam line must start the warning and lock firing and movement");
        player.standAt(c.point(12, 1, 10));
        specials.tickAttack();
        c.expect(specials.isBeamActive(), "Entering melee after beam start must not cancel it");
        WaterTestScene.ticks(11, specials::tickAttack);
        c.expect(!specials.isBeamActive() && specials.suppressesDefault() && !specials.locksMovement(),
                "Beam completion must unlock movement while retaining quiet recovery");
        WaterTestScene.ticks(4, () -> specials.tickTimers(List.of(player), normal));
        c.expect(!specials.suppressesDefault(), "Default combat must resume after configured recovery");
        player.standAt(c.point(15, 1, 10));
        WaterTestScene.ticks(5, () -> normal.tickTarget(List.of(player), true));
        WaterTestScene.ticks(6, () -> specials.tickTimers(List.of(player), normal));
        specials.tryStart(normal, player);
        c.expect(!specials.isBeamActive(), "Finishing a projectile phase must not bypass the beam cooldown");
        WaterSpecialAttacks restored = new WaterSpecialAttacks(boss);
        CompoundTag state = specials.save();
        state.putInt("MineCooldown", 0);
        restored.load(state);
        WaterTestScene.ticks(18, () -> restored.tickTimers(List.of(player), normal));
        restored.tryStart(normal, player);
        c.expect(restored.isMineAttackActive() && !restored.isBeamActive(),
                "Reload must exclude the previous special even after its cooldown expires");
        restored.tickTimers(List.of(), normal);
        c.expect(restored.suppressesDefault() && !restored.locksMovement(),
                "Ending mines must unlock movement and start their own quiet recovery");
        WaterTestScene.ticks(6, () -> restored.tickTimers(List.of(player), normal));
        c.expect(restored.suppressesDefault(), "Mines must still be recovering after the shorter beam recovery");
        restored.tickTimers(List.of(player), normal);
        c.expect(!restored.suppressesDefault(), "Default combat must resume after the configured mine recovery");
        c.pass();
    }

}
