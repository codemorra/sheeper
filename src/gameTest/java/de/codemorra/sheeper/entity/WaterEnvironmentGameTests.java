package de.codemorra.sheeper.entity;

import java.util.List;

import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.entity.goal.WaterOrbitGoal;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests.Scenario;
import de.codemorra.sheeper.gametest.TestPlayer;
import de.codemorra.sheeper.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;

/** Virtual swimming, actual collision hooks and terrain penetration regressions. */
public final class WaterEnvironmentGameTests {
    private WaterEnvironmentGameTests() {
    }

    public static void add(List<Scenario> tests) {
        tests.add(new Scenario("water_swim_bounds_and_config_relationships", WaterEnvironmentGameTests::swimming));
        tests.add(new Scenario("water_swimming_approaches_target", WaterEnvironmentGameTests::movement));
        tests.add(new Scenario("water_bubbles_escape_reopened_cage", WaterEnvironmentGameTests::bubbleCage));
        tests.add(new Scenario("water_bubbles_dodge_incoming_arrows", WaterEnvironmentGameTests::bubbleDodge));
        tests.add(new Scenario("water_projectile_difficulty_and_lifetime", WaterEnvironmentGameTests::projectile));
        tests.add(new Scenario("water_projectile_stops_at_own_arena", WaterEnvironmentGameTests::projectileBoundary));
    }

    /** Small geometry isolates spawn clearance from unrelated combat behavior. */
    private static void configureSpawn(GameTestContext c) {
        c.set(WaterSheeperConfig.WATER_SIZE, 2.0D);
    }

    private static AbyssSheeperEntity spawnAt(GameTestContext c, Vec3 point) {
        var boss = ModEntities.ABYSS_SHEEPER.get().create(c.level);
        boss.setPos(point);
        boss.setNoAi(true);
        c.expect(c.level.addFreshEntity(boss), "Test boss must enter the level before first-tick validation");
        boss.tick();
        return boss;
    }







    private static void swimming(GameTestContext c) {
        var boss = WaterTestScene.boss(c);
        c.expect(boss.canSwimAt(boss.position().add(0, 1, 0)), "Open water above the boss must be navigable");
        Vec3 limited = boss.clampSwimmingPosition(boss.position().add(30, 30, 0));
        // Adding the arena center can round a point on the circle just outside a strict comparison.
        c.near(limited.subtract(Vec3.atBottomCenterOf(boss.getArenaCenter())).horizontalDistance(),
                boss.getMovementRadius(), "Distant swim destinations must clamp to the movement edge");
        c.expect(limited.y + boss.getBbHeight() < boss.getArenaWaterSurfaceY(),
                "Swim destinations must retain ceiling clearance");
        c.expect(!boss.isPushedByFluid(ForgeMod.WATER_TYPE.get()), "Ordinary currents must not displace the boss");
        c.setBlock(10, 2, 10, Blocks.STONE);
        c.expect(!boss.canSwimAt(boss.position().add(0, 1, 0)), "Navigation must reject full-body terrain collisions");
        c.set(WaterSheeperConfig.WATER_CLOSE_RANGE_STOP_DISTANCE, 7.0D);
        c.set(WaterSheeperConfig.WATER_PROXIMITY_PUSH_RADIUS, 2.0D);
        c.near(boss.getMeleeStopDistance(), 2, "Conflicting stop distance must remain within usable push reach");
        c.near(WaterSheeperConfig.WATER_CLOSE_RANGE_STOP_DISTANCE.get(), 7,
                "Resolving dependent settings must not rewrite the user's config");
        c.set(WaterSheeperConfig.WATER_MAELSTROM_SAFE_OUTER_WIDTH, 20.0D);
        c.near(WaterMaelstromWave.dangerRadius(boss), 4, "Safe-ring tuning must retain a central danger area");
        c.pass();
    }

