package de.codemorra.sheeper.gametest;

import java.util.List;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.config.ArenaConfig;
import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.config.LightningSheeperConfig;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.item.ElementalCoreItem;
import de.codemorra.sheeper.registry.ModBlocks;
import de.codemorra.sheeper.registry.ModItems;
import de.codemorra.sheeper.world.arena.ArenaCode;
import de.codemorra.sheeper.world.arena.ArenaCodes;
import de.codemorra.sheeper.world.arena.ArenaLayoutDraw;
import de.codemorra.sheeper.world.arena.ArenaSettings;
import de.codemorra.sheeper.world.arena.ArenaSlots;
import de.codemorra.sheeper.world.arena.LavaArenaSettings;
import de.codemorra.sheeper.world.arena.LavaArenaLimits;
import de.codemorra.sheeper.world.arena.LavaArenaVariant;
import de.codemorra.sheeper.world.arena.LavaTerrain;
import de.codemorra.sheeper.world.arena.LightningArenaSettings;
import de.codemorra.sheeper.world.arena.LightningArenaVariant;
import de.codemorra.sheeper.world.arena.PortalActivation;
import de.codemorra.sheeper.world.arena.PortalFrame;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import de.codemorra.sheeper.world.arena.WaterArenaSettings;
import de.codemorra.sheeper.world.arena.WaterArenaVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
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
        tests.add(new SheeperGameTests.Scenario("portal_activation_follows_the_core_element",
                LavaPortalActivationGameTests::followsCoreElement));
        tests.add(new SheeperGameTests.Scenario("portal_activation_draws_with_the_special_share",
                LavaPortalActivationGameTests::drawsWithTheSpecialShare));
        tests.add(new SheeperGameTests.Scenario("portal_activation_reserves_the_core_values",
                LavaPortalActivationGameTests::reservesTheCoreValues));
        tests.add(new SheeperGameTests.Scenario("portal_activation_refuses_cores_the_server_does_not_allow",
                LavaPortalActivationGameTests::refusesCoresTheServerDoesNotAllow));
        tests.add(new SheeperGameTests.Scenario("portal_activation_refuses_cores_with_disabled_extras",
                LavaPortalActivationGameTests::refusesCoresWithDisabledExtras));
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
            ElementalCoreItem.setArenaCode(core, code(ArenaPortalBlock.Type.LAVA, code));
        }
        return core;
    }

    /** Returns a single core of any element carrying a code. */
    static ItemStack core(Item item, String code) {
        ItemStack core = new ItemStack(item);
        ElementalCoreItem.setArenaCode(core, code(((ElementalCoreItem) item).portalType(), code));
        return core;
    }

    /** Reads a valid code text of an element, filling the positions it leaves out with the config's defaults. */
    static ArenaCode code(ArenaPortalBlock.Type element, String text) {
        ArenaCode.Result result = ArenaCode.parse(text, ArenaCodes.defaults(element, "0"),
                ArenaCodes.layoutTokens(element));
        if (!result.isValid()) {
            throw new IllegalArgumentException("Invalid test code " + text + ": " + result.problem());
        }
        return result.code();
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
        context.fixedArea(ArenaPortalBlock.Type.LAVA, 2500);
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

        context.expect(PortalActivation.activate(survivor, context.pos(3, 2, 3), Direction.NORTH, survivorCore).status()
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
        context.fixedArea(ArenaPortalBlock.Type.LAVA, 2500);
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

        context.fixedArea(ArenaPortalBlock.Type.LIGHTNING, 2500);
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
        // Stored values beyond the bounds, as a command could write them.
        ItemStack invalidCode = core(1, "5");
        invalidCode.getTag().getCompound("ArenaCode").putInt("Area", 100);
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
        context.expect(PortalActivation.activate(inNether, BlockPos.ZERO, Direction.NORTH, core).status()
                == PortalActivation.Status.NOT_OVERWORLD && core.getCount() == 1,
                "A core must not activate a portal outside the Overworld");
        context.pass();
    }

    private static void expectRefused(GameTestContext context, TestPlayer player, ItemStack core, PortalFrame frame,
            BlockPos clicked, Direction face, PortalActivation.Status expected, String description) {
        var status = PortalActivation.activate(player, clicked, face, core).status();
        context.expect(status == expected, "Using a core on " + description + " must give " + expected + ", gave " + status);
        context.expect(core.getCount() == 1, "Using a core on " + description + " must keep the core");
        context.expect(frame.openingBlocks().stream().noneMatch(pos -> context.level.getBlockState(pos)
                .is(ModBlocks.ARENA_PORTAL.get())) && slots(context).reservationForPortal(frame.anchor()).isEmpty(),
                "Using a core on " + description + " must neither place a portal nor reserve an arena");
    }

    /**
     * The special share and its switch reach the draw of a core that leaves the layout open: all specials at 100 %,
     * none at 0 %, and with the switch off a value that the ungrouped draw gives to the special layout gets it even
     * at 0 %. Activation takes the value apart from the seed, so the draw is checked with a chosen value.
     */
    private static void drawsWithTheSpecialShare(GameTestContext context) {
        context.set(LavaSheeperConfig.VOID_LAYOUT_ENABLED, true);
        List<LavaArenaVariant> enabled = List.of(LavaArenaVariant.MOUNTAINS, LavaArenaVariant.VOID);
        long draw = 0;
        while (LavaArenaVariant.forSeed(draw, enabled, ArenaLayoutDraw.WITHOUT_GROUPS) != LavaArenaVariant.VOID) {
            draw++;
        }
        ArenaCode open = code(ArenaPortalBlock.Type.LAVA, "Vulkan");

        context.set(ArenaConfig.SPECIAL_LAYOUT_PERCENT, 100);
        expectLayout(context, open, draw, LavaArenaVariant.VOID, "at a special share of 100 %");
        context.set(ArenaConfig.SPECIAL_LAYOUT_PERCENT, 0);
        expectLayout(context, open, draw, LavaArenaVariant.MOUNTAINS, "at a special share of 0 %");
        context.set(ArenaConfig.SPECIAL_SHARE_ENABLED, false);
        expectLayout(context, open, draw, LavaArenaVariant.VOID, "with the special share switched off");
        context.pass();
    }

    private static void expectLayout(GameTestContext context, ArenaCode code, long draw, LavaArenaVariant expected,
            String description) {
        var settings = ArenaCodes.settings(code, draw);
        context.expect(settings instanceof LavaArenaSettings lava && lava.variant() == expected,
                "The value " + draw + " must draw " + expected + " " + description + ": " + settings);
    }

    /** A configured core of each element reserves exactly its values and is used up. */
    private static void reservesTheCoreValues(GameTestContext context) {
        context.set(LavaSheeperConfig.CAVE_LAYOUT_ENABLED, true);
        context.set(LightningSheeperConfig.DESERT_LAYOUT_ENABLED, true);
        context.set(WaterSheeperConfig.GROTTO_LAYOUT_ENABLED, true);
        TestPlayer player = context.player(10, 1, 18);

        PortalFrame lavaFrame = frame(context, Direction.Axis.X, 2, 2);
        ItemStack lavaCore = core(1, "Vulkan@2500@cave@20@10@r@60");
        expectReserved(context, player, lavaCore, lavaFrame, "Vulkan".hashCode(),
                new LavaArenaSettings(LavaArenaVariant.CAVE,
                        new LavaTerrain(10, 20, false, true, false, LavaArenaLimits.areaPerGeyser(60))));

        PortalFrame lightningFrame = frame(context, Direction.Axis.X, 8, 2);
        ItemStack lightningCore = core(ModItems.LIGHTNING_CORE.get(), "-7@2500@desert@35");
        expectReserved(context, player, lightningCore, lightningFrame, -7L,
                new LightningArenaSettings(LightningArenaVariant.DESERT, 35));

        PortalFrame waterFrame = frame(context, Direction.Axis.X, 14, 2);
        ItemStack waterCore = core(ModItems.WATER_CORE.get(), "Riff@2500@grotto@21@10");
        expectReserved(context, player, waterCore, waterFrame, "Riff".hashCode(),
                new WaterArenaSettings(WaterArenaVariant.GROTTO, 21, 10));
        context.pass();
    }

    private static void expectReserved(GameTestContext context, TestPlayer player, ItemStack core, PortalFrame frame,
            long seed, ArenaSettings expected) {
        String text = ElementalCoreItem.arenaCode(core).orElseThrow().code().text();
        var status = PortalActivation.activate(player, frame.ringBlocks().get(1), Direction.NORTH, core).status();
        var reservation = slots(context).reservationForPortal(frame.anchor()).orElse(null);
        context.expect(status == PortalActivation.Status.ACTIVATED && core.isEmpty(),
                "The core " + text + " must activate and be used up, gave " + status);
        context.expect(reservation != null && reservation.seed() == seed && reservation.targetArea() == 2500
                && reservation.settings().equals(expected) && reservation.code().equals(text),
                "The core " + text + " must reserve its seed, area and values " + expected + ": " + reservation);
    }

    /**
     * A configured core is refused with a message naming the reason when its layout is disabled, or when its area or
     * water depth lies beyond the random ranges while the altar limits cores to them; without the limit the same
     * area is accepted.
     */
    private static void refusesCoresTheServerDoesNotAllow(GameTestContext context) {
        TestPlayer player = context.player(10, 1, 18);
        PortalFrame disabled = frame(context, Direction.Axis.X, 2, 2);
        PortalFrame tooLarge = frame(context, Direction.Axis.X, 8, 2);
        PortalFrame tooShallow = frame(context, Direction.Axis.X, 14, 2);
        PortalFrame allowed = frame(context, Direction.Axis.X, 2, 10);

        // Only the mountains are enabled in a test scene.
        expectRefusedWith(context, player, core(1, "1@2500@rainbow"), disabled,
                "portal.sheeper.activation.layout_disabled");

        context.set(ArenaConfig.LIMIT_TO_RANDOM_RANGES, true);
        context.set(LavaSheeperConfig.LAVA_RANDOM_MIN_AREA, 2500);
        context.set(LavaSheeperConfig.LAVA_RANDOM_MAX_AREA, 3000);
        expectRefusedWith(context, player, core(1, "1@3500"), tooLarge, "portal.sheeper.activation.area_not_allowed");
        context.fixedArea(ArenaPortalBlock.Type.WATER, 2500);
        context.set(WaterSheeperConfig.RANDOM_MIN_WATER_DEPTH, 25);
        context.set(WaterSheeperConfig.RANDOM_MAX_WATER_DEPTH, 26);
        expectRefusedWith(context, player, core(ModItems.WATER_CORE.get(), "1@2500@reef@20"), tooShallow,
                "portal.sheeper.activation.depth_not_allowed");

        context.set(ArenaConfig.LIMIT_TO_RANDOM_RANGES, false);
        ItemStack large = core(1, "1@3500");
        context.expect(PortalActivation.activate(player, allowed.ringBlocks().get(1), Direction.NORTH, large).status()
                == PortalActivation.Status.ACTIVATED
                && slots(context).reservationForPortal(allowed.anchor()).map(r -> r.targetArea()).orElse(0) == 3500,
                "Without the limit an area beyond the random range must be reserved");
        context.pass();
    }

    /** A core using a lava form or geysers the server has switched off is refused, never silently changed. */
    private static void refusesCoresWithDisabledExtras(GameTestContext context) {
        TestPlayer player = context.player(10, 1, 18);
        PortalFrame rivers = frame(context, Direction.Axis.X, 2, 2);
        PortalFrame geysers = frame(context, Direction.Axis.X, 8, 2);
        context.set(LavaSheeperConfig.RIVERS_ENABLED, false);
        expectRefusedWith(context, player, core(1, "1@2500@mountains@15@5@lrp@0"), rivers,
                "portal.sheeper.activation.lava_form_disabled");
        context.set(LavaSheeperConfig.GEYSERS_ENABLED, false);
        expectRefusedWith(context, player, core(1, "1@2500@mountains@15@5@lp@40"), geysers,
                "portal.sheeper.activation.geysers_disabled");
        context.pass();
    }

    private static void expectRefusedWith(GameTestContext context, TestPlayer player, ItemStack core,
            PortalFrame frame, String messageKey) {
        var outcome = PortalActivation.activate(player, frame.ringBlocks().get(1), Direction.NORTH, core);
        context.expect(outcome.status() == PortalActivation.Status.CODE_NOT_ALLOWED && core.getCount() == 1
                && outcome.message() != null && outcome.message().getContents() instanceof TranslatableContents text
                && text.getKey().equals(messageKey),
                "The core must be refused with " + messageKey + " and kept: " + outcome);
        context.expect(frame.openingBlocks().stream().noneMatch(pos -> context.level.getBlockState(pos)
                .is(ModBlocks.ARENA_PORTAL.get())) && slots(context).reservationForPortal(frame.anchor()).isEmpty(),
                "A refused core must neither place a portal nor reserve an arena");
    }
}
