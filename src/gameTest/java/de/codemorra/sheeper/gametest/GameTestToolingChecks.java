package de.codemorra.sheeper.gametest;

import java.io.IOException;

/** Entry point of {@code checkGameTestTooling}: runs all plain-Java checks of the GameTest infrastructure. */
public final class GameTestToolingChecks {
    private GameTestToolingChecks() {
    }

    public static void main(String[] arguments) throws IOException {
        GameTestSelectionChecks.main(arguments);
        TickSchedulerChecks.run();
    }
}
