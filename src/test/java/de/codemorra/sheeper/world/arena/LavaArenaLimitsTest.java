package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LavaArenaLimitsTest {
    @Test
    void theGeyserDensityMapsOntoTheAreaPerGeyser() {
        assertEquals(0, LavaArenaLimits.areaPerGeyser(0));
        assertEquals(LavaArenaLimits.MIN_AREA_PER_GEYSER, LavaArenaLimits.areaPerGeyser(100));
        assertEquals(LavaArenaLimits.MAX_AREA_PER_GEYSER, LavaArenaLimits.areaPerGeyser(1));
        // The default keeps the spacing that lava arenas had before the density became a share.
        assertEquals(250, LavaArenaLimits.areaPerGeyser(40));
        assertEquals(3333, LavaArenaLimits.areaPerGeyser(3));
    }

    @Test
    void everyDensityGivesAnAllowedSpacingThatShrinksAsTheDensityRises() {
        int previous = Integer.MAX_VALUE;
        for (int percent = 1; percent <= 100; percent++) {
            int area = LavaArenaLimits.areaPerGeyser(percent);
            assertTrue(LavaArenaLimits.allowsAreaPerGeyser(area), percent + " percent gives " + area);
            assertTrue(area < previous, percent + " percent gives " + area + ", not less than " + previous);
            previous = area;
        }
    }

    @Test
    void aDensityOutsideZeroToOneHundredIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> LavaArenaLimits.areaPerGeyser(-1));
        assertThrows(IllegalArgumentException.class, () -> LavaArenaLimits.areaPerGeyser(101));
    }

    @Test
    void theAreaPerGeyserConvertsBackToEveryDensity() {
        for (int percent = 0; percent <= 100; percent++) {
            assertEquals(percent, LavaArenaLimits.geyserPercent(LavaArenaLimits.areaPerGeyser(percent)),
                    "density " + percent);
        }
        assertThrows(IllegalArgumentException.class, () -> LavaArenaLimits.geyserPercent(99));
    }
}
