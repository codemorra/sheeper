package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class ArenaLayoutDrawTest {
    private static final long ELEMENT_SALT = 0x1234abcd5678ef90L;
    private static final Map<String, Long> SALTS = Map.of("a", 0x5a17L, "b", -0x7e3d2c1b0a090807L,
            "c", 0x0123456789abcdefL, "d", 0x7fedcba987654321L);
    private static final int SEEDS = 4096;

    private static String pick(long seed, List<String> enabled) {
        return ArenaLayoutDraw.pick(seed, ELEMENT_SALT, enabled, SALTS::get, "fallback");
    }

    @Test
    void addingALayoutMovesOnlyTheSeedsItWins() {
        int won = 0;
        for (long seed = -SEEDS / 2; seed < SEEDS / 2; seed++) {
            String before = pick(seed, List.of("a", "b", "c"));
            String after = pick(seed, List.of("a", "b", "c", "d"));
            assertTrue(after.equals(before) || after.equals("d"), "Seed " + seed + " moved from " + before + " to "
                    + after);
            if (after.equals("d")) {
                won++;
            }
        }
        // A fair draw gives the new layout about a quarter of the seeds.
        assertTrue(won > SEEDS / 8 && won < SEEDS * 3 / 8, "The new layout won " + won + " of " + SEEDS + " seeds");
    }

    @Test
    void disablingALayoutMovesOnlyTheSeedsItHeld() {
        for (long seed = -SEEDS / 2; seed < SEEDS / 2; seed++) {
            String before = pick(seed, List.of("a", "b", "c", "d"));
            String after = pick(seed, List.of("a", "c", "d"));
            if (!before.equals("b")) {
                assertEquals(before, after, "Seed " + seed + " lost its layout when b was disabled");
            }
        }
    }

    @Test
    void noEnabledLayoutGivesTheFallback() {
        assertEquals("fallback", pick(42, List.of()));
    }
}
