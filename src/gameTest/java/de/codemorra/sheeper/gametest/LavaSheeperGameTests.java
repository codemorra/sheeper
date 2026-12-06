package de.codemorra.sheeper.gametest;

import java.util.List;

import de.codemorra.sheeper.config.ArenaConfig;
import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.entity.LavaSheeperEntity;
import de.codemorra.sheeper.item.ElementalCoreItem;
import de.codemorra.sheeper.registry.ModEntities;
import de.codemorra.sheeper.registry.ModItems;
import de.codemorra.sheeper.world.arena.ArenaCode;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldGenSettings;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeSpawnEggItem;

/** Covers the regular lava mob through the command, save and AI entry points. */
final class LavaSheeperGameTests {
    /** Ticks in which the pursuit test's sheeper must ignore everything it may not target. */
    private static final int IGNORED_TICKS = 40;
    /**
     * Distance from the sheeper at which the survivor appears: inside the 8 block follow range
     * with a 2 block reserve, but beyond the 5 block distance the pursuit must reach.
     */
    private static final double PURSUIT_START_DISTANCE = 6.0D;
    /** Last tick by which the sheeper must have acquired the survivor in range. */
    private static final int PURSUIT_ACQUISITION_DEADLINE = 80;
    /** Time the sheeper may take to close in on an acquired survivor two blocks beyond the goal distance. */
    private static final int PURSUIT_APPROACH_TICKS = 60;
    /** Time the sheeper spends close to the survivor before melee damage is ruled out. */
    private static final int CLOSE_RANGE_TICKS = 20;
    /** Time the sheeper may take to drop a target or despawn after the rules changed. */
    private static final int TARGET_RELEASE_TICKS = 10;

