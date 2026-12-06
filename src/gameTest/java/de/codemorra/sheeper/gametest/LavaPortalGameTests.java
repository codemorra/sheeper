package de.codemorra.sheeper.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import com.electronwill.nightconfig.core.CommentedConfig;
import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.event.SheeperArenaEvents;
import de.codemorra.sheeper.registry.ModBlocks;
import de.codemorra.sheeper.world.arena.ArenaSizeLimits;
import de.codemorra.sheeper.world.arena.ArenaSlots;
import de.codemorra.sheeper.world.arena.LavaArenaPortal;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerEvent;

/** Exercises the registered command, block contact and real player dimension transfers. */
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
        tests.add(new SheeperGameTests.Scenario("lava_portal_command_rejects_invalid_requests",
                LavaPortalGameTests::invalidRequests));
        tests.add(new SheeperGameTests.Scenario("lava_portal_shared_round_trip", 310,
                LavaPortalGameTests::sharedRoundTrip));
        tests.add(new SheeperGameTests.Scenario("lava_portal_returns_offline_player_after_abandonment", 620,
                LavaPortalGameTests::savedReturn));
        tests.add(new SheeperGameTests.Scenario("lava_portal_returns_players_after_death",
                LavaPortalGameTests::deathReturn));
    }

    /** Area limits, a blocked site and missing permission are rejected without building a portal or an arena. */
    private static void invalidRequests(GameTestContext context) {
        var commands = context.level.getServer().getCommands();
        var source = context.level.getServer().createCommandSourceStack().withLevel(context.level)
                .withPermission(2).withSuppressedOutput();
        var config = CommentedConfig.inMemory();
        LavaSheeperConfig.SPEC.correct(config);
        for (int candidate : List.of(2499, 2500, 10000, 20000, 20001, 40000)) {
            boolean inRange = candidate >= 2500 && candidate <= 20000;
            var parsed = commands.getDispatcher().parse("sheeper lava_preview %d 42".formatted(candidate), source);
            boolean accepted = !parsed.getReader().canRead() && parsed.getExceptions().isEmpty();
            config.set("arena.targetArea", candidate);
            context.expect(accepted == inRange && ArenaSizeLimits.allows(candidate) == inRange
                    && LavaSheeperConfig.SPEC.isCorrect(config) == inRange,
                    "The config, preview command and arena selection must agree on area " + candidate);
        }

        BlockPos entry = context.pos(8, 1, 12);
        context.level.setBlockAndUpdate(entry.west(), Blocks.DIAMOND_BLOCK.defaultBlockState());
        CommandRun blocked = command(context.level, entry, 2);
        context.expect(blocked.result() == 0, "A blocked portal site must make the command fail: " + blocked);
        context.expect(context.level.getBlockState(entry.west()).is(Blocks.DIAMOND_BLOCK) && context.level.isEmptyBlock(entry),
                "A blocked portal command must preserve the site: " + ArenaPortalStates.portal(context.level, entry));
        context.level.removeBlock(entry.west(), false);
        CommandRun unprivileged = command(context.level, entry, 0);
        context.expect(unprivileged.result() == 0 && context.level.isEmptyBlock(entry),
                "Only operators may create a lava portal: " + unprivileged);
        context.pass();
    }

    private static void sharedRoundTrip(GameTestContext context) {
        var source = context.level.getServer().createCommandSourceStack().withLevel(context.level)
                .withPermission(2).withSuppressedOutput();
        context.expect(context.level.getServer().getCommands().performPrefixedCommand(source, "sheeper lava_preview 3000 42") == 1,
                "The preview command must stage inputs for the next new arena");
        context.set(LavaSheeperConfig.LAVA_TARGET_AREA, 2500);
        BlockPos entry = context.pos(8, 1, 12);
        BlockPos other = context.pos(17, 1, 12);
        createPortal(context, entry);
        createPortal(context, other);

        Vec3 firstDeparture = Vec3.atBottomCenterOf(entry).add(0, 0, -0.23);
        Vec3 secondDeparture = Vec3.atBottomCenterOf(entry).add(0, 0, 0.23);
        TestPlayer first = context.player(context.level, firstDeparture);
        TestPlayer second = context.player(context.level, secondDeparture);
        TestPlayer third = context.player(context.level, Vec3.atBottomCenterOf(other));
        touch(first, firstDeparture);
        touch(second, secondDeparture);
        // The third visitor reserves later, after the first entrance has taken the staged preview.
        context.at(8, () -> touch(third, Vec3.atBottomCenterOf(other)));

        ServerLevel arenas = arenaLevel(context);
        // The first two visitors use the exit next, which needs their arrival cooldown to have expired.
        context.awaitCondition(9, ARRIVAL_DEADLINE, "all three visitors to arrive and be able to use a portal again",
                () -> first.getLevel() == arenas && second.getLevel() == arenas && third.getLevel() == arenas
                        && !first.isOnPortalCooldown() && !second.isOnPortalCooldown(),
                () -> ArenaPortalStates.player("first", first) + ", " + ArenaPortalStates.player("second", second)
                        + ", " + ArenaPortalStates.player("third", third) + "; entry "
                        + ArenaPortalStates.reservation(context.level, entry) + "; other "
                        + ArenaPortalStates.reservation(context.level, other),
                () -> sharedArenas(context, arenas, entry, other, first, second, third, firstDeparture));
    }

    private static void sharedArenas(GameTestContext context, ServerLevel arenas, BlockPos entry, BlockPos other,
            TestPlayer first, TestPlayer second, TestPlayer third, Vec3 firstDeparture) {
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
                "The staged preview must apply to the next new arena: area " + firstArena.targetArea()
                        + ", seed " + firstArena.seed());
        context.expect(otherArena.targetArea() == 2500,
                "The configured target area must apply after the preview: area " + otherArena.targetArea());
        context.expect(!arenas.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                && arenas.getBlockState(arrival.below()).is(Blocks.STONE),
                "Arrival must be on a solid floor in a dimension without mob griefing");
        CommandRun inArena = command(arenas, arrival, 2);
        context.expect(inArena.result() == 0, "Entrances must be Overworld-only: " + inArena);
        TestPlayer breaker = context.player(12, 1, 9);
        context.expect(!breaker.gameMode.destroyBlock(entry.west())
                && !context.level.destroyBlock(entry.above(), true)
                && !context.level.setBlockAndUpdate(entry.east().above(2), Blocks.OBSIDIAN.defaultBlockState()),
                "Every opening and frame block must be protected while the arena is occupied: "
                        + ArenaPortalStates.portal(context.level, entry));

        Vec3 exit = Vec3.atBottomCenterOf(arrival.south(3));
        touch(first, exit);
        awaitTransfer(context, "the first visitor to return through the exit portal", first, context.level, () -> {
            context.expect(!context.level.removeBlock(entry.east(), false),
                    "One remaining visitor must still protect the whole portal: "
                            + ArenaPortalStates.portal(context.level, entry));
            touch(second, exit);
            awaitTransfer(context, "the second visitor to return through the exit portal", second, context.level, () -> {
                context.expect(first.position().equals(second.position())
                        && first.position().distanceToSqr(Vec3.atBottomCenterOf(entry)) <= 16,
                        "Both visitors must use the same safe Overworld return position: "
                                + ArenaPortalStates.player("first", first) + ", " + ArenaPortalStates.player("second", second));
                context.expect(!context.level.removeBlock(other.east(), false),
                        "Returning from one arena must leave the other occupied entrance protected: "
                                + ArenaPortalStates.portal(context.level, other));
                reenter(context, arenas, slots, entry, firstArena, first, arrival, firstDeparture);
            });
        });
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
                                "The manual exit must provide the same safe path in case the return portal is missing");
                        context.pass();
                    });
                });
    }

    private static void savedReturn(GameTestContext context) {
        context.set(LavaSheeperConfig.LAVA_TARGET_AREA, 2500);
        BlockPos entry = context.pos(12, 1, 12);
        createPortal(context, entry);
        Vec3 departure = Vec3.atBottomCenterOf(entry);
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
                    "the damaged portal to be retired",
                    () -> context.level.isEmptyBlock(entry.above()) && context.level.isEmptyBlock(entry.east()),
                    () -> ArenaPortalStates.portal(context.level, entry), () -> {
                        context.expect(context.level.getBlockState(entry).is(Blocks.OBSIDIAN),
                                "Abandonment must preserve the replacement block");
                        context.expect(slots.state(original).map(state -> state == ArenaSlots.State.RELEASING).orElse(true),
                                "Abandonment must release the arena: " + ArenaPortalStates.reservation(context.level, entry));
                    });
            context.awaitCondition(context.tick() + 1, 470, "the abandoned arena to be released",
                    () -> slots.state(original).isEmpty(), () -> ArenaPortalStates.reservation(context.level, entry),
                    () -> revisit(context, arena, slots, entry, original, player, savedPosition, restored));
        });
    }

    private static void revisit(GameTestContext context, ServerLevel arena, ArenaSlots slots, BlockPos entry,
            ArenaSlots.Reservation original, TestPlayer player, Vec3 savedPosition, CompoundTag restored) {
        Vec3 departure = Vec3.atBottomCenterOf(entry);
        context.level.removeBlock(entry, false);
        createPortal(context, entry);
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
        BlockPos entry = context.pos(12, 1, 12);
        createPortal(context, entry);
        TestPlayer player = context.player(context.level, Vec3.atBottomCenterOf(entry));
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

    private static void createPortal(GameTestContext context, BlockPos entry) {
        CommandRun created = command(context.level, entry, 2);
        context.expect(created.result() == 1, "The registered command must create a lava portal: " + created + "; "
                + ArenaPortalStates.portal(context.level, entry));
        context.expect(context.level.getBlockState(entry).is(ModBlocks.ARENA_PORTAL.get())
                && context.level.getBlockState(entry.above()).is(ModBlocks.ARENA_PORTAL.get()),
                "The registered command must create a two-block entrance: " + ArenaPortalStates.portal(context.level, entry));
    }

    /** Runs the portal command once and keeps its result and output for failure messages. */
    private static CommandRun command(ServerLevel level, BlockPos pos, int permission) {
        var server = level.getServer();
        List<String> output = new ArrayList<>();
        var source = server.createCommandSourceStack().withSource(new OutputCapture(output)).withLevel(level)
                .withPermission(permission);
        int result = server.getCommands().performPrefixedCommand(source,
                "sheeper lava_portal %d %d %d".formatted(pos.getX(), pos.getY(), pos.getZ()));
        return new CommandRun(result, output);
    }

    private static void touch(TestPlayer player, Vec3 position) {
        player.standAt(position);
        player.move(MoverType.SELF, Vec3.ZERO);
    }

    /** Result of a command and the messages it sent, including the details of an unexpected exception. */
    private record CommandRun(int result, List<String> output) {
        @Override
        public String toString() {
            return "result " + result + ", output " + output;
        }
    }

    /** Collects the messages that a command sends to its source. */
    private record OutputCapture(List<String> output) implements CommandSource {
        @Override
        public void sendSystemMessage(Component message) {
            // Unexpected exceptions only show their message in the hover text of "command.failed".
            String details = message.toFlatList().stream().map(part -> part.getStyle().getHoverEvent())
                    .filter(hover -> hover != null && hover.getValue(HoverEvent.Action.SHOW_TEXT) != null)
                    .map(hover -> " (" + hover.getValue(HoverEvent.Action.SHOW_TEXT).getString() + ")")
                    .collect(Collectors.joining());
            output.add(message.getString() + details);
        }

        @Override
        public boolean acceptsSuccess() {
            return true;
        }

        @Override
        public boolean acceptsFailure() {
            return true;
        }

        @Override
        public boolean shouldInformAdmins() {
            return false;
        }
    }
}
