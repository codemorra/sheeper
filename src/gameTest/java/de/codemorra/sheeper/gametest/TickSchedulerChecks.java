package de.codemorra.sheeper.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.UnaryOperator;

/** Plain-Java checks of {@link TickScheduler}, run by {@code checkGameTestTooling}. */
final class TickSchedulerChecks {
    private TickSchedulerChecks() {
    }

    private static void expect(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static <T> void expectEquals(T expected, T actual, String message) {
        expect(expected.equals(actual), message + ": expected " + expected + ", got " + actual);
    }

    private static void expectRejected(Class<? extends RuntimeException> type, String fragment, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException failure) {
            expect(type.isInstance(failure) && failure.getMessage().contains(fragment),
                    "Expected " + type.getSimpleName() + " containing '" + fragment + "', got " + failure);
            return;
        }
        throw new AssertionError("Expected a rejection mentioning '" + fragment + "'");
    }

    static void run() {
        TickScheduler scheduler = new TickScheduler(20, UnaryOperator.identity());
        List<String> log = new ArrayList<>();

        // Actions of one tick keep their registration order, however many there are.
        List<Integer> same = new ArrayList<>();
        for (int index = 0; index < 50; index++) {
            int id = index;
            scheduler.schedule(3, () -> same.add(id));
        }
        // Ticks run in ascending order, whatever order they were registered in.
        scheduler.schedule(9, () -> log.add("9"));
        scheduler.schedule(5, () -> log.add("5"));
        scheduler.schedule(2, () -> log.add("2"));
        scheduler.runUntil(3);
        expectEquals(java.util.stream.IntStream.range(0, 50).boxed().toList(), same, "same-tick order");
        expectEquals(List.of("2"), log, "only the reached ticks run");
        scheduler.runUntil(3);
        expectEquals(List.of("2"), log, "a repeated tick runs nothing twice");
        scheduler.runUntil(9);
        expectEquals(List.of("2", "5", "9"), log, "a catch-up runs every missed tick in order");

        // Actions registered while a tick runs: same tick is appended, a later tick waits.
        TickScheduler nested = new TickScheduler(20, UnaryOperator.identity());
        List<String> order = new ArrayList<>();
        nested.schedule(4, () -> {
            order.add("a");
            nested.schedule(4, () -> order.add("a-same-tick"));
            nested.schedule(5, () -> order.add("a-next-tick"));
        });
        nested.schedule(4, () -> order.add("b"));
        nested.runUntil(4);
        expectEquals(List.of("a", "b", "a-same-tick"), order, "same-tick registration runs after the registered actions");
        nested.runUntil(5);
        expectEquals(List.of("a", "b", "a-same-tick", "a-next-tick"), order, "later-tick registration runs when reached");

        // Mistakes in a scene fail instead of being skipped or run out of order.
        expectRejected(IllegalStateException.class, "already been reached", () -> nested.schedule(4, () -> {
        }));
        expectRejected(IllegalArgumentException.class, "tick 21", () -> nested.schedule(21, () -> {
        }));
        expectRejected(IllegalArgumentException.class, "tick -1", () -> nested.schedule(-1, () -> {
        }));
        TickScheduler inside = new TickScheduler(20, UnaryOperator.identity());
        inside.schedule(7, () -> expectRejected(IllegalStateException.class, "tick 7 has already been reached",
                () -> inside.schedule(6, () -> {
                })));
        inside.runUntil(7);

        // The wrapper sees every action.
        AtomicInteger wrapped = new AtomicInteger();
        TickScheduler wrapping = new TickScheduler(5, action -> () -> {
            wrapped.incrementAndGet();
            action.run();
        });
        wrapping.schedule(1, () -> {
        });
        wrapping.schedule(2, () -> {
        });
        wrapping.runUntil(2);
        expectEquals(2, wrapped.get(), "wrapped actions");

        // The current tick is the running one inside an action and the next one outside, so that
        // relative scheduling never targets a tick that has already been passed.
        TickScheduler relative = new TickScheduler(20, UnaryOperator.identity());
        List<Integer> current = new ArrayList<>();
        current.add(relative.currentTick());
        relative.schedule(3, () -> {
            current.add(relative.currentTick());
            relative.schedule(relative.currentTick() + 2, () -> current.add(relative.currentTick()));
        });
        relative.runUntil(3);
        current.add(relative.currentTick());
        relative.runUntil(5);
        expectEquals(List.of(0, 3, 4, 5), current, "current tick inside and outside of actions");

        // Waiting for a condition runs the follow-up in the first tick in which it holds.
        TickScheduler waiting = new TickScheduler(30, UnaryOperator.identity());
        int[] now = { 0 };
        List<String> waited = new ArrayList<>();
        waiting.await(2, 10, "the counter reaches 6", () -> now[0] >= 6, null,
                message -> waited.add("unexpected: " + message), () -> waited.add("then@" + now[0]));
        for (now[0] = 0; now[0] <= 12; now[0]++) {
            waiting.runUntil(now[0]);
        }
        expectEquals(List.of("then@6"), waited, "the follow-up runs once, in the first tick of the condition");

        // A condition that never holds reports the condition, the window and the state.
        TickScheduler timeout = new TickScheduler(30, UnaryOperator.identity());
        List<String> reported = new ArrayList<>();
        timeout.await(2, 10, "the boss is loaded", () -> false, () -> "boss=null",
                reported::add, () -> reported.add("unexpected follow-up"));
        try {
            for (int tick = 0; tick <= 12; tick++) {
                timeout.runUntil(tick);
            }
            throw new AssertionError("The timeout was not reported");
        } catch (IllegalStateException expected) {
            expectEquals(1, reported.size(), "one report");
            String message = reported.get(0);
            expect(message.contains("the boss is loaded") && message.contains("ticks 2 to 10")
                    && message.contains("boss=null"), "Unexpected timeout message: " + message);
        }
        expectRejected(IllegalArgumentException.class, "before it starts", () -> timeout.await(8, 3, "x",
                () -> true, null, message -> {
                }, () -> {
                }));

        System.out.println("GameTest scheduler checks passed.");
    }

    public static void main(String[] arguments) {
        run();
    }
}
