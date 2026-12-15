package de.codemorra.sheeper.world.arena;

import java.util.OptionalInt;
import java.util.regex.Pattern;

import javax.annotation.Nullable;

/**
 * The text a player stores on an elemental core to choose the seed and optionally the area and the water depth of an
 * arena. Without {@code @} the whole text is the seed. {@code <seed>@<area>} additionally sets the target area, and
 * {@code <seed>@<area>@<depth>} also the water depth, which only water cores accept. A seed follows vanilla's world
 * seed rules: a whole number within 64 bits is the seed itself, any other text becomes the seed through its hash.
 *
 * @param canonical the normalized text; entering it again yields the same seed, area and depth
 * @param seed the seed of the arena layout
 * @param area the requested target area in blocks squared, empty if the code leaves it to the config
 * @param depth the requested water depth in blocks, empty if the code leaves it to the config
 */
public record ArenaCode(String canonical, long seed, OptionalInt area, OptionalInt depth) {
    private static final Pattern WHOLE_NUMBER = Pattern.compile("[+-]?\\d+");

    /** Why a text is not an arena code. */
    public enum Problem {
        BLANK,
        TOO_MANY_AT_SIGNS,
        MISSING_SEED,
        MISSING_AREA,
        AREA_NOT_A_NUMBER,
        AREA_OUT_OF_RANGE,
        MISSING_DEPTH,
        DEPTH_NOT_A_NUMBER,
        DEPTH_OUT_OF_RANGE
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
        String[] parts = text.split("@", -1);
        if (parts.length > 3) {
            return invalid(Problem.TOO_MANY_AT_SIGNS);
        }
        String seedText = parts[0].trim();
        if (parts.length == 1) {
            return valid(seedText, OptionalInt.empty(), OptionalInt.empty());
        }
        if (seedText.isEmpty()) {
            return invalid(Problem.MISSING_SEED);
        }
        OptionalInt area = number(parts[1], ArenaSizeLimits.MIN_AREA, ArenaSizeLimits.MAX_AREA);
        if (area == null) {
            return invalid(parts[1].isBlank() ? Problem.MISSING_AREA
                    : isWholeNumber(parts[1]) ? Problem.AREA_OUT_OF_RANGE : Problem.AREA_NOT_A_NUMBER);
        }
        if (parts.length == 2) {
            return valid(seedText, area, OptionalInt.empty());
        }
        OptionalInt depth = number(parts[2], WaterDepthSettings.MIN_DEPTH, WaterDepthSettings.MAX_DEPTH);
        if (depth == null) {
            return invalid(parts[2].isBlank() ? Problem.MISSING_DEPTH
                    : isWholeNumber(parts[2]) ? Problem.DEPTH_OUT_OF_RANGE : Problem.DEPTH_NOT_A_NUMBER);
        }
        return valid(seedText, area, depth);
    }

    private static boolean isWholeNumber(String text) {
        return WHOLE_NUMBER.matcher(text.trim()).matches();
    }

    /** Returns a whole number within the bounds, or null if the text is none. */
    @Nullable
    private static OptionalInt number(String text, int min, int max) {
        if (!isWholeNumber(text)) {
            return null;
        }
        long value;
        try {
            value = Long.parseLong(text.trim());
        } catch (NumberFormatException overflow) {
            return null;
        }
        return value < min || value > max ? null : OptionalInt.of((int) value);
    }

    /**
     * Returns whether a core of an element accepts this code: a depth only on water cores.
     *
     * @param waterCore whether the core is a water core
     * @return whether the code fits the core
     */
    public boolean fitsCore(boolean waterCore) {
        return depth.isEmpty() || waterCore;
    }

    /**
     * Gives this code with an explicit area and, for a water arena, an explicit depth, so it recreates the same arena
     * whatever the config says.
     *
     * @param arenaArea the arena's area, appended if the code does not set one
     * @param arenaDepth the water arena's depth, appended if the code does not set one; empty for other arenas
     * @return the canonical code, completed by the area and depth it leaves to the config
     */
    public String withArenaSize(int arenaArea, OptionalInt arenaDepth) {
        String seedText = canonical.split("@", -1)[0];
        String withArea = seedText + "@" + area.orElse(arenaArea);
        OptionalInt shown = depth.isPresent() ? depth : arenaDepth;
        return shown.isPresent() ? withArea + "@" + shown.getAsInt() : withArea;
    }

    private static Result valid(String seedText, OptionalInt area, OptionalInt depth) {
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
        String canonical = canonicalSeed;
        if (area.isPresent()) {
            canonical += "@" + area.getAsInt();
        }
        if (depth.isPresent()) {
            canonical += "@" + depth.getAsInt();
        }
        return new Result(new ArenaCode(canonical, seed, area, depth), null);
    }

    private static Result invalid(Problem problem) {
        return new Result(null, problem);
    }
}
