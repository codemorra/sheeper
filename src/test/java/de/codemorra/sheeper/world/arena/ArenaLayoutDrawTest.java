package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

class ArenaLayoutDrawTest {
    private static final long ELEMENT_SALT = 0x1234abcd5678ef90L;
    private static final Map<String, Long> SALTS = Map.of("a", 0x5a17L, "b", -0x7e3d2c1b0a090807L,
            "c", 0x0123456789abcdefL, "d", 0x7fedcba987654321L, "e", -0x3c5a7e9f1b2d4c6eL);
    private static final Set<String> SPECIALS = Set.of("d", "e");
    private static final int SEEDS = 4096;

    private static String pick(long seed, List<String> enabled) {
        return ArenaLayoutDraw.pick(seed, ELEMENT_SALT, enabled, SALTS::get, "fallback");
    }

    private static String pick(long seed, List<String> enabled, int specialPercent) {
        return ArenaLayoutDraw.pick(seed, ELEMENT_SALT, enabled, SALTS::get, SPECIALS::contains, specialPercent,
                "fallback");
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

    @Test
    void specialLayoutsGetAboutTheirShareOfTheSeeds() {
        List<String> all = List.of("a", "b", "c", "d", "e");
        int specials = 0;
        for (long seed = -SEEDS / 2; seed < SEEDS / 2; seed++) {
            if (SPECIALS.contains(pick(seed, all, ArenaLayoutDraw.DEFAULT_SPECIAL_PERCENT))) {
                specials++;
            }
            assertFalse(SPECIALS.contains(pick(seed, all, 0)), "Seed " + seed + " drew a special layout at 0 %");
            assertTrue(SPECIALS.contains(pick(seed, all, 100)), "Seed " + seed + " drew a normal layout at 100 %");
        }
        // 15 % of 4096 seeds is 614; the bounds leave room for an uneven but fair hash.
        assertTrue(specials > SEEDS / 10 && specials < SEEDS / 5,
                "Special layouts won " + specials + " of " + SEEDS + " seeds");
    }

    @Test
    void addingALayoutKeepsEverySeedInItsGroup() {
        for (long seed = -SEEDS / 2; seed < SEEDS / 2; seed++) {
            String before = pick(seed, List.of("a", "b", "d"), ArenaLayoutDraw.DEFAULT_SPECIAL_PERCENT);
            String withNormal = pick(seed, List.of("a", "b", "c", "d"), ArenaLayoutDraw.DEFAULT_SPECIAL_PERCENT);
            String withSpecial = pick(seed, List.of("a", "b", "d", "e"), ArenaLayoutDraw.DEFAULT_SPECIAL_PERCENT);
            assertTrue(withNormal.equals(before) || withNormal.equals("c"),
                    "Seed " + seed + " moved from " + before + " to " + withNormal);
            assertTrue(withSpecial.equals(before) || withSpecial.equals("e"),
                    "Seed " + seed + " moved from " + before + " to " + withSpecial);
            assertEquals(SPECIALS.contains(before), SPECIALS.contains(withNormal), "Seed " + seed + " changed group");
            assertEquals(SPECIALS.contains(before), SPECIALS.contains(withSpecial), "Seed " + seed + " changed group");
        }
    }

    @Test
    void disablingALayoutMovesOnlyItsSeedsWithinItsGroup() {
        for (long seed = -SEEDS / 2; seed < SEEDS / 2; seed++) {
            String before = pick(seed, List.of("a", "b", "c", "d", "e"), ArenaLayoutDraw.DEFAULT_SPECIAL_PERCENT);
            String after = pick(seed, List.of("a", "c", "d", "e"), ArenaLayoutDraw.DEFAULT_SPECIAL_PERCENT);
            if (before.equals("b")) {
                assertTrue(after.equals("a") || after.equals("c"), "Seed " + seed + " left its group for " + after);
            } else {
                assertEquals(before, after, "Seed " + seed + " lost its layout when b was disabled");
            }
        }
    }

    @Test
    void anEmptyGroupLeavesItsSeedsToTheOther() {
        for (long seed = -SEEDS / 2; seed < SEEDS / 2; seed++) {
            assertEquals(pick(seed, List.of("a", "b")), pick(seed, List.of("a", "b"), 100), "seed " + seed);
            assertEquals(pick(seed, List.of("d", "e")), pick(seed, List.of("d", "e"), 0), "seed " + seed);
        }
        assertEquals("fallback", pick(42, List.of(), ArenaLayoutDraw.DEFAULT_SPECIAL_PERCENT));
    }

    @Test
    void withoutGroupsAllLayoutsAreDrawnAlike() {
        List<String> all = List.of("a", "b", "c", "d", "e");
        for (long seed = -SEEDS / 2; seed < SEEDS / 2; seed++) {
            assertEquals(pick(seed, all), pick(seed, all, ArenaLayoutDraw.WITHOUT_GROUPS), "seed " + seed);
        }
    }
}
