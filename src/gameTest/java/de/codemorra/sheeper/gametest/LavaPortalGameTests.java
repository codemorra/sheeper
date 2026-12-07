package de.codemorra.sheeper.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import de.codemorra.sheeper.block.SheeperWoolBlock;
import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.event.SheeperArenaEvents;
import de.codemorra.sheeper.world.arena.ArenaSlots;
import de.codemorra.sheeper.world.arena.LavaArenaPortal;
import de.codemorra.sheeper.world.arena.PortalFrame;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.GameRules;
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

    private LavaPortalGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("lava_portal_shared_round_trip", 310,
                LavaPortalGameTests::sharedRoundTrip));
        tests.add(new SheeperGameTests.Scenario("lava_portal_returns_offline_player_after_abandonment", 620,
                LavaPortalGameTests::savedReturn));
        tests.add(new SheeperGameTests.Scenario("lava_portal_returns_players_after_death",
                LavaPortalGameTests::deathReturn));
    }

    private static void sharedRoundTrip(GameTestContext context) {
        context.set(LavaSheeperConfig.LAVA_TARGET_AREA, 2500);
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
        context.expect(!arenas.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                && arenas.getBlockState(arrival.below()).is(Blocks.POLISHED_BASALT),
                "Arrival must be on a solid floor in a dimension without mob griefing");
        TestPlayer breaker = context.player(9, 1, 12);
        context.expect(!breaker.gameMode.destroyBlock(entryFrame.ringBlocks().get(1))
                && !context.level.destroyBlock(entryFrame.openingBlocks().get(1), true)
                && !context.level.setBlockAndUpdate(entryFrame.ringBlocks().get(5), Blocks.OBSIDIAN.defaultBlockState()),
                "Every opening and frame block must be protected while the arena is occupied: "
                        + ArenaPortalStates.portal(context.level, entry));

        context.expect(LavaArenaPortal.leave(first) && first.getLevel() == context.level,
                "The first visitor must be able to leave through the command path");
        context.expect(!context.level.removeBlock(entryFrame.ringBlocks().get(2), false),
                "One remaining visitor must still protect the whole portal: "
                        + ArenaPortalStates.portal(context.level, entry));
        context.expect(LavaArenaPortal.leave(second) && second.getLevel() == context.level,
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
                        context.expect(LavaArenaPortal.leave(first) && first.getLevel() == context.level,
                                "The manual exit must lead back to the Overworld again after the re-entry");
                        context.pass();
                    });
                });
    }

    private static void savedReturn(GameTestContext context) {
        context.set(LavaSheeperConfig.LAVA_TARGET_AREA, 2500);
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
        context.set(LavaSheeperConfig.LAVA_TARGET_AREA, 2500);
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
