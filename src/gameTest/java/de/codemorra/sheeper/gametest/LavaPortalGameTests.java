package de.codemorra.sheeper.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.electronwill.nightconfig.core.CommentedConfig;
import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.registry.ModBlocks;
import de.codemorra.sheeper.world.arena.ArenaSizeLimits;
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

/** Exercises the registered command, block contact and real player dimension transfers. */
final class LavaPortalGameTests {
    private LavaPortalGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("lava_portal_shared_round_trip", LavaPortalGameTests::sharedRoundTrip));
        tests.add(new SheeperGameTests.Scenario("lava_portal_restores_saved_return", LavaPortalGameTests::savedReturn));
    }

    private static void sharedRoundTrip(GameTestContext context) {
        int area = LavaSheeperConfig.LAVA_TARGET_AREA.get();
        long seed = context.level.getSeed();
        var commands = context.level.getServer().getCommands();
        var source = context.level.getServer().createCommandSourceStack().withLevel(context.level)
                .withPermission(2).withSuppressedOutput();
        context.expect(area == 10000, "The default lava arena area must be 10000 blocks squared");
        var config = CommentedConfig.inMemory();
        LavaSheeperConfig.SPEC.correct(config);
        for (int candidate : List.of(2499, 2500, 10000, 20000, 20001, 40000)) {
            boolean inRange = candidate >= 2500 && candidate <= 20000;
            var parsed = commands.getDispatcher().parse("sheeper lava_preview %d %d".formatted(candidate, seed), source);
            // Parsing checks the command range independently of the world's existing selection.
            boolean accepted = !parsed.getReader().canRead() && parsed.getExceptions().isEmpty();
            config.set("arena.targetArea", candidate);
            context.expect(accepted == inRange && ArenaSizeLimits.allows(candidate) == inRange
                    && LavaSheeperConfig.SPEC.isCorrect(config) == inRange,
                    "The config, preview command and arena selection must agree on area " + candidate);
        }
        context.expect(commands.performPrefixedCommand(source, "sheeper lava_preview %d %d".formatted(area, seed)) == 1
                && commands.performPrefixedCommand(source, "sheeper lava_preview %d %d".formatted(area, seed + 1)) == 0,
                "The preview command must keep a world's original area and seed selection");
        BlockPos entry = context.pos(12, 1, 12);
        context.level.setBlockAndUpdate(entry.west(), Blocks.DIAMOND_BLOCK.defaultBlockState());
        context.expect(command(context.level, entry, 2) == 0
                && context.level.getBlockState(entry.west()).is(Blocks.DIAMOND_BLOCK)
                && context.level.isEmptyBlock(entry), "A blocked portal command must preserve the site");
        context.level.removeBlock(entry.west(), false);
        context.expect(command(context.level, entry, 0) == 0 && context.level.isEmptyBlock(entry),
                "Only operators may create a lava portal");
        createPortal(context, entry);

        Vec3 firstDeparture = Vec3.atBottomCenterOf(entry).add(0, 0, -0.23);
        Vec3 secondDeparture = Vec3.atBottomCenterOf(entry).add(0, 0, 0.23);
        TestPlayer first = context.player(context.level, firstDeparture);
        TestPlayer second = context.player(context.level, secondDeparture);
        touch(first, firstDeparture);
        touch(second, secondDeparture);

        var arena = SheeperArenas.lava(context.level.getServer().getLevel(SheeperArenas.DIMENSION));
        Vec3 arrival = Vec3.atBottomCenterOf(arena.arrival());
        Vec3 exit = Vec3.atBottomCenterOf(arena.arrival().south(3));
        BlockPos floorMarker = arena.arrival().east(3).below();
        context.at(8, () -> {
            ServerLevel level = first.getLevel();
            context.expect(level.dimension().equals(SheeperArenas.DIMENSION) && second.getLevel() == level,
                    "Both players must arrive in the same dimension through one portal");
            context.expect(!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                    && first.position().equals(arrival) && second.position().equals(arrival)
                    && level.getBlockState(arena.arrival().below()).is(Blocks.STONE),
                    "Both players must arrive on the safe platform with mob griefing disabled");
            context.expect(command(level, arena.arrival(), 2) == 0,
                    "The entrance command must be restricted to the overworld");
            level.setBlockAndUpdate(floorMarker, Blocks.BASALT.defaultBlockState());
        });
        context.at(20, () -> {
            touch(second, exit);
            touch(first, exit);
        });
        context.at(34, () -> {
            context.expect(first.getLevel() == context.level && second.getLevel() == context.level
                    && first.position().equals(firstDeparture) && second.position().equals(secondDeparture),
                    "Both players must stay at their own departure position after returning");
            first.standAt(firstDeparture.add(0, 0, -1));
        });
        context.at(47, () -> touch(first, firstDeparture));
        context.at(55, () -> {
            ServerLevel level = first.getLevel();
            context.expect(level.dimension().equals(SheeperArenas.DIMENSION) && first.position().equals(arrival),
                    "The same entrance must still work on a second visit");
            context.expect(level.getBlockState(floorMarker).is(Blocks.BASALT),
                    "Opening the same arena again must preserve completed terrain");
            level.setBlockAndUpdate(floorMarker, Blocks.STONE.defaultBlockState());
            context.pass();
        });
    }

    private static void savedReturn(GameTestContext context) {
        BlockPos entry = context.pos(12, 1, 12);
        createPortal(context, entry);
        Vec3 departure = Vec3.atBottomCenterOf(entry);
        TestPlayer player = context.player(context.level, departure);
        player.setYRot(37);
        touch(player, departure);
        context.at(15, () -> {
            ServerLevel arena = player.getLevel();
            context.expect(arena.dimension().equals(SheeperArenas.DIMENSION),
                    "The player must enter the lava arena before saving");
            Path file = context.level.getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR)
                    .resolve(player.getStringUUID() + ".dat");
            CompoundTag restored;
            try {
                Files.createDirectories(file.getParent());
                NbtIo.writeCompressed(player.saveWithoutId(new CompoundTag()), file.toFile());
                context.disconnectPlayer(player);
                restored = NbtIo.readCompressed(file.toFile());
                Files.delete(file);
            } catch (IOException failure) {
                throw new IllegalStateException("Cannot reload the saved portal player", failure);
            }
            TestPlayer rejoined = new TestPlayer(arena, player.position(), player.getGameProfile());
            rejoined.load(restored);
            context.attachPlayer(rejoined);

            context.level.setBlockAndUpdate(entry, Blocks.OBSIDIAN.defaultBlockState());
            touch(rejoined, Vec3.atBottomCenterOf(SheeperArenas.lava(arena).arrival().south(3)));
            context.at(23, () -> {
                context.expect(rejoined.getLevel() == context.level
                        && rejoined.position().distanceToSqr(departure) > 0
                        && rejoined.position().distanceToSqr(departure) <= 16,
                        "A reloaded player must land near their own entrance when the exact return is blocked");
                context.near(rejoined.getYRot(), 37, "The return must restore the saved yaw");
                context.pass();
            });
        });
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
