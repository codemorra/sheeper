package de.codemorra.sheeper.entity;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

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
    /** Latest tick by which the mob must have acquired, approached and shot the player. */
    private static final int FIRST_SHOT_DEADLINE = 120;
    /** The configured two-second cooldown between shots. */
    private static final int COOLDOWN_TICKS = 40;
    /** Time after the cooldown in which a visible target in range must be shot again. */
    private static final int REFIRE_TICKS = 40;
    /** Time the mob may take to close in again on a target that left its firing range. */
    private static final int RESUME_TICKS = 60;
    /** Time the mob may take to drop a target beyond its follow range. */
    private static final int TARGET_LOSS_TICKS = 20;

    private LavaProjectileGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("lava_projectile_ranged_combat", 300, LavaProjectileGameTests::rangedCombat));
        tests.add(new SheeperGameTests.Scenario("lava_projectile_pursuit_around_cover", LavaProjectileGameTests::pursuitAroundCover));
        tests.add(new SheeperGameTests.Scenario("lava_projectile_damage_and_ignition", LavaProjectileGameTests::damageAndIgnition));
        tests.add(new SheeperGameTests.Scenario("lava_projectile_cover_and_blocks", LavaProjectileGameTests::coverAndBlocks));
        tests.add(new SheeperGameTests.Scenario("lava_projectile_flight", LavaProjectileGameTests::flight));
    }

    /**
     * Range, cooldown, resumed pursuit and target loss of the real combat goal. Circling the target and
     * changing direction are checked manually; their timing and paths are random by design.
     */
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
        Supplier<String> state = () -> "target " + lava.getTarget() + ", distance " + lava.distanceTo(player);
        context.awaitCondition(1, FIRST_SHOT_DEADLINE, "the mob to approach the player and fire",
                () -> newShot(context, seen), state, () -> {
                    context.expect(lava.getTarget() == player && lava.position().distanceTo(start) > 4,
                            "The mob must acquire and approach the player before firing at short range");
                    context.expect(lava.distanceTo(player) <= 4.01D,
                            "The mob must fire from within its configured range: " + state.get());
                    int firstShot = context.tick();
                    for (int tick = firstShot + 1; tick < firstShot + COOLDOWN_TICKS; tick++) {
                        context.at(tick, () -> context.expect(!newShot(context, seen),
                                "A new shot must wait for the configured two-second cooldown"));
                    }
                    context.awaitCondition(firstShot + COOLDOWN_TICKS, firstShot + COOLDOWN_TICKS + REFIRE_TICKS,
                            "a repeated shot at the stationary visible target after the cooldown",
                            () -> newShot(context, seen), state, () -> {
                                context.expect(lava.distanceTo(player) <= 4.01D,
                                        "The mob must keep firing from within its configured range: " + state.get());
                                resumeAndLoseTarget(context, lava, player, state);
                            });
                });
    }

    private static void resumeAndLoseTarget(GameTestContext context, LavaSheeperEntity lava, TestPlayer player,
            Supplier<String> state) {
        player.standAt(lava.position().add(0.0D, 0.0D, 7.0D));
        context.awaitCondition(context.tick() + 1, context.tick() + RESUME_TICKS,
                "the mob to resume pursuit when the player leaves firing range",
                () -> lava.getTarget() == player && lava.distanceTo(player) <= 4.01D, state, () -> {
                    Vec3 center = context.point(12, 1, 12);
                    player.standAt(context.point(lava.getX() < center.x ? 23 : 0, 1, lava.getZ() < center.z ? 23 : 0));
                    context.expect(lava.distanceTo(player) > 12.0D, "The last position must be outside follow range");
                    context.awaitCondition(context.tick() + 1, context.tick() + TARGET_LOSS_TICKS,
                            "leaving follow range to clear the attack target", () -> lava.getTarget() == null, state,
                            context::pass);
                });
    }

    /** Reports whether a projectile that has not been seen before is in the scene, and remembers it. */
    private static boolean newShot(GameTestContext context, Set<Integer> seen) {
        boolean found = false;
        for (LavaProjectile shot : context.entities(LavaProjectile.class)) {
            found |= seen.add(shot.getId());
        }
        return found;
    }

    private static void pursuitAroundCover(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.set(LavaSheeperConfig.MOB_FOLLOW_RANGE, 12.0D);
        context.set(LavaSheeperConfig.PROJECTILE_RANGE_BLOCKS, 4.0D);
        context.set(LavaSheeperConfig.PROJECTILE_DAMAGE, 2.0D);
        context.set(LavaSheeperConfig.MOB_IGNITE_SECONDS, 0.0D);
        for (int y = 1; y <= 3; y++) {
            for (int z = 7; z <= 9; z++) {
                context.setBlock(8, y, z, Blocks.STONE);
            }
        }
        var lava = context.spawn(ModEntities.LAVA_SHEEPER.get(), 6, 1, 8);
        TestPlayer player = context.player(10, 1, 8);
        context.expect(!lava.hasLineOfSight(player), "Cover must block sight when the player enters follow range");
        context.at(10, () -> context.near(player.getHealth(), 20.0D, "The mob must not shoot through cover"));
        context.awaitCondition(11, 115, "the mob to find an open shot around the cover and hit the player",
                () -> player.getHealth() < 20.0F,
                () -> "target " + lava.getTarget() + ", line of sight " + lava.hasLineOfSight(player), () -> {
                    context.expect(lava.getTarget() == player && lava.hasLineOfSight(player),
                            "The hit must come from the mob that acquired the occluded player and has a clear shot");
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
