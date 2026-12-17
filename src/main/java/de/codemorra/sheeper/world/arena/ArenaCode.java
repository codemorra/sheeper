package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

import javax.annotation.Nullable;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * Every value that determines an arena of one element, as stored on a configured core and written as the full arena
 * code {@code <seed>@<area>@<layout>@<element values>}. The element values follow in a fixed order: lava
 * {@code <lavaPercent>@<craterLakePercent>@<forms>@<geyserPercent>} (forms: the letters {@code l}akes, {@code r}ivers,
 * {@code p}uddles of the enabled forms, {@code -} for none), lightning {@code <waterPercent>}, water
 * {@code <depth>@<ventPercent>}. The layout is a fixed, language-independent token or {@code random}, which leaves the
 * layout to the draw at activation. The seed follows vanilla's world seed rules: a whole number within 64 bits is the
 * seed itself, any other text becomes the seed through its hash, and the text is kept as entered.
 *
 * <p>The code only checks the technical bounds that hold on every server; whether a server allows a layout or a value
 * is checked where the code is used.
 *
 * @param element the arena element
 * @param seedText the seed as entered: a whole number in its canonical form or any other text
 * @param area the target area in blocks squared
 * @param layout the layout token, empty for a layout drawn at activation
 * @param values the element's values, matching the element
 */
