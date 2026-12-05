package de.codemorra.sheeper.gametest;

import java.nio.file.Path;

import javax.xml.parsers.ParserConfigurationException;

import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.JUnitLikeTestReporter;
import net.minecraft.gametest.framework.LogTestReporter;
import net.minecraft.gametest.framework.TestReporter;

/**
 * Retains console diagnostics and writes machine-readable results, including failures.
 * <p>
 * A failed test is only recorded. The server keeps running until every scheduled test has finished,
 * so one run reports all failures; the Gradle verification evaluates the complete report and fails
 * if a single test failed, is missing or did not finish.
 */
final class SuiteReporter implements TestReporter {
    private final LogTestReporter log = new LogTestReporter();
    private final JUnitLikeTestReporter xml;
    private final Runnable closeScene;
    private boolean finished;

    /**
     * @param directory  receives {@code results.xml}
     * @param closeScene releases the settings and arenas of the scene that is still open, so a failed
     *                   test cannot influence the tests after it
     * @throws ParserConfigurationException if the XML writer cannot be created
     */
    SuiteReporter(Path directory, Runnable closeScene) throws ParserConfigurationException {
        xml = new JUnitLikeTestReporter(directory.resolve("results.xml").toFile());
        this.closeScene = closeScene;
    }

    @Override
    public void onTestFailed(GameTestInfo test) {
        closeScene.run();
        log.onTestFailed(test);
        xml.onTestFailed(test);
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
            closeScene.run();
            xml.finish();
        }
    }
}
