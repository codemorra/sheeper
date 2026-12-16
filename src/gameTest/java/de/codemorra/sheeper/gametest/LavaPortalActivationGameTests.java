package de.codemorra.sheeper.gametest;

import java.util.List;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.config.ArenaConfig;
import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.config.LightningSheeperConfig;
import de.codemorra.sheeper.item.ElementalCoreItem;
import de.codemorra.sheeper.registry.ModBlocks;
import de.codemorra.sheeper.registry.ModItems;
import de.codemorra.sheeper.world.arena.ArenaLayoutDraw;
import de.codemorra.sheeper.world.arena.ArenaSlots;
import de.codemorra.sheeper.world.arena.LavaArenaSettings;
import de.codemorra.sheeper.world.arena.LavaArenaVariant;
import de.codemorra.sheeper.world.arena.PortalActivation;
import de.codemorra.sheeper.world.arena.PortalFrame;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Covers activating Overworld portal frames with a Lava Core. */
final class LavaPortalActivationGameTests {
    private LavaPortalActivationGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("lava_portal_activates_in_both_axes",
                LavaPortalActivationGameTests::activatesInBothAxes));
        tests.add(new SheeperGameTests.Scenario("lava_portal_rejects_invalid_frames",
                LavaPortalActivationGameTests::rejectsInvalidFrames));
        tests.add(new SheeperGameTests.Scenario("lava_portal_rejects_code_area_when_disabled",
                LavaPortalActivationGameTests::rejectsCodeAreaWhenDisabled));
        tests.add(new SheeperGameTests.Scenario("portal_activation_follows_the_core_element",
                LavaPortalActivationGameTests::followsCoreElement));
        tests.add(new SheeperGameTests.Scenario("portal_activation_draws_with_the_special_share",
                LavaPortalActivationGameTests::drawsWithTheSpecialShare));
    }

    /** Right-clicks through the real interaction path. */
    static void use(TestPlayer player, ItemStack core, BlockPos clicked, Direction face) {
        player.setItemInHand(InteractionHand.MAIN_HAND, core);
        var hit = new BlockHitResult(Vec3.atCenterOf(clicked), face, clicked, false);
        player.gameMode.useItemOn(player, player.getLevel(), core, InteractionHand.MAIN_HAND, hit);
    }

    /** Builds a ring of Sheeper wool in mixed colors. */
    static PortalFrame frame(GameTestContext context, Direction.Axis axis, int x, int z) {
        // Looked up here because the registries do not exist yet when the catalog is listed.
        List<Block> wool = List.of(ModBlocks.RED_SHEEPER_WOOL.get(), ModBlocks.ORANGE_SHEEPER_WOOL.get(),
                ModBlocks.BLACK_SHEEPER_WOOL.get(), ModBlocks.LIME_SHEEPER_WOOL.get(), ModBlocks.GRAY_SHEEPER_WOOL.get());
        PortalFrame frame = new PortalFrame(axis, context.pos(x, 1, z));
        List<BlockPos> ring = frame.ringBlocks();
        for (int index = 0; index < ring.size(); index++) {
            context.level.setBlockAndUpdate(ring.get(index), wool.get(index % wool.size()).defaultBlockState());
        }
        return frame;
    }

    static ItemStack core(int count, String code) {
        ItemStack core = new ItemStack(ModItems.LAVA_CORE.get(), count);
        if (code != null) {
            ElementalCoreItem.setArenaCode(core, code);
        }
        return core;
    }

    static ArenaSlots slots(GameTestContext context) {
        return ArenaSlots.get(context.level.getServer().getLevel(SheeperArenas.DIMENSION));
    }

    private static boolean isActive(GameTestContext context, PortalFrame frame, Direction.Axis axis) {
        return frame.openingBlocks().stream().allMatch(pos -> context.level.getBlockState(pos).is(ModBlocks.ARENA_PORTAL.get())
                && context.level.getBlockState(pos).getValue(ArenaPortalBlock.AXIS) == axis);
    }

    private static boolean isEmpty(GameTestContext context, PortalFrame frame) {
        return frame.openingBlocks().stream().allMatch(pos -> context.level.getBlockState(pos).isAir());
    }

    private static void activatesInBothAxes(GameTestContext context) {
        context.set(LavaSheeperConfig.LAVA_TARGET_AREA, 2500);
        // Two frames share a column, so the clicked side must decide which one the click means.
        PortalFrame left = frame(context, Direction.Axis.X, 3, 3);
        PortalFrame right = frame(context, Direction.Axis.X, 6, 3);
        PortalFrame crossing = frame(context, Direction.Axis.Z, 14, 3);
        TestPlayer survivor = context.player(10, 1, 10);
        ItemStack survivorCore = core(2, "42@3000");

        use(survivor, survivorCore, context.pos(6, 2, 3), Direction.EAST);
        context.expect(isActive(context, right, Direction.Axis.X) && isEmpty(context, left),
                "A click on the shared column from the east must activate the eastern frame only");
        context.expect(survivorCore.getCount() == 1, "A survival activation must consume one core, found "
                + survivorCore.getCount());
        var reservation = slots(context).reservationForPortal(right.anchor()).orElse(null);
        context.expect(reservation != null && reservation.seed() == 42L && reservation.targetArea() == 3000,
                "The arena must be reserved with the seed and area of the code: " + reservation);

        context.expect(PortalActivation.activate(survivor, context.pos(3, 2, 3), Direction.NORTH, survivorCore)
                == PortalActivation.Status.FRAME_IN_USE && survivorCore.getCount() == 1 && isEmpty(context, left)
                && slots(context).reservationForPortal(left.anchor()).isEmpty(),
                "A frame sharing a block with an active portal must be refused without a reservation");

        TestPlayer creative = context.player(12, 1, 10);
        creative.setGameMode(GameType.CREATIVE);
        ItemStack creativeCore = core(1, null);
        use(creative, creativeCore, context.pos(14, 3, 6), Direction.EAST);
        context.expect(isActive(context, crossing, Direction.Axis.Z), "A frame along Z must activate with a Z surface");
        context.expect(creativeCore.getCount() == 1, "Creative activation must not consume the core");
        var configured = slots(context).reservationForPortal(crossing.anchor()).orElse(null);
        context.expect(configured != null && configured.targetArea() == 2500,
                "A core without code must use the configured area: " + configured);
        context.pass();
    }

    private static void followsCoreElement(GameTestContext context) {
        context.set(LavaSheeperConfig.LAVA_TARGET_AREA, 2500);
        PortalFrame lava = frame(context, Direction.Axis.X, 3, 3);
        PortalFrame lightning = frame(context, Direction.Axis.X, 9, 3);
        TestPlayer player = context.player(6, 1, 10);

        use(player, core(1, null), context.pos(3, 2, 3), Direction.NORTH);
        context.expect(lava.openingBlocks().stream().allMatch(pos -> context.level.getBlockState(pos)
                        .is(ModBlocks.ARENA_PORTAL.get())
                        && context.level.getBlockState(pos).getValue(ArenaPortalBlock.TYPE) == ArenaPortalBlock.Type.LAVA),
                "A Lava Core must open a lava portal surface");
        var reservation = slots(context).reservationForPortal(lava.anchor()).orElse(null);
        context.expect(reservation != null && reservation.element().equals(ArenaPortalBlock.Type.LAVA.element()),
                "A Lava Core must reserve a lava arena: " + reservation);

        context.set(LightningSheeperConfig.TARGET_AREA, 2500);
        use(player, new ItemStack(ModItems.LIGHTNING_CORE.get()), context.pos(9, 2, 3), Direction.NORTH);
        context.expect(lightning.openingBlocks().stream().allMatch(pos -> context.level.getBlockState(pos)
                        .is(ModBlocks.ARENA_PORTAL.get()) && context.level.getBlockState(pos)
                        .getValue(ArenaPortalBlock.TYPE) == ArenaPortalBlock.Type.LIGHTNING),
                "A Lightning Core must open a lightning portal surface");
        var stormy = slots(context).reservationForPortal(lightning.anchor()).orElse(null);
        context.expect(stormy != null && stormy.element().equals(ArenaPortalBlock.Type.LIGHTNING.element())
                && stormy.targetArea() == 2500,
                "A Lightning Core must reserve a lightning arena with the lightning area: " + stormy);
        context.pass();
    }

    private static void rejectsInvalidFrames(GameTestContext context) {
        TestPlayer player = context.player(12, 1, 18);
        ItemStack core = core(1, null);
        ArenaSlots slots = slots(context);

        PortalFrame missingCorner = frame(context, Direction.Axis.X, 2, 2);
        context.level.setBlockAndUpdate(missingCorner.origin(), Blocks.AIR.defaultBlockState());
        PortalFrame plainWool = frame(context, Direction.Axis.X, 8, 2);
        context.level.setBlockAndUpdate(plainWool.ringBlocks().get(5), Blocks.WHITE_WOOL.defaultBlockState());
        PortalFrame blocked = frame(context, Direction.Axis.X, 14, 2);
        context.level.setBlockAndUpdate(blocked.openingBlocks().get(2), Blocks.STONE.defaultBlockState());
        PortalFrame badCode = frame(context, Direction.Axis.Z, 20, 2);
        PortalFrame leftOfPair = frame(context, Direction.Axis.X, 2, 10);
        PortalFrame rightOfPair = frame(context, Direction.Axis.X, 5, 10);

        expectRefused(context, player, core, missingCorner, missingCorner.ringBlocks().get(1), Direction.NORTH,
                PortalActivation.Status.INVALID_FRAME, "a frame with a missing corner");
        expectRefused(context, player, core, plainWool, plainWool.ringBlocks().get(1), Direction.NORTH,
                PortalActivation.Status.INVALID_FRAME, "a frame with a plain wool block");
        expectRefused(context, player, core, blocked, blocked.ringBlocks().get(1), Direction.NORTH,
                PortalActivation.Status.BLOCKED_OPENING, "a frame with a blocked opening");
        ItemStack invalidCode = core(1, "5@100");
        expectRefused(context, player, invalidCode, badCode, badCode.ringBlocks().get(1), Direction.EAST,
                PortalActivation.Status.INVALID_CODE, "a core with an invalid code");
        // The shared column belongs to two valid frames; only a side facing one opening decides.
        BlockPos shared = context.pos(5, 2, 10);
        expectRefused(context, player, core, leftOfPair, shared, Direction.NORTH,
                PortalActivation.Status.AMBIGUOUS_FRAME, "a click on the back of two frames");
        context.expect(isEmpty(context, rightOfPair) && slots.reservationForPortal(rightOfPair.anchor()).isEmpty(),
                "An ambiguous click must not touch the second frame either");

        var nether = context.level.getServer().getLevel(Level.NETHER);
        TestPlayer inNether = context.player(nether, Vec3.atBottomCenterOf(new BlockPos(0, 80, 0)));
        context.expect(PortalActivation.activate(inNether, BlockPos.ZERO, Direction.NORTH, core)
                == PortalActivation.Status.NOT_OVERWORLD && core.getCount() == 1,
                "A core must not activate a portal outside the Overworld");
        context.pass();
    }

    private static void expectRefused(GameTestContext context, TestPlayer player, ItemStack core, PortalFrame frame,
            BlockPos clicked, Direction face, PortalActivation.Status expected, String description) {
        var status = PortalActivation.activate(player, clicked, face, core);
        context.expect(status == expected, "Using a core on " + description + " must give " + expected + ", gave " + status);
        context.expect(core.getCount() == 1, "Using a core on " + description + " must keep the core");
        context.expect(frame.openingBlocks().stream().noneMatch(pos -> context.level.getBlockState(pos)
                .is(ModBlocks.ARENA_PORTAL.get())) && slots(context).reservationForPortal(frame.anchor()).isEmpty(),
                "Using a core on " + description + " must neither place a portal nor reserve an arena");
    }

    private static void rejectsCodeAreaWhenDisabled(GameTestContext context) {
        context.set(LavaSheeperConfig.LAVA_TARGET_AREA, 2500);
        context.set(ArenaConfig.CODE_AREA_ENABLED, false);
        PortalFrame withArea = frame(context, Direction.Axis.X, 3, 3);
        PortalFrame withoutArea = frame(context, Direction.Axis.X, 12, 3);
        TestPlayer player = context.player(10, 1, 10);
        ItemStack areaCore = core(1, "Vulkan@12000");
        expectRefused(context, player, areaCore, withArea, withArea.ringBlocks().get(1), Direction.NORTH,
                PortalActivation.Status.AREA_CODE_DISABLED, "a core whose code sets the area");

        ItemStack plainCode = core(1, "Vulkan");
        context.expect(PortalActivation.activate(player, withoutArea.ringBlocks().get(1), Direction.NORTH, plainCode)
                == PortalActivation.Status.ACTIVATED && plainCode.isEmpty(),
                "A code without an area must keep working while the switch is off");
        var reservation = slots(context).reservationForPortal(withoutArea.anchor()).orElse(null);
        context.expect(reservation != null && reservation.seed() == "Vulkan".hashCode() && reservation.targetArea() == 2500,
                "The text seed must be reserved with the configured area: " + reservation);
        context.pass();
    }

    /**
     * The special share and its switch reach the draw at activation: all specials at 100 %, none at 0 %, and with the
     * switch off a seed that the ungrouped draw gives to the special layout gets it even at 0 %.
     */
    private static void drawsWithTheSpecialShare(GameTestContext context) {
        context.set(LavaSheeperConfig.LAVA_TARGET_AREA, 2500);
        context.set(LavaSheeperConfig.VOID_LAYOUT_ENABLED, true);
        List<LavaArenaVariant> enabled = List.of(LavaArenaVariant.MOUNTAINS, LavaArenaVariant.VOID);
        long seed = 0;
        while (LavaArenaVariant.forSeed(seed, enabled, ArenaLayoutDraw.WITHOUT_GROUPS) != LavaArenaVariant.VOID) {
            seed++;
        }
        TestPlayer player = context.player(10, 1, 10);

        context.set(ArenaConfig.SPECIAL_LAYOUT_PERCENT, 100);
        expectLayout(context, player, frame(context, Direction.Axis.X, 3, 3), seed, LavaArenaVariant.VOID,
                "at a special share of 100 %");
        context.set(ArenaConfig.SPECIAL_LAYOUT_PERCENT, 0);
        expectLayout(context, player, frame(context, Direction.Axis.X, 9, 3), seed, LavaArenaVariant.MOUNTAINS,
                "at a special share of 0 %");
        context.set(ArenaConfig.SPECIAL_SHARE_ENABLED, false);
        expectLayout(context, player, frame(context, Direction.Axis.X, 15, 3), seed, LavaArenaVariant.VOID,
                "with the special share switched off");
        context.pass();
    }

    private static void expectLayout(GameTestContext context, TestPlayer player, PortalFrame frame, long seed,
            LavaArenaVariant expected, String description) {
        use(player, core(1, Long.toString(seed)), frame.ringBlocks().get(1), Direction.NORTH);
        var reservation = slots(context).reservationForPortal(frame.anchor()).orElse(null);
        context.expect(reservation != null && reservation.seed() == seed
                && reservation.settings() instanceof LavaArenaSettings lava && lava.variant() == expected,
                "Seed " + seed + " must draw " + expected + " " + description + ": " + reservation);
    }
}
