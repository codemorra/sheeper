package de.codemorra.sheeper.config;

import java.util.ArrayList;
import java.util.List;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.world.arena.ArenaAreaSettings;
import de.codemorra.sheeper.world.arena.ArenaSizeLimits;
import de.codemorra.sheeper.world.arena.LavaArenaLimits;
import de.codemorra.sheeper.world.arena.LavaArenaVariant;
import de.codemorra.sheeper.world.arena.LavaTerrain;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;

/** World-specific lava mob and arena settings. */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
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
                    "Used while arena.randomAreaEnabled is false. An arena code with an area takes precedence.",
                    "New arenas capture this area when their layout is selected.")
            .defineInRange("arena.targetArea", 10000, ArenaSizeLimits.MIN_AREA, ArenaSizeLimits.MAX_AREA);

    public static final ForgeConfigSpec.BooleanValue LAVA_RANDOM_AREA_ENABLED = BUILDER
            .comment("Whether each new lava arena draws its area from arena.randomMinArea to arena.randomMaxArea",
                    "instead of using arena.targetArea. The area is drawn from the arena seed, so the arena code",
                    "reproduces it. An arena code with an area takes precedence.",
                    "Changes apply to portals activated afterwards. Existing arenas keep their area.")
            .define("arena.randomAreaEnabled", false);

    public static final ForgeConfigSpec.IntValue LAVA_RANDOM_MIN_AREA = BUILDER
            .comment("Smallest randomly drawn lava arena area in blocks squared, inclusive.",
                    "Must not exceed arena.randomMaxArea; otherwise the range between both values is used and a warning is logged.",
                    "Changes apply to portals activated afterwards.")
            .defineInRange("arena.randomMinArea", 5000, ArenaSizeLimits.MIN_AREA, ArenaSizeLimits.MAX_AREA);

    public static final ForgeConfigSpec.IntValue LAVA_RANDOM_MAX_AREA = BUILDER
            .comment("Largest randomly drawn lava arena area in blocks squared, inclusive.",
                    "Equal minimum and maximum always give that area. Changes apply to portals activated afterwards.")
            .defineInRange("arena.randomMaxArea", 15000, ArenaSizeLimits.MIN_AREA, ArenaSizeLimits.MAX_AREA);

    public static final ForgeConfigSpec.IntValue CRATER_LAKE_PERCENT = BUILDER
            .comment("Share of a lava arena's interior that the central crater lake covers, in percent.",
                    "Every lava arena has this lake. New arenas capture this value when their layout is selected;",
                    "the same arena code gives a different landscape if this value differs.")
            .defineInRange("arena.terrain.craterLakePercent", 5, LavaArenaLimits.MIN_CRATER_LAKE_PERCENT,
                    LavaArenaLimits.MAX_CRATER_LAKE_PERCENT);

    public static final ForgeConfigSpec.IntValue LAVA_PERCENT = BUILDER
            .comment("Share of a lava arena's interior outside the crater lake that side lakes, rivers and puddles",
                    "cover together, in percent. Each arena shows one or more of the enabled forms. 0 disables them.",
                    "New arenas capture this value when their layout is selected; the same arena code gives a",
                    "different landscape if this value differs. If the forms cannot hold the share, a warning is",
                    "logged and the arena keeps less lava; with side lakes enabled the share is met within",
                    LavaArenaLimits.LAVA_PERCENT_TOLERANCE + " percentage points.")
            .defineInRange("arena.terrain.lavaPercent", 15, 0, LavaArenaLimits.MAX_LAVA_PERCENT);

    public static final ForgeConfigSpec.BooleanValue LAKES_ENABLED = BUILDER
            .comment("Whether new lava arenas may contain side lakes. Changes apply to portals activated afterwards.")
            .define("arena.terrain.lakesEnabled", true);

    public static final ForgeConfigSpec.BooleanValue RIVERS_ENABLED = BUILDER
            .comment("Whether new lava arenas may contain lava rivers near the edge, crossed by rock bridges.",
                    "Changes apply to portals activated afterwards.")
            .define("arena.terrain.riversEnabled", true);

    public static final ForgeConfigSpec.BooleanValue PUDDLES_ENABLED = BUILDER
            .comment("Whether new lava arenas may contain small lava puddles all over the floor.",
                    "Changes apply to portals activated afterwards.")
            .define("arena.terrain.puddlesEnabled", true);

    public static final ForgeConfigSpec.BooleanValue MOUNTAINS_LAYOUT_ENABLED = BUILDER
            .comment("Whether new lava arenas may use the mountains layout: a caldera enclosed by its rim mountains.",
                    "The layout is drawn from the arena seed among the enabled layouts, so the same arena code gives",
                    "the same layout where the same layouts are enabled. If no layout is enabled, the mountains layout",
                    "is used. Changes apply to portals activated afterwards. Existing arenas keep their layout.")
            .define("arena.layouts.mountainsEnabled", true);

    public static final ForgeConfigSpec.BooleanValue ISLAND_LAYOUT_ENABLED = BUILDER
            .comment("Whether new lava arenas may use the island layout: an island in a lava sea that fades into fog.",
                    "Changes apply to portals activated afterwards. Existing arenas keep their layout.")
            .define("arena.layouts.islandEnabled", true);

    public static final ForgeConfigSpec.BooleanValue VOID_LAYOUT_ENABLED = BUILDER
            .comment("Whether new lava arenas may use the void layout: a plateau above the void with a crumbling edge,",
                    "where players who fall over the edge die. Changes apply to portals activated afterwards.",
                    "Existing arenas keep their layout.")
            .define("arena.layouts.voidEnabled", true);

    public static final ForgeConfigSpec.BooleanValue CAVE_LAYOUT_ENABLED = BUILDER
            .comment("Whether new lava arenas may use the cave layout: a cave under a rock ceiling with lavafalls, whose",
                    "wall opens in bays of lava sea into fog. Changes apply to portals activated afterwards.",
                    "Existing arenas keep their layout.")
            .define("arena.layouts.caveEnabled", true);

    public static final ForgeConfigSpec.BooleanValue RAINBOW_LAYOUT_ENABLED = BUILDER
            .comment("Whether new lava arenas may use the rainbow layout: the mountains in coloured wool, with a",
                    "flatter floor, under a rainbow sky. Changes apply to portals activated afterwards.",
                    "Existing arenas keep their layout.")
            .define("arena.layouts.rainbowEnabled", true);

    public static final ForgeConfigSpec.BooleanValue GEYSERS_ENABLED = BUILDER
            .comment("Whether lava arenas have geysers: vents in the floor that erupt in an irregular rhythm, hurting",
                    "players above them and launching them up. false places none in new arenas and stops the",
                    "eruptions of existing geysers at once; their vents keep steaming.")
            .define("arena.environment.geysers.enabled", true);

    public static final ForgeConfigSpec.IntValue GEYSER_DENSITY = BUILDER
            .comment("How many geysers new lava arenas get, in percent of the highest sensible density (one geyser",
                    "per " + LavaArenaLimits.MIN_AREA_PER_GEYSER + " blocks squared of interior). 0 places none; where the",
                    "floor offers no room, fewer are placed. New arenas capture this value when their layout is",
                    "selected; the same arena code gives a different landscape if this value differs.")
            .defineInRange("arena.environment.geysers.densityPercent", 40, 0, 100);

    public static final ForgeConfigSpec.DoubleValue GEYSER_MIN_INTERVAL_SECONDS = BUILDER
            .comment("Shortest rest of a geyser between two eruptions, in seconds; each rest is drawn anew.",
                    "Must not exceed arena.environment.geysers.maxIntervalSeconds; otherwise the range between both",
                    "values is used and a warning is logged. Changes apply from each geyser's next rest.")
            .defineInRange("arena.environment.geysers.minIntervalSeconds", 32.0D, 1.0D, 120.0D);

    public static final ForgeConfigSpec.DoubleValue GEYSER_MAX_INTERVAL_SECONDS = BUILDER
            .comment("Longest rest of a geyser between two eruptions, in seconds. Equal minimum and maximum give a",
                    "steady rhythm. Changes apply from each geyser's next rest.")
            .defineInRange("arena.environment.geysers.maxIntervalSeconds", 80.0D, 1.0D, 120.0D);

    public static final ForgeConfigSpec.DoubleValue GEYSER_WARNING_SECONDS = BUILDER
            .comment("How long a geyser steams more strongly before it erupts, in seconds. 0 gives no warning.",
                    "Changes apply from each geyser's next eruption.")
            .defineInRange("arena.environment.geysers.warningSeconds", 1.5D, 0.0D, 10.0D);

    public static final ForgeConfigSpec.DoubleValue GEYSER_ERUPTION_SECONDS = BUILDER
            .comment("How long a geyser's fountain lasts, in seconds. A player in it is hit and launched once per",
                    "eruption. Changes apply from each geyser's next eruption.")
            .defineInRange("arena.environment.geysers.eruptionSeconds", 2.0D, 0.5D, 10.0D);

    public static final ForgeConfigSpec.DoubleValue GEYSER_DAMAGE = BUILDER
            .comment("Damage of an eruption to a player in its fountain, in health points (2 = one heart). Fire",
                    "Resistance halves it. 0 only launches the player. Changes apply at once.")
            .defineInRange("arena.environment.geysers.damage", 4.0D, 0.0D, 40.0D);

    public static final ForgeConfigSpec.DoubleValue GEYSER_LAUNCH_HEIGHT_BLOCKS = BUILDER
            .comment("How high an eruption launches a player in its fountain, in blocks. 0 launches nobody.",
                    "Changes apply at once.")
            .defineInRange("arena.environment.geysers.launchHeightBlocks", 4.5D, 0.0D, 12.0D);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private LavaSheeperConfig() {
    }

    /** Returns the current terrain settings for new lava arenas. */
    public static LavaTerrain terrain() {
        return new LavaTerrain(CRATER_LAKE_PERCENT.get(), LAVA_PERCENT.get(), LAKES_ENABLED.get(),
                RIVERS_ENABLED.get(), PUDDLES_ENABLED.get(), GEYSERS_ENABLED.get() ? LavaArenaLimits.areaPerGeyser(GEYSER_DENSITY.get()) : 0);
    }

    /** Returns the shortest rest between two geyser eruptions in ticks, the smaller of both interval bounds. */
    public static int geyserMinIntervalTicks() {
        return seconds(Math.min(GEYSER_MIN_INTERVAL_SECONDS.get(), GEYSER_MAX_INTERVAL_SECONDS.get()));
    }

    /** Returns the longest rest between two geyser eruptions in ticks, the larger of both interval bounds. */
    public static int geyserMaxIntervalTicks() {
        return seconds(Math.max(GEYSER_MIN_INTERVAL_SECONDS.get(), GEYSER_MAX_INTERVAL_SECONDS.get()));
    }

    public static int geyserWarningTicks() {
        return seconds(GEYSER_WARNING_SECONDS.get());
    }

    public static int geyserEruptionTicks() {
        return Math.max(1, seconds(GEYSER_ERUPTION_SECONDS.get()));
    }

    private static int seconds(double seconds) {
        return (int) Math.round(seconds * 20);
    }

    /** Returns the layouts that new lava arenas may use; empty if all are disabled. */
    public static List<LavaArenaVariant> enabledLayouts() {
        List<LavaArenaVariant> layouts = new ArrayList<>();
        if (MOUNTAINS_LAYOUT_ENABLED.get()) {
            layouts.add(LavaArenaVariant.MOUNTAINS);
        }
        if (ISLAND_LAYOUT_ENABLED.get()) {
            layouts.add(LavaArenaVariant.ISLAND);
        }
        if (VOID_LAYOUT_ENABLED.get()) {
            layouts.add(LavaArenaVariant.VOID);
        }
        if (CAVE_LAYOUT_ENABLED.get()) {
            layouts.add(LavaArenaVariant.CAVE);
        }
        if (RAINBOW_LAYOUT_ENABLED.get()) {
            layouts.add(LavaArenaVariant.RAINBOW);
        }
        return layouts;
    }

    /** Returns the current area settings for new lava arenas. */
    public static ArenaAreaSettings areaSettings() {
        return new ArenaAreaSettings(LAVA_TARGET_AREA.get(), LAVA_RANDOM_AREA_ENABLED.get(),
                LAVA_RANDOM_MIN_AREA.get(), LAVA_RANDOM_MAX_AREA.get());
    }

    @SubscribeEvent
    public static void onLoad(ModConfigEvent.Loading event) {
        warnAboutInvertedGeyserInterval(event.getConfig());
        warnAboutInvertedAreaRange(event.getConfig());
        warnAboutLavaWithoutForms(event.getConfig());
        warnAboutNoLayout(event.getConfig());
    }

    @SubscribeEvent
    public static void onReload(ModConfigEvent.Reloading event) {
        warnAboutInvertedGeyserInterval(event.getConfig());
        warnAboutInvertedAreaRange(event.getConfig());
        warnAboutLavaWithoutForms(event.getConfig());
        warnAboutNoLayout(event.getConfig());
    }

    private static void warnAboutNoLayout(ModConfig config) {
        if (config.getSpec() == SPEC && enabledLayouts().isEmpty()) {
            SheeperMod.LOGGER.warn("{}: no lava arena layout is enabled under arena.layouts; "
                    + "new lava arenas use the mountains layout.", FILE_NAME);
        }
    }

    private static void warnAboutLavaWithoutForms(ModConfig config) {
        if (config.getSpec() == SPEC && LAVA_PERCENT.get() > 0 && !LAKES_ENABLED.get() && !RIVERS_ENABLED.get()
                && !PUDDLES_ENABLED.get()) {
            SheeperMod.LOGGER.warn("{}: arena.terrain.lavaPercent is {} but no lava form is enabled; "
                    + "new lava arenas get the crater lake only.", FILE_NAME, LAVA_PERCENT.get());
        }
    }

    private static void warnAboutInvertedGeyserInterval(ModConfig config) {
        if (config.getSpec() == SPEC && GEYSER_MIN_INTERVAL_SECONDS.get() > GEYSER_MAX_INTERVAL_SECONDS.get()) {
            SheeperMod.LOGGER.warn("{}: arena.environment.geysers.minIntervalSeconds {} exceeds maxIntervalSeconds {}; "
                    + "geysers rest for the range between both values.", FILE_NAME,
                    GEYSER_MIN_INTERVAL_SECONDS.get(), GEYSER_MAX_INTERVAL_SECONDS.get());
        }
    }

    private static void warnAboutInvertedAreaRange(ModConfig config) {
        if (config.getSpec() == SPEC && LAVA_RANDOM_MIN_AREA.get() > LAVA_RANDOM_MAX_AREA.get()) {
            SheeperMod.LOGGER.warn("{}: arena.randomMinArea {} exceeds arena.randomMaxArea {}; "
                    + "random lava arena areas use the range between both values.", FILE_NAME,
                    LAVA_RANDOM_MIN_AREA.get(), LAVA_RANDOM_MAX_AREA.get());
        }
    }
}
