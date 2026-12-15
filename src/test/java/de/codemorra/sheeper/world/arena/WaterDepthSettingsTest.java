package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class WaterDepthSettingsTest {
    @Test
    void theFixedDepthAppliesWhileTheRandomModeIsOff() {
        WaterDepthSettings settings = new WaterDepthSettings(26, false, 20, 32);
        for (long seed = -50; seed <= 50; seed++) {
            assertEquals(26, settings.depthFor(seed));
        }
    }

    @Test
    void randomDepthsStayWithinTheInclusiveRangeAndVaryWithTheSeed() {
        WaterDepthSettings settings = new WaterDepthSettings(26, true, 21, 24);
        Set<Integer> drawn = new HashSet<>();
        for (long seed = 0; seed < 500; seed++) {
            int depth = settings.depthFor(seed);
            assertTrue(depth >= 21 && depth <= 24, "Depth outside the range: " + depth);
            drawn.add(depth);
        }
        assertEquals(Set.of(21, 22, 23, 24), drawn, "Both bounds must be reachable");
    }

    @Test
    void theSameSeedReproducesTheDepth() {
        WaterDepthSettings settings = new WaterDepthSettings(26, true, 20, 32);
        for (long seed : new long[] { Long.MIN_VALUE, -1, 0, 42, "Reef".hashCode(), Long.MAX_VALUE }) {
            assertEquals(settings.depthFor(seed), new WaterDepthSettings(30, true, 20, 32).depthFor(seed));
        }
    }

    @Test
    void anInvertedRangeUsesTheDepthsBetweenBothBounds() {
        WaterDepthSettings inverted = new WaterDepthSettings(26, true, 32, 20);
        WaterDepthSettings ordered = new WaterDepthSettings(26, true, 20, 32);
        for (long seed = 0; seed < 100; seed++) {
            assertEquals(ordered.depthFor(seed), inverted.depthFor(seed));
        }
    }
}
