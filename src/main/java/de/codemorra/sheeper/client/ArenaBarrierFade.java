package de.codemorra.sheeper.client;

import de.codemorra.sheeper.block.ArenaBarrierBlock;
import net.minecraft.Util;

/**
 * Eases the look of the barriers around the local player between the states the server sends: the fog builds up when
 * a fight starts, strengthens when its entry locks and dissolves slowly when the fight ends, instead of switching at
 * once. Only the look eases; whom a barrier blocks or slows follows the state at once. Render thread only.
 */
public final class ArenaBarrierFade {
    /** Milliseconds the fog takes to build up, and to strengthen or weaken between open and locked. */
    private static final float RISE_MILLIS = 1000;
    /** Milliseconds the fog takes to dissolve when its fight ends. */
    private static final float FALL_MILLIS = 3000;

    private static float shown = 1;
    private static float locked;
    private static long lastMillis = Util.getMillis();

    private ArenaBarrierFade() {
    }

    /** Advances the fade to the current time; called once per frame. */
    static void update() {
        long now = Util.getMillis();
        float elapsed = Math.min(now - lastMillis, FALL_MILLIS);
        lastMillis = now;
        ArenaBarrierBlock.Visibility target = ArenaBarrierBlock.clientVisibility();
        boolean hidden = target == ArenaBarrierBlock.Visibility.HIDDEN;
        // Dissolving fades the locked look out with the fog itself.
        float fall = hidden ? FALL_MILLIS : RISE_MILLIS;
        shown = approach(shown, hidden ? 0 : 1, elapsed, fall);
        locked = approach(locked, target == ArenaBarrierBlock.Visibility.LOCKED ? 1 : 0, elapsed, fall);
    }

    private static float approach(float value, float target, float elapsed, float fallMillis) {
        return value < target ? Math.min(target, value + elapsed / RISE_MILLIS)
                : Math.max(target, value - elapsed / fallMillis);
    }

    /** Returns how much of the fog shows, from 0 (none) to 1 (full). */
    public static float shown() {
        return shown;
    }

    /** Returns how far the fog has turned to its locked look, from 0 (open) to 1 (locked). */
    static float locked() {
        return locked;
    }
}
