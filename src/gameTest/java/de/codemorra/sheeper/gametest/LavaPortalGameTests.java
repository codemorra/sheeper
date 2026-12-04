package de.codemorra.sheeper.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.electronwill.nightconfig.core.CommentedConfig;
import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.event.SheeperArenaEvents;
import de.codemorra.sheeper.registry.ModBlocks;
import de.codemorra.sheeper.world.arena.ArenaSizeLimits;
import de.codemorra.sheeper.world.arena.ArenaSlots;
import de.codemorra.sheeper.world.arena.LavaArenaPortal;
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

/** Exercises the registered command, block contact and real player dimension transfers. */
final class LavaPortalGameTests {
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
        long seed = 42;
        var commands = context.level.getServer().getCommands();
        var source = context.level.getServer().createCommandSourceStack().withLevel(context.level)
                .withPermission(2).withSuppressedOutput();
        context.expect(LavaSheeperConfig.LAVA_TARGET_AREA.get() == 10000,
                "The default lava arena area must be 10000 blocks squared");
        var config = CommentedConfig.inMemory();
        LavaSheeperConfig.SPEC.correct(config);
        for (int candidate : List.of(2499, 2500, 10000, 20000, 20001, 40000)) {
            boolean inRange = candidate >= 2500 && candidate <= 20000;
            var parsed = commands.getDispatcher().parse("sheeper lava_preview %d %d".formatted(candidate, seed), source);
            boolean accepted = !parsed.getReader().canRead() && parsed.getExceptions().isEmpty();
            config.set("arena.targetArea", candidate);
            context.expect(accepted == inRange && ArenaSizeLimits.allows(candidate) == inRange
                    && LavaSheeperConfig.SPEC.isCorrect(config) == inRange,
                    "The config, preview command and arena selection must agree on area " + candidate);
        }
        context.expect(commands.performPrefixedCommand(source, "sheeper lava_preview 3000 42") == 1,
                "The preview command must stage inputs for the next new arena");
        context.set(LavaSheeperConfig.LAVA_TARGET_AREA, 2500);
        BlockPos entry = context.pos(8, 1, 12);
        BlockPos other = context.pos(17, 1, 12);
        context.level.setBlockAndUpdate(entry.west(), Blocks.DIAMOND_BLOCK.defaultBlockState());
        context.expect(command(context.level, entry, 2) == 0
                && context.level.getBlockState(entry.west()).is(Blocks.DIAMOND_BLOCK)
                && context.level.isEmptyBlock(entry), "A blocked portal command must preserve the site");
        context.level.removeBlock(entry.west(), false);
        context.expect(command(context.level, entry, 0) == 0 && context.level.isEmptyBlock(entry),
                "Only operators may create a lava portal");
        createPortal(context, entry);
        createPortal(context, other);

        Vec3 firstDeparture = Vec3.atBottomCenterOf(entry).add(0, 0, -0.23);
        Vec3 secondDeparture = Vec3.atBottomCenterOf(entry).add(0, 0, 0.23);
        TestPlayer first = context.player(context.level, firstDeparture);
        TestPlayer second = context.player(context.level, secondDeparture);
        TestPlayer third = context.player(context.level, Vec3.atBottomCenterOf(other));
        touch(first, firstDeparture);
        touch(second, secondDeparture);
        context.at(8, () -> touch(third, Vec3.atBottomCenterOf(other)));

