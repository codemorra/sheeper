package de.codemorra.sheeper.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.block.SheeperWoolBlock;
import de.codemorra.sheeper.event.SheeperArenaEvents;
import de.codemorra.sheeper.registry.ModBlocks;
import de.codemorra.sheeper.registry.ModEntities;
import de.codemorra.sheeper.registry.ModItems;
import de.codemorra.sheeper.util.ResourceLocations;
import de.codemorra.sheeper.world.arena.ArenaLayoutUnlocks;
import de.codemorra.sheeper.world.arena.ArenaPlacement;
import de.codemorra.sheeper.world.arena.ArenaProtection;
import de.codemorra.sheeper.world.arena.ArenaSlotGameTests;
import de.codemorra.sheeper.world.arena.ArenaSizeLimits;
import de.codemorra.sheeper.world.arena.ArenaSlots;
import de.codemorra.sheeper.world.arena.ArenaTravel;
import de.codemorra.sheeper.world.arena.LavaArenaBoundaryGameTests;
import de.codemorra.sheeper.world.arena.LavaArenaSettings;
import de.codemorra.sheeper.world.arena.LavaArenaVariant;
import de.codemorra.sheeper.world.arena.LavaTerrain;
import de.codemorra.sheeper.world.arena.LightningArenaSettings;
import de.codemorra.sheeper.world.arena.LightningArenaVariant;
import de.codemorra.sheeper.world.arena.PortalFrame;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerEvent;

/** Exercises block contact and real player dimension transfers through Survival portals. */
final class LavaPortalGameTests {
    /** Latest scene tick by which visitors of a new portal must have arrived in its freshly built arena. */
    private static final int ARRIVAL_DEADLINE = 150;
    /** Time a transfer through a portal may take once a player has touched it. */
    private static final int TRANSFER_TICKS = 20;
    /** Time a player's portal cooldown may take to expire after the previous transfer. */
    private static final int COOLDOWN_TICKS = 20;
    /** Timeout of a scene that builds a layout, returns through its portal and then checks its bounds. */
    private static final int RETURN_AND_BOUNDS_TICKS = 300;

