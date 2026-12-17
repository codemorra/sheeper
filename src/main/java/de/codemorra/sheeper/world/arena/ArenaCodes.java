package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.config.ArenaConfig;
import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.config.LightningSheeperConfig;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Connects arena codes to the server's config and to the arenas: the layouts and defaults of an element, the values a
 * server allows, the settings a code reserves, the code of an existing arena and the texts that describe a code.
 */
public final class ArenaCodes {
    /** The step in blocks squared of the area slider, to which the default area is rounded. */
    public static final int AREA_STEP = 500;

    private ArenaCodes() {
    }

    /**
     * Inclusive bounds of a value.
     *
     * @param min the smallest allowed value
     * @param max the largest allowed value
     */
    public record Bounds(int min, int max) {
        public boolean contains(int value) {
            return value >= min && value <= max;
        }
    }

    /** Returns the layout tokens of an element, without {@link ArenaCode#RANDOM_LAYOUT}. */
    public static List<String> layoutTokens(ArenaPortalBlock.Type element) {
        return switch (element) {
            case LAVA -> LavaArenaVariant.tokens();
            case LIGHTNING -> LightningArenaVariant.tokens();
            case WATER -> WaterArenaVariant.tokens();
        };
    }

    /**
     * Returns the code a core of the element gets when nothing is changed: the middle of the area range and, for
     * water, of the depth range, rounded to the slider step; the other values from the config; a random layout.
     *
     * @param element the element
     * @param seedText the seed text the code carries
     * @return the default code
     */
    public static ArenaCode defaults(ArenaPortalBlock.Type element, String seedText) {
        ArenaAreaSettings areas = areaSettings(element);
        int area = midpoint(areas.randomMinArea(), areas.randomMaxArea(), AREA_STEP);
        ArenaCode.Values values = switch (element) {
            case LAVA -> {
                LavaTerrain terrain = LavaSheeperConfig.terrain();
                yield new ArenaCode.LavaValues(terrain.lavaPercent(), terrain.craterLakePercent(), terrain.lakes(),
                        terrain.rivers(), terrain.puddles(), LavaArenaLimits.geyserPercent(terrain.areaPerGeyser()));
            }
            case LIGHTNING -> new ArenaCode.LightningValues(LightningSheeperConfig.WATER_PERCENT.get());
            case WATER -> new ArenaCode.WaterValues(midpoint(WaterSheeperConfig.RANDOM_MIN_WATER_DEPTH.get(),
                    WaterSheeperConfig.RANDOM_MAX_WATER_DEPTH.get(), 1), WaterSheeperConfig.AIR_VENT_DENSITY.get());
        };
        return new ArenaCode(element, seedText, area, Optional.empty(), values);
    }

    /**
     * Returns the middle of a range rounded to a multiple of the step, kept within the range.
     *
     * @param first one inclusive bound
     * @param second the other inclusive bound
     * @param step the step to round to, positive
     */
    static int midpoint(int first, int second, int step) {
        int min = Math.min(first, second);
        int max = Math.max(first, second);
        long rounded = Math.round((min + max) / 2.0D / step) * step;
        return (int) Math.max(min, Math.min(max, rounded));
    }

    /** Returns the area range from which arenas of an element without a code draw their area. */
    public static ArenaAreaSettings areaSettings(ArenaPortalBlock.Type element) {
        return switch (element) {
            case LAVA -> LavaSheeperConfig.areaSettings();
            case LIGHTNING -> LightningSheeperConfig.areaSettings();
            case WATER -> WaterSheeperConfig.areaSettings();
        };
    }

    /** Returns the range random arenas of the element draw their area from, its bounds in order. */
    public static Bounds randomArea(ArenaPortalBlock.Type element) {
        ArenaAreaSettings areas = areaSettings(element);
        return new Bounds(Math.min(areas.randomMinArea(), areas.randomMaxArea()),
                Math.max(areas.randomMinArea(), areas.randomMaxArea()));
    }

    /** Returns the range random water arenas draw their depth from, its bounds in order. */
    public static Bounds randomDepth() {
        int first = WaterSheeperConfig.RANDOM_MIN_WATER_DEPTH.get();
        int second = WaterSheeperConfig.RANDOM_MAX_WATER_DEPTH.get();
        return new Bounds(Math.min(first, second), Math.max(first, second));
    }

    /** Returns the areas a configured core of the element may use on this server. */
    public static Bounds allowedArea(ArenaPortalBlock.Type element) {
        return ArenaConfig.LIMIT_TO_RANDOM_RANGES.get() ? randomArea(element)
                : new Bounds(ArenaSizeLimits.MIN_AREA, ArenaSizeLimits.MAX_AREA);
    }

    /** Returns the water depths a configured water core may use on this server. */
    public static Bounds allowedDepth() {
        return ArenaConfig.LIMIT_TO_RANDOM_RANGES.get() ? randomDepth()
                : new Bounds(WaterDepthSettings.MIN_DEPTH, WaterDepthSettings.MAX_DEPTH);
    }

