package de.codemorra.sheeper.world.arena;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;

/**
 * Draws an arena's layout from its seed in two stages. First the seed decides between the special layouts and the
 * normal ones, with a fixed share for the special group whatever the number of layouts in it. Then rendezvous hashing
 * picks within the group: every enabled layout scores the seed with its own fixed salt and the highest score wins. A
 * seed keeps its layout when other layouts are added or disabled; only the seeds that a new layout wins, or that a
 * disabled layout held, move, and only within their group.
 */
public final class ArenaLayoutDraw {
    /** Default share of random arenas with a special layout, in percent. */
    public static final int DEFAULT_SPECIAL_PERCENT = 15;
    /** In place of a share: no group stage, every enabled layout is drawn alike. */
    public static final int WITHOUT_GROUPS = -1;
    /** Keeps the group stage independent of the rendezvous scores drawn from the same seed. */
    private static final long GROUP_SALT = 0x6c1f3b9a52e8d407L;

    private ArenaLayoutDraw() {
    }

    /**
     * @param seed the arena's seed
     * @param elementSalt keeps the element's draw independent of other random choices made from the same seed
     * @param enabled the enabled layouts, in declaration order; a tie goes to the earlier one
     * @param salt each layout's fixed salt
     * @param special whether a layout belongs to the special group
     * @param specialPercent share of seeds that draw from the special group, 0 to 100; a group without an enabled
     *        layout gives its seeds to the other. {@link #WITHOUT_GROUPS} draws among all enabled layouts alike.
     * @param fallback the layout used when none is enabled
     * @return the drawn layout
     */
    static <T> T pick(long seed, long elementSalt, List<T> enabled, ToLongFunction<T> salt, Predicate<T> special,
            int specialPercent, T fallback) {
        if (specialPercent == WITHOUT_GROUPS) {
            return pick(seed, elementSalt, enabled, salt, fallback);
        }
        List<T> specials = enabled.stream().filter(special).toList();
        List<T> normals = enabled.stream().filter(special.negate()).toList();
        boolean drawSpecial = Long.remainderUnsigned(mix(seed ^ elementSalt ^ GROUP_SALT), 100) < specialPercent;
        List<T> group = drawSpecial ? specials : normals;
        return pick(seed, elementSalt, group.isEmpty() ? enabled : group, salt, fallback);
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
