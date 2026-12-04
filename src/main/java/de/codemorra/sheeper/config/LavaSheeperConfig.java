package de.codemorra.sheeper.config;

import de.codemorra.sheeper.world.arena.ArenaSizeLimits;
import net.minecraftforge.common.ForgeConfigSpec;

/** World-specific lava boss and arena settings. */
public final class LavaSheeperConfig {
    public static final String FILE_NAME = "sheeper/lava.toml";
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    /** Lava boss settings (boss). */
    public static final ForgeConfigSpec.DoubleValue LAVA_MAX_HEALTH = ElementalConfigValues
            .elementalHealth(BUILDER, "lava", 200.0);

    public static final ForgeConfigSpec.DoubleValue LAVA_SIZE = ElementalConfigValues.elementalSize(BUILDER, "lava", 2.0);

    public static final ForgeConfigSpec.IntValue LAVA_TARGET_AREA = BUILDER
            .comment("Approximate horizontal area within the lava arena rim in blocks squared.",
                    "New arenas capture this area when their layout is selected.")
            .defineInRange("arena.targetArea", 10000, ArenaSizeLimits.MIN_AREA, ArenaSizeLimits.MAX_AREA);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private LavaSheeperConfig() {
    }
}
