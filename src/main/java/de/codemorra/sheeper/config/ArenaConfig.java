package de.codemorra.sheeper.config;

import de.codemorra.sheeper.world.arena.ArenaEntry;
import de.codemorra.sheeper.world.arena.ArenaLayoutDraw;
import net.minecraftforge.common.ForgeConfigSpec;

/** World-specific rules shared by the arenas and bosses of all elements. */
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

    public static final ForgeConfigSpec.BooleanValue RESCUE_HARDCORE_ENABLED = BUILDER
            .comment("Whether players in a hardcore world are rescued instead of dying in an arena. A rescued player",
                    "is carried to the arena's portal room with half health and is out of a running boss fight. false",
                    "lets them die as hardcore intends. Applies at once.")
            .define("arena.rescue.hardcoreEnabled", false);

    public static final ForgeConfigSpec.BooleanValue RESCUE_KILL_COMMAND_ENABLED = BUILDER
            .comment("Whether players hit by /kill in an arena are rescued instead of dying, like from any other",
                    "lethal hit. false lets /kill kill them; a kill run through /execute or a function is still",
                    "rescued. Applies at once.")
            .define("arena.rescue.killCommandEnabled", true);

    public static final ForgeConfigSpec.BooleanValue ENTRY_WINDOW_ENABLED = BUILDER
            .comment("Whether a boss fight closes to newcomers after an entry window. From the fight start (the",
                    "boss's appearance, or after a reset the first hit, approach or a few seconds in the fight area)",
                    "every player may enter the fight; afterwards only the players then fighting stay in, and whoever",
                    "leaves stays out until victory or the boss's full recovery. false keeps entry open throughout the",
                    "fight. Either way entry locks while the boss recovers after every fighter has left. Applies from",
                    "the next fight start.")
            .define("boss.entryWindow.enabled", true);

    public static final ForgeConfigSpec.DoubleValue ENTRY_WINDOW_SECONDS = BUILDER
            .comment("Length of a boss fight's entry window in seconds, counted in game ticks from the fight start.",
                    "Applies from the next fight start; a running window keeps its end. Ignored while",
                    "boss.entryWindow.enabled is false.")
            .defineInRange("boss.entryWindow.seconds", 30.0D, 5.0D, 300.0D);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private ArenaConfig() {
    }

    /** Returns the length of an entry window starting now, or {@link ArenaEntry#UNLIMITED} while it is disabled. */
    public static int entryWindowTicks() {
        return ENTRY_WINDOW_ENABLED.get() ? SheeperConfig.secondsToTicks(ENTRY_WINDOW_SECONDS.get())
                : ArenaEntry.UNLIMITED;
    }

    /** Returns the special layouts' share for the layout draw, or {@link ArenaLayoutDraw#WITHOUT_GROUPS}. */
    public static int specialLayoutPercent() {
        return SPECIAL_SHARE_ENABLED.get() ? SPECIAL_LAYOUT_PERCENT.get() : ArenaLayoutDraw.WITHOUT_GROUPS;
    }
}