    private LavaSheeperGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("lava_sheeper_summon_and_immunity", LavaSheeperGameTests::summonAndImmunity));
        tests.add(new SheeperGameTests.Scenario("lava_sheeper_creative_spawn_egg", LavaSheeperGameTests::spawnEgg));
        tests.add(new SheeperGameTests.Scenario("lava_sheeper_configured_attributes", LavaSheeperGameTests::attributes));
        tests.add(new SheeperGameTests.Scenario("lava_sheeper_player_pursuit", LavaSheeperGameTests::playerPursuit));
        tests.add(new SheeperGameTests.Scenario("lava_core_drops_only_on_player_kill", LavaSheeperGameTests::coreDrop));
        tests.add(new SheeperGameTests.Scenario("lava_core_anvil_stores_arena_code", LavaSheeperGameTests::coreAnvil));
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
        // Configured attributes are covered by lava_sheeper_configured_attributes; defaults are balancing.
        context.near(lava.getHealth(), lava.getMaxHealth(), "Lava Sheeper must spawn at full health");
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

    private static void coreDrop(GameTestContext context) {
        context.set(LavaSheeperConfig.CORE_CHANCE_PERCENT, 100.0D);
        context.set(LavaSheeperConfig.CORE_LOOTING_BONUS_PERCENT, 0.0D);
        var core = ModItems.LAVA_CORE.get();
        TestPlayer player = context.player(12, 1, 8);
        var killedByPlayer = context.spawn(ModEntities.LAVA_SHEEPER.get(), 4, 1, 8);
        killedByPlayer.setNoAi(true);
        killedByPlayer.hurt(DamageSource.playerAttack(player), killedByPlayer.getMaxHealth() + 1.0F);
        context.expect(killedByPlayer.isDeadOrDying() && context.count(core) == 1,
                "A player kill with 100 percent chance must drop exactly one core, found " + context.count(core));
        var killedByEnvironment = context.spawn(ModEntities.LAVA_SHEEPER.get(), 8, 1, 8);
        killedByEnvironment.setNoAi(true);
        killedByEnvironment.hurt(DamageSource.OUT_OF_WORLD, killedByEnvironment.getMaxHealth() + 1.0F);
        context.expect(killedByEnvironment.isDeadOrDying() && context.count(core) == 1,
                "A kill without a player must not drop a core, found " + context.count(core));
        context.set(LavaSheeperConfig.CORE_CHANCE_PERCENT, 0.0D);
        var unlucky = context.spawn(ModEntities.LAVA_SHEEPER.get(), 6, 1, 4);
        unlucky.setNoAi(true);
        unlucky.hurt(DamageSource.playerAttack(player), unlucky.getMaxHealth() + 1.0F);
        context.expect(unlucky.isDeadOrDying() && context.count(core) == 1,
                "A player kill with 0 percent chance must not drop a core, found " + context.count(core));
        context.pass();
    }

    private static void coreAnvil(GameTestContext context) {
        TestPlayer player = context.player(8, 1, 8);
        var menu = new AnvilMenu(1, player.getInventory(), ContainerLevelAccess.create(context.level, context.pos(8, 1, 8)));
        // The event clears a stale result through the menu the player has open.
        player.containerMenu = menu;
        var coreItem = ModItems.LAVA_CORE.get();
        ItemStack named = new ItemStack(coreItem, 3);
        named.setHoverName(Component.literal("Heart of Ash"));

        menu.getSlot(0).set(named.copy());
        menu.setItemName("Max");
        ItemStack stored = menu.getSlot(2).getItem();
        context.expect(stored.is(coreItem) && stored.getCount() == 3
                && ElementalCoreItem.arenaCode(stored).orElse("").equals("Max")
                && stored.getHoverName().getString().equals("Heart of Ash") && menu.getCost() == 1,
                "A text must be stored as code on the whole stack, keep the name and cost one level: " + stored
                        + " " + stored.getTag() + " cost " + menu.getCost());
        context.expect(ElementalCoreItem.arenaCode(named).isEmpty(), "The input stack must stay untouched");

        menu.setItemName(" 42 @ 5000 ");
        context.expect(ElementalCoreItem.arenaCode(menu.getSlot(2).getItem()).orElse("").equals("42@5000"),
                "A seed with area must be stored in its canonical form: " + menu.getSlot(2).getItem().getTag());
        menu.setItemName("Vulkan@12000");
        context.expect(ElementalCoreItem.arenaCode(menu.getSlot(2).getItem()).orElse("").equals("Vulkan@12000"),
                "A text seed with an area must be stored: " + menu.getSlot(2).getItem().getTag());
        for (String text : List.of("Max", "-7", "9223372036854775808", "Lava Fields", "Vulkan")) {
            context.expect(ArenaCode.parse(text).code().seed() == WorldGenSettings.parseSeed(text).getAsLong(),
                    "The seed of '" + text + "' must match vanilla");
        }

        for (String invalid : List.of("5@100", "2wd7q@348", "Max@Home", "a@b@5000", "@12000", "Vulkan@")) {
            menu.setItemName("Max");
            menu.setItemName(invalid);
            context.expect(menu.getSlot(2).getItem().isEmpty(),
                    "An invalid code must leave no result, not even the previous one: " + invalid);
        }

        ItemStack coded = named.copy();
        ElementalCoreItem.setArenaCode(coded, "Max");
        menu.getSlot(0).set(coded);
        menu.setItemName("");
        ItemStack cleared = menu.getSlot(2).getItem();
        context.expect(cleared.getCount() == 3 && ElementalCoreItem.arenaCode(cleared).isEmpty()
                && ItemStack.isSameItemSameTags(cleared, named),
                "An empty field must remove the code and make the stack equal to an uncoded one: " + cleared.getTag());
        menu.setItemName("Max");
        context.expect(menu.getSlot(2).getItem().isEmpty(), "Storing the code a core already has must give no result");

        menu.getSlot(0).set(named.copy());
        menu.setItemName("");
        context.expect(menu.getSlot(2).getItem().isEmpty(), "An empty field on a core without code must give no result");

        context.set(ArenaConfig.CODE_AREA_ENABLED, false);
        menu.getSlot(0).set(named.copy());
        menu.setItemName("Vulkan@12000");
        context.expect(menu.getSlot(2).getItem().isEmpty(), "A code with an area must be refused while the switch is off");
        menu.setItemName("Vulkan");
        context.expect(ElementalCoreItem.arenaCode(menu.getSlot(2).getItem()).orElse("").equals("Vulkan"),
                "A code without an area must still work while the switch is off");

        menu.getSlot(0).set(new ItemStack(Items.STICK));
        menu.setItemName("Max");
        context.expect(menu.getSlot(2).getItem().getHoverName().getString().equals("Max"),
                "Other items must keep the vanilla rename");
        context.pass();
    }

    private static void playerPursuit(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.set(LavaSheeperConfig.MOB_FOLLOW_RANGE, 8.0D);
        context.set(LavaSheeperConfig.PROJECTILE_RANGE_BLOCKS, 4.0D);
        context.set(LavaSheeperConfig.PROJECTILE_DAMAGE, 0.0D);
        context.set(LavaSheeperConfig.MOB_IGNITE_SECONDS, 0.0D);
        Vec3 start = context.point(8, 1, 8);
        var lava = context.spawn(ModEntities.LAVA_SHEEPER.get(), 8, 1, 8);
        // Target acquisition and idle strolling are random. The seed makes the run repeatable;
        // the staged checks below stay correct for any acquisition time before the deadline.
        lava.getRandom().setSeed(55831);
        // The decoys stand west of the sheeper, so the lane to the survivor in the east stays free.
        var sheep = context.spawn(EntityType.SHEEP, 6, 1, 10);
        sheep.setNoAi(true);
        TestPlayer creative = context.player(6, 1, 6);
        creative.setGameMode(GameType.CREATIVE);
        TestPlayer spectator = context.player(7, 1, 7);
        spectator.setGameMode(GameType.SPECTATOR);
        TestPlayer survivor = context.player(22, 1, 8);
        for (int tick = 1; tick <= IGNORED_TICKS; tick++) {
            context.at(tick, () -> context.expect(lava.getTarget() == null,
                    "Ignore other mobs, creative and spectator players, and survivors outside the configured range: "
                            + lava.getTarget()));
        }
        context.at(IGNORED_TICKS, () -> {
            // Idle strolling may have moved the sheeper next to a decoy. Restart from the free lane.
            lava.getNavigation().stop();
            lava.moveTo(start.x, start.y, start.z);
            standInRange(lava, survivor);
        });
        // Stage 1: the survivor is acquired. Until then it keeps its distance to the sheeper,
        // so idle strolling cannot take the sheeper out of its detection range.
        for (int tick = IGNORED_TICKS + 1; tick < PURSUIT_ACQUISITION_DEADLINE; tick++) {
            context.at(tick, () -> {
                if (lava.getTarget() != survivor) {
                    standInRange(lava, survivor);
                }
            });
        }
        context.awaitCondition(IGNORED_TICKS + 1, PURSUIT_ACQUISITION_DEADLINE,
                "the sheeper to acquire a visible survivor inside the configured range",
                () -> lava.getTarget() == survivor, () -> "target " + lava.getTarget(), () -> approach(context, lava, survivor));
    }

    /** Stage 2: the sheeper closes in on the acquired survivor, then drops it and despawns when required. */
    private static void approach(GameTestContext context, LavaSheeperEntity lava, TestPlayer survivor) {
        context.awaitCondition(context.tick(), context.tick() + PURSUIT_APPROACH_TICKS,
                "the sheeper to close in on the acquired survivor",
                () -> lava.getTarget() == survivor && lava.distanceTo(survivor) < 5.0D,
                () -> "target " + lava.getTarget() + ", distance " + lava.distanceTo(survivor),
                () -> context.at(context.tick() + CLOSE_RANGE_TICKS, () -> {
                    context.expect(lava.getTarget() == survivor, "Keep the survivor as the target at close range");
                    context.near(survivor.getHealth(), survivor.getMaxHealth(), "Pursuit must not deal melee damage");
                    survivor.setGameMode(GameType.CREATIVE);
                    context.awaitCondition(context.tick() + 1, context.tick() + TARGET_RELEASE_TICKS,
                            "the sheeper to drop a target that switched to creative", () -> lava.getTarget() == null,
                            () -> "target " + lava.getTarget(), () -> {
                                context.difficulty(Difficulty.PEACEFUL);
                                context.awaitCondition(context.tick() + 1, context.tick() + TARGET_RELEASE_TICKS,
                                        "the Lava Sheeper to despawn in Peaceful difficulty", lava::isRemoved,
                                        context::pass);
                            });
                }));
    }

    /** Places the survivor {@link #PURSUIT_START_DISTANCE} blocks east of the sheeper. */
    private static void standInRange(LavaSheeperEntity lava, TestPlayer survivor) {
        survivor.standAt(lava.position().add(PURSUIT_START_DISTANCE, 0.0D, 0.0D));
    }
}