public record ArenaCode(ArenaPortalBlock.Type element, String seedText, int area, Optional<String> layout,
        Values values) {
    /** The layout token of a layout drawn at activation. */
    public static final String RANDOM_LAYOUT = "random";
    private static final String SEPARATOR = "@";
    private static final String NO_FORMS = "-";
    private static final Pattern WHOLE_NUMBER = Pattern.compile("[+-]?\\d+");

    /** The values of one element, in the order of the code. */
    public sealed interface Values permits LavaValues, LightningValues, WaterValues {
    }

    /**
     * @param lavaPercent share of the interior outside the crater lake covered by further lava forms, in percent
     * @param craterLakePercent share of the interior covered by the crater lake, in percent
     * @param lakes whether side lakes may appear
     * @param rivers whether rivers may appear
     * @param puddles whether puddles may appear
     * @param geyserPercent the geyser density in percent of the densest spacing; 0 for none
     */
    public record LavaValues(int lavaPercent, int craterLakePercent, boolean lakes, boolean rivers, boolean puddles,
            int geyserPercent) implements Values {
    }

    /** @param waterPercent share of the interior outside the clearing covered by rivers and the lake, in percent */
    public record LightningValues(int waterPercent) implements Values {
    }

    /**
     * @param depth blocks from the water surface down to the deepest point of the floor
     * @param ventPercent the air vent density in percent of the highest sensible density
     */
    public record WaterValues(int depth, int ventPercent) implements Values {
    }

    /** Why a text or a stored core is no valid arena code. */
    public enum Problem {
        BLANK,
        TOO_MANY_PARTS,
        MISSING_SEED,
        AREA,
        LAYOUT,
        LAVA_PERCENT,
        CRATER_LAKE_PERCENT,
        LAVA_FORMS,
        GEYSER_PERCENT,
        WATER_PERCENT,
        DEPTH,
        VENT_PERCENT,
        /** The vent density lies below the layout's minimum, such as the water void's. */
        VOID_VENT_PERCENT
    }

    /**
     * The outcome of reading a code.
     *
     * @param code the code, null if it is invalid
     * @param problem the first reason the code is invalid, null if it is valid
     */
    public record Result(@Nullable ArenaCode code, @Nullable Problem problem) {
        public boolean isValid() {
            return code != null;
        }
    }

    /**
     * @throws IllegalArgumentException if the values do not belong to the element
     */
    public ArenaCode {
        if (!(switch (element) {
            case LAVA -> values instanceof LavaValues;
            case LIGHTNING -> values instanceof LightningValues;
            case WATER -> values instanceof WaterValues;
        })) {
            throw new IllegalArgumentException("Values " + values + " do not belong to " + element);
        }
    }

    /** Returns the seed the text stands for, by vanilla's world seed rule. */
    public long seed() {
        try {
            return Long.parseLong(seedText);
        } catch (NumberFormatException text) {
            return seedText.hashCode();
        }
    }

    /** Returns this code with another layout token, empty for a layout drawn at activation. */
    public ArenaCode withLayout(Optional<String> token) {
        return new ArenaCode(element, seedText, area, token, values);
    }

    /** Returns the full code text, which {@link #parse} reads back to an equal code. */
    public String text() {
        List<String> parts = new ArrayList<>(List.of(seedText, Integer.toString(area), layout.orElse(RANDOM_LAYOUT)));
        if (values instanceof LavaValues lava) {
            parts.addAll(List.of(Integer.toString(lava.lavaPercent()), Integer.toString(lava.craterLakePercent()),
                    forms(lava), Integer.toString(lava.geyserPercent())));
        } else if (values instanceof LightningValues lightning) {
            parts.add(Integer.toString(lightning.waterPercent()));
        } else if (values instanceof WaterValues water) {
            parts.addAll(List.of(Integer.toString(water.depth()), Integer.toString(water.ventPercent())));
        }
        return String.join(SEPARATOR, parts);
    }

    /**
     * Counts the options in which another code of the same element differs from this one: seed, area, layout and
     * each element value, the lava forms as one option. The arena altar charges one level per changed option.
     *
     * @param other the other code
     * @return the number of positions of the full code that differ
     * @throws IllegalArgumentException if the other code belongs to another element
     */
    public int changes(ArenaCode other) {
        return changedPositions(other).size();
    }

    /**
     * Returns the positions of the full code in which another code of the same element differs from this one:
     * 0 seed, 1 area, 2 layout, then the element values in the code's order.
     *
     * @param other the other code
     * @return the changed positions in ascending order
     * @throws IllegalArgumentException if the other code belongs to another element
     */
    public List<Integer> changedPositions(ArenaCode other) {
        if (other.element != element) {
            throw new IllegalArgumentException("Cannot compare a " + element + " code with a " + other.element
                    + " code");
        }
        String[] mine = text().split(SEPARATOR, -1);
        String[] theirs = other.text().split(SEPARATOR, -1);
        List<Integer> changed = new ArrayList<>();
        for (int position = 0; position < mine.length; position++) {
            if (!mine[position].equals(theirs[position])) {
                changed.add(position);
            }
        }
        return changed;
    }

    private static String forms(LavaValues lava) {
        String forms = (lava.lakes() ? "l" : "") + (lava.rivers() ? "r" : "") + (lava.puddles() ? "p" : "");
        return forms.isEmpty() ? NO_FORMS : forms;
    }

    /**
     * Reads a code text of the defaults' element. Every position may be left out from the end on, for example
     * {@code Vulkan} or {@code Vulkan@12000}; the defaults fill the positions left out.
     *
     * @param input the text
     * @param defaults the code whose values fill the positions the text leaves out; also sets the element
     * @param layouts the layout tokens of the element, without {@link #RANDOM_LAYOUT}
     * @return the code, or the first reason the text is none; a blank text is {@link Problem#BLANK}
     */
    public static Result parse(String input, ArenaCode defaults, Collection<String> layouts) {
        String text = input.trim();
        if (text.isEmpty()) {
            return invalid(Problem.BLANK);
        }
        List<String> fields = List.of(text.split(SEPARATOR, -1));
        List<String> full = List.of(defaults.text().split(SEPARATOR, -1));
        if (fields.size() > full.size()) {
            return invalid(Problem.TOO_MANY_PARTS);
        }
        List<String> parts = new ArrayList<>(fields.stream().map(String::trim).toList());
        parts.addAll(full.subList(fields.size(), full.size()));
        if (parts.get(0).isEmpty()) {
            return invalid(Problem.MISSING_SEED);
        }
        String seedText = canonicalSeed(parts.get(0));
        Integer area = number(parts.get(1), ArenaSizeLimits.MIN_AREA, ArenaSizeLimits.MAX_AREA);
        if (area == null) {
            return invalid(Problem.AREA);
        }
        String token = parts.get(2).toLowerCase(Locale.ROOT);
        if (!token.equals(RANDOM_LAYOUT) && !layouts.contains(token)) {
            return invalid(Problem.LAYOUT);
        }
        Optional<String> layout = token.equals(RANDOM_LAYOUT) ? Optional.empty() : Optional.of(token);
        List<String> rest = parts.subList(3, parts.size());
        Values values;
        switch (defaults.element()) {
            case LAVA -> {
                Integer lava = number(rest.get(0), 0, LavaArenaLimits.MAX_LAVA_PERCENT);
                Integer crater = number(rest.get(1), LavaArenaLimits.MIN_CRATER_LAKE_PERCENT,
                        LavaArenaLimits.MAX_CRATER_LAKE_PERCENT);
                String forms = rest.get(2).toLowerCase(Locale.ROOT);
                Integer geysers = number(rest.get(3), 0, 100);
                Problem problem = lava == null ? Problem.LAVA_PERCENT : crater == null ? Problem.CRATER_LAKE_PERCENT
                        : !validForms(forms) ? Problem.LAVA_FORMS : geysers == null ? Problem.GEYSER_PERCENT : null;
                if (problem != null) {
                    return invalid(problem);
                }
                values = new LavaValues(lava, crater, forms.contains("l"), forms.contains("r"), forms.contains("p"),
                        geysers);
            }
            case LIGHTNING -> {
                Integer water = number(rest.get(0), 0, LightningArenaSettings.MAX_WATER_PERCENT);
                if (water == null) {
                    return invalid(Problem.WATER_PERCENT);
                }
                values = new LightningValues(water);
            }
            case WATER -> {
                Integer depth = number(rest.get(0), WaterDepthSettings.MIN_DEPTH, WaterDepthSettings.MAX_DEPTH);
                Integer vents = number(rest.get(1), 0, 100);
                if (depth == null || vents == null) {
                    return invalid(depth == null ? Problem.DEPTH : Problem.VENT_PERCENT);
                }
                if (vents < WaterArenaLimits.minVentPercent(layout)) {
                    return invalid(Problem.VOID_VENT_PERCENT);
                }
                values = new WaterValues(depth, vents);
            }
            default -> throw new IllegalStateException("Unknown element " + defaults.element());
        }
        return new Result(new ArenaCode(defaults.element(), seedText, area, layout, values), null);
    }

    /** Accepts the letters l, r and p at most once each, in any order, or - for no form. */
    private static boolean validForms(String forms) {
        if (forms.equals(NO_FORMS)) {
            return true;
        }
        if (forms.isEmpty() || forms.length() > 3) {
            return false;
        }
        return forms.chars().allMatch(letter -> "lrp".indexOf(letter) >= 0)
                && forms.chars().distinct().count() == forms.length();
    }

    /** Keeps a whole number within 64 bits in its canonical form and any other text as entered. */
    private static String canonicalSeed(String text) {
        try {
            return Long.toString(Long.parseLong(text));
        } catch (NumberFormatException notANumber) {
            return text;
        }
    }

    /** Returns a whole number within the bounds, or null if the text is none. */
    @Nullable
    private static Integer number(String text, int min, int max) {
        if (!WHOLE_NUMBER.matcher(text).matches()) {
            return null;
        }
        try {
            long value = Long.parseLong(text);
            return value < min || value > max ? null : (int) value;
        } catch (NumberFormatException overflow) {
            return null;
        }
    }

    /** Stores every value structurally in the tag. */
    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Seed", seedText);
        tag.putInt("Area", area);
        tag.putString("Layout", layout.orElse(RANDOM_LAYOUT));
        if (values instanceof LavaValues lava) {
            tag.putInt("LavaPercent", lava.lavaPercent());
            tag.putInt("CraterLakePercent", lava.craterLakePercent());
            tag.putBoolean("Lakes", lava.lakes());
            tag.putBoolean("Rivers", lava.rivers());
            tag.putBoolean("Puddles", lava.puddles());
            tag.putInt("GeyserPercent", lava.geyserPercent());
        } else if (values instanceof LightningValues lightning) {
            tag.putInt("WaterPercent", lightning.waterPercent());
        } else if (values instanceof WaterValues water) {
            tag.putInt("Depth", water.depth());
            tag.putInt("VentPercent", water.ventPercent());
        }
        return tag;
    }

    /**
     * Reads a code stored by {@link #save}, checking it like a code text; a missing value makes the code invalid.
     *
     * @param tag the stored tag
     * @param element the element of the core it is stored on
     * @param layouts the layout tokens of the element, without {@link #RANDOM_LAYOUT}
     * @return the code, or the first reason the stored values are none
     */
    public static Result load(CompoundTag tag, ArenaPortalBlock.Type element, Collection<String> layouts) {
        if (!tag.contains("Seed", Tag.TAG_STRING) || tag.getString("Seed").isBlank()) {
            return invalid(Problem.MISSING_SEED);
        }
        List<String> parts = new ArrayList<>(List.of(tag.getString("Seed").trim(), intText(tag, "Area"),
                tag.contains("Layout", Tag.TAG_STRING) ? tag.getString("Layout") : ""));
        switch (element) {
            case LAVA -> parts.addAll(List.of(intText(tag, "LavaPercent"), intText(tag, "CraterLakePercent"),
                    storedForms(tag), intText(tag, "GeyserPercent")));
            case LIGHTNING -> parts.add(intText(tag, "WaterPercent"));
            case WATER -> parts.addAll(List.of(intText(tag, "Depth"), intText(tag, "VentPercent")));
        }
        if (parts.stream().anyMatch(part -> part.contains(SEPARATOR))) {
            return invalid(Problem.TOO_MANY_PARTS);
        }
        return parse(String.join(SEPARATOR, parts), placeholder(element), layouts);
    }

    private static String intText(CompoundTag tag, String key) {
        return tag.contains(key, Tag.TAG_INT) ? Integer.toString(tag.getInt(key)) : "";
    }

    private static String storedForms(CompoundTag tag) {
        if (!tag.contains("Lakes", Tag.TAG_BYTE) || !tag.contains("Rivers", Tag.TAG_BYTE)
                || !tag.contains("Puddles", Tag.TAG_BYTE)) {
            return "";
        }
        return forms(new LavaValues(0, 0, tag.getBoolean("Lakes"), tag.getBoolean("Rivers"),
                tag.getBoolean("Puddles"), 0));
    }

    /** A code of the element whose positions are never used, since a stored code sets every one. */
    private static ArenaCode placeholder(ArenaPortalBlock.Type element) {
        Values values = switch (element) {
            case LAVA -> new LavaValues(0, LavaArenaLimits.MIN_CRATER_LAKE_PERCENT, false, false, false, 0);
            case LIGHTNING -> new LightningValues(0);
            case WATER -> new WaterValues(WaterDepthSettings.MIN_DEPTH, 0);
        };
        return new ArenaCode(element, "0", ArenaSizeLimits.MIN_AREA, Optional.empty(), values);
    }

    private static Result invalid(Problem problem) {
        return new Result(null, problem);
    }
}
