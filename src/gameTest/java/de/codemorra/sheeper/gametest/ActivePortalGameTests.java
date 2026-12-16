package de.codemorra.sheeper.gametest;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.entity.PrimedSheeperWool;
import de.codemorra.sheeper.registry.ModBlocks;
import de.codemorra.sheeper.world.arena.ArenaPortals;
import de.codemorra.sheeper.world.arena.ArenaSlots;
import de.codemorra.sheeper.world.arena.PortalActivation;
import de.codemorra.sheeper.world.arena.PortalFrame;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Covers how active Survival portals resist damage and how they are deactivated. */
final class ActivePortalGameTests {
    /** Ticks a frame block must take to mine, whatever the tool. */
    private static final int FRAME_MINING_TICKS = 200;
    /** Ticks after which a damaged portal must have been deactivated. */
    private static final int RETIRE_WINDOW = 10;

    private ActivePortalGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("active_portal_frame_breaks_in_fixed_time",
                ActivePortalGameTests::frameBreaksInFixedTime));
        tests.add(new SheeperGameTests.Scenario("active_portal_deactivates_when_frame_is_mined",
                ActivePortalGameTests::deactivatesWhenFrameIsMined));
        tests.add(new SheeperGameTests.Scenario("active_portal_deactivates_on_creative_surface_break",
                ActivePortalGameTests::deactivatesOnCreativeSurfaceBreak));
        tests.add(new SheeperGameTests.Scenario("active_portal_resists_environment",
                ActivePortalGameTests::resistsEnvironment));
    }

    private static PortalFrame activePortal(GameTestContext context, int x, int z) {
        context.fixedArea(ArenaPortalBlock.Type.LAVA, 2500);
        return TestPortals.activate(context, x, z, null);
    }

    private static Map<BlockPos, BlockState> snapshot(GameTestContext context, List<BlockPos> blocks) {
        Map<BlockPos, BlockState> states = new LinkedHashMap<>();
        blocks.forEach(pos -> states.put(pos, context.level.getBlockState(pos)));
        return states;
    }

    private static boolean unchanged(GameTestContext context, Map<BlockPos, BlockState> states) {
        return states.entrySet().stream().allMatch(entry -> context.level.getBlockState(entry.getKey()) == entry.getValue());
    }

    private static boolean isReleasing(GameTestContext context, PortalFrame frame) {
        var slots = LavaPortalActivationGameTests.slots(context);
        return slots.reservationForPortal(frame.anchor())
                .map(reservation -> slots.state(reservation).map(state -> state == ArenaSlots.State.RELEASING)
                        .orElse(true))
                .orElse(true);
    }

    /** Waits until the portal is deactivated and checks that only the surface is gone. */
    private static void expectDeactivated(GameTestContext context, PortalFrame frame, String cause,
            Map<BlockPos, BlockState> remaining, Runnable then) {
        context.awaitCondition(context.tick() + 1, context.tick() + RETIRE_WINDOW, "the portal to deactivate after " + cause,
                () -> frame.openingBlocks().stream().noneMatch(pos -> context.level.getBlockState(pos)
                        .is(ModBlocks.ARENA_PORTAL.get())),
                () -> "frame " + frame.origin(), () -> {
                    context.expect(unchanged(context, remaining),
                            "Only the surface and the damaged block may be gone after " + cause);
                    context.expect(remaining.keySet().stream().noneMatch(pos -> ArenaPortals.isPortalBlock(context.level, pos)),
                            "The remaining frame must be plain wool again after " + cause);
                    context.expect(isReleasing(context, frame), "The arena must be given up after " + cause);
                    then.run();
                });
    }

    private static void frameBreaksInFixedTime(GameTestContext context) {
        PortalFrame active = activePortal(context, 3, 3);
        PortalFrame plain = LavaPortalActivationGameTests.frame(context, Direction.Axis.X, 12, 3);
        BlockPos frameBlock = active.ringBlocks().get(1);
        BlockPos plainBlock = plain.ringBlocks().get(1);

        TestPlayer hand = context.player(10, 1, 10);
        TestPlayer pickaxe = context.player(11, 1, 10);
        ItemStack diamondPickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        diamondPickaxe.enchant(Enchantments.BLOCK_EFFICIENCY, 5);
        pickaxe.setItemInHand(InteractionHand.MAIN_HAND, diamondPickaxe);
        TestPlayer shears = context.player(12, 1, 10);
        ItemStack enchantedShears = new ItemStack(Items.SHEARS);
        enchantedShears.enchant(Enchantments.BLOCK_EFFICIENCY, 5);
        shears.setItemInHand(InteractionHand.MAIN_HAND, enchantedShears);
        shears.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 1200, 1));

        // Progress per tick must be 1/200 for everyone; plain wool shows that the tools really differ.
        for (TestPlayer miner : List.of(hand, pickaxe, shears)) {
            float progress = context.level.getBlockState(frameBlock).getDestroyProgress(miner, context.level, frameBlock);
            context.near(progress * FRAME_MINING_TICKS, 1.0, "A frame block must take 200 ticks for " + miner.getMainHandItem());
        }
        float handOnPlain = context.level.getBlockState(plainBlock).getDestroyProgress(hand, context.level, plainBlock);
        float shearsOnPlain = context.level.getBlockState(plainBlock).getDestroyProgress(shears, context.level, plainBlock);
        context.expect(shearsOnPlain > handOnPlain * 2 && handOnPlain * FRAME_MINING_TICKS > 1.5,
                "Control: plain wool must mine faster than a frame block and faster with shears, got hand "
                        + handOnPlain + " and shears " + shearsOnPlain);
        context.pass();
    }

    private static void deactivatesWhenFrameIsMined(GameTestContext context) {
        PortalFrame withShears = activePortal(context, 3, 3);
        PortalFrame withHand = activePortal(context, 12, 3);
        // On Peaceful the blast could not hurt the puncher, who stands right in front of the frame.
        context.difficulty(Difficulty.NORMAL);
        TestPlayer shearer = context.player(8, 1, 10);
        shearer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
        TestPlayer puncher = context.player(14, 1, 4);

        Map<Item, Integer> frameWool = new HashMap<>();
        withShears.ringBlocks().forEach(pos -> frameWool.merge(context.level.getBlockState(pos).getBlock().asItem(), 1,
                Integer::sum));
        int pushesBefore = puncher.ownMotion().size();
        context.expect(shearer.gameMode.destroyBlock(withShears.ringBlocks().get(1))
                && puncher.gameMode.destroyBlock(withHand.ringBlocks().get(1)),
                "Mining a frame block of an unvisited portal must succeed");

        Map<Item, Integer> dropped = new HashMap<>();
        context.entities(ItemEntity.class).forEach(item -> dropped.merge(item.getItem().getItem(),
                item.getItem().getCount(), Integer::sum));
        context.expect(dropped.equals(frameWool),
                "Shears must drop the wool of the whole frame and punching nothing: expected " + frameWool
                        + ", got " + dropped);
        for (PortalFrame frame : List.of(withShears, withHand)) {
            context.expect(frame.ringBlocks().stream().allMatch(context.level::isEmptyBlock)
                    && frame.openingBlocks().stream().allMatch(context.level::isEmptyBlock),
                    "Mining a frame block must take down the whole portal at " + frame.origin());
            context.expect(isReleasing(context, frame), "The arena must be given up at " + frame.origin());
        }
        var pushes = puncher.ownMotion();
        context.expect(puncher.getHealth() < puncher.getMaxHealth() && pushes.size() == pushesBefore + 1
                && pushes.get(pushesBefore).getZa() > 0,
                "A punched frame must hurt the player once and push it away from the portal, got "
                        + puncher.getHealth() + " health and " + (pushes.size() - pushesBefore) + " pushes");
        context.expect(shearer.getHealth() == shearer.getMaxHealth(), "Shears must not set off a blast");
        context.expect(context.explosions.isEmpty(), "Mining a frame block must not run a real explosion");
        context.pass();
    }

    private static void deactivatesOnCreativeSurfaceBreak(GameTestContext context) {
        PortalFrame creativeBreak = activePortal(context, 3, 3);
        PortalFrame foreignBreak = activePortal(context, 12, 3);
        BlockPos surface = creativeBreak.openingBlocks().get(0);
        TestPlayer survivor = context.player(8, 1, 10);
        TestPlayer creative = context.player(9, 1, 10);
        creative.setGameMode(GameType.CREATIVE);

        BlockState surfaceState = context.level.getBlockState(surface);
        context.expect(surfaceState.getDestroySpeed(context.level, surface) < 0
                && surfaceState.getDestroyProgress(survivor, context.level, surface) == 0.0F,
                "A Survival player must not be able to mine the portal surface");

        var slots = LavaPortalActivationGameTests.slots(context);
        var released = slots.reservationForPortal(creativeBreak.anchor()).orElseThrow();
        var framesOnly = snapshot(context, creativeBreak.ringBlocks());
        context.expect(creative.gameMode.destroyBlock(surface), "A Creative player must be able to break the surface");
        BlockPos foreign = foreignBreak.openingBlocks().get(2);
        var foreignFrame = snapshot(context, foreignBreak.ringBlocks());
        context.level.setBlockAndUpdate(foreign, Blocks.STONE.defaultBlockState());

        expectDeactivated(context, creativeBreak, "a Creative surface break", framesOnly,
                () -> expectDeactivated(context, foreignBreak, "a foreign block write", foreignFrame, () -> {
                    context.expect(context.level.getBlockState(foreign).is(Blocks.STONE),
                            "The foreign block must stay where it was written");
                    reactivatesWhileReleasing(context, creativeBreak, creative, released);
                    context.pass();
                }));
    }

    /** The released arena is still being cleaned up, which must not block a new portal at the same site. */
    private static void reactivatesWhileReleasing(GameTestContext context, PortalFrame frame, TestPlayer activator,
            ArenaSlots.Reservation released) {
        var slots = LavaPortalActivationGameTests.slots(context);
        context.expect(slots.state(released).orElse(null) == ArenaSlots.State.RELEASING,
                "The released arena must still be cleaning up, got " + slots.state(released));
        var status = PortalActivation.activate(activator, frame.ringBlocks().get(1), Direction.NORTH,
                LavaPortalActivationGameTests.core(1, null)).status();
        context.expect(status == PortalActivation.Status.ACTIVATED,
                "A deactivated frame must activate again at once, got " + status);
        var renewed = slots.reservationForPortal(frame.anchor()).orElse(null);
        context.expect(renewed != null && !renewed.id().equals(released.id()) && renewed.slotId() != released.slotId(),
                "The new portal must get a new arena in another cell: new " + renewed + ", released " + released);
    }

    private static void resistsEnvironment(GameTestContext context) {
        PortalFrame portal = activePortal(context, 3, 3);
        PortalFrame plain = LavaPortalActivationGameTests.frame(context, Direction.Axis.X, 12, 3);
        List<BlockPos> blocks = new java.util.ArrayList<>(portal.ringBlocks());
        blocks.addAll(portal.openingBlocks());
        var before = snapshot(context, blocks);
        var ring = portal.ringBlocks();
        var wool = ring.get(1);

        // An explosion right next to the portal must destroy a control block but nothing of the portal.
        BlockPos control = portal.anchor().south(2);
        context.level.setBlockAndUpdate(control, Blocks.DIRT.defaultBlockState());
        Vec3 center = Vec3.atCenterOf(portal.anchor().south());
        context.level.explode(null, center.x, center.y, center.z, 4.0F, Explosion.BlockInteraction.DESTROY);
        context.expect(context.level.isEmptyBlock(control), "Control: the explosion must destroy ordinary blocks");
        context.expect(unchanged(context, before), "An explosion must not damage an active portal");

        // Lighting by hand, redstone and fire spread must not work on the frame, but must on plain wool.
        TestPlayer lighter = context.player(8, 1, 10);
        ItemStack flint = new ItemStack(Items.FLINT_AND_STEEL);
        lighter.setItemInHand(InteractionHand.MAIN_HAND, flint);
        LavaPortalActivationGameTests.use(lighter, flint, wool, Direction.NORTH);
        context.level.setBlockAndUpdate(ring.get(2).south(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        context.expect(context.entities(PrimedSheeperWool.class).isEmpty() && unchanged(context, before),
                "Flint and steel and redstone must not ignite the wool of an active portal");
        context.expect(!context.level.getBlockState(wool).isFlammable(context.level, wool, Direction.UP)
                && context.level.getBlockState(wool).getFireSpreadSpeed(context.level, wool, Direction.UP) == 0,
                "Fire must not be able to burn or spread over the frame");

        BlockPos plainBlock = plain.ringBlocks().get(1);
        context.expect(context.level.getBlockState(plainBlock).isFlammable(context.level, plainBlock, Direction.UP),
                "Control: plain Sheeper wool must stay flammable");
        LavaPortalActivationGameTests.use(lighter, flint, plainBlock, Direction.NORTH);
        context.expect(context.entities(PrimedSheeperWool.class).size() == 1,
                "Control: flint and steel must still ignite plain Sheeper wool");

        context.at(context.tick() + RETIRE_WINDOW, () -> {
            context.expect(unchanged(context, before) && blocks.stream().allMatch(pos -> ArenaPortals.isPortalBlock(context.level, pos)),
                    "The portal must still be active after the attacks");
            context.expect(!isReleasing(context, portal) && LavaPortalActivationGameTests.slots(context)
                    .reservationForPortal(portal.anchor()).isPresent(), "The portal must keep its arena");
            context.pass();
        });
    }
}
