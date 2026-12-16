package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ArenaCodesTest {
    @Test
    void theDefaultIsTheMiddleOfTheRangeRoundedToTheStep() {
        assertEquals(11000, ArenaCodes.midpoint(8000, 14000, 500));
        assertEquals(10500, ArenaCodes.midpoint(8000, 13000, 500));
        assertEquals(26, ArenaCodes.midpoint(20, 32, 1));
        assertEquals(11000, ArenaCodes.midpoint(14000, 8000, 500), "an inverted range");
        assertEquals(12000, ArenaCodes.midpoint(12000, 12000, 500), "a fixed value");
    }

    @Test
    void theRoundedDefaultStaysWithinTheRange() {
        // The middle 8150 rounds to 8000, below the range.
        assertEquals(8100, ArenaCodes.midpoint(8100, 8200, 500));
        assertEquals(2600, ArenaCodes.midpoint(2600, 2600, 500));
    }
}
