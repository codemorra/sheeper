package de.codemorra.sheeper.gametest;

import java.util.List;

import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.entity.WaterSheeperEntity;
import de.codemorra.sheeper.entity.WaterShot;
import de.codemorra.sheeper.registry.ModEntities;
import de.codemorra.sheeper.registry.ModItems;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Covers the regular water mob's movement between water and land, its shots, its pushback and its drop. */
final class WaterSheeperGameTests {
    /** Last column of the pool; the bank beside it is level with the water. */
    private static final int SHORE_X = 8;
    private static final int BANK_END_X = 17;
    /** Distance the mob must reach, a little above its shot range in the movement test. */
    private static final double REACHED = 5.0D;
    private static final float DAMAGE = 5.0F;
    /** Ticks after which every direct shot has hit or ended. */
    private static final int SHOTS_DONE = 40;
    /** Delay and cooldown of the pushback in ticks. */
    private static final int PUSH_DELAY = 10;
    private static final int PUSH_COOLDOWN = 30;
    /** Least motion of a push in the packet's units, half of the configured one. */
    private static final double PUSH_MOTION = 4000;

    private WaterSheeperGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("water_sheeper_swims_and_walks_to_its_target", 500,
                WaterSheeperGameTests::movement));
        tests.add(new SheeperGameTests.Scenario("water_sheeper_shots_hurt_players_and_stop_at_cover", 300,
                WaterSheeperGameTests::shots));
        tests.add(new SheeperGameTests.Scenario("water_sheeper_stays_and_pushes_close_players_away", 200,
                WaterSheeperGameTests::pushback));
        tests.add(new SheeperGameTests.Scenario("water_core_drops_only_on_player_kill",
                WaterSheeperGameTests::coreDrop));
    }

    /** From the bottom of a pool to a player on its bank and back; takes about 8 s, as the mob covers the whole way. */
    private static void movement(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.set(WaterSheeperConfig.MOB_PROJECTILE_RANGE_BLOCKS, 4.0D);
        context.set(WaterSheeperConfig.MOB_PROJECTILE_DAMAGE, 0.0D);
        for (int x = 0; x <= BANK_END_X; x++) {
            for (int z = 4; z <= 12; z++) {
                boolean water = x > 0 && x <= SHORE_X && z > 4 && z < 12;
                for (int y = 1; y <= 3; y++) {
                    context.setBlock(x, y, z, water ? Blocks.WATER : Blocks.STONE);
                }
            }
        }
        var mob = context.spawn(ModEntities.WATER_SHEEPER.get(), 2, 1, 8);
        // Target acquisition and the choice of ways are random; the seed makes the run repeatable.
        mob.getRandom().setSeed(55831);
        TestPlayer player = context.player(BANK_END_X - 1, 4, 8);
        // The mob knows about the water around it only after its first ticks.
        context.at(5, () -> context.expect(mob.isUnderWater(), "The mob must start under water"));
        context.awaitCondition(6, 240, "the mob to leave the water and reach the player on land",
                () -> mob.isOnGround() && !mob.isInWater() && mob.distanceTo(player) < REACHED,
                () -> state(mob, player), () -> {
                    player.standAt(context.point(2, 1, 8));
                    context.awaitCondition(context.tick() + 1, context.tick() + 240,
                            "the mob to dive to the player in the pool",
                            () -> mob.isUnderWater() && mob.distanceTo(player) < REACHED,
                            () -> state(mob, player), () -> {
                                context.expect(mob.getAirSupply() == mob.getMaxAirSupply()
                                        && mob.getHealth() == mob.getMaxHealth(),
                                        "The mob must neither run out of air nor take damage in water or on land");
                                context.pass();
                            });
                });
    }

    private static String state(WaterSheeperEntity mob, TestPlayer player) {
        return "target " + mob.getTarget() + ", distance " + mob.distanceTo(player) + ", in water " + mob.isInWater();
    }

    /** Shots along two lanes, one through another Sheeper and one against a wall, then one the mob fires by itself. */
    private static void shots(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.set(WaterSheeperConfig.MOB_PROJECTILE_DAMAGE, (double) DAMAGE);
        TestPlayer open = context.player(11, 1, 4);
        TestPlayer covered = context.player(11, 1, 12);
        var bystander = context.sheeper(7, 1, 4, false, false);
        for (int y = 1; y <= 3; y++) {
            for (int z = 11; z <= 13; z++) {
                context.setBlock(7, y, z, Blocks.STONE);
            }
        }
        shoot(context, 4, open);
        shoot(context, 12, covered);
        context.at(SHOTS_DONE, () -> {
            context.near(open.getHealth(), open.getMaxHealth() - DAMAGE, "A shot must deal the configured damage");
            context.near(bystander.getHealth(), bystander.getMaxHealth(), "A shot must pass through other Sheepers");
            context.near(covered.getHealth(), covered.getMaxHealth(), "A wall must stop a shot");
            context.expect(context.entities(WaterShot.class).isEmpty(), "Every shot must end at what it hits");
            covered.setGameMode(GameType.CREATIVE);
            context.spawn(ModEntities.WATER_SHEEPER.get(), 3, 1, 6).getRandom().setSeed(55831);
        });
        context.awaitCondition(SHOTS_DONE + 1, 280, "the mob to shoot a player in range by itself",
                () -> open.getHealth() == open.getMaxHealth() - 2 * DAMAGE, () -> "health " + open.getHealth(),
                context::pass);
    }

    private static void shoot(GameTestContext context, int z, LivingEntity target) {
        var shooter = context.spawn(ModEntities.WATER_SHEEPER.get(), 3, 1, z);
        shooter.setNoAi(true);
        var origin = shooter.getEyePosition();
        context.level.addFreshEntity(new WaterShot(shooter, origin, target.getEyePosition().subtract(origin), 16.0D));
    }

    /** One player stays close after a short step aside, another one is as close behind a wall. */
    private static void pushback(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.set(WaterSheeperConfig.MOB_PROJECTILE_DAMAGE, 0.0D);
        context.set(WaterSheeperConfig.MOB_PROJECTILE_KNOCKBACK, 0.0D);
        context.set(WaterSheeperConfig.MOB_PUSHBACK_DELAY_SECONDS, PUSH_DELAY / 20.0D);
        context.set(WaterSheeperConfig.MOB_PUSHBACK_COOLDOWN_SECONDS, PUSH_COOLDOWN / 20.0D);
        for (int x = 6; x <= 10; x++) {
            for (int y = 1; y <= 3; y++) {
                context.setBlock(x, y, 6, Blocks.STONE);
            }
        }
        var mob = context.spawn(ModEntities.WATER_SHEEPER.get(), 8, 1, 8);
        mob.getRandom().setSeed(55831);
        var start = mob.position();
        TestPlayer close = context.player(10, 1, 8);
        TestPlayer covered = context.player(8, 1, 5);
        context.at(PUSH_DELAY / 2, () -> close.standAt(context.point(13, 1, 8)));
        int back = PUSH_DELAY / 2 + 2;
        context.at(back, () -> close.standAt(context.point(10, 1, 8)));
        context.awaitCondition(1, back + 2 * PUSH_DELAY, "the mob to push the close player", () -> pushes(close) == 1,
                () -> state(mob, close), () -> {
            int first = context.tick();
            context.expect(first >= back + PUSH_DELAY, "Leaving must clear the timer, pushed at tick " + first);
            var motion = close.ownMotion().get(close.ownMotion().size() - 1);
            context.expect(motion.getXa() > 0 && motion.getYa() > 0, "The push must lead away from the mob and up,"
                    + " was " + motion.getXa() + ", " + motion.getYa() + ", " + motion.getZa());
            context.awaitCondition(first + 1, first + 2 * PUSH_COOLDOWN, "the mob to push again",
                    () -> pushes(close) == 2, () -> state(mob, close), () -> {
                context.expect(context.tick() >= first + PUSH_COOLDOWN, "The pushback must wait for its cooldown");
                context.expect(pushes(covered) == 0, "A wall must protect from the pushback");
                context.expect(mob.position().distanceTo(start) < 1.0D, "The mob must not retreat from a close player,"
                        + " went from " + start + " to " + mob.position());
                context.near(close.getHealth(), close.getMaxHealth(), "The pushback must not hurt");
                context.set(WaterSheeperConfig.MOB_PUSHBACK_RADIUS_BLOCKS, 0.0D);
                // A fixed period: a disabled pushback must never come.
                context.at(context.tick() + PUSH_COOLDOWN + PUSH_DELAY, () -> {
                    context.expect(pushes(close) == 2, "A radius of 0 must disable the pushback");
                    context.pass();
                });
            });
        });
    }

    /** Counts the pushes that a player's client was told, not the shots, which do not move anyone in this scene. */
    private static long pushes(TestPlayer player) {
        return player.ownMotion().stream()
                .filter(motion -> Math.hypot(motion.getXa(), motion.getZa()) > PUSH_MOTION).count();
    }

    private static void coreDrop(GameTestContext context) {
        context.set(WaterSheeperConfig.MOB_CORE_CHANCE_PERCENT, 100.0D);
        context.set(WaterSheeperConfig.MOB_CORE_LOOTING_BONUS_PERCENT, 0.0D);
        TestPlayer player = context.player(12, 1, 8);
        kill(context, 4, DamageSource.playerAttack(player), 1, "A player kill with 100 percent chance must drop a core");
        var ofPreRound = context.spawn(ModEntities.WATER_SHEEPER.get(), 10, 1, 8);
        ofPreRound.joinPreRound();
        kill(context, ofPreRound, DamageSource.playerAttack(player), 1, "A Sheeper of a pre-round must not drop a core");
        kill(context, 8, DamageSource.OUT_OF_WORLD, 1, "A kill without a player must not drop a core");
        context.set(WaterSheeperConfig.MOB_CORE_CHANCE_PERCENT, 0.0D);
        kill(context, 6, DamageSource.playerAttack(player), 1, "A player kill with 0 percent chance must drop nothing");
        context.pass();
    }

    private static void kill(GameTestContext context, int x, DamageSource source, int cores, String message) {
        kill(context, context.spawn(ModEntities.WATER_SHEEPER.get(), x, 1, 8), source, cores, message);
    }

    private static void kill(GameTestContext context, WaterSheeperEntity mob, DamageSource source, int cores,
            String message) {
        mob.setNoAi(true);
        mob.hurt(source, mob.getMaxHealth() + 1.0F);
        int found = context.count(ModItems.WATER_CORE.get());
        context.expect(mob.isDeadOrDying() && found == cores, message + ", found " + found);
    }
}
