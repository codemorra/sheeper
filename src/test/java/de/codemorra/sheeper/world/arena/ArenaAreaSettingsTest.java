package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class ArenaAreaSettingsTest {
    @Test
    void theFixedAreaAppliesWhileTheRandomModeIsOff() {
        ArenaAreaSettings settings = new ArenaAreaSettings(7000, false, 5000, 15000);
        for (long seed = -50; seed <= 50; seed++) {
            assertEquals(7000, settings.areaFor(seed));
        }
    }

    @Test
    void randomAreasStayWithinTheInclusiveRangeAndVaryWithTheSeed() {
        ArenaAreaSettings settings = new ArenaAreaSettings(7000, true, 5000, 5004);
        Set<Integer> drawn = new HashSet<>();
        for (long seed = 0; seed < 500; seed++) {
            int area = settings.areaFor(seed);
            assertTrue(area >= 5000 && area <= 5004, "Area outside the range: " + area);
            drawn.add(area);
        }
        assertEquals(Set.of(5000, 5001, 5002, 5003, 5004), drawn, "Both bounds must be reachable");
    }

    @Test
    void theSameSeedReproducesTheArea() {
        ArenaAreaSettings settings = new ArenaAreaSettings(7000, true, 2500, 20000);
        for (long seed : new long[] { Long.MIN_VALUE, -1, 0, 42, "Vulkan".hashCode(), Long.MAX_VALUE }) {
            assertEquals(settings.areaFor(seed), new ArenaAreaSettings(10000, true, 2500, 20000).areaFor(seed));
        }
    }

    @Test
    void equalBoundsGiveThatArea() {
        assertEquals(12000, new ArenaAreaSettings(7000, true, 12000, 12000).areaFor(99));
    }

    @Test
    void anInvertedRangeUsesTheAreasBetweenBothBounds() {
        ArenaAreaSettings inverted = new ArenaAreaSettings(7000, true, 15000, 5000);
        ArenaAreaSettings ordered = new ArenaAreaSettings(7000, true, 5000, 15000);
        for (long seed = 0; seed < 100; seed++) {
            assertEquals(ordered.areaFor(seed), inverted.areaFor(seed));
        }
    }
}