    /** Returns what this server allows arenas of the element to use. */
    public static ArenaAllowance allowance(ArenaPortalBlock.Type element) {
        boolean lava = element == ArenaPortalBlock.Type.LAVA;
        return new ArenaAllowance(enabledTokens(element), allowedArea(element), allowedDepth(),
                !lava || LavaSheeperConfig.LAKES_ENABLED.get(), !lava || LavaSheeperConfig.RIVERS_ENABLED.get(),
                !lava || LavaSheeperConfig.PUDDLES_ENABLED.get(), !lava || LavaSheeperConfig.GEYSERS_ENABLED.get());
    }

    /**
     * Checks a valid code against this server: its layout must be enabled, its area and water depth allowed and
     * every arena extra it uses permitted.
     *
     * @param code the code of a configured core
     * @return the message naming why the server refuses the code, empty if it accepts it
     */
    public static Optional<Component> refusal(ArenaCode code) {
        return allowance(code.element()).refusal(code);
    }

    /** Returns the layout tokens of an element that this server's config enables. */
    public static List<String> enabledTokens(ArenaPortalBlock.Type element) {
        return switch (element) {
            case LAVA -> LavaSheeperConfig.enabledLayouts().stream().map(LavaArenaVariant::token).toList();
            case LIGHTNING -> LightningSheeperConfig.enabledLayouts().stream().map(LightningArenaVariant::token)
                    .toList();
            case WATER -> WaterSheeperConfig.enabledLayouts().stream().map(WaterArenaVariant::token).toList();
        };
    }

    /**
     * Returns the settings a code reserves. A code without a layout draws it among the enabled layouts from a value
     * independent of the seed, so a copied seed never decides the layout.
     *
     * @param code the code
     * @param layoutDraw the value the layout is drawn from when the code leaves it open
     * @return the settings of the arena
     * @throws IllegalArgumentException if the code's layout token is unknown
     */
    public static ArenaSettings settings(ArenaCode code, long layoutDraw) {
        int special = ArenaConfig.specialLayoutPercent();
        String token = code.layout().orElse(null);
        if (code.values() instanceof ArenaCode.LavaValues lava) {
            LavaArenaVariant variant = token == null
                    ? LavaArenaVariant.forSeed(layoutDraw, LavaSheeperConfig.enabledLayouts(), special)
                    : LavaArenaVariant.byToken(token).orElseThrow(() -> unknown(code));
            return new LavaArenaSettings(variant, new LavaTerrain(lava.craterLakePercent(), lava.lavaPercent(),
                    lava.lakes(), lava.rivers(), lava.puddles(), LavaArenaLimits.areaPerGeyser(lava.geyserPercent())));
        }
        if (code.values() instanceof ArenaCode.LightningValues lightning) {
            LightningArenaVariant variant = token == null
                    ? LightningArenaVariant.forSeed(layoutDraw, LightningSheeperConfig.enabledLayouts(), special)
                    : LightningArenaVariant.byToken(token).orElseThrow(() -> unknown(code));
            return new LightningArenaSettings(variant, lightning.waterPercent());
        }
        ArenaCode.WaterValues water = (ArenaCode.WaterValues) code.values();
        WaterArenaVariant variant = token == null
                ? WaterArenaVariant.forSeed(layoutDraw, WaterSheeperConfig.enabledLayouts(), special)
                : WaterArenaVariant.byToken(token).orElseThrow(() -> unknown(code));
        // A drawn layout raises the density to its minimum; a code naming the layout already holds it.
        return new WaterArenaSettings(variant, water.depth(), Math.max(water.ventPercent(),
                WaterArenaLimits.minVentPercent(Optional.of(variant.token()))));
    }

    private static IllegalArgumentException unknown(ArenaCode code) {
        return new IllegalArgumentException("Unknown layout in arena code " + code.text());
    }

    /**
     * Returns the code of a random arena, as an unmodified core opens it: area and water depth drawn from the seed
     * within the config's ranges, the other values from the config, the layout left to the draw.
     *
     * @param element the element
     * @param seed the arena's random seed
     * @return the code, whose seed text is the seed
     */
    public static ArenaCode random(ArenaPortalBlock.Type element, long seed) {
        ArenaCode defaults = defaults(element, Long.toString(seed));
        ArenaCode.Values values = defaults.values() instanceof ArenaCode.WaterValues water
                ? new ArenaCode.WaterValues(WaterSheeperConfig.depthSettings().depthFor(seed), water.ventPercent())
                : defaults.values();
        return new ArenaCode(element, defaults.seedText(), areaSettings(element).areaFor(seed), Optional.empty(),
                values);
    }

