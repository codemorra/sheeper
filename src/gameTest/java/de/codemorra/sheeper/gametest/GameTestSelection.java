package de.codemorra.sheeper.gametest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import de.codemorra.sheeper.gametest.SheeperGameTests.Scenario;

/**
 * Resolves a requested selection of GameTests against the catalog. The Gradle
 * task {@code resolveGameTestSelection} runs {@link #main} before the server
 * starts; the server then registers only the resolved tests.
 */
public final class GameTestSelection {
    /** System property naming the file with the selected full test IDs. */
    public static final String FILE_PROPERTY = "sheeper.gameTestSelection";
    private static final String TESTS_OPTION = "--tests=";
    private static final String GROUPS_OPTION = "--groups=";

    private GameTestSelection() {
    }

    /**
     * Resolves test names and groups to the union of all matching tests.
     *
     * @param catalog all required tests
     * @param tests   comma-separated test names (short name or full ID), or {@code null} if absent
     * @param groups  comma-separated group IDs, or {@code null} if absent
     * @return the selected tests once each, in catalog order
     * @throws IllegalArgumentException if nothing is selected, a value is empty or
     *                                  an entry is unknown
     */
    public static List<Scenario> resolve(List<Scenario> catalog, String tests, String groups) {
        if (tests == null && groups == null) {
            throw new IllegalArgumentException(
                    "No GameTests selected. Use -PgameTest=<tests> and/or -PgameTestGroups=<groups>.");
        }
        List<String> names = split("gameTest", tests);
        List<String> groupIds = split("gameTestGroups", groups);
        List<String> problems = new ArrayList<>();
        Set<Scenario> selected = new LinkedHashSet<>();
        for (String name : names) {
            Optional<Scenario> match = catalog.stream()
                    .filter(scenario -> scenario.id().equals(name) || scenario.name().equals(name)).findFirst();
            match.ifPresentOrElse(selected::add, () -> problems.add("Unknown GameTest '" + name + "'"));
        }
        for (String id : groupIds) {
            Optional<GameTestGroup> group = Arrays.stream(GameTestGroup.values())
                    .filter(candidate -> candidate.id().equals(id)).findFirst();
            group.ifPresentOrElse(
                    found -> catalog.stream().filter(scenario -> scenario.groups().contains(found))
                            .forEach(selected::add),
                    () -> problems.add("Unknown GameTest group '" + id + "'. Valid groups: "
                            + Arrays.stream(GameTestGroup.values()).map(GameTestGroup::id)
                                    .collect(Collectors.joining(", "))));
        }
        if (!problems.isEmpty()) {
            throw new IllegalArgumentException(
                    String.join("; ", problems) + ". Run './gradlew listGameTests' for all tests and groups.");
        }
        if (selected.isEmpty()) {
            throw new IllegalArgumentException("The selection does not contain any GameTest.");
        }
        return catalog.stream().filter(selected::contains).toList();
    }

    /**
     * Restricts the catalog to the tests listed in a resolved selection file.
     *
     * @param catalog all required tests
     * @param file    file with one full test ID per line
     * @return the listed tests, in catalog order
     * @throws IllegalStateException if the file is empty or lists an unregistered test
     */
    public static List<Scenario> load(List<Scenario> catalog, Path file) {
        List<String> ids;
        try {
            ids = Files.readAllLines(file, StandardCharsets.UTF_8).stream().filter(line -> !line.isBlank()).toList();
        } catch (IOException failure) {
            throw new UncheckedIOException("Cannot read the GameTest selection " + file, failure);
        }
        Set<String> unknown = new LinkedHashSet<>(ids);
        catalog.forEach(scenario -> unknown.remove(scenario.id()));
        if (ids.isEmpty() || !unknown.isEmpty()) {
            throw new IllegalStateException("Invalid GameTest selection " + file + ": "
                    + (ids.isEmpty() ? "no tests" : "unregistered tests " + unknown));
        }
        return catalog.stream().filter(scenario -> ids.contains(scenario.id())).toList();
    }

    private static List<String> split(String parameter, String value) {
        if (value == null) {
            return List.of();
        }
        List<String> entries = Arrays.stream(value.split(",", -1)).map(String::trim).toList();
        if (entries.stream().anyMatch(String::isEmpty)) {
            throw new IllegalArgumentException("-P" + parameter + " must be a comma-separated list without empty entries, got '"
                    + value + "'.");
        }
        return entries;
    }

    /**
     * Resolves the selection given as {@code --tests=...} and/or {@code --groups=...},
     * prints it and writes the full IDs to the file given as first argument.
     * Exits with status 1 and a message on stderr for an invalid selection.
     */
    public static void main(String[] arguments) throws IOException {
        String tests = null;
        String groups = null;
        for (String argument : Arrays.asList(arguments).subList(1, arguments.length)) {
            if (argument.startsWith(TESTS_OPTION)) {
                tests = argument.substring(TESTS_OPTION.length());
            } else if (argument.startsWith(GROUPS_OPTION)) {
                groups = argument.substring(GROUPS_OPTION.length());
            }
        }
        List<Scenario> catalog = GameTestCatalog.scenarios();
        List<Scenario> selected;
        try {
            selected = resolve(catalog, tests, groups);
        } catch (IllegalArgumentException failure) {
            System.err.println(failure.getMessage());
            System.exit(1);
            return;
        }
        Path file = Path.of(arguments[0]);
        Files.createDirectories(file.toAbsolutePath().getParent());
        Files.write(file, selected.stream().map(Scenario::id).toList(), StandardCharsets.UTF_8);
        System.out.println("Selected " + selected.size() + " of " + catalog.size() + " GameTests:");
        selected.forEach(scenario -> System.out.println("  " + scenario.id()));
    }
}
