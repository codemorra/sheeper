package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class ArenaCodeTest {
    private static final List<String> LAVA_LAYOUTS = List.of("mountains", "island", "void", "cave", "rainbow");
    private static final List<String> LIGHTNING_LAYOUTS = List.of("forest", "island", "desert", "void", "rainbow");
    // WaterArenaVariant needs the registries, so its tokens are written out here.
    private static final List<String> WATER_LAYOUTS = List.of("reef", "hall", "grotto", "rainbow", "void");
    private static final ArenaCode LAVA_DEFAULTS = new ArenaCode(ArenaPortalBlock.Type.LAVA, "0", 11000,
            Optional.empty(), new ArenaCode.LavaValues(15, 5, true, true, true, 40));
    private static final ArenaCode LIGHTNING_DEFAULTS = new ArenaCode(ArenaPortalBlock.Type.LIGHTNING, "0", 11000,
            Optional.empty(), new ArenaCode.LightningValues(15));
    private static final ArenaCode WATER_DEFAULTS = new ArenaCode(ArenaPortalBlock.Type.WATER, "0", 11000,
            Optional.empty(), new ArenaCode.WaterValues(26, 50));

    private static ArenaCode lava(String text) {
        ArenaCode.Result result = ArenaCode.parse(text, LAVA_DEFAULTS, LAVA_LAYOUTS);
        assertTrue(result.isValid(), "Expected a valid code: " + text + ", got " + result.problem());
        return result.code();
    }

    private static void assertProblem(ArenaCode.Problem expected, String text, ArenaCode defaults,
            List<String> layouts) {
        ArenaCode.Result result = ArenaCode.parse(text, defaults, layouts);
        assertNull(result.code(), text + " must be rejected");
        assertEquals(expected, result.problem(), text);
    }

    private static void assertLavaProblem(ArenaCode.Problem expected, String text) {
        assertProblem(expected, text, LAVA_DEFAULTS, LAVA_LAYOUTS);
    }

    @Test
    void everyElementsFullCodeReadsBackToTheSameCode() {
        ArenaCode lava = new ArenaCode(ArenaPortalBlock.Type.LAVA, "Vulkan", 12000, Optional.of("island"),
                new ArenaCode.LavaValues(20, 10, true, false, true, 0));
        ArenaCode lightning = new ArenaCode(ArenaPortalBlock.Type.LIGHTNING, "-7", 2500, Optional.of("desert"),
                new ArenaCode.LightningValues(50));
        ArenaCode water = new ArenaCode(ArenaPortalBlock.Type.WATER, "Riff", 20000, Optional.empty(),
                new ArenaCode.WaterValues(20, 0));
        assertEquals("Vulkan@12000@island@20@10@lp@0", lava.text());
        assertEquals("-7@2500@desert@50", lightning.text());
        assertEquals("Riff@20000@random@20@0", water.text());
        assertEquals(lava, ArenaCode.parse(lava.text(), LAVA_DEFAULTS, LAVA_LAYOUTS).code());
        assertEquals(lightning, ArenaCode.parse(lightning.text(), LIGHTNING_DEFAULTS, LIGHTNING_LAYOUTS).code());
        assertEquals(water, ArenaCode.parse(water.text(), WATER_DEFAULTS, WATER_LAYOUTS).code());
    }

    @Test
    void positionsLeftOutAtTheEndTakeTheDefaults() {
        assertEquals("Vulkan@11000@random@15@5@lrp@40", lava("Vulkan").text());
        assertEquals("Vulkan@3000@random@15@5@lrp@40", lava("Vulkan@3000").text());
        assertEquals("Vulkan@3000@cave@15@5@lrp@40", lava("Vulkan@3000@cave").text());
        assertEquals("Vulkan@3000@cave@0@30@-@100", lava("Vulkan@3000@cave@0@30@-@100").text());
        assertEquals("Riff@3000@hall@32@50",
                ArenaCode.parse("Riff@3000@hall@32", WATER_DEFAULTS, WATER_LAYOUTS).code().text());
    }

    @Test
    void theSeedFollowsVanillasRuleAndKeepsTheEnteredText() {
        assertEquals(12345L, lava("12345").seed());
        assertEquals("12345", lava("+12345").seedText());
        assertEquals(Long.MAX_VALUE, lava(Long.toString(Long.MAX_VALUE)).seed());
        assertEquals("Lava Fields".hashCode(), lava(" Lava Fields ").seed());
        assertEquals("Lava Fields", lava(" Lava Fields ").seedText());
        // Beyond 64 bits a number is hashed as text and kept as entered.
        String tooLarge = "9223372036854775808";
        assertEquals(tooLarge.hashCode(), lava(tooLarge).seed());
        assertEquals(tooLarge, lava(tooLarge).seedText());
    }

    @Test
    void layoutTokensIgnoreCaseAndRandomLeavesTheLayoutOpen() {
        assertEquals(Optional.of("void"), lava("1@3000@VOID").layout());
        assertEquals(Optional.empty(), lava("1@3000@Random").layout());
        assertLavaProblem(ArenaCode.Problem.LAYOUT, "1@3000@desert");
        assertLavaProblem(ArenaCode.Problem.LAYOUT, "1@3000@");
    }

    @Test
    void lavaFormsTakeEachLetterOnceInAnyOrderOrNone() {
        ArenaCode.LavaValues reordered = (ArenaCode.LavaValues) lava("1@3000@cave@15@5@pr@40").values();
        assertTrue(!reordered.lakes() && reordered.rivers() && reordered.puddles());
        ArenaCode.LavaValues none = (ArenaCode.LavaValues) lava("1@3000@cave@15@5@-@40").values();
        assertTrue(!none.lakes() && !none.rivers() && !none.puddles());
        assertEquals("1@3000@cave@15@5@rp@40", lava("1@3000@cave@15@5@PR@40").text());
        for (String forms : new String[] { "", "ll", "lx", "lrpl", "l-" }) {
            assertLavaProblem(ArenaCode.Problem.LAVA_FORMS, "1@3000@cave@15@5@" + forms + "@40");
        }
    }

    @Test
    void everyValueOutsideItsTechnicalBoundsNamesItsProblem() {
        assertLavaProblem(ArenaCode.Problem.AREA, "1@2499");
        assertLavaProblem(ArenaCode.Problem.AREA, "1@20001");
        assertLavaProblem(ArenaCode.Problem.AREA, "1@lots");
        assertLavaProblem(ArenaCode.Problem.AREA, "1@99999999999");
        assertLavaProblem(ArenaCode.Problem.LAVA_PERCENT, "1@3000@cave@51");
        assertLavaProblem(ArenaCode.Problem.CRATER_LAKE_PERCENT, "1@3000@cave@15@4");
        assertLavaProblem(ArenaCode.Problem.CRATER_LAKE_PERCENT, "1@3000@cave@15@31");
        assertLavaProblem(ArenaCode.Problem.GEYSER_PERCENT, "1@3000@cave@15@5@l@101");
        assertProblem(ArenaCode.Problem.WATER_PERCENT, "1@3000@forest@-1", LIGHTNING_DEFAULTS, LIGHTNING_LAYOUTS);
        assertProblem(ArenaCode.Problem.DEPTH, "1@3000@reef@19", WATER_DEFAULTS, WATER_LAYOUTS);
        assertProblem(ArenaCode.Problem.DEPTH, "1@3000@reef@33", WATER_DEFAULTS, WATER_LAYOUTS);
        assertProblem(ArenaCode.Problem.VENT_PERCENT, "1@3000@reef@26@101", WATER_DEFAULTS, WATER_LAYOUTS);
        // The bounds themselves are allowed.
        assertEquals("1@2500@cave@50@30@l@100", lava("1@2500@cave@50@30@l@100").text());
        assertEquals("1@20000@cave@0@5@l@0", lava("1@20000@cave@0@5@l@0").text());
    }

    @Test
    void theWaterVoidNeedsItsVentMinimumWhileOtherLayoutsAllowNone() {
        assertProblem(ArenaCode.Problem.VOID_VENT_PERCENT, "1@3000@void@26@9", WATER_DEFAULTS, WATER_LAYOUTS);
        assertProblem(ArenaCode.Problem.VOID_VENT_PERCENT, "1@3000@VOID@26@0", WATER_DEFAULTS, WATER_LAYOUTS);
        assertEquals("1@3000@void@26@10",
                ArenaCode.parse("1@3000@void@26@10", WATER_DEFAULTS, WATER_LAYOUTS).code().text());
        for (String layout : new String[] { "reef", "hall", "grotto", "rainbow", "random" }) {
            String text = "1@3000@" + layout + "@26@0";
            assertEquals(text, ArenaCode.parse(text, WATER_DEFAULTS, WATER_LAYOUTS).code().text());
        }
    }

    @Test
    void malformedTextsNameTheirProblem() {
        assertLavaProblem(ArenaCode.Problem.BLANK, "   ");
        assertLavaProblem(ArenaCode.Problem.MISSING_SEED, "@3000");
        assertLavaProblem(ArenaCode.Problem.AREA, "Vulkan@");
        assertLavaProblem(ArenaCode.Problem.TOO_MANY_PARTS, "1@3000@cave@15@5@l@40@7");
        assertProblem(ArenaCode.Problem.TOO_MANY_PARTS, "1@3000@forest@15@26", LIGHTNING_DEFAULTS,
                LIGHTNING_LAYOUTS);
    }

    @Test
    void aStoredCodeLoadsBackAndAMissingOrInvalidValueMakesItInvalid() {
        ArenaCode code = lava("Vulkan@12000@island@20@10@r@60");
        assertEquals(code, ArenaCode.load(code.save(), ArenaPortalBlock.Type.LAVA, LAVA_LAYOUTS).code());

        CompoundTag missing = code.save();
        missing.remove("GeyserPercent");
        assertEquals(ArenaCode.Problem.GEYSER_PERCENT,
                ArenaCode.load(missing, ArenaPortalBlock.Type.LAVA, LAVA_LAYOUTS).problem());
        CompoundTag tooSmall = code.save();
        tooSmall.putInt("Area", 100);
        assertEquals(ArenaCode.Problem.AREA, ArenaCode.load(tooSmall, ArenaPortalBlock.Type.LAVA, LAVA_LAYOUTS).problem());
        CompoundTag withSeparator = code.save();
        withSeparator.putString("Seed", "a@b");
        assertEquals(ArenaCode.Problem.TOO_MANY_PARTS,
                ArenaCode.load(withSeparator, ArenaPortalBlock.Type.LAVA, LAVA_LAYOUTS).problem());
        assertEquals(ArenaCode.Problem.MISSING_SEED,
                ArenaCode.load(new CompoundTag(), ArenaPortalBlock.Type.LAVA, LAVA_LAYOUTS).problem());

        ArenaCode water = ArenaCode.parse("Riff@3000@random@24@10", WATER_DEFAULTS, WATER_LAYOUTS).code();
        assertEquals(water, ArenaCode.load(water.save(), ArenaPortalBlock.Type.WATER, WATER_LAYOUTS).code());
    }

    @Test
    void valuesOfAnotherElementAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new ArenaCode(ArenaPortalBlock.Type.WATER, "1", 3000,
                Optional.empty(), new ArenaCode.LightningValues(10)));
    }

    @Test
    void changesCountEveryChangedOptionWithTheLavaFormsAsOne() {
        assertEquals(0, LAVA_DEFAULTS.changes(lava("0")));
        assertEquals(2, LAVA_DEFAULTS.changes(lava("Vulkan@12000")));
        assertEquals(1, LAVA_DEFAULTS.changes(lava("0@11000@random@15@5@-")), "Three forms switched off count once");
        assertEquals(7, LAVA_DEFAULTS.changes(lava("Vulkan@12000@island@20@10@l@0")));
        assertEquals(0, LAVA_DEFAULTS.changes(lava("00")), "A seed in another spelling of the same number is no change");
        assertThrows(IllegalArgumentException.class, () -> LAVA_DEFAULTS.changes(WATER_DEFAULTS));
    }

    @Test
    void changedPositionsNameEveryChangedOptionInCodeOrder() {
        assertEquals(List.of(), LAVA_DEFAULTS.changedPositions(lava("0")));
        assertEquals(List.of(1, 5, 6), LAVA_DEFAULTS.changedPositions(lava("0@12000@random@15@5@l@0")));
    }
}
