package de.codemorra.sheeper.gametest;

import java.util.List;

import de.codemorra.sheeper.config.SheeperConfig;
import de.codemorra.sheeper.entity.SheeperEntity;
import de.codemorra.sheeper.entity.goal.BabyBumpPlayerGoal;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.DyeColor;
import net.minecraftforge.event.ForgeEventFactory;

/** Baby behavior and deterministic spawning and breeding at configured limits. */
final class LifecycleGameTests {
    private LifecycleGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        // Checks that damage immediately detonates a baby without Sheeper loot.
        tests.add(new SheeperGameTests.Scenario("damage_detonates_baby", LifecycleGameTests::babyDamage));
        // Checks the configured pause between two pursuits of the baby bump goal.
        tests.add(new SheeperGameTests.Scenario("baby_pursuit_pause_follows_config", LifecycleGameTests::babyPause));
        // Checks guaranteed natural-spawn replacement while preserving age category,
        // color, and fleece state.
        tests.add(new SheeperGameTests.Scenario("natural_spawn_replaces_sheep", LifecycleGameTests::spawn));
        // Checks that the mixed-pair chance decides between sheep and Sheeper offspring.
        tests.add(new SheeperGameTests.Scenario("mixed_breeding_follows_config", LifecycleGameTests::mixedBreeding));
    }

    private static void babyDamage(GameTestContext context) {
        SheeperEntity baby = context.sheeper(12, 1, 12, true, false);
        baby.hurt(DamageSource.GENERIC, 1);
        context.expect(baby.isRemoved(), "Damage must immediately remove the baby");
        context.expect(context.explosions.size() == 1, "Damage must detonate the baby exactly once, got "
                + context.explosions.size() + " explosions");
        context.expect(context.sheeperDrops().isEmpty(), "Baby detonation must not produce Sheeper loot");
        context.pass();
    }

    /**
     * Drives a separate goal instance through its public lifecycle, so the pause does not depend on
     * the baby's own goal selector or navigation.
     */
    private static void babyPause(GameTestContext context) {
        context.set(SheeperConfig.DETECTION_RADIUS, 16.0);
        context.set(SheeperConfig.BABY_ATTACK_PAUSE_MIN, 0.0);
        context.set(SheeperConfig.BABY_ATTACK_PAUSE_MAX, 0.0);
        SheeperEntity baby = context.sheeper(12, 1, 12, true, false);
        context.player(12, 1, 15);
        BabyBumpPlayerGoal goal = new BabyBumpPlayerGoal(baby);
        context.expect(goal.canUse(), "A nearby player must be a pursuit target");
        goal.stop();
        context.expect(goal.canUse(), "A zero pause must allow immediate pursuit");

        // 0.075 s rounds up to two ticks and wins over the lower maximum.
        context.set(SheeperConfig.BABY_ATTACK_PAUSE_MIN, 0.075);
        goal.stop();
        context.at(1, () -> context.expect(!goal.canUse(), "An inverted range must honor the minimum pause rounded up"));
        context.at(2, () -> {
            context.expect(goal.canUse(), "Pursuit must resume after the effective two-tick pause");
            context.pass();
        });
    }

    private static void spawn(GameTestContext context) {
        Sheep original = context.spawn(EntityType.SHEEP, 12, 1, 12);
        original.setNoAi(true);
        original.setAge(-400);
        original.setColor(DyeColor.CYAN);
        original.setSheared(true);
        postNaturalSpawn(context, original);
        context.at(2, () -> {
            context.expect(!original.isRemoved() && context.entities(SheeperEntity.class).isEmpty(),
                    "A zero percent replacement chance must retain the original sheep");
            context.set(SheeperConfig.NATURAL_SPAWN_CHANCE_PERCENT, 100.0);
            postNaturalSpawn(context, original);
        });
        context.at(7, () -> {
            List<SheeperEntity> replacements = context.entities(SheeperEntity.class);
            context.expect(original.isRemoved() && replacements.size() == 1,
                    "A 100 percent replacement chance must replace the sheep exactly once");
            SheeperEntity replacement = replacements.get(0);
            context.expect(replacement.isBaby() && replacement.isSheared() && replacement.getColor() == DyeColor.CYAN,
                    "Replacement must retain age category, sheared state, and color");
            context.pass();
        });
    }

    private static void postNaturalSpawn(GameTestContext context, Sheep original) {
        ForgeEventFactory.doSpecialSpawn(original, context.level, (float) original.getX(), (float) original.getY(),
                (float) original.getZ(), null, MobSpawnType.NATURAL);
    }

    private static void mixedBreeding(GameTestContext context) {
        SheeperEntity sheeper = context.sheeper(12, 1, 12, false, false);
        Sheep sheep = context.spawn(EntityType.SHEEP, 14, 1, 12);
        context.set(SheeperConfig.MIXED_BREEDING_CHANCE_PERCENT, 0.0);
        Sheep offspring = sheeper.getBreedOffspring(context.level, sheep);
        context.expect(offspring != null && offspring.getType() == EntityType.SHEEP,
                "A zero percent mixed breeding chance must produce vanilla sheep, got " + offspring);
        context.set(SheeperConfig.MIXED_BREEDING_CHANCE_PERCENT, 100.0);
        offspring = sheeper.getBreedOffspring(context.level, sheep);
        context.expect(offspring instanceof SheeperEntity,
                "A 100 percent mixed breeding chance must produce Sheeper, got " + offspring);
        context.pass();
    }
}
