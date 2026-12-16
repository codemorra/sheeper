package de.codemorra.sheeper.world.arena;

import java.util.List;
import java.util.function.ToLongFunction;

/**
 * Draws an arena's layout from its seed by rendezvous hashing: every enabled layout scores the seed with its own fixed
 * salt and the highest score wins. A seed keeps its layout when other layouts are added or disabled; only the seeds
 * that a new layout wins, or that a disabled layout held, move.
 */
final class ArenaLayoutDraw {
    private ArenaLayoutDraw() {
    }

    /**
     * @param seed the arena's seed
     * @param elementSalt keeps the element's draw independent of other random choices made from the same seed
     * @param enabled the enabled layouts, in declaration order; a tie goes to the earlier one
     * @param salt each layout's fixed salt
     * @param fallback the layout used when none is enabled
     * @return the drawn layout
     */
    static <T> T pick(long seed, long elementSalt, List<T> enabled, ToLongFunction<T> salt, T fallback) {
        long drawn = mix(seed ^ elementSalt);
        T best = fallback;
        long bestScore = 0;
        boolean first = true;
        for (T layout : enabled) {
            long score = mix(drawn ^ salt.applyAsLong(layout));
            if (first || score > bestScore) {
                best = layout;
                bestScore = score;
                first = false;
            }
        }
        return best;
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }
}
