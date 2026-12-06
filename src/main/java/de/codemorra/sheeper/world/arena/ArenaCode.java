package de.codemorra.sheeper.world.arena;

import java.util.OptionalInt;
import java.util.regex.Pattern;

import javax.annotation.Nullable;

/**
 * The text a player stores on an elemental core to choose the seed and optionally the area of an
 * arena. Without {@code @} the whole text is the seed. {@code <seed>@<area>} additionally sets the
 * target area. A seed follows vanilla's world seed rules: a whole number within 64 bits is the seed
 * itself, any other text becomes the seed through its hash.
 *
 * @param canonical the normalized text; entering it again yields the same seed and area
 * @param seed the seed of the arena layout
 * @param area the requested target area in blocks squared, empty if the code leaves it to the config
 */
public record ArenaCode(String canonical, long seed, OptionalInt area) {
    private static final Pattern WHOLE_NUMBER = Pattern.compile("[+-]?\\d+");

    /** Why a text is not an arena code. */
    public enum Problem {
        BLANK,
        MULTIPLE_AT_SIGNS,
        MISSING_SEED,
        MISSING_AREA,
        AREA_NOT_A_NUMBER,
        AREA_OUT_OF_RANGE
    }

    /**
     * The outcome of {@link #parse}.
     *
     * @param code the code, null if the text is invalid
     * @param problem the reason the text is invalid, null if it is a code
     */
    public record Result(@Nullable ArenaCode code, @Nullable Problem problem) {
        public boolean isValid() {
            return code != null;
        }
    }

    /**
     * Checks entered text.
     *
     * @param input the text, for example from an anvil name field
     * @return the code, or the reason the text is none. A blank text is {@link Problem#BLANK}.
     */
    public static Result parse(String input) {
        String text = input.trim();
        if (text.isEmpty()) {
            return invalid(Problem.BLANK);
        }
        int at = text.indexOf('@');
        if (at < 0) {
            return valid(text, OptionalInt.empty());
        }
        if (text.indexOf('@', at + 1) >= 0) {
            return invalid(Problem.MULTIPLE_AT_SIGNS);
        }
        String seedText = text.substring(0, at).trim();
        String areaText = text.substring(at + 1).trim();
        if (seedText.isEmpty()) {
            return invalid(Problem.MISSING_SEED);
        }
        if (areaText.isEmpty()) {
            return invalid(Problem.MISSING_AREA);
        }
        if (!WHOLE_NUMBER.matcher(areaText).matches()) {
            return invalid(Problem.AREA_NOT_A_NUMBER);
        }
        long area;
        try {
            area = Long.parseLong(areaText);
        } catch (NumberFormatException overflow) {
            return invalid(Problem.AREA_OUT_OF_RANGE);
        }
        if (area < ArenaSizeLimits.MIN_AREA || area > ArenaSizeLimits.MAX_AREA) {
            return invalid(Problem.AREA_OUT_OF_RANGE);
        }
        return valid(seedText, OptionalInt.of((int) area));
    }

    /**
     * Gives this code with an explicit area, so it recreates the same arena whatever the config says.
     *
     * @param fallbackArea the area to append if the code does not set one
     * @return the canonical code if it sets an area, otherwise the code followed by {@code @fallbackArea}
     */
    public String withArea(int fallbackArea) {
        return area.isPresent() ? canonical : canonical + "@" + fallbackArea;
    }

    private static Result valid(String seedText, OptionalInt area) {
        // Same rule as WorldGenSettings.parseSeed, which cannot be loaded without Minecraft's bootstrap.
        // Numbers beyond 64 bits are hashed as text and keep their text as canonical form.
        long seed;
        String canonicalSeed;
        try {
            seed = Long.parseLong(seedText);
            canonicalSeed = Long.toString(seed);
        } catch (NumberFormatException text) {
            seed = seedText.hashCode();
            canonicalSeed = seedText;
        }
        String canonical = area.isPresent() ? canonicalSeed + "@" + area.getAsInt() : canonicalSeed;
        return new Result(new ArenaCode(canonical, seed, area), null);
    }

    private static Result invalid(Problem problem) {
        return new Result(null, problem);
    }
}