    private LavaPortalGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("lava_portal_shared_round_trip", 310,
                LavaPortalGameTests::sharedRoundTrip));
        tests.add(new SheeperGameTests.Scenario("lava_portal_returns_offline_player_after_abandonment", 620,
                LavaPortalGameTests::savedReturn));
        tests.add(new SheeperGameTests.Scenario("lava_portal_returns_players_after_death",
                LavaPortalGameTests::deathReturn));
        // Each layout's arena is built once for its return portal and its bounds, with the seeds and settings the
        // bound checks have always used.
        tests.add(new SheeperGameTests.Scenario("lava_mountains_return_portal_and_ceiling_hold", RETURN_AND_BOUNDS_TICKS,
                context -> lavaReturn(context, LavaArenaVariant.MOUNTAINS, 53, Blocks.POLISHED_BASALT,
                        reservation -> LavaArenaBoundaryGameTests.ceilingHolds(context, reservation, context::pass))));
        tests.add(new SheeperGameTests.Scenario("lava_island_return_portal_and_side_bound_hold", RETURN_AND_BOUNDS_TICKS,
                context -> lavaReturn(context, LavaArenaVariant.ISLAND, 61, Blocks.POLISHED_BASALT,
                        reservation -> LavaArenaBoundaryGameTests.sideBoundHolds(context, reservation,
                                new LavaArenaSettings(LavaArenaVariant.MOUNTAINS, LavaTerrain.craterOnly(20)),
                                context::pass))));
        // Above the void the return portal stands in obsidian, crying only at the corners.
        tests.add(new SheeperGameTests.Scenario("lava_void_return_portal_and_edge_hold", RETURN_AND_BOUNDS_TICKS,
                context -> lavaReturn(context, LavaArenaVariant.VOID, 63, Blocks.OBSIDIAN,
                        reservation -> LavaArenaBoundaryGameTests.voidEdgeHolds(context, reservation,
                                ModEntities.LAVA_SHEEPER.get(), context::pass))));
        tests.add(new SheeperGameTests.Scenario("lava_cave_return_portal_and_ceiling_hold", RETURN_AND_BOUNDS_TICKS,
                context -> lavaReturn(context, LavaArenaVariant.CAVE, 67, Blocks.POLISHED_BASALT,
                        reservation -> LavaArenaBoundaryGameTests.caveCeilingHolds(context, reservation, context::pass))));
        tests.add(new SheeperGameTests.Scenario("lightning_forest_return_portal_and_ceiling_hold", RETURN_AND_BOUNDS_TICKS,
                context -> lightningReturn(context, LightningArenaVariant.FOREST, 53, Blocks.MOSSY_COBBLESTONE,
                        reservation -> LavaArenaBoundaryGameTests.ceilingHolds(context, reservation, context::pass)))
                .in(GameTestGroup.LIGHTNING));
        tests.add(new SheeperGameTests.Scenario("lightning_island_return_portal_ceiling_and_side_bound_hold",
                RETURN_AND_BOUNDS_TICKS,
                context -> lightningReturn(context, LightningArenaVariant.ISLAND, 61, Blocks.MOSSY_COBBLESTONE,
                        reservation -> LavaArenaBoundaryGameTests.ceilingHolds(context, reservation,
                                () -> LavaArenaBoundaryGameTests.sideBoundHolds(context, reservation,
                                        new LightningArenaSettings(LightningArenaVariant.FOREST, 15), context::pass))))
                .in(GameTestGroup.LIGHTNING));
        // The ruin's return portal stands in a frame of chiseled sandstone; the desert has no bound of its own to check.
        tests.add(new SheeperGameTests.Scenario("lightning_desert_return_portal_leads_back_without_bouncing", 250,
                context -> lightningReturn(context, LightningArenaVariant.DESERT, 53, Blocks.CHISELED_SANDSTONE,
                        reservation -> context.pass()))
                .in(GameTestGroup.LIGHTNING));
        // The shrine's return portal stands in obsidian, crying only at the corners.
        tests.add(new SheeperGameTests.Scenario("lightning_void_return_portal_and_edge_hold", RETURN_AND_BOUNDS_TICKS,
                context -> lightningReturn(context, LightningArenaVariant.VOID, 63, Blocks.OBSIDIAN,
                        reservation -> LavaArenaBoundaryGameTests.voidEdgeHolds(context, reservation,
                                ModEntities.LIGHTNING_SHEEPER.get(), context::pass)))
                .in(GameTestGroup.LIGHTNING));
        tests.add(new SheeperGameTests.Scenario("lava_arena_return_portal_leads_to_its_own_entrance", 310,
                LavaPortalGameTests::foreignReturnPortal));
        tests.add(new SheeperGameTests.Scenario("lava_arena_return_command_is_for_operators",
                LavaPortalGameTests::returnCommand));
    }

    private static void sharedRoundTrip(GameTestContext context) {
        context.fixedArea(ArenaPortalBlock.Type.LAVA, 2500);
        // The code of the first core sets the layout of its arena; the second core uses the configuration.
        PortalFrame entryFrame = TestPortals.activate(context, 3, 8, "42@3000");
        PortalFrame otherFrame = TestPortals.activate(context, 12, 8, null);
        BlockPos entry = entryFrame.anchor();
        BlockPos other = otherFrame.anchor();

        Vec3 firstDeparture = TestPortals.opening(entryFrame).add(0, 0, -0.23);
        Vec3 secondDeparture = TestPortals.opening(entryFrame).add(0, 0, 0.23);
        TestPlayer first = context.player(context.level, firstDeparture);
        TestPlayer second = context.player(context.level, secondDeparture);
        TestPlayer third = context.player(context.level, TestPortals.opening(otherFrame));
        touch(first, firstDeparture);
        touch(second, secondDeparture);
        touch(third, TestPortals.opening(otherFrame));

        ServerLevel arenas = arenaLevel(context);
        context.awaitCondition(1, ARRIVAL_DEADLINE, "all three visitors to arrive",
                () -> first.getLevel() == arenas && second.getLevel() == arenas && third.getLevel() == arenas,
                () -> ArenaPortalStates.player("first", first) + ", " + ArenaPortalStates.player("second", second)
                        + ", " + ArenaPortalStates.player("third", third) + "; entry "
                        + ArenaPortalStates.reservation(context.level, entry) + "; other "
                        + ArenaPortalStates.reservation(context.level, other),
                () -> sharedArenas(context, arenas, entryFrame, otherFrame, first, second, third, firstDeparture));
    }

    private static boolean hasDone(TestPlayer player, String advancement) {
        var unlock = player.getServer().getAdvancements().getAdvancement(
                ResourceLocations.create(SheeperMod.MODID, advancement));
        return unlock != null && player.getAdvancements().getOrStartProgress(unlock).isDone();
    }

    private static void sharedArenas(GameTestContext context, ServerLevel arenas, PortalFrame entryFrame,
            PortalFrame otherFrame, TestPlayer first, TestPlayer second, TestPlayer third, Vec3 firstDeparture) {
        BlockPos entry = entryFrame.anchor();
        BlockPos other = otherFrame.anchor();
        ArenaSlots slots = ArenaSlots.get(arenas);
        var firstArena = slots.reservationForPortal(entry).orElseThrow();
        var otherArena = slots.reservationForPortal(other).orElseThrow();
        BlockPos arrival = first.blockPosition();
        context.expect(first.position().equals(second.position()),
                "Visitors of one entrance must share its arena: " + ArenaPortalStates.player("first", first)
                        + ", " + ArenaPortalStates.player("second", second));
        context.expect(!first.position().equals(third.position()) && firstArena.slotId() != otherArena.slotId(),
                "A second entrance must create a separate instance: slots " + firstArena.slotId() + " and "
                        + otherArena.slotId());
        context.expect(firstArena.targetArea() == 3000 && firstArena.seed() == 42,
                "The arena code of the core must set the layout of its arena: area " + firstArena.targetArea()
                        + ", seed " + firstArena.seed());
        context.expect(otherArena.targetArea() == 2500,
                "A core without a code must use the configured target area: area " + otherArena.targetArea());
        // None of the visitors opened a portal, and each unlocks the layout of the arena entered, nothing else.
        context.expect(Stream.of(first, second, third).allMatch(visitor -> ArenaLayoutUnlocks.isUnlocked(visitor,
                        ArenaPortalBlock.Type.LAVA, "mountains") && hasDone(visitor, "arena_layouts/root"))
                && !ArenaLayoutUnlocks.isUnlocked(first, ArenaPortalBlock.Type.LAVA, "island"),
                "Entering an arena must unlock its layout and the tab for every visitor");
        context.expect(!arenas.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                && arenas.getBlockState(arrival.below()).is(ArenaSlotGameTests.arrivalFloor(firstArena)),
                "Arrival must be on a solid floor in a dimension without mob griefing");
        TestPlayer breaker = context.player(9, 1, 12);
        context.expect(!breaker.gameMode.destroyBlock(entryFrame.ringBlocks().get(1))
                && !context.level.destroyBlock(entryFrame.openingBlocks().get(1), true)
                && !context.level.setBlockAndUpdate(entryFrame.ringBlocks().get(5), Blocks.OBSIDIAN.defaultBlockState()),
                "Every opening and frame block must be protected while the arena is occupied: "
                        + ArenaPortalStates.portal(context.level, entry));
        context.expect(breaker.messages.stream().anyMatch(message -> message.getContents() instanceof TranslatableContents
                contents && contents.getKey().equals("portal.sheeper.protection.locked")),
                "Mining a frame block of an occupied portal must say why it is locked: " + breaker.messages);

        context.expect(ArenaTravel.leave(first) && first.getLevel() == context.level,
                "The first visitor must be able to leave through the command path");
        context.expect(!context.level.removeBlock(entryFrame.ringBlocks().get(2), false),
                "One remaining visitor must still protect the whole portal: "
                        + ArenaPortalStates.portal(context.level, entry));
        context.expect(ArenaTravel.leave(second) && second.getLevel() == context.level,
                "The second visitor must be able to leave through the command path");
        context.expect(first.position().equals(second.position())
                && first.position().distanceToSqr(Vec3.atBottomCenterOf(entry)) <= 16,
                "Both visitors must use the same safe Overworld return position: "
                        + ArenaPortalStates.player("first", first) + ", " + ArenaPortalStates.player("second", second));
        context.expect(!context.level.removeBlock(otherFrame.ringBlocks().get(2), false),
                "Returning from one arena must leave the other occupied entrance protected: "
                        + ArenaPortalStates.portal(context.level, other));
        reenter(context, arenas, slots, entry, firstArena, first, arrival, firstDeparture);
    }

    private static void reenter(GameTestContext context, ServerLevel arenas, ArenaSlots slots, BlockPos entry,
            ArenaSlots.Reservation firstArena, TestPlayer first, BlockPos arrival, Vec3 departure) {
        context.awaitCondition(context.tick(), context.tick() + COOLDOWN_TICKS,
                "the first visitor's portal cooldown to expire", () -> !first.isOnPortalCooldown(), () -> {
                    touch(first, departure);
                    awaitTransfer(context, "the first visitor to re-enter the arena", first, arenas, () -> {
                        context.expect(first.blockPosition().equals(arrival)
                                && slots.reservationForPortal(entry).orElseThrow().equals(firstArena),
                                "Re-entry must preserve the same instance and layout: "
                                        + ArenaPortalStates.player("first", first) + "; "
                                        + ArenaPortalStates.reservation(context.level, entry));
                        context.expect(ArenaTravel.leave(first) && first.getLevel() == context.level,
                                "The manual exit must lead back to the Overworld again after the re-entry");
                        context.pass();
                    });
                });
    }

    private static void savedReturn(GameTestContext context) {
        context.fixedArea(ArenaPortalBlock.Type.LAVA, 2500);
        PortalFrame frame = TestPortals.activate(context, 11, 12, null);
        BlockPos entry = frame.anchor();
        Vec3 departure = TestPortals.opening(frame);
        TestPlayer player = context.player(context.level, departure);
        touch(player, departure);
        ServerLevel arena = arenaLevel(context);
        awaitArrival(context, entry, player, () -> {
            ArenaSlots slots = ArenaSlots.get(arena);
            var original = slots.reservationForPortal(entry).orElseThrow();
            var savedPosition = player.position();
            CompoundTag restored = saveAndDisconnect(context, player);
            TestPlayer stillReserved = new TestPlayer(arena, savedPosition, player.getGameProfile());
            stillReserved.load(restored);
            context.attachPlayer(stillReserved);
            SheeperArenaEvents.onLogin(new PlayerEvent.PlayerLoggedInEvent(stillReserved));
            context.expect(stillReserved.getLevel() == arena && stillReserved.position().equals(savedPosition),
                    "A player must reconnect inside a still-reserved arena: "
                            + ArenaPortalStates.player("reconnected", stillReserved));
            context.disconnectPlayer(stillReserved);

            context.expect(context.level.setBlockAndUpdate(entry, Blocks.OBSIDIAN.defaultBlockState()),
                    "A player who has logged out must no longer protect their portal");
            context.awaitCondition(context.tick() + 1, context.tick() + TRANSFER_TICKS,
                    "the damaged portal to be deactivated",
                    () -> frame.openingBlocks().stream().skip(1).allMatch(context.level::isEmptyBlock),
                    () -> ArenaPortalStates.portal(context.level, entry), () -> {
                        context.expect(context.level.getBlockState(entry).is(Blocks.OBSIDIAN),
                                "Abandonment must preserve the replacement block");
                        context.expect(frame.ringBlocks().stream().allMatch(pos -> context.level.getBlockState(pos)
                                .getBlock() instanceof SheeperWoolBlock),
                                "Abandonment must leave the wool frame in place");
                        context.expect(slots.state(original).map(state -> state == ArenaSlots.State.RELEASING).orElse(true),
                                "Abandonment must release the arena: " + ArenaPortalStates.reservation(context.level, entry));
                    });
            context.awaitCondition(context.tick() + 1, 470, "the abandoned arena to be released",
                    () -> slots.state(original).isEmpty(), () -> ArenaPortalStates.reservation(context.level, entry),
                    () -> revisit(context, arena, slots, frame, original, player, savedPosition, restored));
        });
    }

    private static void revisit(GameTestContext context, ServerLevel arena, ArenaSlots slots, PortalFrame frame,
            ArenaSlots.Reservation original, TestPlayer player, Vec3 savedPosition, CompoundTag restored) {
        BlockPos entry = frame.anchor();
        Vec3 departure = TestPortals.opening(frame);
        // The deactivated frame is still there; a new core activates it again.
        context.level.removeBlock(entry, false);
        TestPortals.activate(context, frame, null);
        TestPlayer newVisitor = context.player(context.level, departure);
        touch(newVisitor, departure);
        context.awaitCondition(context.tick() + 1, 610, "the new visitor to arrive in the rebuilt arena",
                () -> newVisitor.getLevel() == arena,
                () -> ArenaPortalStates.player("new visitor", newVisitor) + "; "
                        + ArenaPortalStates.reservation(context.level, entry), () -> {
                    var current = slots.reservationForPortal(entry).orElseThrow();
                    context.expect(current.slotId() == original.slotId() && !current.id().equals(original.id()),
                            "The same site and cell must support a new visit: slot " + current.slotId()
                                    + " instead of " + original.slotId());
                    TestPlayer oldVisitor = new TestPlayer(arena, savedPosition, player.getGameProfile());
                    oldVisitor.load(restored);
                    context.attachPlayer(oldVisitor);
                    SheeperArenaEvents.onLogin(new PlayerEvent.PlayerLoggedInEvent(oldVisitor));
                    context.expect(oldVisitor.getLevel() == context.level
                            && oldVisitor.position().distanceToSqr(departure) <= 16,
                            "A stale visitor must return safely instead of entering the new reservation: "
                                    + ArenaPortalStates.player("stale visitor", oldVisitor));
                    context.pass();
                });
    }

    private static void deathReturn(GameTestContext context) {
        context.fixedArea(ArenaPortalBlock.Type.LAVA, 2500);
        PortalFrame frame = TestPortals.activate(context, 11, 12, null);
        BlockPos entry = frame.anchor();
        TestPlayer player = context.player(context.level, TestPortals.opening(frame));
        touch(player, player.position());
        awaitArrival(context, entry, player, () -> {
            ArenaSlots slots = ArenaSlots.get(arenaLevel(context));
            var reservation = slots.reservationForPortal(entry).orElseThrow();
            player.setHealth(0);
            context.disconnectPlayer(player);
            TestPlayer respawned = context.attachPlayer(new TestPlayer(context.level, context.point(6, 1, 6),
                    player.getGameProfile()));
            SheeperArenaEvents.onClone(new PlayerEvent.Clone(respawned, player, true));
            SheeperArenaEvents.onRespawn(new PlayerEvent.PlayerRespawnEvent(respawned, false));
            context.expect(respawned.getLevel() == context.level
                    && respawned.position().distanceToSqr(Vec3.atBottomCenterOf(entry)) <= 16,
                    "Death and respawn must return the player safely: " + ArenaPortalStates.player("respawned", respawned));
            context.expect(slots.reservationForPortal(entry).orElseThrow().equals(reservation),
                    "Death and respawn must preserve the arena: " + ArenaPortalStates.reservation(context.level, entry));
            context.pass();
        });
    }

    /**
     * Opens a lava portal to the only enabled layout with the bound checks' settings (crater lake 20 %, no further
     * lava, no geysers) at the smallest area and runs {@link #returnPortal}.
     */
    private static void lavaReturn(GameTestContext context, LavaArenaVariant layout, long seed, Block frameBlock,
            Consumer<ArenaSlots.Reservation> then) {
        context.fixedArea(ArenaPortalBlock.Type.LAVA, ArenaSizeLimits.MIN_AREA);
        context.onlyLayout(layout);
        returnPortal(context, "lava_" + layout.token(), LavaPortalActivationGameTests.core(1,
                seed + "@" + ArenaSizeLimits.MIN_AREA + "@" + layout.token() + "@0@20@-@0"), frameBlock, then);
    }

    /**
     * Opens a lightning portal to the only enabled layout with a water share of 15 % at the smallest area and runs
     * {@link #returnPortal}.
     */
    private static void lightningReturn(GameTestContext context, LightningArenaVariant layout, long seed,
            Block frameBlock, Consumer<ArenaSlots.Reservation> then) {
        context.fixedArea(ArenaPortalBlock.Type.LIGHTNING, ArenaSizeLimits.MIN_AREA);
        context.onlyLayout(layout);
        returnPortal(context, "lightning_" + layout.token(), LavaPortalActivationGameTests.core(
                ModItems.LIGHTNING_CORE.get(), seed + "@" + ArenaSizeLimits.MIN_AREA + "@" + layout.token() + "@15"),
                frameBlock, then);
    }

    /**
     * Travels through a portal opened with the core, checks the return portal in its element's frame behind the
     * arrival and returns through it without bouncing.
     *
     * @param layout the path of the template ID the arena must be built from
     * @param then continues with the arena, which stays reserved, once the visitor is back at the entry portal
     */
    private static void returnPortal(GameTestContext context, String layout, ItemStack core, Block frameBlock,
            Consumer<ArenaSlots.Reservation> then) {
        PortalFrame frame = TestPortals.activateWith(context, 11, 12, core);
        BlockPos entry = frame.anchor();
        TestPlayer player = context.player(context.level, TestPortals.opening(frame));
        touch(player, player.position());
        awaitArrival(context, entry, player, () -> {
            ServerLevel arenas = arenaLevel(context);
            ArenaPlacement placement = ArenaProtection.placementAt(arenas, player.blockPosition());
            context.expect(placement != null && player.blockPosition().equals(placement.arrival()),
                    "The visitor must arrive at the arena's arrival: " + ArenaPortalStates.player("visitor", player));
            String built = ArenaSlots.get(arenas).reservationForPortal(entry).orElseThrow().template().getPath();
            context.expect(built.equals(layout), "The arena must have the layout " + layout + ", not " + built);
            Direction facing = placement.arrivalFacing();
            context.expect(Math.abs(Mth.wrapDegrees(player.getYRot() - facing.toYRot())) < 0.01F,
                    "The visitor must face the cave exit " + facing + ", yaw " + player.getYRot());
            BlockPos portal = null;
            for (int behind = 1; behind <= 5 && portal == null; behind++) {
                BlockPos pos = placement.arrival().relative(facing.getOpposite(), behind);
                if (arenas.getBlockState(pos).is(ModBlocks.ARENA_PORTAL.get())) {
                    portal = pos;
                }
            }
            context.expect(portal != null && arenas.getBlockState(portal.below()).is(frameBlock),
                    "A return portal in a frame of " + frameBlock + " must stand behind the arrival");
            context.expect(player.isOnPortalCooldown(), "The arrival must start the portal lock");
            Vec3 inPortal = Vec3.atBottomCenterOf(portal);
            Vec3 outside = Vec3.atBottomCenterOf(placement.arrival());
            int start = context.tick();
            // Staying in the portal keeps the lock, so walking straight back in does not bounce the player.
            for (int tick = start; tick <= start + 2 * COOLDOWN_TICKS; tick++) {
                context.at(tick, () -> touch(player, inPortal));
            }
            context.at(start + 2 * COOLDOWN_TICKS + 1, () -> {
                context.expect(player.getLevel() == arenas,
                        "The portal lock must hold while the player stays inside: " + ArenaPortalStates.player("visitor", player));
                touch(player, outside);
                context.awaitCondition(context.tick(), context.tick() + COOLDOWN_TICKS,
                        "the portal lock to expire outside the portal", () -> !player.isOnPortalCooldown(), () -> {
                            touch(player, inPortal);
                            awaitTransfer(context, "the visitor to return through the portal", player, context.level, () -> {
                                context.expect(player.position().distanceToSqr(Vec3.atBottomCenterOf(entry)) <= 16,
                                        "The return portal must lead back to the entry portal: "
                                                + ArenaPortalStates.player("visitor", player));
                                then.accept(ArenaSlots.get(arenas).reservationForPortal(entry).orElseThrow());
                            });
                        });
            });
        });
    }

    /** A visitor who reaches another arena (e.g. in Creative) leaves through that arena's own entrance. */
    private static void foreignReturnPortal(GameTestContext context) {
        context.fixedArea(ArenaPortalBlock.Type.LAVA, 2500);
        PortalFrame entryFrame = TestPortals.activate(context, 3, 8, null);
        PortalFrame otherFrame = TestPortals.activate(context, 12, 8, null);
        TestPlayer traveller = context.player(context.level, TestPortals.opening(entryFrame));
        TestPlayer resident = context.player(context.level, TestPortals.opening(otherFrame));
        touch(traveller, TestPortals.opening(entryFrame));
        touch(resident, TestPortals.opening(otherFrame));
        ServerLevel arenas = arenaLevel(context);
        context.awaitCondition(1, ARRIVAL_DEADLINE, "both visitors to arrive",
                () -> traveller.getLevel() == arenas && resident.getLevel() == arenas,
                () -> ArenaPortalStates.player("traveller", traveller) + ", "
                        + ArenaPortalStates.player("resident", resident),
                () -> {
                    ArenaPlacement other = ArenaProtection.placementAt(arenas, resident.blockPosition());
                    ArenaSlots slots = ArenaSlots.get(arenas);
                    var travellerArena = slots.reservationAt(traveller.blockPosition()).orElseThrow();
                    var residentArena = slots.reservationAt(resident.blockPosition()).orElseThrow();
                    context.expect(other != null && !travellerArena.id().equals(residentArena.id()),
                            "The two entrances must lead into different arenas");
                    BlockPos portal = returnPortalBehind(arenas, other);
                    context.expect(portal != null, "The other arena must have a return portal behind its arrival");
                    Vec3 outside = Vec3.atBottomCenterOf(other.arrival());
                    traveller.teleportTo(arenas, outside.x, outside.y, outside.z, traveller.getYRot(), 0);
                    touch(traveller, outside);
                    context.awaitCondition(context.tick(), context.tick() + COOLDOWN_TICKS,
                            "the traveller's portal lock to expire", () -> !traveller.isOnPortalCooldown(), () -> {
                                touch(traveller, Vec3.atBottomCenterOf(portal));
                                awaitTransfer(context, "the traveller to return through the other arena's portal",
                                        traveller, context.level, () -> {
                                            context.expect(traveller.position().distanceToSqr(
                                                    Vec3.atBottomCenterOf(otherFrame.anchor())) <= 16,
                                                    "A return portal must lead to its own arena's entrance: "
                                                            + ArenaPortalStates.player("traveller", traveller));
                                            context.pass();
                                        });
                            });
                });
    }

    private static BlockPos returnPortalBehind(ServerLevel arenas, ArenaPlacement placement) {
        for (int behind = 1; behind <= 5; behind++) {
            BlockPos pos = placement.arrival().relative(placement.arrivalFacing().getOpposite(), behind);
            if (arenas.getBlockState(pos).is(ModBlocks.ARENA_PORTAL.get())) {
                return pos;
            }
        }
        return null;
    }

    private static void returnCommand(GameTestContext context) {
        context.fixedArea(ArenaPortalBlock.Type.LAVA, 2500);
        PortalFrame frame = TestPortals.activate(context, 11, 12, null);
        BlockPos entry = frame.anchor();
        TestPlayer player = context.player(context.level, TestPortals.opening(frame));
        touch(player, player.position());
        awaitArrival(context, entry, player, () -> {
            var commands = context.level.getServer().getCommands();
            String command = "sheeper arena return @s";
            context.expect(commands.performPrefixedCommand(player.createCommandSourceStack(), command) == 0
                    && player.getLevel() == arenaLevel(context),
                    "Players without operator rights must not use the command: " + ArenaPortalStates.player("visitor", player));
            CommandSourceStack operator = player.createCommandSourceStack().withPermission(2).withSuppressedOutput();
            context.expect(commands.performPrefixedCommand(operator, command) == 1 && player.getLevel() == context.level
                    && player.position().distanceToSqr(Vec3.atBottomCenterOf(entry)) <= 16,
                    "An operator must return the player to the entry portal: " + ArenaPortalStates.player("visitor", player));
            context.expect(commands.performPrefixedCommand(operator, command) == 0,
                    "A player outside the arenas must not count as returned");
            context.pass();
        });
    }

    private static ServerLevel arenaLevel(GameTestContext context) {
        return context.level.getServer().getLevel(SheeperArenas.DIMENSION);
    }

    /** Waits until a visitor who touched a new portal has arrived in its arena. */
    private static void awaitArrival(GameTestContext context, BlockPos entry, TestPlayer player, Runnable then) {
        ServerLevel arenas = arenaLevel(context);
        context.awaitCondition(1, ARRIVAL_DEADLINE, "the visitor to arrive in the arena",
                () -> player.getLevel() == arenas,
                () -> ArenaPortalStates.player("visitor", player) + "; " + ArenaPortalStates.reservation(context.level, entry),
                then);
    }

    private static void awaitTransfer(GameTestContext context, String description, TestPlayer player,
            ServerLevel destination, Runnable then) {
        context.awaitCondition(context.tick() + 1, context.tick() + TRANSFER_TICKS, description,
                () -> player.getLevel() == destination, () -> ArenaPortalStates.player("player", player), then);
    }

    private static CompoundTag saveAndDisconnect(GameTestContext context, TestPlayer player) {
        Path file = context.level.getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR)
                .resolve(player.getStringUUID() + ".dat");
        try {
            Files.createDirectories(file.getParent());
            NbtIo.writeCompressed(player.saveWithoutId(new CompoundTag()), file.toFile());
            context.disconnectPlayer(player);
            CompoundTag restored = NbtIo.readCompressed(file.toFile());
            Files.delete(file);
            return restored;
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot reload the saved portal player", failure);
        }
    }

    private static void touch(TestPlayer player, Vec3 position) {
        player.standAt(position);
        player.move(MoverType.SELF, Vec3.ZERO);
    }
}
