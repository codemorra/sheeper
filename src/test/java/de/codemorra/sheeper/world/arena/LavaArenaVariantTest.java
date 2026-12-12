package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import de.codemorra.sheeper.util.ResourceLocations;
import org.junit.jupiter.api.Test;

class LavaArenaVariantTest {
    private static final List<LavaArenaVariant> BOTH = List.of(LavaArenaVariant.MOUNTAINS, LavaArenaVariant.ISLAND);

    @Test
    void theSeedChoosesTheSameLayoutEveryTimeAndUsesEveryEnabledLayout() {
        Set<LavaArenaVariant> chosen = EnumSet.noneOf(LavaArenaVariant.class);
        for (long seed = -32; seed < 32; seed++) {
            LavaArenaVariant variant = LavaArenaVariant.forSeed(seed, BOTH);
            assertEquals(variant, LavaArenaVariant.forSeed(seed, BOTH), "seed " + seed);
            chosen.add(variant);
        }
        assertEquals(EnumSet.copyOf(BOTH), chosen);
    }

    @Test
    void onlyEnabledLayoutsAreChosenAndNoneFallsBackToTheMountains() {
        for (long seed : new long[] { 0, 7, Long.MIN_VALUE, Long.MAX_VALUE }) {
            assertEquals(LavaArenaVariant.ISLAND, LavaArenaVariant.forSeed(seed, List.of(LavaArenaVariant.ISLAND)));
            assertEquals(LavaArenaVariant.MOUNTAINS, LavaArenaVariant.forSeed(seed, List.of(LavaArenaVariant.MOUNTAINS)));
            assertEquals(LavaArenaVariant.MOUNTAINS, LavaArenaVariant.forSeed(seed, List.of()));
        }
    }

    @Test
    void savedTemplateIdsFindTheirLayoutAndUnknownOnesNone() {
        for (LavaArenaVariant variant : LavaArenaVariant.values()) {
            assertEquals(variant, LavaArenaVariant.byTemplateId(variant.templateId()).orElseThrow());
        }
        assertTrue(LavaArenaVariant.byTemplateId(ResourceLocations.create("sheeper", "lava")).isEmpty());
    }
}
