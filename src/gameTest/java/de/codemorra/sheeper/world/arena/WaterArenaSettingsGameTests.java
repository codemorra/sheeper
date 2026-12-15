package de.codemorra.sheeper.world.arena;

import java.util.List;

import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import de.codemorra.sheeper.gametest.TestPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.LiteralContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Covers the water arena's captured settings: their persistence and the code that recreates the arena. */
public final class WaterArenaSettingsGameTests {
    private WaterArenaSettingsGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("water_arena_settings_survive_reload",
                WaterArenaSettingsGameTests::surviveReload));
        tests.add(new SheeperGameTests.Scenario("arena_seed_command_adds_the_water_depth",
                WaterArenaSettingsGameTests::seedCommandAddsTheDepth));
    }

    private static void surviveReload(GameTestContext context) {
        ServerLevel arenas = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        WaterArenaSettings settings = new WaterArenaSettings(WaterArenaVariant.REEF, 23, 35);
        var reservation = ArenaSlots.get(arenas).reserve(arenas, context.pos(5, 1, 5), settings,
                ArenaSizeLimits.MIN_AREA, 17, "").orElseThrow();

        ArenaSlots resumed = SavedArenaSlots.reload(arenas, checkpoint -> {
        });
        var reloaded = resumed.reservationForPortal(reservation.portal()).orElse(null);
        context.expect(reloaded != null && settings.equals(reloaded.settings()),
                "The layout and depth must survive a restart: " + (reloaded == null ? null : reloaded.settings()));

        // A depth outside the bounds leaves the saved registry unreadable instead of building another arena.
        CompoundTag damaged = resumed.save(new CompoundTag());
        SavedArenaSlots.slot(damaged, reservation).putInt("WaterDepth", WaterDepthSettings.MAX_DEPTH + 1);
        context.expect(!ArenaSlots.load(damaged).isReadable(),
                "A saved depth outside the bounds must make the saved registry unreadable");
        context.pass();
    }

    private static void seedCommandAddsTheDepth(GameTestContext context) {
        ServerLevel arenas = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        // Entered without area and depth, so the report must add both as the arena was created.
        ArenaCode code = ArenaCode.parse("Reef").code();
        var reservation = ArenaSlots.get(arenas).reserve(arenas, context.pos(5, 1, 5),
                new WaterArenaSettings(WaterArenaVariant.REEF, 23, 0), ArenaSizeLimits.MIN_AREA, code.seed(),
                code.canonical()).orElseThrow();
        TestPlayer visitor = context.player(arenas, Vec3.atBottomCenterOf(reservation.origin().offset(
                reservation.settings().template(reservation.targetArea(), code.seed()).arrival())));

        context.expect(ArenaSeedGameTests.run(visitor) == 1, "The command must succeed inside a water arena");
        List<TranslatableContents> lines = ArenaSeedGameTests.translatables(visitor.messages);
        String expected = "Reef@" + ArenaSizeLimits.MIN_AREA + "@23";
        context.expect(ArenaSeedGameTests.argument(lines, "command.sheeper.seed.code") instanceof Component copy
                && copy.getContents() instanceof LiteralContents shown && shown.text().equals(expected),
                "The report must offer the entered text with area and depth as code, " + expected + ": " + lines);
        context.pass();
    }
}
