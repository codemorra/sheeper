package de.codemorra.sheeper.config;

import de.codemorra.sheeper.world.arena.ArenaLayoutDraw;
import net.minecraftforge.common.ForgeConfigSpec;

/** World-specific rules shared by the arenas of all elements. */
public final class ArenaConfig {
    public static final String FILE_NAME = "sheeper/arenas.toml";
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.BooleanValue LIMIT_TO_RANDOM_RANGES = BUILDER
            .comment("Whether configured cores may only use an area and, on water cores, a water depth within the",
                    "element's random ranges (arena.randomMinArea to arena.randomMaxArea and",
                    "arena.randomMinWaterDepthBlocks to arena.randomMaxWaterDepthBlocks in the element's file). false",
                    "allows the full technical bounds: area 2500 to 20000, depth 20 to 32. A core beyond the allowed",
                    "values is refused at the portal with a message, also when it was configured before a change.",
                    "Applies to the next portal activation; existing arenas keep their area and depth.")
            .define("arena.altar.limitToRandomRanges", false);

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

    public static final ForgeConfigSpec.BooleanValue UNLOCK_REQUIRED = BUILDER
            .comment("Whether players must unlock a layout before they can choose it at an arena altar. A player",
                    "unlocks a layout by entering an arena of it, whoever opened it; the unlocks are advancements in",
                    "the \"Arena Layouts\" tab, which operators can grant or revoke with /sheeper layouts. false lets",
                    "every player choose every enabled layout, for example on creative servers. Applies at once.")
            .define("arena.layouts.unlockRequired", true);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private ArenaConfig() {
    }

    /** Returns the special layouts' share for the layout draw, or {@link ArenaLayoutDraw#WITHOUT_GROUPS}. */
    public static int specialLayoutPercent() {
        return SPECIAL_SHARE_ENABLED.get() ? SPECIAL_LAYOUT_PERCENT.get() : ArenaLayoutDraw.WITHOUT_GROUPS;
    }
}
