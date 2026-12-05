package de.codemorra.sheeper.entity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import de.codemorra.sheeper.gametest.TestPlayer;
import de.codemorra.sheeper.registry.ModEntities;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Covers combat decisions and the server-authoritative fire projectile. */
public final class LavaProjectileGameTests {
    private static final int OBSERVED_TICKS = 300;

    private LavaProjectileGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("lava_projectile_ranged_combat", 400, LavaProjectileGameTests::rangedCombat));
        tests.add(new SheeperGameTests.Scenario("lava_projectile_pursuit_around_cover", LavaProjectileGameTests::pursuitAroundCover));
        tests.add(new SheeperGameTests.Scenario("lava_projectile_damage_and_ignition", LavaProjectileGameTests::damageAndIgnition));
        tests.add(new SheeperGameTests.Scenario("lava_projectile_cover_and_blocks", LavaProjectileGameTests::coverAndBlocks));
        tests.add(new SheeperGameTests.Scenario("lava_projectile_flight", LavaProjectileGameTests::flight));
    }

    private static void rangedCombat(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.set(LavaSheeperConfig.MOB_FOLLOW_RANGE, 12.0D);
        context.set(LavaSheeperConfig.PROJECTILE_RANGE_BLOCKS, 4.0D);
        context.set(LavaSheeperConfig.PROJECTILE_COOLDOWN_SECONDS, 2.0D);
        context.set(LavaSheeperConfig.PROJECTILE_DAMAGE, 0.0D);
        context.set(LavaSheeperConfig.MOB_IGNITE_SECONDS, 0.0D);
        var lava = context.spawn(ModEntities.LAVA_SHEEPER.get(), 4, 1, 8);
        TestPlayer player = context.player(13, 1, 8);
        Vec3 start = lava.position();
        Set<Integer> seen = new HashSet<>();
        List<Integer> shotTicks = new ArrayList<>();
        List<Vec3> orbitSamples = new ArrayList<>();
        // The mob reverses 100 to 160 ticks after it starts circling, so observe well past that window.
        for (int tick = 1; tick <= OBSERVED_TICKS; tick++) {
            int observationTick = tick;
            context.at(tick, () -> {
                if (observationTick % 5 == 0 && !shotTicks.isEmpty() && lava.distanceTo(player) <= 4.01D) {
                    orbitSamples.add(lava.position().subtract(player.position()));
                }
                for (LavaProjectile shot : context.entities(LavaProjectile.class)) {
                    if (seen.add(shot.getId())) {
                        context.expect(lava.getTarget() == player && lava.position().distanceTo(start) > 4,
                                "The mob must acquire and approach the player before firing at short range");
                        context.expect(lava.distanceTo(player) <= 4.01D,
                                "The mob must fire from within its configured range");
                        shotTicks.add(observationTick);
                    }
                }
            });
        }
        context.at(OBSERVED_TICKS + 1, () -> {
            context.expect(shotTicks.size() >= 2, "A stationary visible target should receive repeated single shots");
            for (int index = 1; index < shotTicks.size(); index++) {
                context.expect(shotTicks.get(index) - shotTicks.get(index - 1) >= 40,
                        "A new shot must wait for the configured two-second cooldown");
            }
            boolean positiveTurn = false;
            boolean negativeTurn = false;
            for (int index = 1; index < orbitSamples.size(); index++) {
                Vec3 before = orbitSamples.get(index - 1);
                Vec3 after = orbitSamples.get(index);
                double turn = before.x * after.z - before.z * after.x;
                positiveTurn |= turn > 1.0D;
                negativeTurn |= turn < -1.0D;
            }
            context.expect(positiveTurn && negativeTurn,
                    "The mob must move around its stationary target and change direction between shots ("
                            + orbitSamples.size() + " orbit samples)");
            player.standAt(lava.position().add(0.0D, 0.0D, 7.0D));
        });
        context.at(OBSERVED_TICKS + 61, () -> {
            context.expect(lava.getTarget() == player && lava.distanceTo(player) <= 4.01D,
                    "The mob must resume pursuit when the player leaves firing range");
            Vec3 center = context.point(12, 1, 12);
            player.standAt(context.point(lava.getX() < center.x ? 23 : 0, 1, lava.getZ() < center.z ? 23 : 0));
            context.expect(lava.distanceTo(player) > 12.0D, "The last position must be outside follow range");
        });
        context.at(OBSERVED_TICKS + 69, () -> {
            context.expect(lava.getTarget() == null, "Leaving follow range must clear the attack target");
            context.pass();
        });
    }

    private static void pursuitAroundCover(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.set(LavaSheeperConfig.PROJECTILE_RANGE_BLOCKS, 4.0D);
        for (int y = 1; y <= 3; y++) {
            for (int z = 7; z <= 9; z++) {
                context.setBlock(8, y, z, Blocks.STONE);
            }
        }
        var lava = context.spawn(ModEntities.LAVA_SHEEPER.get(), 6, 1, 8);
        TestPlayer player = context.player(10, 1, 8);
        context.expect(!lava.hasLineOfSight(player), "Cover must block sight when the player enters follow range");
        context.at(10, () -> context.near(player.getHealth(), 20.0D, "The mob must not shoot through cover"));
        context.at(115, () -> {
            context.expect(lava.getTarget() == player && lava.hasLineOfSight(player) && player.getHealth() < 20.0F,
                    "The mob must acquire an occluded player, find an open shot and hit the player");
            context.pass();
        });
    }

    private static void damageAndIgnition(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.set(LavaSheeperConfig.PROJECTILE_SPEED_BLOCKS_PER_SECOND, 20.0D);
        var lava = idleShooter(context);

        TestPlayer first = context.player(8, 1, 4);
        context.set(LavaSheeperConfig.PROJECTILE_DAMAGE, 4.0D);
        context.set(LavaSheeperConfig.MOB_IGNITE_SECONDS, 1.5D);
        var shot = launch(context, lava, first.position().add(-1.0D, 1.0D, 0.0D), 4.0D);
        shot.tick();
        context.expect(shot.isRemoved(), "A fire projectile must retire after the first impact");
        context.near(first.getHealth(), 16.0D, "The shot applies its configured direct damage");
        context.expect(first.getRemainingFireTicks() == 30, "The shot applies the configured 1.5-second ignition");

        TestPlayer second = context.player(8, 1, 8);
        context.set(LavaSheeperConfig.PROJECTILE_DAMAGE, 0.0D);
        context.set(LavaSheeperConfig.MOB_IGNITE_SECONDS, 1.0D);
        launch(context, lava, second.position().add(-1.0D, 1.0D, 0.0D), 4.0D).tick();
        context.near(second.getHealth(), 20.0D, "Zero direct damage must leave health unchanged on impact");
        context.expect(second.getRemainingFireTicks() == 20, "Damage and ignition are independently configurable");

        TestPlayer third = context.player(8, 1, 12);
        context.set(LavaSheeperConfig.PROJECTILE_DAMAGE, 2.0D);
        context.set(LavaSheeperConfig.MOB_IGNITE_SECONDS, 0.0D);
        launch(context, lava, third.position().add(-1.0D, 1.0D, 0.0D), 4.0D).tick();
        context.near(third.getHealth(), 18.0D, "Zero ignition must leave direct damage enabled");
        context.expect(third.getRemainingFireTicks() <= 0, "Zero ignition must leave the player unlit");
        context.pass();
    }

    private static void coverAndBlocks(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.rule(GameRules.RULE_MOBGRIEFING, true);
        context.set(LavaSheeperConfig.PROJECTILE_SPEED_BLOCKS_PER_SECOND, 40.0D);
        var lava = idleShooter(context);
        context.setBlock(8, 1, 8, Blocks.STONE);
        context.setBlock(8, 2, 8, Blocks.TNT);
        TestPlayer player = context.player(9, 1, 8);
        player.standAt(player.position().add(-0.19D, 0.0D, 0.0D));
        var shot = launch(context, lava, context.point(6, 1, 8).add(0.0D, 1.1D, 0.0D), 8.0D);
        shot.tick();
        context.expect(shot.isRemoved(), "A solid block must stop the shot");
        context.near(player.getHealth(), 20.0D, "The shot must not damage a player just behind a wall");
        context.expect(player.getRemainingFireTicks() <= 0, "The shot must not ignite a player behind a wall");
        context.expect(context.level.getBlockState(context.pos(8, 2, 8)).is(Blocks.TNT)
                && context.level.isEmptyBlock(context.pos(7, 2, 8))
                && context.entities(PrimedTnt.class).isEmpty(), "An impact must leave TNT and adjacent air unchanged");

        for (int z = 0; z < 24; z++) {
            for (int y = 1; y <= 3; y++) {
                context.setBlock(8, y, z, Blocks.STONE);
            }
        }
        lava.setPos(context.point(6, 1, 8));
        lava.setNoAi(false);
        lava.setTarget(player);
        for (int tick = 1; tick <= 20; tick++) {
            context.at(tick, () -> context.expect(context.entities(LavaProjectile.class).isEmpty(),
                    "The mob must withhold fire at a target in range behind solid cover"));
        }
        context.at(21, context::pass);
    }

    private static void flight(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.set(LavaSheeperConfig.PROJECTILE_SPEED_BLOCKS_PER_SECOND, 30.0D);
        var lava = idleShooter(context);
        TestPlayer player = context.player(7, 1, 8);
        Vec3 origin = context.point(4, 1, 8).add(0.0D, 1.1D, 0.0D);
        var shot = launch(context, lava, origin, 4.0D);
        shot.tick();
        context.near(origin.distanceTo(shot.position()), 1.5D, "Thirty blocks per second means 1.5 blocks per tick");
        player.standAt(context.point(8, 1, 10));
        shot.tick();
        context.near(shot.getZ(), origin.z, "Moving the target must not steer an airborne shot");
        player.standAt(context.point(9, 1, 8));
        shot.tick();
        context.near(origin.distanceTo(shot.position()), 4.0D, "The last step must end at the configured range");
        context.expect(shot.isRemoved() && player.getRemainingFireTicks() <= 0,
                "A shot must expire without hitting a player beyond its travel range");
        context.near(player.getHealth(), 20.0D, "A player beyond the travel range must take no damage");
        context.pass();
    }

    private static LavaSheeperEntity idleShooter(GameTestContext context) {
        var lava = context.spawn(ModEntities.LAVA_SHEEPER.get(), 3, 1, 8);
        lava.setNoAi(true);
        return lava;
    }

    private static LavaProjectile launch(GameTestContext context, LavaSheeperEntity shooter, Vec3 origin, double range) {
        var shot = new LavaProjectile(shooter, origin, new Vec3(1.0D, 0.0D, 0.0D), range);
        // Keep configured speed and remove launch spread from deterministic impact scenes.
        shot.setDeltaMovement(shot.getDeltaMovement().length(), 0.0D, 0.0D);
        context.expect(context.level.addFreshEntity(shot), "Test projectile must enter the level");
        return shot;
    }
}
