package de.codemorra.sheeper.config;

import de.codemorra.sheeper.world.arena.ArenaCode;
import de.codemorra.sheeper.world.arena.ArenaLayoutDraw;
import net.minecraftforge.common.ForgeConfigSpec;

/** World-specific rules shared by the arenas of all elements. */
public final class ArenaConfig {
    public static final String FILE_NAME = "sheeper/arenas.toml";
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.BooleanValue CODE_AREA_ENABLED = BUILDER
            .comment("Whether arena codes may set the arena area with <seed>@<area> and, on water cores, also the",
                    "water depth with <seed>@<area>@<depth>.",
                    "If false, anvils reject such codes and portals refuse to activate with them; codes with only a seed keep working.",
                    "Changes apply to the next anvil use and portal activation. Existing arenas keep their area and depth.")
            .define("arena.codeAreaEnabled", true);

    public static final ForgeConfigSpec.BooleanValue SPECIAL_SHARE_ENABLED = BUILDER
            .comment("Whether random arenas draw the special layouts (lava and lightning: void and rainbow; water:",
                    "rainbow) with their own share, specialPercent. false draws every enabled layout alike, so each",
                    "comes as often as the others, and ignores specialPercent. Applies to the next portal activation;",
                    "existing arenas keep their layout.")
            .define("arena.layouts.specialShareEnabled", true);

    public static final ForgeConfigSpec.IntValue SPECIAL_LAYOUT_PERCENT = BUILDER
            .comment("Share of random arenas of every element that get a special layout (lava and lightning: void and",
                    "rainbow; water: rainbow), in percent; the others get one of the normal layouts. The share stays",
                    "the same however many layouts are enabled. 0 never draws a special layout, 100 always does while",
                    "one is enabled; a group without an enabled layout leaves its arenas to the other. Applies to the",
                    "next portal activation; existing arenas keep their layout. Ignored while specialShareEnabled is",
                    "false.")
            .defineInRange("arena.layouts.specialPercent", ArenaLayoutDraw.DEFAULT_SPECIAL_PERCENT, 0, 100);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private ArenaConfig() {
    }

    /** Returns the special layouts' share for the layout draw, or {@link ArenaLayoutDraw#WITHOUT_GROUPS}. */
    public static int specialLayoutPercent() {
        return SPECIAL_SHARE_ENABLED.get() ? SPECIAL_LAYOUT_PERCENT.get() : ArenaLayoutDraw.WITHOUT_GROUPS;
    }

    /**
     * Checks a valid code against the switch for codes with an area or a depth.
     *
     * @param code the code to check
     * @return whether the current settings accept the code
     */
    public static boolean allows(ArenaCode code) {
        return code.area().isEmpty() && code.depth().isEmpty() || CODE_AREA_ENABLED.get();
    }
}
