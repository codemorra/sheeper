package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import de.codemorra.sheeper.util.ResourceLocations;
import org.junit.jupiter.api.Test;

class LightningArenaVariantTest {
    private static final int SPECIAL = ArenaLayoutDraw.DEFAULT_SPECIAL_PERCENT;
    private static final List<LightningArenaVariant> ALL = List.of(LightningArenaVariant.values());

    @Test
    void theSeedChoosesTheSameLayoutEveryTimeAndUsesEveryEnabledLayout() {
        Set<LightningArenaVariant> chosen = EnumSet.noneOf(LightningArenaVariant.class);
        for (long seed = -32; seed < 32; seed++) {
            LightningArenaVariant variant = LightningArenaVariant.forSeed(seed, ALL, SPECIAL);
            assertEquals(variant, LightningArenaVariant.forSeed(seed, ALL, SPECIAL), "seed " + seed);
            chosen.add(variant);
        }
        assertEquals(EnumSet.copyOf(ALL), chosen);
    }

    @Test
    void onlyEnabledLayoutsAreChosenAndNoneFallsBackToTheForest() {
        for (long seed : new long[] { 0, 7, Long.MIN_VALUE, Long.MAX_VALUE }) {
            for (LightningArenaVariant only : ALL) {
                assertEquals(only, LightningArenaVariant.forSeed(seed, List.of(only), SPECIAL));
            }
            assertEquals(LightningArenaVariant.FOREST, LightningArenaVariant.forSeed(seed, List.of(), SPECIAL));
        }
    }

    @Test
    void savedTemplateIdsFindTheirLayoutAndUnknownOnesNone() {
        for (LightningArenaVariant variant : LightningArenaVariant.values()) {
            assertEquals(variant, LightningArenaVariant.byTemplateId(variant.templateId()).orElseThrow());
        }
        assertTrue(LightningArenaVariant.byTemplateId(ResourceLocations.create("sheeper", "lightning")).isEmpty());
    }

    @Test
    void layoutTokensStayFixedAndFindTheirLayout() {
        // Arena codes carry these tokens, so renaming a layout must not change them.
        assertEquals(List.of("forest", "island", "desert", "void", "rainbow"), LightningArenaVariant.tokens());
        for (LightningArenaVariant variant : LightningArenaVariant.values()) {
            assertEquals(variant, LightningArenaVariant.byToken(variant.token()).orElseThrow());
        }
        assertTrue(LightningArenaVariant.byToken("random").isEmpty());
    }
}
