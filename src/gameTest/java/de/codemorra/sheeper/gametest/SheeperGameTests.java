package de.codemorra.sheeper.gametest;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import javax.xml.parsers.ParserConfigurationException;

import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GlobalTestReporter;
import net.minecraft.gametest.framework.JUnitLikeTestReporter;
import net.minecraft.gametest.framework.LogTestReporter;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.gametest.framework.TestReporter;
import net.minecraftforge.gametest.GameTestHolder;

/**
 * Registers required gameplay regressions in separate, sequential batches.
 * A run started by {@code verifySelectedGameTests} registers only its selection.
 * Each batch has one scene so settings and explosions cannot affect another
 * test.
 * The shared test_arena template is 24 x 9 x 24 blocks with a bedrock floor.
 */
@GameTestHolder("sheeper")
public final class SheeperGameTests {
    private static final int PREPARATION_TICKS = 100;
    /**
     * Extra time for scenes that use arenas. Before they start, the arenas of earlier tests must have
     * been cleaned up, which the scene's own timeout does not account for.
     */
    static final int ARENA_RELEASE_TICKS = 600;

    private SheeperGameTests() {
    }

    /**
     * A named behavioral contract, its maximum time in game ticks and the groups
     * that can select it.
     */
    public record Scenario(String name, int timeout, Consumer<GameTestContext> test, Set<GameTestGroup> groups) {
        public Scenario {
            // Enum order keeps listings stable.
            Set<GameTestGroup> ordered = EnumSet.noneOf(GameTestGroup.class);
            ordered.addAll(groups);
            groups = Collections.unmodifiableSet(ordered);
        }

        public Scenario(String name, int timeout, Consumer<GameTestContext> test) {
            this(name, timeout, test, Set.of());
        }

        public Scenario(String name, Consumer<GameTestContext> test) {
            this(name, 240, test);
        }

        /**
         * @return whether the scenario reserves arenas and therefore needs the registry of earlier tests
         *         to be released first
         */
        public boolean usesArenas() {
            return groups.contains(GameTestGroup.ARENA) || groups.contains(GameTestGroup.PORTAL);
        }

        /** @return the unique GameTest identifier registered with Minecraft */
        public String id() {
            return "sheeper." + name;
        }

        /**
         * Adds groups to the ones already assigned; the catalog requires at least one.
         *
         * @param additional groups to add
         * @return a copy that belongs to the union of all groups
         */
        public Scenario in(GameTestGroup... additional) {
            Set<GameTestGroup> union = new HashSet<>(groups);
            union.addAll(List.of(additional));
            return new Scenario(name, timeout, test, union);
        }
    }

    @GameTestGenerator
    public static Collection<TestFunction> suite() {
        // Only verifySelectedGameTests sets the selection file; every other run keeps the full suite.
        String selection = System.getProperty(GameTestSelection.FILE_PROPERTY);
        List<Scenario> scenarios = selection == null ? GameTestCatalog.scenarios()
                : GameTestSelection.load(GameTestCatalog.scenarios(), Path.of(selection));

        List<TestFunction> tests = scenarios.stream().map(scenario -> {
            String name = scenario.id();
            int waitTicks = scenario.usesArenas() ? ARENA_RELEASE_TICKS : 0;
            return new TestFunction(name, name, "sheeper:test_arena", scenario.timeout() + PREPARATION_TICKS + waitTicks,
                    0, true,
                    helper -> helper.startSequence()
                            .thenWaitUntil(() -> GameTestContext.requireReady(helper, scenario.usesArenas()))
                            .thenExecute(() -> {
                                GameTestContext context = new GameTestContext(helper, scenario.timeout() + PREPARATION_TICKS);
                                try {
                                    scenario.test().accept(context);
                                } catch (RuntimeException failure) {
                                    context.closeAfterFailure(failure);
                                    throw failure;
                                }
                            }));
        }).toList();
        try {
            Path directory = Path.of(System.getProperty("sheeper.gameTestReportDirectory"));
            Files.createDirectories(directory);
            Files.write(directory.resolve("expected-tests.txt"),
                    tests.stream().map(TestFunction::getTestName).toList(), StandardCharsets.UTF_8);
            GlobalTestReporter.replaceWith(new SuiteReporter(directory));
        } catch (IOException | ParserConfigurationException failure) {
            throw new IllegalStateException("Cannot initialize the GameTest result report", failure);
        }
        return tests;
    }

    /**
     * Retains console diagnostics and writes machine-readable results, including
     * failures.
     */
    private static final class SuiteReporter implements TestReporter {
        private final LogTestReporter log = new LogTestReporter();
        private final JUnitLikeTestReporter xml;
        private boolean finished;

        SuiteReporter(Path directory) throws ParserConfigurationException {
            xml = new JUnitLikeTestReporter(directory.resolve("results.xml").toFile());
        }

        @Override
        public void onTestFailed(GameTestInfo test) {
            GameTestContext.closeActive();
            log.onTestFailed(test);
            xml.onTestFailed(test);
            finish();
            test.getLevel().getServer().halt(false);
        }

        @Override
        public void onTestSuccess(GameTestInfo test) {
            log.onTestSuccess(test);
            xml.onTestSuccess(test);
        }

        @Override
        public void finish() {
            if (!finished) {
                finished = true;
                GameTestContext.closeActive();
                xml.finish();
            }
        }
    }
}
