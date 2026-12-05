package de.codemorra.sheeper.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.w3c.dom.Element;
import org.xml.sax.SAXException;

import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;

/** Guards that one run records every failure instead of stopping at the first one. */
final class ReportingGameTests {
    private ReportingGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("gametest_reporter_records_every_failure",
                ReportingGameTests::recordsEveryFailure).in(GameTestGroup.GENERAL));
    }

    private static void recordsEveryFailure(GameTestContext context) {
        Path directory = null;
        try {
            directory = Files.createTempDirectory("gametest-reporter");
            int[] closedScenes = { 0 };
            SuiteReporter reporter = new SuiteReporter(directory, () -> closedScenes[0]++);

            // The reporter of this very suite is not touched. A separate one is fed with results that
            // Minecraft never produced; their failures appear in the log as reporter_check_*.
            reporter.onTestFailed(result(context.level, "reporter_check_first", new RuntimeException("first failure")));
            reporter.onTestSuccess(result(context.level, "reporter_check_second", null));
            reporter.onTestFailed(result(context.level, "reporter_check_third", new RuntimeException("third failure")));
            context.expect(context.level.getServer().isRunning(), "A failed test must not stop the server");
            reporter.finish();
            reporter.finish();

            var cases = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(directory.resolve("results.xml").toFile()).getElementsByTagName("testcase");
            context.expect(cases.getLength() == 3, "Every result must be reported, got " + cases.getLength());
            String reported = "";
            for (int index = 0; index < cases.getLength(); index++) {
                Element testCase = (Element) cases.item(index);
                var failures = testCase.getElementsByTagName("failure");
                reported += testCase.getAttribute("name") + (failures.getLength() == 0 ? " passed; "
                        : " failed: " + ((Element) failures.item(0)).getAttribute("message") + "; ");
            }
            context.expect(reported.equals("sheeper.reporter_check_first failed: first failure; "
                    + "sheeper.reporter_check_second passed; sheeper.reporter_check_third failed: third failure; "),
                    "Both failures must be reported with their message: " + reported);
            context.expect(closedScenes[0] == 3, "Every failure and the end of the run must close the open scene");
        } catch (IOException | ParserConfigurationException | SAXException failure) {
            throw new IllegalStateException("Cannot check the GameTest report", failure);
        } finally {
            delete(directory);
        }
        context.pass();
    }

    private static GameTestInfo result(ServerLevel level, String name, RuntimeException error) {
        TestFunction function = new TestFunction("reporter", "sheeper." + name, "sheeper:test_arena", 20, 0, true,
                helper -> {
                });
        // An unstarted GameTestInfo cannot finish, so the two values the reporter reads are provided.
        return new GameTestInfo(function, Rotation.NONE, level) {
            @Override
            public Throwable getError() {
                return error;
            }

            @Override
            public long getRunTime() {
                return 1000;
            }
        };
    }

    private static void delete(Path directory) {
        if (directory == null) {
            return;
        }
        try (var files = Files.walk(directory)) {
            files.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot remove " + directory, failure);
        }
    }
}