        context.at(120, () -> {
            ServerLevel arenas = arenaLevel(context);
            ArenaSlots slots = ArenaSlots.get(arenas);
            var firstArena = slots.reservationForPortal(entry).orElseThrow();
            var otherArena = slots.reservationForPortal(other).orElseThrow();
            BlockPos arrival = first.blockPosition();
            context.expect(first.getLevel() == arenas && second.getLevel() == arenas && third.getLevel() == arenas
                    && first.position().equals(second.position()) && !first.position().equals(third.position())
                    && firstArena.slotId() != otherArena.slotId(),
                    "One entrance must share its arena and a second entrance must create a separate instance");
            context.expect(firstArena.targetArea() == 3000 && firstArena.seed() == 42 && otherArena.targetArea() == 2500,
                    "The staged preview must apply to one new arena, then the configured target area must apply");
            context.expect(!arenas.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                    && arenas.getBlockState(arrival.below()).is(Blocks.STONE)
                    && command(arenas, arrival, 2) == 0, "Arrival must be safe and entrances must be Overworld-only");
            TestPlayer breaker = context.player(12, 1, 9);
            context.expect(!breaker.gameMode.destroyBlock(entry.west())
                    && !context.level.destroyBlock(entry.above(), true)
                    && !context.level.setBlockAndUpdate(entry.east().above(2), Blocks.OBSIDIAN.defaultBlockState()),
                    "Every opening and frame block must be protected while the arena is occupied");
            touch(first, Vec3.atBottomCenterOf(arrival.south(3)));

            context.at(132, () -> {
                context.expect(first.getLevel() == context.level && !context.level.removeBlock(entry.east(), false),
                        "One remaining visitor must still protect the whole portal");
                touch(second, Vec3.atBottomCenterOf(arrival.south(3)));
            });
            context.at(146, () -> {
                context.expect(first.getLevel() == context.level && second.getLevel() == context.level
                        && first.position().equals(second.position())
                        && first.position().distanceToSqr(Vec3.atBottomCenterOf(entry)) <= 16,
                        "Both visitors must use the same safe Overworld return position");
                context.expect(!context.level.removeBlock(other.east(), false),
                        "Returning from one arena must leave the other occupied entrance protected");
            });
            context.at(165, () -> touch(first, firstDeparture));
            context.at(180, () -> {
                context.expect(first.getLevel() == arenas && first.blockPosition().equals(arrival)
                        && slots.reservationForPortal(entry).orElseThrow().equals(firstArena),
                        "Re-entry must preserve the same instance and layout");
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
        context.at(100, () -> {
            ServerLevel arena = player.getLevel();
            ArenaSlots slots = ArenaSlots.get(arenasOrFail(context, arena));
            var original = slots.reservationForPortal(entry).orElseThrow();
            var savedPosition = player.position();
            CompoundTag restored = saveAndDisconnect(context, player);
            TestPlayer stillReserved = new TestPlayer(arena, savedPosition, player.getGameProfile());
            stillReserved.load(restored);
            context.attachPlayer(stillReserved);
            SheeperArenaEvents.onLogin(new PlayerEvent.PlayerLoggedInEvent(stillReserved));
            context.expect(stillReserved.getLevel() == arena && stillReserved.position().equals(savedPosition),
                    "A player must reconnect inside a still-reserved arena");
            context.disconnectPlayer(stillReserved);

            context.expect(context.level.setBlockAndUpdate(entry, Blocks.OBSIDIAN.defaultBlockState()),
                    "A player who has logged out must no longer protect their portal");
            context.at(125, () -> context.expect(
                    context.level.getBlockState(entry).is(Blocks.OBSIDIAN)
                            && context.level.isEmptyBlock(entry.above()) && context.level.isEmptyBlock(entry.east())
                            && slots.state(original).map(state -> state == ArenaSlots.State.RELEASING).orElse(true),
                    "Abandonment must preserve the replacement block and retire the other portal members"));
            context.at(390, () -> {
                context.expect(slots.state(original).isEmpty(), "An abandoned arena must become reusable");
                context.level.removeBlock(entry, false);
                createPortal(context, entry);
                TestPlayer newVisitor = context.player(context.level, departure);
                touch(newVisitor, departure);
                context.at(510, () -> {
                    var current = slots.reservationForPortal(entry).orElseThrow();
                    context.expect(newVisitor.getLevel() == arena && current.slotId() == original.slotId()
                            && !current.id().equals(original.id()), "The same site and cell must support a new visit");
                    TestPlayer oldVisitor = new TestPlayer(arena, savedPosition, player.getGameProfile());
                    oldVisitor.load(restored);
                    context.attachPlayer(oldVisitor);
                    SheeperArenaEvents.onLogin(new PlayerEvent.PlayerLoggedInEvent(oldVisitor));
                    context.expect(oldVisitor.getLevel() == context.level
                            && oldVisitor.position().distanceToSqr(departure) <= 16,
                            "A stale visitor must return safely instead of entering the new reservation");
                    context.pass();
                });
            });
        });
    }

    private static void deathReturn(GameTestContext context) {
        context.set(LavaSheeperConfig.LAVA_TARGET_AREA, 2500);
        BlockPos entry = context.pos(12, 1, 12);
        createPortal(context, entry);
        TestPlayer player = context.player(context.level, Vec3.atBottomCenterOf(entry));
        touch(player, player.position());
        context.at(100, () -> {
            ServerLevel arena = arenasOrFail(context, player.getLevel());
            ArenaSlots slots = ArenaSlots.get(arena);
            var reservation = slots.reservationForPortal(entry).orElseThrow();
            player.setHealth(0);
            context.disconnectPlayer(player);
            TestPlayer respawned = context.attachPlayer(new TestPlayer(context.level, context.point(6, 1, 6),
                    player.getGameProfile()));
            SheeperArenaEvents.onClone(new PlayerEvent.Clone(respawned, player, true));
            SheeperArenaEvents.onRespawn(new PlayerEvent.PlayerRespawnEvent(respawned, false));
            context.expect(respawned.getLevel() == context.level
                    && respawned.position().distanceToSqr(Vec3.atBottomCenterOf(entry)) <= 16
                    && slots.reservationForPortal(entry).orElseThrow().equals(reservation),
                    "Death and respawn must return the player safely while preserving the arena");
            context.pass();
        });
    }

    private static ServerLevel arenaLevel(GameTestContext context) {
        return context.level.getServer().getLevel(SheeperArenas.DIMENSION);
    }

    private static ServerLevel arenasOrFail(GameTestContext context, ServerLevel level) {
        context.expect(level == arenaLevel(context), "The player must have reached the arena before testing return");
        return level;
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
        context.expect(command(context.level, entry, 2) == 1
                && context.level.getBlockState(entry).is(ModBlocks.LAVA_PORTAL.get())
                && context.level.getBlockState(entry.above()).is(ModBlocks.LAVA_PORTAL.get()),
                "The registered command must create a two-block entrance");
    }

    private static int command(ServerLevel level, BlockPos pos, int permission) {
        var server = level.getServer();
        var source = server.createCommandSourceStack().withLevel(level).withPermission(permission).withSuppressedOutput();
        return server.getCommands().performPrefixedCommand(source,
                "sheeper lava_portal %d %d %d".formatted(pos.getX(), pos.getY(), pos.getZ()));
    }

    private static void touch(TestPlayer player, Vec3 position) {
        player.standAt(position);
        player.move(MoverType.SELF, Vec3.ZERO);
    }
}
