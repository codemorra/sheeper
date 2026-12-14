package de.codemorra.sheeper.world.arena;

import java.util.List;

import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import de.codemorra.sheeper.gametest.TestPlayer;
import de.codemorra.sheeper.network.ArenaBoundaryPacket;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Covers the weather stage of a lightning arena: its saved form, its way to the client and its command. */
public final class LightningArenaWeatherGameTests {
    private LightningArenaWeatherGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("lightning_arena_weather_survives_reload",
                LightningArenaWeatherGameTests::survivesReload));
        tests.add(new SheeperGameTests.Scenario("lightning_arena_weather_command_needs_an_operator_in_the_arena",
                LightningArenaWeatherGameTests::command));
    }

    private static void survivesReload(GameTestContext context) {
        ServerLevel arenas = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(arenas);
        var reservation = reserveLightning(context, arenas, slots);
        context.expect(slots.weather(reservation).orElseThrow() == LightningArenaWeather.SUNNY,
                "A new lightning arena must start sunny");
        context.expect(slots.setWeather(reservation, LightningArenaWeather.STORM),
                "Setting the stage of a reserved arena must succeed");

        // Every player in the arena receives the stage and the layout with the boundary.
        TestPlayer visitor = context.player(arenas, arrival(reservation));
        ArenaBoundaryPacket packet = ArenaBoundaryPacket.capture(visitor);
        context.expect(packet.boundary() != null && packet.weather() == LightningArenaWeather.STORM
                && packet.layout() == LightningArenaVariant.FOREST,
                "The boundary packet must carry the arena's stage and layout: " + packet);

        ArenaSlots resumed = SavedArenaSlots.reload(arenas, checkpoint -> {
        });
        context.expect(resumed.weather(reservation).orElse(null) == LightningArenaWeather.STORM,
                "The stage must survive a restart: " + resumed.weather(reservation));

        // An unknown stage leaves the saved registry unreadable instead of silently resetting the arena.
        CompoundTag damaged = resumed.save(new CompoundTag());
        SavedArenaSlots.slot(damaged, reservation).putString("Weather", "hail");
        context.expect(!ArenaSlots.load(damaged).isReadable(),
                "An unknown saved stage must make the saved registry unreadable");
        context.pass();
    }

    private static void command(GameTestContext context) {
        ServerLevel arenas = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(arenas);
        var lightning = reserveLightning(context, arenas, slots);
        var lava = slots.reserve(arenas, context.pos(9, 1, 5),
                new LavaArenaSettings(LavaArenaVariant.MOUNTAINS, LavaTerrain.craterOnly(20)),
                ArenaSizeLimits.MIN_AREA, 11, "").orElseThrow();
        TestPlayer visitor = context.player(arenas, arrival(lightning));
        TestPlayer lavaVisitor = context.player(arenas, arrival(lava));
        TestPlayer outsider = context.player(context.level, Vec3.atBottomCenterOf(context.pos(3, 1, 3)));

        context.expect(run(visitor.createCommandSourceStack(), "storm") == 0
                && slots.weather(lightning).orElseThrow() == LightningArenaWeather.SUNNY,
                "Players without operator rights must not change the stage");
        context.expect(run(operator(visitor), "storm") == 1
                && slots.weather(lightning).orElseThrow() == LightningArenaWeather.STORM,
                "An operator in the lightning arena must set its stage");
        visitor.messages.clear();
        context.expect(run(operator(visitor), null) == LightningArenaWeather.STORM.ordinal() + 1
                && reports(visitor, "command.sheeper.arena.weather.query"),
                "An operator in the lightning arena must get its stage reported: " + visitor.messages);

        context.expect(run(operator(lavaVisitor), "rain") == 0
                && reports(lavaVisitor, "command.sheeper.arena.weather.outside"),
                "The command must refuse an arena of another element: " + lavaVisitor.messages);
        context.expect(run(operator(outsider), null) == 0 && reports(outsider, "command.sheeper.arena.weather.outside"),
                "The command must refuse a player outside the arenas: " + outsider.messages);
        context.expect(slots.weather(lightning).orElseThrow() == LightningArenaWeather.STORM,
                "Refused commands must leave the stage unchanged");
        context.pass();
    }

    private static ArenaSlots.Reservation reserveLightning(GameTestContext context, ServerLevel arenas,
            ArenaSlots slots) {
        // Without water, so the small layout generates quickly.
        return slots.reserve(arenas, context.pos(5, 1, 5), new LightningArenaSettings(LightningArenaVariant.FOREST, 0),
                ArenaSizeLimits.MIN_AREA, 7, "").orElseThrow();
    }

    private static Vec3 arrival(ArenaSlots.Reservation reservation) {
        return Vec3.atBottomCenterOf(reservation.origin().offset(
                reservation.settings().template(reservation.targetArea(), reservation.seed()).arrival()));
    }

    private static CommandSourceStack operator(TestPlayer player) {
        return player.createCommandSourceStack().withPermission(2);
    }

    /** Runs the weather command: with a stage it sets it, without one it reports it. */
    private static int run(CommandSourceStack source, String stage) {
        String command = stage == null ? "sheeper arena weather" : "sheeper arena weather " + stage;
        return source.getServer().getCommands().performPrefixedCommand(source, command);
    }

    private static boolean reports(TestPlayer player, String key) {
        return player.messages.stream().anyMatch(message -> contains(message, key));
    }

    /** Failures arrive as a styled sibling of an empty message, so the siblings are searched too. */
    private static boolean contains(Component component, String key) {
        return component.getContents() instanceof TranslatableContents translatable && translatable.getKey().equals(key)
                || component.getSiblings().stream().anyMatch(sibling -> contains(sibling, key));
    }
}
