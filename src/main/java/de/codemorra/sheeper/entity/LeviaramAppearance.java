package de.codemorra.sheeper.entity;

import net.minecraft.util.Mth;

/**
 * Leviaram's appearance in the vortex after the round of Water Sheepers: the swollen vortex warns, then it pulls the
 * players to the middle and turns them around the boss, which slowly becomes visible in it, and at last it bursts and
 * pushes them out ({@link WaterVortexCarry}). Until it is over the boss is not ready for combat, so it neither moves
 * nor attacks nor takes damage. It counts on after a restart. A summoned boss has none.
 */
final class LeviaramAppearance {
    private static final int WARNING_TICKS = 20;
    private static final int PULL_TICKS = 60;
    private static final int CIRCLING_TICKS = 60;
    private static final int PUSH_TICKS = 15;
    static final int DURATION = WARNING_TICKS + PULL_TICKS + CIRCLING_TICKS + PUSH_TICKS;
    /** Ticks before the pushback in which the boss is already fully visible. */
    private static final int VISIBLE_TICKS = 10;

    private final LeviaramEntity boss;
    private final WaterVortexCarry carry;
    // The client's last two values, for a smooth fade; 0 until the first tick.
    private int previousTicks;
    private int currentTicks;

    LeviaramAppearance(LeviaramEntity boss) {
        this.boss = boss;
        carry = new WaterVortexCarry(boss);
    }

    /** Lets the boss appear instead of just being there. Call before it joins the level. */
    void start() {
        boss.setAppearanceTicks(DURATION);
    }

    boolean isRunning() {
        return boss.getAppearanceTicks() > 0;
    }

    /** Returns whether the swollen vortex still turns; it bursts with the pushback. */
    boolean isVortexTurning() {
        return boss.getAppearanceTicks() > PUSH_TICKS;
    }

    /**
     * Counts down and moves the players on the server, and follows the synchronized count on the client. Call once per
     * tick.
     */
    void tick() {
        if (!boss.level.isClientSide) {
            if (isRunning()) {
                int remaining = boss.getAppearanceTicks();
                int elapsed = DURATION - remaining;
                if (!isVortexTurning()) {
                    carry.push();
                } else {
                    carry.refillAir();
                    if (elapsed >= WARNING_TICKS) {
                        carry.pull(elapsed - WARNING_TICKS, WARNING_TICKS + PULL_TICKS - elapsed);
                    }
                }
                boss.setAppearanceTicks(remaining - 1);
            }
            return;
        }
        int ticks = boss.getAppearanceTicks();
        previousTicks = currentTicks == 0 ? ticks : currentTicks;
        currentTicks = ticks;
    }

    /** Returns the opacity of the whole boss, below 1 only while it appears. */
    float opacity(float partialTick) {
        int ticks = boss.getAppearanceTicks();
        if (ticks == 0) {
            return 1;
        }
        float remaining = currentTicks == 0 ? ticks : Mth.lerp(partialTick, (float) previousTicks, currentTicks);
        float shown = Mth.clamp((DURATION - WARNING_TICKS - remaining)
                / (PULL_TICKS + CIRCLING_TICKS - VISIBLE_TICKS), 0, 1);
        return shown * shown * (3 - 2 * shown);
    }
}
