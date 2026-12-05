package de.codemorra.sheeper.gametest;

import java.util.List;

import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.entity.LavaSheeperEntity;
import de.codemorra.sheeper.registry.ModEntities;
import de.codemorra.sheeper.registry.ModItems;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.ForgeSpawnEggItem;

/** Covers the regular lava mob through the command, save and AI entry points. */
final class LavaSheeperGameTests {
    private LavaSheeperGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("lava_sheeper_summon_and_immunity", LavaSheeperGameTests::summonAndImmunity));
        tests.add(new SheeperGameTests.Scenario("lava_sheeper_creative_spawn_egg", LavaSheeperGameTests::spawnEgg));
        tests.add(new SheeperGameTests.Scenario("lava_sheeper_configured_attributes", LavaSheeperGameTests::attributes));
        tests.add(new SheeperGameTests.Scenario("lava_sheeper_player_pursuit", LavaSheeperGameTests::playerPursuit));
    }

    private static void spawnEgg(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        var egg = ModItems.LAVA_SHEEPER_SPAWN_EGG.get();
        NonNullList<ItemStack> contents = NonNullList.create();
        egg.fillItemCategory(CreativeModeTab.TAB_MISC, contents);
        context.expect(contents.size() == 1 && contents.get(0).is(egg), "The egg must appear in Creative Miscellaneous");
        context.expect(ForgeSpawnEggItem.fromEntityType(ModEntities.WATER_SHEEPER.get()) == null
                && ForgeSpawnEggItem.fromEntityType(ModEntities.LIGHTNING_SHEEPER.get()) == null,
                "The elemental bosses must have no registered spawn eggs");

        TestPlayer player = context.player(8, 1, 6);
        player.setGameMode(GameType.CREATIVE);
        var stack = contents.get(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(context.point(8, 1, 8), Direction.UP, context.pos(8, 0, 8), false);
        var result = player.gameMode.useItemOn(player, context.level, stack, InteractionHand.MAIN_HAND, hit);
        var spawned = context.entities(LavaSheeperEntity.class);
        context.expect(result.consumesAction() && spawned.size() == 1
                && spawned.get(0).getType() == ModEntities.LAVA_SHEEPER.get() && !spawned.get(0).isBaby(),
                "Using the egg on the ground must spawn one adult Lava Sheeper");
        context.expect(player.getMainHandItem().is(egg) && player.getMainHandItem().getCount() == 1,
                "Using the egg in Creative must preserve the stack");
        context.pass();
    }

    private static void summonAndImmunity(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        TestPlayer observer = context.player(12, 1, 8);
        observer.setGameMode(GameType.CREATIVE);
        var server = context.level.getServer();
        int summoned = server.getCommands().performPrefixedCommand(server.createCommandSourceStack()
                .withLevel(context.level).withPosition(context.point(8, 1, 8)).withSuppressedOutput(),
                "summon sheeper:lava_sheeper");
        var found = context.entities(LavaSheeperEntity.class);
        context.expect(summoned == 1 && found.size() == 1, "The summon command must create one regular Lava Sheeper");
        var lava = found.get(0);
        var sheeper = context.sheeper(4, 1, 8, false, false);
        context.expect(lava.getType().getCategory() == MobCategory.MONSTER, "Lava Sheeper must be a hostile mob");
        context.near(lava.getBoundingBox().getXsize(), sheeper.getBbWidth(), "Sheeper hitbox width");
        context.near(lava.getBoundingBox().getYsize(), sheeper.getBbHeight(), "Sheeper hitbox height");
        context.near(lava.getEyeHeight(), sheeper.getEyeHeight(), "Sheeper eye height");
        context.near(lava.getMaxHealth(), 20.0D, "Default maximum health");
        // A summoned mob receives vanilla's random spawn bonus on the effective value, so check the configured base.
        context.near(lava.getAttribute(Attributes.FOLLOW_RANGE).getBaseValue(), 24.0D, "Default follow range");
        context.near(LavaSheeperConfig.PROJECTILE_RANGE_BLOCKS.get(), 12.0D, "Default projectile range");
        context.expect(lava.getHealth() == lava.getMaxHealth() && lava.getHealth() > sheeper.getMaxHealth(),
                "Lava Sheeper must spawn at full health with more health than an ordinary Sheeper");
        for (DamageSource source : List.of(DamageSource.IN_FIRE, DamageSource.ON_FIRE, DamageSource.LAVA,
                DamageSource.HOT_FLOOR)) {
            context.expect(!lava.hurt(source, 4.0F), "Lava Sheeper must be immune to " + source.msgId);
        }
        lava.setNoAi(true);
        context.setBlock(8, 1, 8, Blocks.LAVA);
        context.at(8, () -> {
            context.expect(lava.isInLava() && !lava.isOnFire() && lava.getHealth() == lava.getMaxHealth(),
                    "Standing in a lava block must neither ignite nor damage Lava Sheeper");
            context.expect(observer.bossPackets.isEmpty(), "Tracking Lava Sheeper must send no boss bar packets");
            context.pass();
        });
    }

    private static void attributes(GameTestContext context) {
        context.set(LavaSheeperConfig.MOB_MAX_HEALTH, 36.0D);
        context.set(LavaSheeperConfig.MOB_FOLLOW_RANGE, 32.0D);
        context.set(LavaSheeperConfig.MOB_MOVEMENT_SPEED_MULTIPLIER, 1.5D);
        var lava = context.spawn(ModEntities.LAVA_SHEEPER.get(), 8, 1, 8);
        double baseSpeed = context.sheeper(4, 1, 8, false, false).getAttributeValue(Attributes.MOVEMENT_SPEED);
        context.near(lava.getHealth(), 36.0D, "New mobs use the configured maximum health");
        context.near(lava.getAttributeValue(Attributes.FOLLOW_RANGE), 32.0D, "Configured follow range");
        context.near(lava.getAttributeValue(Attributes.MOVEMENT_SPEED), 1.5D * baseSpeed, "Configured movement speed");
        lava.setHealth(24.0F);
        CompoundTag saved = lava.saveWithoutId(new CompoundTag());

        context.set(LavaSheeperConfig.MOB_MAX_HEALTH, 48.0D);
        context.set(LavaSheeperConfig.MOB_FOLLOW_RANGE, 8.0D);
        context.set(LavaSheeperConfig.MOB_MOVEMENT_SPEED_MULTIPLIER, 0.5D);
        var loaded = ModEntities.LAVA_SHEEPER.get().create(context.level);
        loaded.load(saved);
        context.near(loaded.getMaxHealth(), 48.0D, "Loading uses the current maximum health");
        context.near(loaded.getHealth(), 24.0D, "Raising maximum health must preserve saved damage");
        context.near(loaded.getAttributeValue(Attributes.FOLLOW_RANGE), 8.0D, "Loading uses the current follow range");
        context.near(loaded.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.5D * baseSpeed,
                "Loading uses the current movement speed");

        context.set(LavaSheeperConfig.MOB_MAX_HEALTH, 16.0D);
        loaded.load(saved);
        context.near(loaded.getHealth(), 16.0D, "Lowering the maximum caps saved health");
        context.near(lava.getMaxHealth(), 36.0D, "An already loaded mob keeps its settings");
        context.pass();
    }

    private static void playerPursuit(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.set(LavaSheeperConfig.MOB_FOLLOW_RANGE, 8.0D);
        context.set(LavaSheeperConfig.PROJECTILE_RANGE_BLOCKS, 4.0D);
        context.set(LavaSheeperConfig.PROJECTILE_DAMAGE, 0.0D);
        context.set(LavaSheeperConfig.MOB_IGNITE_SECONDS, 0.0D);
        var lava = context.spawn(ModEntities.LAVA_SHEEPER.get(), 4, 1, 8);
        var sheep = context.spawn(EntityType.SHEEP, 5, 1, 10);
        sheep.setNoAi(true);
        TestPlayer creative = context.player(5, 1, 6);
        creative.setGameMode(GameType.CREATIVE);
        TestPlayer spectator = context.player(6, 1, 7);
        spectator.setGameMode(GameType.SPECTATOR);
        TestPlayer survivor = context.player(22, 1, 8);
        context.at(40, () -> {
            context.expect(lava.getTarget() == null,
                    "Ignore other mobs, creative and spectator players, and survivors outside the configured range");
            survivor.standAt(lava.position().add(7.0D, 0.0D, 0.0D));
        });
        context.at(100, () -> {
            context.expect(lava.getTarget() == survivor && lava.distanceTo(survivor) < 5.0D,
                    "Acquire and pursue a visible survivor without being attacked first");
            context.near(survivor.getHealth(), survivor.getMaxHealth(), "Pursuit must not deal melee damage");
            survivor.setGameMode(GameType.CREATIVE);
        });
        context.at(110, () -> {
            context.expect(lava.getTarget() == null, "Drop the target when the player switches to creative");
            context.difficulty(Difficulty.PEACEFUL);
        });
        context.at(120, () -> {
            context.expect(lava.isRemoved(), "A Lava Sheeper must despawn in Peaceful difficulty");
            context.pass();
        });
    }
}
