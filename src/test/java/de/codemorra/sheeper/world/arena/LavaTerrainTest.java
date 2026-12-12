package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LavaTerrainTest {
    @Test
    void sharesOutsideTheLimitsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new LavaTerrain(20, -1, true, true, true, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new LavaTerrain(20, LavaArenaLimits.MAX_LAVA_PERCENT + 1, true, true, true, 0));
        assertThrows(IllegalArgumentException.class, () -> new LavaTerrain(4, 15, true, true, true, 0));
    }

    @Test
    void aGeyserDensityOutsideTheLimitsIsRejectedAndZeroMeansNone() {
        assertThrows(IllegalArgumentException.class,
                () -> new LavaTerrain(20, 15, true, true, true, LavaArenaLimits.MIN_AREA_PER_GEYSER - 1));
        assertThrows(IllegalArgumentException.class,
                () -> new LavaTerrain(20, 15, true, true, true, LavaArenaLimits.MAX_AREA_PER_GEYSER + 1));
        assertThrows(IllegalArgumentException.class, () -> new LavaTerrain(20, 15, true, true, true, -1));
        new LavaTerrain(20, 15, true, true, true, 0);
    }

    @Test
    void furtherLavaNeedsAShareAndAnEnabledForm() {
        assertTrue(new LavaTerrain(20, 15, false, false, true, 0).hasFurtherLava());
        assertFalse(new LavaTerrain(20, 0, true, true, true, 0).hasFurtherLava());
        assertFalse(new LavaTerrain(20, 15, false, false, false, 0).hasFurtherLava());
        assertFalse(LavaTerrain.craterOnly(20).hasFurtherLava());
    }
}
