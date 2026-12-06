package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.OptionalInt;

import org.junit.jupiter.api.Test;

class ArenaCodeTest {
    private static ArenaCode parse(String input) {
        ArenaCode.Result result = ArenaCode.parse(input);
        assertTrue(result.isValid(), "Expected a valid code: " + input + ", got " + result.problem());
        return result.code();
    }

    private static void assertProblem(ArenaCode.Problem expected, String input) {
        ArenaCode.Result result = ArenaCode.parse(input);
        assertNull(result.code(), input + " must be rejected");
        assertEquals(expected, result.problem(), input);
    }

    @Test
    void aWholeNumberIsTheSeed() {
        assertEquals(new ArenaCode("12345", 12345L, OptionalInt.empty()), parse("12345"));
        assertEquals(new ArenaCode("-7", -7L, OptionalInt.empty()), parse("-7"));
        assertEquals(Long.MAX_VALUE, parse(Long.toString(Long.MAX_VALUE)).seed());
    }

    @Test
    void textBecomesTheSeedThroughItsHashLikeInVanilla() {
        assertEquals(new ArenaCode("Max", "Max".hashCode(), OptionalInt.empty()), parse("Max"));
        assertEquals("Lava Fields".hashCode(), parse("Lava Fields").seed());
    }

    @Test
    void aNumberBeyond64BitsIsHashedAsText() {
        String tooLarge = "9223372036854775808";
        assertEquals(new ArenaCode(tooLarge, tooLarge.hashCode(), OptionalInt.empty()), parse(tooLarge));
        assertEquals(new ArenaCode(tooLarge + "@5000", tooLarge.hashCode(), OptionalInt.of(5000)),
                parse(tooLarge + "@5000"));
    }

    @Test
    void aNumberOrTextSeedMayCarryAnArea() {
        assertEquals(new ArenaCode("42@5000", 42L, OptionalInt.of(5000)), parse("42@5000"));
        assertEquals(new ArenaCode("-1@2500", -1L, OptionalInt.of(2500)), parse("-1@2500"));
        assertEquals(new ArenaCode("Vulkan@12000", "Vulkan".hashCode(), OptionalInt.of(12000)), parse("Vulkan@12000"));
        assertEquals(new ArenaCode("2wd7q@3000", "2wd7q".hashCode(), OptionalInt.of(3000)), parse("2wd7q@3000"));
    }

    @Test
    void theAreaMustStayWithinTheGlobalLimits() {
        parse("1@2500");
        parse("1@20000");
        for (String code : new String[] { "1@2499", "1@20001", "1@0", "1@-5000", "1@99999999999999999999", "2wd7q@348" }) {
            assertProblem(ArenaCode.Problem.AREA_OUT_OF_RANGE, code);
        }
    }

    @Test
    void theAreaMustBeAWholeNumber() {
        assertProblem(ArenaCode.Problem.AREA_NOT_A_NUMBER, "Max@Home");
        assertProblem(ArenaCode.Problem.AREA_NOT_A_NUMBER, "12@5000.5");
        assertProblem(ArenaCode.Problem.AREA_NOT_A_NUMBER, "12@abc");
    }

    @Test
    void anAtSignNeedsASeedAndAnAreaAroundIt() {
        assertProblem(ArenaCode.Problem.MISSING_SEED, "@12000");
        assertProblem(ArenaCode.Problem.MISSING_SEED, "  @");
        assertProblem(ArenaCode.Problem.MISSING_AREA, "Vulkan@");
        assertProblem(ArenaCode.Problem.MISSING_AREA, "Vulkan @  ");
        assertProblem(ArenaCode.Problem.MULTIPLE_AT_SIGNS, "a@b@5000");
        assertProblem(ArenaCode.Problem.MULTIPLE_AT_SIGNS, "7@5000@");
    }

    @Test
    void blankInputIsNoCode() {
        assertProblem(ArenaCode.Problem.BLANK, "");
        assertProblem(ArenaCode.Problem.BLANK, "  \t");
    }

    @Test
    void whitespaceIsIgnoredAroundTheCode() {
        assertEquals(parse("42@5000"), parse("  42 @ 5000 "));
        assertEquals(parse("Vulkan@12000"), parse(" Vulkan @ 12000"));
        assertEquals(parse("7"), parse("\t7 "));
        assertEquals(parse("Max"), parse(" Max "));
    }

    @Test
    void theCanonicalFormYieldsTheSameCode() {
        for (String input : new String[] { "+5", "007", " 9 @ +3000", "Max", "Vulkan @ 12000", "9223372036854775808" }) {
            ArenaCode code = parse(input);
            assertEquals(code, parse(code.canonical()), input);
        }
    }

    @Test
    void aCodeWithAreaKeepsTheSeedAndSetsTheArea() {
        for (String input : new String[] { "Vulkan", "-1234567", "9223372036854775808" }) {
            ArenaCode code = parse(input);
            ArenaCode withArea = parse(code.withArea(12000));
            assertEquals(code.seed(), withArea.seed(), input);
            assertEquals(12000, withArea.area().orElseThrow(), input);
        }
        assertEquals("Vulkan@3000", parse("Vulkan@3000").withArea(12000), "An area in the code must win");
    }
}
