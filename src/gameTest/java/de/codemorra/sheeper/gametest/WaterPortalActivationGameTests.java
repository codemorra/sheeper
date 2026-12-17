package de.codemorra.sheeper.gametest;

import java.util.List;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.item.ElementalCoreItem;
import de.codemorra.sheeper.registry.ModBlocks;
import de.codemorra.sheeper.registry.ModItems;
import de.codemorra.sheeper.world.arena.PortalActivation;
import de.codemorra.sheeper.world.arena.PortalFrame;
import de.codemorra.sheeper.world.arena.WaterArenaLimits;
import de.codemorra.sheeper.world.arena.WaterArenaSettings;
import de.codemorra.sheeper.world.arena.WaterArenaVariant;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Covers activating portal frames with a Water Core and the water depth carried by arena codes. */
final class WaterPortalActivationGameTests {
    private WaterPortalActivationGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("water_portal_takes_the_depth_from_the_code_then_the_config",
                WaterPortalActivationGameTests::depthPrecedence));
        tests.add(new SheeperGameTests.Scenario("water_void_draw_raises_the_vent_density_to_its_minimum",
                WaterPortalActivationGameTests::voidVentMinimum));
    }

    private static ItemStack core(Item item, String code) {
        ItemStack core = new ItemStack(item);
        if (code != null) {
            ElementalCoreItem.setArenaCode(core, LavaPortalActivationGameTests.code(
                    ((ElementalCoreItem) item).portalType(), code));
        }
        return core;
    }

    /** Activates a frame with a Water Core and returns the captured settings of the reserved arena. */
    private static WaterArenaSettings activate(GameTestContext context, TestPlayer player, PortalFrame frame,
            String code, String description) {
        ItemStack core = core(ModItems.WATER_CORE.get(), code);
        var status = PortalActivation.activate(player, frame.ringBlocks().get(1), Direction.NORTH, core).status();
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
        context.fixedArea(ArenaPortalBlock.Type.WATER, 2500);
        context.set(WaterSheeperConfig.RANDOM_MIN_WATER_DEPTH, 25);
        context.set(WaterSheeperConfig.RANDOM_MAX_WATER_DEPTH, 25);
        // The code's seed must give the reef, whichever layout it would draw among all of them.
        context.set(WaterSheeperConfig.HALL_LAYOUT_ENABLED, false);
        context.set(WaterSheeperConfig.GROTTO_LAYOUT_ENABLED, false);
        context.set(WaterSheeperConfig.RAINBOW_LAYOUT_ENABLED, false);
        context.set(WaterSheeperConfig.VOID_LAYOUT_ENABLED, false);
        TestPlayer player = context.player(9, 1, 10);
        PortalFrame coded = LavaPortalActivationGameTests.frame(context, Direction.Axis.X, 3, 3);
        PortalFrame random = LavaPortalActivationGameTests.frame(context, Direction.Axis.X, 9, 3);
        PortalFrame fixed = LavaPortalActivationGameTests.frame(context, Direction.Axis.X, 15, 3);

        WaterArenaSettings fromCode = activate(context, player, coded, "Reef@2500@reef@22", "A core with a depth code");
        context.expect(fromCode.depth() == 22 && fromCode.variant() == WaterArenaVariant.REEF,
                "The depth of the code must win over the depth range: " + fromCode);
        WaterArenaSettings drawn = activate(context, player, random, "Reef", "A core whose code has no depth");
        context.expect(drawn.depth() == 25, "Without a depth in the code the depth range must apply: " + drawn);
        WaterArenaSettings configured = activate(context, player, fixed, null, "A core without code");
        context.expect(configured.depth() == 25, "Without code the depth range must apply: " + configured);
        context.pass();
    }

    /** A drawn water void raises a lower vent density from the config or from a code without layout to its minimum. */
    private static void voidVentMinimum(GameTestContext context) {
        context.fixedArea(ArenaPortalBlock.Type.WATER, 2500);
        context.set(WaterSheeperConfig.AIR_VENT_DENSITY, 0);
        context.set(WaterSheeperConfig.REEF_LAYOUT_ENABLED, false);
        context.set(WaterSheeperConfig.HALL_LAYOUT_ENABLED, false);
        context.set(WaterSheeperConfig.GROTTO_LAYOUT_ENABLED, false);
        context.set(WaterSheeperConfig.RAINBOW_LAYOUT_ENABLED, false);
        context.set(WaterSheeperConfig.VOID_LAYOUT_ENABLED, true);
        TestPlayer player = context.player(9, 1, 10);
        PortalFrame random = LavaPortalActivationGameTests.frame(context, Direction.Axis.X, 3, 3);
        PortalFrame coded = LavaPortalActivationGameTests.frame(context, Direction.Axis.X, 9, 3);

        WaterArenaSettings configured = activate(context, player, random, null, "A core without code");
        context.expect(configured.variant() == WaterArenaVariant.VOID
                        && configured.ventPercent() == WaterArenaLimits.MIN_VOID_VENT_PERCENT,
                "A drawn void must raise the configured density of 0 to its minimum: " + configured);
        WaterArenaSettings fromCode = activate(context, player, coded, "Tiefe@2500@random@25@0",
                "A core whose code leaves the layout open");
        context.expect(fromCode.variant() == WaterArenaVariant.VOID
                        && fromCode.ventPercent() == WaterArenaLimits.MIN_VOID_VENT_PERCENT,
                "A drawn void must raise the code's density of 0 to its minimum: " + fromCode);
        context.pass();
    }
}
