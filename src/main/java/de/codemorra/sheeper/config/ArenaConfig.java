package de.codemorra.sheeper.config;

import de.codemorra.sheeper.world.arena.ArenaCode;
import net.minecraftforge.common.ForgeConfigSpec;

/** World-specific rules shared by the arenas of all elements. */
public final class ArenaConfig {
    public static final String FILE_NAME = "sheeper/arenas.toml";
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.BooleanValue CODE_AREA_ENABLED = BUILDER
            .comment("Whether arena codes may set the arena area with <seed>@<area>.",
                    "If false, anvils reject such codes and portals refuse to activate with them; codes without an area keep working.",
                    "Changes apply to the next anvil use and portal activation. Existing arenas keep their area.")
            .define("arena.codeAreaEnabled", true);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private ArenaConfig() {
    }

    /**
     * Checks a valid code against the area switch.
     *
     * @param code the code to check
     * @return whether the current settings accept the code
     */
    public static boolean allows(ArenaCode code) {
        return code.area().isEmpty() || CODE_AREA_ENABLED.get();
    }
}