    private static void movement(GameTestContext c) {
        var boss = WaterTestScene.boss(c);
        c.set(WaterSheeperConfig.WATER_MOVEMENT_SPEED, 1.0D);
        c.set(WaterSheeperConfig.WATER_MOVEMENT_ORBIT_DISTANCE, 3.0D);
        c.set(WaterSheeperConfig.WATER_MOVEMENT_HEIGHT_OFFSET, 0.0D);
        c.set(WaterSheeperConfig.WATER_MOVEMENT_INTERVAL_MIN, 0.1D);
        c.set(WaterSheeperConfig.WATER_MOVEMENT_INTERVAL_MAX, 0.1D);
        var sprintChance = WaterSheeperConfig.WATER_MOVEMENT_SPRINT_CHANCE_PERCENT;
        c.near(sprintChance.get(), 25.0D, "The default sprint chance must be 25 percent");
        c.set(WaterSheeperConfig.WATER_CLOSE_RANGE_DISTANCE, 1.0D);
        var player = WaterTestScene.player(c, 16, 2, 10);
        // Keep the ordinary entry pause open so this scene isolates navigation.
        CompoundTag state = new CompoundTag();
        boss.addAdditionalSaveData(state);
        state.getCompound("WaterDefaultAttack").putInt("PhaseTicks", 1200);
        boss.readAdditionalSaveData(state);
        boss.setTarget(player);
        var orbit = new WaterOrbitGoal(boss);
        c.set(sprintChance, 0.0D);
        c.near(orbitSpeed(c, boss, orbit), 1.0D, "A zero percent chance must leave navigation at ordinary speed");
        c.set(sprintChance, 100.0D);
        c.near(orbitSpeed(c, boss, orbit), 2.0D, "A 100 percent chance must start a sprint on an eligible path");
        c.set(sprintChance, 0.0D);
        boss.setNoAi(false);
        Vec3 start = boss.position();
        double distance = start.distanceTo(player.position());
        c.at(45, () -> {
            c.expect(boss.position().distanceTo(start) > 1,
                    "The actual swimming AI must leave its spawn position");
            c.expect(boss.position().distanceTo(player.position()) < distance - 1,
                    "Swimming must make progress toward a distant target");
            c.expect(boss.isWithinMovementArea(boss.getX(), boss.getZ())
                    && boss.getY() >= boss.getArenaWaterMinimumY(),
                    "Swimming must retain the captured arena limits");
            c.pass();
        });
    }

    private static double orbitSpeed(GameTestContext c, AbyssSheeperEntity boss, WaterOrbitGoal orbit) {
        orbit.start();
        orbit.tick();
        boss.getNavigation().tick();
        c.expect(!boss.getNavigation().isDone(), "The sprint check must have a usable route");
        double speed = boss.getMoveControl().getSpeedModifier();
        orbit.reset();
        return speed;
    }

    private static void bubbleDodge(GameTestContext c) {
        c.set(WaterSheeperConfig.WATER_COMBAT_ENTRY_DELAY, 0.0);
        c.set(WaterSheeperConfig.WATER_MOVEMENT_SPEED, 0.0);
        c.set(WaterSheeperConfig.WATER_PROJECTILE_ENABLED, false);
        c.set(WaterSheeperConfig.WATER_BEAM_ENABLED, false);
        c.set(WaterSheeperConfig.WATER_MINES_ENABLED, false);
        c.set(WaterSheeperConfig.WATER_MAELSTROM_ENABLED, false);
        c.set(WaterSheeperConfig.WATER_DODGE_ENABLED, true);
        c.set(WaterSheeperConfig.WATER_DODGE_COOLDOWN, 2.0);
        var boss = WaterTestScene.boss(c);
        var player = WaterTestScene.player(c, 15, 1, 10);
        boss.setNoAi(false);
        Vec3 start = boss.position();
        float health = boss.getHealth();
        var close = launchArrow(c, player, boss, 1.4);
        boss.tick();
        c.expect(!boss.isInBubbleForm(), "A shot one tick from impact must leave no time to dodge");
        close.discard();

        launchArrow(c, player, boss, 3.25);
        boss.tick();
        c.expect(boss.isInBubbleForm(), "The boss must dissolve when it has time and room to dodge");
        c.at(20, () -> {
            c.expect(!boss.isInBubbleForm() && Math.abs(boss.getZ() - start.z) > 3,
                    "The boss must move sideways and regain full size");
            c.near(boss.getHealth(), health, "The incoming arrow must miss the dodging boss");
            launchArrow(c, player, boss, 3.25);
            c.at(26, () -> {
                c.expect(!boss.isInBubbleForm() && boss.getHealth() < health,
                        "A second shot during the configured cooldown must hit");
                c.pass();
            });
        });
    }

    private static Arrow launchArrow(GameTestContext c, TestPlayer player, AbyssSheeperEntity boss, double distance) {
        Vec3 aim = boss.getBoundingBox().getCenter();
        var arrow = new Arrow(c.level, player);
        arrow.setPos(aim.x + distance, aim.y, aim.z);
        arrow.setNoGravity(true);
        arrow.setDeltaMovement(-2, 0, 0);
        c.level.addFreshEntity(arrow);
        return arrow;
    }

