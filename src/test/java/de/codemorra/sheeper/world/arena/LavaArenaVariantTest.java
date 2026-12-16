package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import de.codemorra.sheeper.util.ResourceLocations;
import org.junit.jupiter.api.Test;

class LavaArenaVariantTest {
    private static final int SPECIAL = ArenaLayoutDraw.DEFAULT_SPECIAL_PERCENT;
    private static final List<LavaArenaVariant> ALL = List.of(LavaArenaVariant.values());

    @Test
    void theSeedChoosesTheSameLayoutEveryTimeAndUsesEveryEnabledLayout() {
        Set<LavaArenaVariant> chosen = EnumSet.noneOf(LavaArenaVariant.class);
        for (long seed = -32; seed < 32; seed++) {
            LavaArenaVariant variant = LavaArenaVariant.forSeed(seed, ALL, SPECIAL);
            assertEquals(variant, LavaArenaVariant.forSeed(seed, ALL, SPECIAL), "seed " + seed);
            chosen.add(variant);
        }
        assertEquals(EnumSet.copyOf(ALL), chosen);
    }

    @Test
    void onlyEnabledLayoutsAreChosenAndNoneFallsBackToTheMountains() {
        for (long seed : new long[] { 0, 7, Long.MIN_VALUE, Long.MAX_VALUE }) {
            assertEquals(LavaArenaVariant.ISLAND,
                    LavaArenaVariant.forSeed(seed, List.of(LavaArenaVariant.ISLAND), SPECIAL));
            assertEquals(LavaArenaVariant.VOID,
                    LavaArenaVariant.forSeed(seed, List.of(LavaArenaVariant.VOID), SPECIAL));
            assertEquals(LavaArenaVariant.CAVE,
                    LavaArenaVariant.forSeed(seed, List.of(LavaArenaVariant.CAVE), SPECIAL));
            assertEquals(LavaArenaVariant.MOUNTAINS,
                    LavaArenaVariant.forSeed(seed, List.of(LavaArenaVariant.MOUNTAINS), SPECIAL));
            assertEquals(LavaArenaVariant.MOUNTAINS, LavaArenaVariant.forSeed(seed, List.of(), SPECIAL));
        }
    }

    @Test
    void savedTemplateIdsFindTheirLayoutAndUnknownOnesNone() {
        for (LavaArenaVariant variant : LavaArenaVariant.values()) {
            assertEquals(variant, LavaArenaVariant.byTemplateId(variant.templateId()).orElseThrow());
        }
        assertTrue(LavaArenaVariant.byTemplateId(ResourceLocations.create("sheeper", "lava")).isEmpty());
    }

    @Test
    void layoutTokensStayFixedAndFindTheirLayout() {
        // Arena codes carry these tokens, so renaming a layout must not change them.
        assertEquals(List.of("mountains", "island", "void", "cave", "rainbow"), LavaArenaVariant.tokens());
        for (LavaArenaVariant variant : LavaArenaVariant.values()) {
            assertEquals(variant, LavaArenaVariant.byToken(variant.token()).orElseThrow());
        }
        assertTrue(LavaArenaVariant.byToken("random").isEmpty());
    }
}
