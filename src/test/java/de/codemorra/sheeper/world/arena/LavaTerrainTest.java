package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LavaTerrainTest {
    @Test
    void sharesOutsideTheLimitsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new LavaTerrain(20, -1, true, true, true));
        assertThrows(IllegalArgumentException.class,
                () -> new LavaTerrain(20, LavaArenaLimits.MAX_LAVA_PERCENT + 1, true, true, true));
        assertThrows(IllegalArgumentException.class, () -> new LavaTerrain(4, 15, true, true, true));
    }

    @Test
    void furtherLavaNeedsAShareAndAnEnabledForm() {
        assertTrue(new LavaTerrain(20, 15, false, false, true).hasFurtherLava());
        assertFalse(new LavaTerrain(20, 0, true, true, true).hasFurtherLava());
        assertFalse(new LavaTerrain(20, 15, false, false, false).hasFurtherLava());
        assertFalse(LavaTerrain.craterOnly(20).hasFurtherLava());
    }
}