    private static void bubbleCage(GameTestContext c) {
        configureSpawn(c);
        c.set(WaterSheeperConfig.WATER_CLOSE_RANGE_DISTANCE, 3.0);
        c.set(WaterSheeperConfig.WATER_CLOSE_RANGE_STOP_DISTANCE, 1.0);
        c.set(WaterSheeperConfig.WATER_PROJECTILE_ENABLED, false);
        c.set(WaterSheeperConfig.WATER_MOVEMENT_SPRINT_ENABLED, false);
        var boss = spawnAt(c, c.point(10, 1, 10));
        boss.getRandom().setSeed(92401);
        for (int y = 1; y <= 4; y++) {
            for (int side = 5; side <= 16; side++) {
                c.setBlock(5, y, side, Blocks.STONE);
                c.setBlock(16, y, side, Blocks.STONE);
                c.setBlock(side, y, 5, Blocks.STONE);
                c.setBlock(side, y, 16, Blocks.STONE);
            }
        }
        for (int x = 5; x <= 16; x++) {
            for (int z = 5; z <= 16; z++) {
                c.setBlock(x, 5, z, Blocks.STONE);
            }
        }
        var player = WaterTestScene.player(c, 21, 1, 10);
        boss.setNoAi(false);
        c.at(75, () -> {
            c.expect(boss.getTarget() == player && !boss.isClosingOnTarget(),
                    "The player outside the cage must be a ranged target");
            c.expect(!boss.isInBubbleForm() && boss.getX() > c.pos(5, 1, 10).getX(),
                    "The boss must stay inside a sealed cage and retain its size");
            // The only opening is on the side facing away from the player.
            c.setBlock(5, 1, 10, Blocks.AIR);
            awaitCageExit(c, boss, c.pos(5, 1, 10).getX(), 76);
        });
    }

    private static void awaitCageExit(GameTestContext c, AbyssSheeperEntity boss, double wallX, int tick) {
        c.at(tick, () -> {
            if (!boss.isInBubbleForm() && boss.getBoundingBox().maxX <= wallX) {
                c.pass();
                return;
            }
            c.expect(tick < 220, "The boss must use the narrow opening and regain full size outside the cage: "
                    + boss.position() + ", width=" + boss.getBbWidth() + ", bubble=" + boss.isInBubbleForm());
            awaitCageExit(c, boss, wallX, tick + 1);
        });
    }


    private static void projectile(GameTestContext c) {
        var boss = WaterTestScene.boss(c);
        var player = WaterTestScene.player(c, 15, 1, 10);
        c.set(WaterSheeperConfig.WATER_PROJECTILE_DAMAGE, 4.0D);
        c.set(WaterSheeperConfig.WATER_PROJECTILE_LIFETIME, 0.2D);
        float[] expected = { 3, 4, 6 };
        Difficulty[] difficulties = { Difficulty.EASY, Difficulty.NORMAL, Difficulty.HARD };
        for (int index = 0; index < difficulties.length; index++) {
            c.difficulty(difficulties[index]);
            player.invulnerableTime = 0;
            player.setHealth(20);
            WaterProjectile shot = new WaterProjectile(ModEntities.WATER_PROJECTILE.get(), c.level);
            shot.setOwner(boss);
            shot.setPos(player.position().add(-2, 1, 0));
            shot.setDeltaMovement(new Vec3(3, 0, 0));
            c.level.addFreshEntity(shot);
            shot.tick();
            c.near(player.getHealth(), 20 - expected[index], "Projectile damage must use vanilla mob difficulty scaling");
            c.expect(shot.isRemoved(), "An entity impact must consume the projectile");
        }
        WaterProjectile flight = new WaterProjectile(ModEntities.WATER_PROJECTILE.get(), c.level);
        flight.setOwner(boss);
        flight.setPos(boss.position().add(0, 3, 0));
        flight.setDeltaMovement(new Vec3(0, 0, 0.2D));
        c.level.addFreshEntity(flight);
        WaterTestScene.ticks(4, flight::tick);
        c.expect(!flight.isRemoved(), "Projectile must remain alive through its configured flight duration");
        flight.tick();
        c.expect(flight.isRemoved(), "Projectile must expire at the configured lifetime");
        c.pass();
    }

    private static void projectileBoundary(GameTestContext c) {
        var boss = WaterTestScene.boss(c);
        var neighbor = WaterTestScene.boss(c, 16);
        var player = WaterTestScene.player(c, 20, 1, 10);
        c.expect(neighbor.getCombatParticipants().contains(player),
                "The target must be in the neighboring arena so union geometry would allow a hit");
        c.set(WaterSheeperConfig.WATER_PROJECTILE_DAMAGE, 4.0D);
        c.rule(GameRules.RULE_MOBGRIEFING, true);
        c.setBlock(19, 2, 10, Blocks.OAK_LEAVES);
        var shot = c.spawn(ModEntities.WATER_PROJECTILE.get(), 17, 2, 10);
        shot.setOwner(boss);
        shot.setPos(c.point(17, 2, 10));
        shot.setDeltaMovement(new Vec3(5, 0, 0));
        shot.tick();
        c.expect(shot.isRemoved(), "One fast flight step must stop even where another arena overlaps");
        c.near(shot.getX(), c.point(18, 2, 10).x, "The flight must stop at the firing boss's water edge");
        c.expect(c.level.getBlockState(c.pos(19, 2, 10)).is(Blocks.OAK_LEAVES),
                "The shot must leave foliage beyond its boundary intact");
        c.near(player.getHealth(), player.getMaxHealth(), "The shot must leave players in the other arena unharmed");
        c.pass();
    }
}
