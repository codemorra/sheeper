package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.List;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import de.codemorra.sheeper.gametest.TestPlayer;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.LiteralContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Covers {@code /sheeper seed}. */
public final class ArenaSeedGameTests {
    private ArenaSeedGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("arena_seed_command_reports_the_arena",
                ArenaSeedGameTests::reportsTheArena));
    }

    private static void reportsTheArena(GameTestContext context) {
        ServerLevel arenas = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        // Stored with a random layout, so the report must name the layout the arena was created with.
        long seed = "Vulkan".hashCode();
        var reservation = ArenaSlots.get(arenas).reserve(arenas, context.pos(5, 1, 5),
                new LavaArenaSettings(LavaArenaVariant.MOUNTAINS, LavaTerrain.craterOnly(20)),
                2500, seed, "Vulkan@2500@random@0@20@-@0").orElseThrow();
        // Ordinary players without operator rights may use the command.
        TestPlayer visitor = context.player(arenas, Vec3.atBottomCenterOf(
                reservation.origin().offset(reservation.settings().template(reservation.targetArea(), seed).arrival())));
        TestPlayer outsider = context.player(context.level, Vec3.atBottomCenterOf(context.pos(3, 1, 3)));

        context.expect(run(visitor) == 1, "The command must succeed inside an arena");
        List<TranslatableContents> lines = translatables(visitor.messages);
        context.expect(argument(lines, "command.sheeper.seed.header") instanceof Component element
                && element.getContents() instanceof TranslatableContents name && name.getKey().equals("element.sheeper.lava"),
                "The report must name the Lava element: " + lines);
        context.expect(Long.valueOf(seed).equals(argument(lines, "command.sheeper.seed.seed")),
                "The report must give the seed: " + lines);
        // The copyable text keeps the entered text and must recreate the arena: same seed, same area.
        context.expect(argument(lines, "command.sheeper.seed.code") instanceof Component copy
                && copy.getContents() instanceof LiteralContents shown && shown.text().equals("Vulkan@2500@mountains@0@20@-@0"),
                "The report must offer the entered seed with every value of the arena as code: " + lines);
        context.expect(argument(lines, "command.sheeper.seed.code") instanceof Component copy
                && copy.getContents() instanceof LiteralContents text
                && copy.getStyle().getClickEvent() != null
                && copy.getStyle().getClickEvent().getAction() == ClickEvent.Action.COPY_TO_CLIPBOARD
                && copy.getStyle().getClickEvent().getValue().equals(text.text())
                && reproduces(text.text(), reservation),
                "The report must offer a code to copy that recreates the arena: " + lines);

        context.expect(run(outsider) == 0
                && find(translatables(outsider.messages), "command.sheeper.seed.outside") != null,
                "The command must say that the player is not in an arena");
        context.pass();
    }

    /** Returns whether a code text gives the reservation's seed, area and every value it was built with. */
    static boolean reproduces(String text, ArenaSlots.Reservation reservation) {
        ArenaPortalBlock.Type element = ArenaPortalBlock.Type.byElement(reservation.element()).orElseThrow();
        ArenaCode code = ArenaCode.parse(text, ArenaCodes.defaults(element, "0"), ArenaCodes.layoutTokens(element))
                .code();
        // The layout is named in the code, so the value of the layout draw does not matter.
        return code != null && code.seed() == reservation.seed() && code.area() == reservation.targetArea()
                && ArenaCodes.settings(code, 0).equals(reservation.settings());
    }

    static int run(TestPlayer player) {
        return player.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack(), "sheeper seed");
    }

    /** Collects the translatable parts of messages, including their siblings, in order. */
    static List<TranslatableContents> translatables(List<Component> messages) {
        List<TranslatableContents> found = new ArrayList<>();
        messages.forEach(message -> collect(message, found));
        return found;
    }

    private static void collect(Component component, List<TranslatableContents> found) {
        if (component.getContents() instanceof TranslatableContents translatable) {
            found.add(translatable);
        }
        component.getSiblings().forEach(sibling -> collect(sibling, found));
    }

    private static TranslatableContents find(List<TranslatableContents> lines, String key) {
        return lines.stream().filter(line -> line.getKey().equals(key)).findFirst().orElse(null);
    }

    static Object argument(List<TranslatableContents> lines, String key) {
        TranslatableContents line = find(lines, key);
        return line == null || line.getArgs().length == 0 ? null : line.getArgs()[0];
    }
}
