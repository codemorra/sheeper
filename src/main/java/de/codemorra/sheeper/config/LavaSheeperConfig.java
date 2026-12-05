package de.codemorra.sheeper.config;

import de.codemorra.sheeper.world.arena.ArenaSizeLimits;
import net.minecraftforge.common.ForgeConfigSpec;

/** World-specific lava mob and arena settings. */
public final class LavaSheeperConfig {
    public static final String FILE_NAME = "sheeper/lava.toml";
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.DoubleValue MOB_MAX_HEALTH = BUILDER
            .comment("Maximum health in health points (2 = one heart).",
                    "Applies when the mob is created or loaded. Saved health is capped at the new maximum.")
            .defineInRange("mob.maxHealth", 20.0D, 8.0D, 60.0D);

    public static final ForgeConfigSpec.DoubleValue MOB_FOLLOW_RANGE = BUILDER
            .comment("Target acquisition and pursuit range in blocks.",
                    "Applies when the mob is created or loaded.")
            .defineInRange("mob.followRange", 24.0D, 8.0D, 48.0D);

    public static final ForgeConfigSpec.DoubleValue MOB_MOVEMENT_SPEED_MULTIPLIER = BUILDER
            .comment("Multiplier for the mob's base movement speed (1.0 = unmodified).",
                    "Applies when the mob is created or loaded.")
            .defineInRange("mob.movementSpeedMultiplier", 1.0D, 0.5D, 2.0D);

    public static final ForgeConfigSpec.DoubleValue PROJECTILE_DAMAGE = BUILDER
            .comment("Direct damage in health points (2 = one heart).",
                    "0 disables direct damage. Changes apply to newly fired projectiles.")
            .defineInRange("mob.attacks.projectile.damage", 3.0D, 0.0D, 12.0D);

    public static final ForgeConfigSpec.DoubleValue PROJECTILE_RANGE_BLOCKS = BUILDER
            .comment("Maximum firing distance and projectile travel distance in blocks.",
                    "Target acquisition uses mob.followRange independently. The mob pursues its target within follow range when it is too far to shoot.",
                    "Changes apply to movement and firing decisions and to newly fired projectiles.")
            .defineInRange("mob.attacks.projectile.rangeBlocks", 12.0D, 4.0D, 48.0D);

    public static final ForgeConfigSpec.DoubleValue PROJECTILE_SPEED_BLOCKS_PER_SECOND = BUILDER
            .comment("Projectile speed in blocks per second. Changes apply to newly fired projectiles.")
            .defineInRange("mob.attacks.projectile.speedBlocksPerSecond", 16.0D, 4.0D, 40.0D);

    public static final ForgeConfigSpec.DoubleValue PROJECTILE_COOLDOWN_SECONDS = BUILDER
            .comment("Minimum time between shots in seconds. Changes apply when the next shot starts a cooldown.")
            .defineInRange("mob.attacks.projectile.cooldownSeconds", 3.0D, 1.0D, 10.0D);

    public static final ForgeConfigSpec.DoubleValue PROJECTILE_PLAYER_IGNITE_SECONDS = BUILDER
            .comment("Burn duration in seconds for a player hit by the projectile, before Fire Protection.",
                    "0 disables ignition. Changes apply to newly fired projectiles.")
            .defineInRange("mob.attacks.projectile.playerIgniteSeconds", 3.0D, 0.0D, 12.0D);

    public static final ForgeConfigSpec.IntValue LAVA_TARGET_AREA = BUILDER
            .comment("Approximate horizontal area within the lava arena rim in blocks squared.",
                    "New arenas capture this area when their layout is selected.")
            .defineInRange("arena.targetArea", 10000, ArenaSizeLimits.MIN_AREA, ArenaSizeLimits.MAX_AREA);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private LavaSheeperConfig() {
    }
}
