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
            .comment("Base target acquisition and pursuit range in blocks.",
                    "Like other hostile mobs, each spawned Lava Sheeper receives vanilla's random spawn bonus of up to",
                    "11.5 percent, so its effective range varies slightly around this value.",
                    "Applies when the mob is created or loaded.")
            .defineInRange("mob.followRange", 24.0D, 8.0D, 48.0D);

    public static final ForgeConfigSpec.DoubleValue MOB_MOVEMENT_SPEED_MULTIPLIER = BUILDER
            .comment("Multiplier for the mob's base movement speed (1.0 = unmodified).",
                    "Applies when the mob is created or loaded.")
            .defineInRange("mob.movementSpeedMultiplier", 1.0D, 0.5D, 2.0D);

    public static final ForgeConfigSpec.DoubleValue MOB_IGNITE_SECONDS = BUILDER
            .comment("Burn duration in seconds for a player ignited by this mob's projectiles, sparks or body contact,",
                    "before Fire Protection. 0 prevents all three from igniting players.",
                    "Direct projectile damage and block ignition by sparks are configured separately.",
                    "Changes apply immediately, including to projectiles and sparks already in flight.")
            .defineInRange("mob.igniteSeconds", 3.0D, 0.0D, 12.0D);

    public static final ForgeConfigSpec.DoubleValue CORE_CHANCE_PERCENT = BUILDER
            .comment("Percent chance that a Lava Sheeper killed by a player drops a Lava Core, before Looting.",
                    "At most one core drops per mob. 0 disables the drop. Changes apply to mobs that die afterwards.")
            .defineInRange("mob.drops.coreChancePercent", 5.0D, 0.0D, 100.0D);

    public static final ForgeConfigSpec.DoubleValue CORE_LOOTING_BONUS_PERCENT = BUILDER
            .comment("Additional percentage points of Lava Core drop chance per Looting level.",
                    "The total chance is limited to 100 percent. Changes apply to mobs that die afterwards.")
            .defineInRange("mob.drops.coreLootingBonusPercent", 2.0D, 0.0D, 100.0D);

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

    public static final ForgeConfigSpec.DoubleValue SPARK_INTERVAL_SECONDS = BUILDER
            .comment("Time in seconds between spark emissions of a Lava Sheeper, independent of any target.",
                    "Changes apply after the current interval ends.")
            .defineInRange("mob.sparks.intervalSeconds", 2.0D, 0.25D, 10.0D);

    public static final ForgeConfigSpec.DoubleValue SPARK_RANGE_BLOCKS = BUILDER
            .comment("Maximum distance in blocks a hazardous spark travels along its arc before it burns out.",
                    "Changes apply to newly emitted sparks.")
            .defineInRange("mob.sparks.rangeBlocks", 3.0D, 0.5D, 8.0D);

    public static final ForgeConfigSpec.DoubleValue SPARK_HAZARD_CHANCE_PERCENT = BUILDER
            .comment("Percent chance that an emission is a hazardous spark instead of a purely visual one.",
                    "0 keeps the visual sparks but disables every gameplay effect of sparks.",
                    "Changes apply to newly emitted sparks.")
            .defineInRange("mob.sparks.hazardChancePercent", 20.0D, 0.0D, 100.0D);

    public static final ForgeConfigSpec.DoubleValue SPARK_BLOCK_IGNITE_CHANCE_PERCENT = BUILDER
            .comment("Percent chance that a hazardous spark hitting a block places fire next to it.",
                    "Requires mobGriefing and unprotected terrain. 0 disables block ignition.",
                    "Changes apply to sparks already in flight.")
            .defineInRange("mob.sparks.blockIgniteChancePercent", 10.0D, 0.0D, 100.0D);

    public static final ForgeConfigSpec.IntValue LAVA_TARGET_AREA = BUILDER
            .comment("Approximate horizontal area within the lava arena rim in blocks squared.",
                    "New arenas capture this area when their layout is selected.")
            .defineInRange("arena.targetArea", 10000, ArenaSizeLimits.MIN_AREA, ArenaSizeLimits.MAX_AREA);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private LavaSheeperConfig() {
    }
}
