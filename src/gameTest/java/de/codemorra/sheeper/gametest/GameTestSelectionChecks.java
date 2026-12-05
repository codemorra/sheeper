package de.codemorra.sheeper.gametest;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Supplier;

import de.codemorra.sheeper.gametest.SheeperGameTests.Scenario;

/**
 * Plain-Java checks of {@link GameTestSelection} against a fabricated catalog,
 * run by the Gradle task {@code checkGameTestTooling}. No Minecraft code runs.
 */
public final class GameTestSelectionChecks {
    private static final List<Scenario> CATALOG = List.of(
            scenario("lava_a", GameTestGroup.LAVA),
            scenario("lava_arena_b", GameTestGroup.LAVA, GameTestGroup.ARENA),
            scenario("arena_c", GameTestGroup.ARENA),
            scenario("portal_d", GameTestGroup.PORTAL));

    private GameTestSelectionChecks() {
    }

    private static Scenario scenario(String name, GameTestGroup... groups) {
        return new Scenario(name, context -> {
        }).in(groups);
    }

    private static void expectIds(List<String> expected, List<Scenario> actual, String message) {
        List<String> ids = actual.stream().map(Scenario::name).toList();
        if (!ids.equals(expected)) {
            throw new AssertionError(message + ": expected " + expected + ", got " + ids);
        }
    }

    private static void expectRejected(String fragment, Supplier<?> action) {
        try {
            action.get();
        } catch (IllegalArgumentException | IllegalStateException failure) {
            if (!failure.getMessage().contains(fragment)) {
                throw new AssertionError("Expected message containing '" + fragment + "', got: " + failure.getMessage());
            }
            return;
        }
        throw new AssertionError("Expected a rejection mentioning '" + fragment + "'");
    }

    public static void main(String[] arguments) throws IOException {
        expectIds(List.of("lava_a"), GameTestSelection.resolve(CATALOG, "lava_a", null), "short name");
        expectIds(List.of("lava_a"), GameTestSelection.resolve(CATALOG, "sheeper.lava_a", null), "full ID");
        expectIds(List.of("lava_a", "arena_c"), GameTestSelection.resolve(CATALOG, " arena_c , lava_a", null),
                "several tests are returned in catalog order");
        expectIds(List.of("lava_a", "lava_arena_b"), GameTestSelection.resolve(CATALOG, null, "lava"), "one group");
        expectIds(List.of("lava_arena_b", "arena_c", "portal_d"),
                GameTestSelection.resolve(CATALOG, null, "arena,portal"), "several groups");
        expectIds(List.of("lava_a", "lava_arena_b", "arena_c"),
                GameTestSelection.resolve(CATALOG, "arena_c,sheeper.arena_c,lava_a", "lava,arena"),
                "overlapping tests and groups are scheduled once");

        expectRejected("No GameTests selected", () -> GameTestSelection.resolve(CATALOG, null, null));
        expectRejected("empty entries", () -> GameTestSelection.resolve(CATALOG, "", null));
        expectRejected("empty entries", () -> GameTestSelection.resolve(CATALOG, "lava_a,", null));
        expectRejected("empty entries", () -> GameTestSelection.resolve(CATALOG, null, " "));
        expectRejected("Unknown GameTest 'nope'", () -> GameTestSelection.resolve(CATALOG, "lava_a,nope", null));
        expectRejected("Unknown GameTest 'lava'", () -> GameTestSelection.resolve(CATALOG, "lava", null));
        expectRejected("Unknown GameTest group 'Lava'", () -> GameTestSelection.resolve(CATALOG, null, "Lava"));
        expectRejected("Valid groups: general", () -> GameTestSelection.resolve(CATALOG, "lava_a", "nope"));
        expectRejected("does not contain any GameTest", () -> GameTestSelection.resolve(CATALOG, null, "water"));

        Path directory = Files.createTempDirectory("gametest-selection");
        try {
            Path file = directory.resolve("selection.txt");
            Files.write(file, List.of("sheeper.portal_d", "sheeper.lava_a"), StandardCharsets.UTF_8);
            expectIds(List.of("lava_a", "portal_d"), GameTestSelection.load(CATALOG, file), "selection file");
            Files.write(file, List.of("sheeper.removed"), StandardCharsets.UTF_8);
            expectRejected("unregistered tests [sheeper.removed]", () -> GameTestSelection.load(CATALOG, file));
            Files.write(file, List.of(""), StandardCharsets.UTF_8);
            expectRejected("no tests", () -> GameTestSelection.load(CATALOG, file));
        } finally {
            try (var files = Files.walk(directory)) {
                files.sorted(java.util.Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
            }
        }
        System.out.println("GameTest selection checks passed.");
    }
}