    /**
     * Returns the full code that recreates an existing arena: the seed as it was entered, its area, its layout and
     * every element value it was built with.
     *
     * @param reservation the arena's reservation
     * @return the code, never with a random layout
     * @throws IllegalArgumentException if the reservation's settings belong to no known element
     */
    public static ArenaCode of(ArenaSlots.Reservation reservation) {
        String stored = reservation.code();
        String seedText = stored.isEmpty() ? Long.toString(reservation.seed()) : stored.split("@", -1)[0];
        ArenaSettings settings = reservation.settings();
        if (settings instanceof LavaArenaSettings lava) {
            LavaTerrain terrain = lava.terrain();
            return new ArenaCode(ArenaPortalBlock.Type.LAVA, seedText, reservation.targetArea(),
                    Optional.of(lava.variant().token()), new ArenaCode.LavaValues(terrain.lavaPercent(),
                            terrain.craterLakePercent(), terrain.lakes(), terrain.rivers(), terrain.puddles(),
                            LavaArenaLimits.geyserPercent(terrain.areaPerGeyser())));
        }
        if (settings instanceof LightningArenaSettings lightning) {
            return new ArenaCode(ArenaPortalBlock.Type.LIGHTNING, seedText, reservation.targetArea(),
                    Optional.of(lightning.variant().token()), new ArenaCode.LightningValues(lightning.waterPercent()));
        }
        if (settings instanceof WaterArenaSettings water) {
            return new ArenaCode(ArenaPortalBlock.Type.WATER, seedText, reservation.targetArea(),
                    Optional.of(water.variant().token()), new ArenaCode.WaterValues(water.depth(),
                            water.ventPercent()));
        }
        throw new IllegalArgumentException("Unknown arena settings " + settings);
    }

    /** Returns the localized name of a layout, or of the random layout for an empty token. */
    public static MutableComponent layoutName(ArenaPortalBlock.Type element, Optional<String> token) {
        return token.map(name -> Component.translatable("arena_layout.sheeper." + element.getSerializedName() + "."
                + name)).orElseGet(() -> Component.translatable("arena_layout.sheeper.random"));
    }

    /** Returns the localized reason a code is invalid, naming the allowed values. */
    public static MutableComponent problem(ArenaCode.Problem problem) {
        String key = "arena_code.sheeper.problem." + problem.name().toLowerCase(Locale.ROOT);
        return switch (problem) {
            case AREA -> Component.translatable(key, ArenaSizeLimits.MIN_AREA, ArenaSizeLimits.MAX_AREA);
            case LAVA_PERCENT -> Component.translatable(key, 0, LavaArenaLimits.MAX_LAVA_PERCENT);
            case CRATER_LAKE_PERCENT -> Component.translatable(key, LavaArenaLimits.MIN_CRATER_LAKE_PERCENT,
                    LavaArenaLimits.MAX_CRATER_LAKE_PERCENT);
            case WATER_PERCENT -> Component.translatable(key, 0, LightningArenaSettings.MAX_WATER_PERCENT);
            case DEPTH -> Component.translatable(key, WaterDepthSettings.MIN_DEPTH, WaterDepthSettings.MAX_DEPTH);
            case GEYSER_PERCENT, VENT_PERCENT -> Component.translatable(key, 0, 100);
            case VOID_VENT_PERCENT -> Component.translatable(key, WaterArenaLimits.MIN_VOID_VENT_PERCENT, 100);
            default -> Component.translatable(key);
        };
    }

    /** Returns the readable lines of a code's seed, area and layout, as a core's tooltip always shows them. */
    public static List<Component> describe(ArenaCode code) {
        return List.of(line("seed", code.seedText()), line("area", code.area()),
                line("layout", layoutName(code.element(), code.layout())));
    }

    /** Returns one readable line per element value of a code, as a core's tooltip shows them on request. */
    public static List<Component> details(ArenaCode code) {
        List<Component> lines = new ArrayList<>();
        if (code.values() instanceof ArenaCode.LavaValues lava) {
            lines.add(line("lava_percent", lava.lavaPercent()));
            lines.add(line("crater_lake_percent", lava.craterLakePercent()));
            lines.add(line("lava_forms", lavaForms(lava)));
            lines.add(line("geyser_percent", lava.geyserPercent()));
        } else if (code.values() instanceof ArenaCode.LightningValues lightning) {
            lines.add(line("water_percent", lightning.waterPercent()));
        } else if (code.values() instanceof ArenaCode.WaterValues water) {
            lines.add(line("depth", water.depth()));
            lines.add(line("vent_percent", water.ventPercent()));
        }
        return lines;
    }

    private static Component lavaForms(ArenaCode.LavaValues lava) {
        List<String> forms = new ArrayList<>();
        if (lava.lakes()) {
            forms.add("lakes");
        }
        if (lava.rivers()) {
            forms.add("rivers");
        }
        if (lava.puddles()) {
            forms.add("puddles");
        }
        if (forms.isEmpty()) {
            return Component.translatable("arena_code.sheeper.lava_forms.none");
        }
        MutableComponent text = Component.empty();
        for (int index = 0; index < forms.size(); index++) {
            if (index > 0) {
                text.append(", ");
            }
            text.append(Component.translatable("arena_code.sheeper.lava_forms." + forms.get(index)));
        }
        return text;
    }

    private static Component line(String value, Object argument) {
        return Component.translatable("arena_code.sheeper.value." + value, argument).withStyle(ChatFormatting.GRAY);
    }
}
