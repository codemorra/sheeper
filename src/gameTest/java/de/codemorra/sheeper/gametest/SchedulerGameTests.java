package de.codemorra.sheeper.gametest;

import java.util.ArrayList;
import java.util.List;

/** Guards the order in which a scene's scheduled actions run on the real server. */
final class SchedulerGameTests {
    private SchedulerGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        // Minecraft alone runs actions of the same tick in arbitrary order; see TickScheduler.
        tests.add(new SheeperGameTests.Scenario("gametest_actions_run_in_registration_order",
                SchedulerGameTests::registrationOrder).in(GameTestGroup.GENERAL));
    }

    private static void registrationOrder(GameTestContext context) {
        List<String> order = new ArrayList<>();
        List<String> expected = new ArrayList<>();
        boolean[] ready = { false };
        for (int index = 0; index < 40; index++) {
            String name = "same-tick-" + index;
            expected.add(name);
            context.at(5, () -> order.add(name));
        }
        context.at(5, () -> {
            context.at(5, () -> order.add("registered-in-tick-5-for-tick-5"));
            context.at(6, () -> order.add("registered-in-tick-5-for-tick-6"));
        });
        expected.add("registered-in-tick-5-for-tick-5");
        context.at(6, () -> order.add("registered-before-for-tick-6"));
        expected.add("registered-before-for-tick-6");
        expected.add("registered-in-tick-5-for-tick-6");

        // The condition becomes true in tick 8 and is seen in that tick, not before or after it.
        context.at(8, () -> {
            ready[0] = true;
            order.add("condition-set");
        });
        context.awaitCondition(0, 12, "the condition is set", () -> ready[0], () -> order.add("condition-seen"));
        expected.add("condition-set");
        expected.add("condition-seen");

        context.at(12, () -> {
            context.expect(order.equals(expected), "Scheduled actions ran in the wrong order: " + order);
            context.pass();
        });
    }
}
