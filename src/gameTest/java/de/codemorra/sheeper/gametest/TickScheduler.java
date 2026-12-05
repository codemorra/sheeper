package de.codemorra.sheeper.gametest;

import java.util.ArrayDeque;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * Runs the actions of one GameTest scene in a fixed order. Minecraft keeps the actions registered
 * with {@code GameTestHelper#runAtTickTime} in a hash map, so actions due in the same tick run in an
 * arbitrary order, and actions registered by a running action can run a tick late. This scheduler
 * is driven by {@link #runUntil} instead and follows these rules:
 * <ul>
 * <li>Ticks run in ascending order; a tick that has not been reached yet is never run early.</li>
 * <li>Actions of one tick run in the order they were registered.</li>
 * <li>An action registered for the tick that is currently running is appended to that tick and runs
 * in the same pass, after the actions already registered. An action registered for a later tick runs
 * when that tick is reached.</li>
 * <li>Registering an action for a tick that has already been passed is a mistake in the scene and
 * is rejected, as is a tick beyond the last tick of the scene.</li>
 * <li>If an action throws, the exception propagates and the scheduler must not be used any more.</li>
 * </ul>
 * Plain Java, so that {@code checkGameTestTooling} can test it without starting Minecraft.
 */
final class TickScheduler {
    private final int lastTick;
    private final UnaryOperator<Runnable> wrapper;
    private final TreeMap<Integer, ArrayDeque<Runnable>> queues = new TreeMap<>();
    /** First tick that has not been started. */
    private int nextTick;
    /** Tick whose actions are running, or -1. */
    private int runningTick = -1;

    /**
     * @param lastTick the last tick an action may be registered for
     * @param wrapper  applied to every action when it is registered, e.g. to guard its execution
     */
    TickScheduler(int lastTick, UnaryOperator<Runnable> wrapper) {
        this.lastTick = lastTick;
        this.wrapper = wrapper;
    }

    /**
     * Registers an action for a tick of the scene.
     *
     * @param tick   scene tick, counted from the start of the scene
     * @param action the action to run
     * @throws IllegalArgumentException if the tick is outside the scene
     * @throws IllegalStateException    if the tick has already been passed
     */
    void schedule(int tick, Runnable action) {
        Objects.requireNonNull(action, "action");
        if (tick < 0 || tick > lastTick) {
            throw new IllegalArgumentException("Cannot schedule tick " + tick + ": the scene runs from tick 0 to " + lastTick);
        }
        int earliest = runningTick >= 0 ? runningTick : nextTick;
        if (tick < earliest) {
            throw new IllegalStateException("Cannot schedule tick " + tick + ": tick " + earliest + " has already been reached");
        }
        queues.computeIfAbsent(tick, key -> new ArrayDeque<>()).addLast(wrapper.apply(action));
    }

    /**
     * @return the tick whose actions are running, or the next tick to run when called outside of
     *         {@link #runUntil}; actions may be scheduled for it and every later tick of the scene
     */
    int currentTick() {
        return runningTick >= 0 ? runningTick : nextTick;
    }

    /**
     * Runs every action of the ticks that have not been started up to and including the given tick.
     * Repeating a tick does not run anything twice.
     *
     * @param currentTick the scene tick that has been reached
     */
    void runUntil(int currentTick) {
        try {
            while (nextTick <= currentTick) {
                runningTick = nextTick;
                ArrayDeque<Runnable> queue;
                while ((queue = queues.get(runningTick)) != null && !queue.isEmpty()) {
                    queue.pollFirst().run();
                }
                queues.remove(runningTick);
                nextTick++;
            }
        } finally {
            runningTick = -1;
        }
    }

    /**
     * Checks a condition at every tick of a window and runs {@code then} in the first tick in which it
     * holds. If it never holds, {@code fail} receives a message with the condition, the window and
     * the state at the end of the window.
     *
     * @param fromTick    first tick that is checked
     * @param untilTick   last tick that is checked
     * @param description what is being waited for, used in the failure message
     * @param condition   the condition to wait for
     * @param state       describes the relevant state for the failure message, may be {@code null}
     * @param fail        reports the failure and is expected to throw
     * @param then        runs in the tick in which the condition holds
     * @throws IllegalArgumentException if the window is empty or outside the scene
     */
    void await(int fromTick, int untilTick, String description, BooleanSupplier condition,
            Supplier<String> state, Consumer<String> fail, Runnable then) {
        if (untilTick < fromTick) {
            throw new IllegalArgumentException("The window of '" + description + "' ends at tick " + untilTick
                    + " before it starts at tick " + fromTick);
        }
        poll(fromTick, fromTick, untilTick, description, condition, state, fail, then);
    }

    private void poll(int tick, int fromTick, int untilTick, String description, BooleanSupplier condition,
            Supplier<String> state, Consumer<String> fail, Runnable then) {
        schedule(tick, () -> {
            if (condition.getAsBoolean()) {
                then.run();
            } else if (tick < untilTick) {
                poll(tick + 1, fromTick, untilTick, description, condition, state, fail, then);
            } else {
                String message = "Timed out waiting for: " + description + " (checked in ticks " + fromTick + " to "
                        + untilTick + ")" + (state == null ? "" : "; state: " + state.get());
                fail.accept(message);
                throw new IllegalStateException(message);
            }
        });
    }
}
