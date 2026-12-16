package de.codemorra.sheeper.gametest;

import java.util.List;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.item.ElementalCoreItem;
import de.codemorra.sheeper.registry.ModBlocks;
import de.codemorra.sheeper.registry.ModItems;
import de.codemorra.sheeper.world.arena.PortalActivation;
import de.codemorra.sheeper.world.arena.PortalFrame;
import de.codemorra.sheeper.world.arena.WaterArenaSettings;
import de.codemorra.sheeper.world.arena.WaterArenaVariant;
import net.minecraft.core.Direction;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Covers activating portal frames with a Water Core and the water depth carried by arena codes. */
final class WaterPortalActivationGameTests {
    private WaterPortalActivationGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("water_portal_takes_the_depth_from_the_code_then_the_config",
                WaterPortalActivationGameTests::depthPrecedence));
        tests.add(new SheeperGameTests.Scenario("water_depth_codes_only_fit_water_cores",
                WaterPortalActivationGameTests::depthOnlyOnWaterCores));
    }

    private static ItemStack core(Item item, String code) {
        ItemStack core = new ItemStack(item);
        if (code != null) {
            ElementalCoreItem.setArenaCode(core, code);
        }
        return core;
    }

    /** Activates a frame with a Water Core and returns the captured settings of the reserved arena. */
    private static WaterArenaSettings activate(GameTestContext context, TestPlayer player, PortalFrame frame,
            String code, String description) {
        ItemStack core = core(ModItems.WATER_CORE.get(), code);
        var status = PortalActivation.activate(player, frame.ringBlocks().get(1), Direction.NORTH, core);
        context.expect(status == PortalActivation.Status.ACTIVATED, description + " must activate, gave " + status);
        context.expect(frame.openingBlocks().stream().allMatch(pos -> context.level.getBlockState(pos)
                        .is(ModBlocks.ARENA_PORTAL.get()) && context.level.getBlockState(pos)
                        .getValue(ArenaPortalBlock.TYPE) == ArenaPortalBlock.Type.WATER),
                description + " must open a water portal surface");
        var reservation = LavaPortalActivationGameTests.slots(context).reservationForPortal(frame.anchor()).orElse(null);
        context.expect(reservation != null && reservation.settings() instanceof WaterArenaSettings
                && reservation.targetArea() == 2500,
                description + " must reserve a water arena of the configured area: " + reservation);
        return (WaterArenaSettings) reservation.settings();
    }

    private static void depthPrecedence(GameTestContext context) {
        context.set(WaterSheeperConfig.TARGET_AREA, 2500);
        context.set(WaterSheeperConfig.WATER_DEPTH, 30);
        context.set(WaterSheeperConfig.RANDOM_WATER_DEPTH_ENABLED, true);
        context.set(WaterSheeperConfig.RANDOM_MIN_WATER_DEPTH, 25);
        context.set(WaterSheeperConfig.RANDOM_MAX_WATER_DEPTH, 25);
        // The code's seed must give the reef, whichever layout it would draw among all of them.
        context.set(WaterSheeperConfig.HALL_LAYOUT_ENABLED, false);
        context.set(WaterSheeperConfig.GROTTO_LAYOUT_ENABLED, false);
        context.set(WaterSheeperConfig.RAINBOW_LAYOUT_ENABLED, false);
        TestPlayer player = context.player(9, 1, 10);
        PortalFrame coded = LavaPortalActivationGameTests.frame(context, Direction.Axis.X, 3, 3);
        PortalFrame random = LavaPortalActivationGameTests.frame(context, Direction.Axis.X, 9, 3);
        PortalFrame fixed = LavaPortalActivationGameTests.frame(context, Direction.Axis.X, 15, 3);

        WaterArenaSettings fromCode = activate(context, player, coded, "Reef@2500@22", "A core with a depth code");
        context.expect(fromCode.depth() == 22 && fromCode.variant() == WaterArenaVariant.REEF,
                "The depth of the code must win over the random mode: " + fromCode);
        WaterArenaSettings drawn = activate(context, player, random, "Reef", "A core whose code has no depth");
        context.expect(drawn.depth() == 25, "Without a depth in the code the random mode must win: " + drawn);
        context.set(WaterSheeperConfig.RANDOM_WATER_DEPTH_ENABLED, false);
        WaterArenaSettings configured = activate(context, player, fixed, null, "A core without code");
        context.expect(configured.depth() == 30, "Without code and random mode the fixed depth applies: " + configured);
        context.pass();
    }

    private static void depthOnlyOnWaterCores(GameTestContext context) {
        TestPlayer player = context.player(8, 1, 8);
        var menu = new AnvilMenu(1, player.getInventory(), ContainerLevelAccess.create(context.level, context.pos(8, 1, 8)));
        // The event clears a stale result through the menu the player has open.
        player.containerMenu = menu;

        menu.getSlot(0).set(new ItemStack(ModItems.WATER_CORE.get()));
        menu.setItemName(" Reef @ 2500 @ 24 ");
        context.expect(ElementalCoreItem.arenaCode(menu.getSlot(2).getItem()).orElse("").equals("Reef@2500@24"),
                "A Water Core must store a code with a depth in its canonical form: "
                        + menu.getSlot(2).getItem().getTag());
        for (Item other : List.of(ModItems.LAVA_CORE.get(), ModItems.LIGHTNING_CORE.get())) {
            menu.getSlot(0).set(new ItemStack(other));
            menu.setItemName("Reef");
            menu.setItemName("Reef@2500@24");
            context.expect(menu.getSlot(2).getItem().isEmpty(),
                    "A " + other + " must refuse a code with a depth and leave no result");
        }

        // A core that carries a depth code by other means, e.g. a command, must not open a portal either.
        PortalFrame frame = LavaPortalActivationGameTests.frame(context, Direction.Axis.X, 3, 3);
        ItemStack lavaCore = core(ModItems.LAVA_CORE.get(), "7@2500@24");
        var status = PortalActivation.activate(player, frame.ringBlocks().get(1), Direction.NORTH, lavaCore);
        context.expect(status == PortalActivation.Status.INVALID_CODE && lavaCore.getCount() == 1,
                "A Lava Core with a depth code must be refused as invalid and kept, gave " + status);
        context.expect(frame.openingBlocks().stream().noneMatch(pos -> context.level.getBlockState(pos)
                        .is(ModBlocks.ARENA_PORTAL.get()))
                && LavaPortalActivationGameTests.slots(context).reservationForPortal(frame.anchor()).isEmpty(),
                "A refused depth code must neither place a portal nor reserve an arena");
        context.pass();
    }
}
