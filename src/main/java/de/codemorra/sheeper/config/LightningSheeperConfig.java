package de.codemorra.sheeper.config;

import java.util.ArrayList;
import java.util.List;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.world.arena.ArenaAreaSettings;
import de.codemorra.sheeper.world.arena.ArenaSizeLimits;
import de.codemorra.sheeper.world.arena.LightningArenaSettings;
import de.codemorra.sheeper.world.arena.LightningArenaVariant;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;

/** World-specific lightning boss and arena settings. */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class LightningSheeperConfig {
    public static final String FILE_NAME = "sheeper/lightning.toml";
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    /** Lightning boss attributes and health scaling. */
    public static final ForgeConfigSpec.DoubleValue LIGHTNING_MAX_HEALTH = ElementalConfigValues
            .bossMaxHealth(BUILDER, 350.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_SIZE = ElementalConfigValues.bossSize(BUILDER, 2.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_HEALTH_PER_ADDITIONAL_PLAYER = ElementalConfigValues
            .additionalPlayerHealth(BUILDER, 50.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_BOSS_BAR_DISTANCE = ElementalConfigValues
            .bossBarDistance(BUILDER, 10.0);

    /** Storm arena geometry and lifecycle. */
    public static final ForgeConfigSpec.DoubleValue LIGHTNING_COMBAT_RADIUS = ElementalConfigValues
            .arenaRadius(BUILDER, 50.0);

    public static final ForgeConfigSpec.IntValue LIGHTNING_ARENA_HEIGHT = BUILDER
            .comment("Blocks from the boss's spawn point up to the top of the storm arena.",
                    "Applies to new arenas.")
            .defineInRange("arena.heightBlocks", 24, 4, 64);

    public static final ForgeConfigSpec.IntValue LIGHTNING_ARENA_DEPTH = BUILDER
            .comment("Blocks from the boss's spawn point down to the arena floor.",
                    "Applies to new arenas.")
            .defineInRange("arena.depthBlocks", 24, 0, 32);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_BOUNDARY_SLOWDOWN_WIDTH = ElementalConfigValues
            .boundaryWidth(BUILDER, 1.5);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_BOUNDARY_SLOWDOWN_PERCENT = ElementalConfigValues
            .boundarySlowdownPercent(BUILDER, 70.0);

    /** Storm buildup and drainage. */
    public static final ForgeConfigSpec.DoubleValue LIGHTNING_PREPARATION_DURATION = BUILDER
            .comment("Seconds for the storm front to spread from the center to the arena edge. 0 skips the buildup.",
                    "Captured when the arena starts forming.")
            .defineInRange("arena.buildDurationSeconds", 5.0, 0.0, 30.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_ARENA_DRAIN_DURATION = ElementalConfigValues
            .arenaDrainDuration(BUILDER, 8.0,
                    "Seconds for the storm front to retreat and fade after the boss is defeated or removed.");

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_COMBAT_ENTRY_DELAY = BUILDER
            .comment("Seconds after the first player enters the ready arena before combat hazards begin.")
            .defineInRange("arena.entryDelaySeconds", 2.0, 0.0, 10.0);

    public static final ForgeConfigSpec.BooleanValue LIGHTNING_EMPTY_ARENA_RECOVERY_ENABLED = BUILDER
            .comment("Allows the boss to heal in an empty arena and reset the fight after full recovery.")
            .define("boss.recovery.enabled", true);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_EMPTY_ARENA_GRACE = ElementalConfigValues
            .recoveryGrace(BUILDER, 10.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_EMPTY_ARENA_REGENERATION = ElementalConfigValues
            .recoveryRate(BUILDER, 5.0);

    /** Local storm weather and leaf ignition. */
    public static final ForgeConfigSpec.BooleanValue LIGHTNING_STORM_ENABLED = BUILDER
            .comment("Local arena rain and thunder, including normal rain effects on exposed entities and blocks.")
            .define("arena.environment.storm.enabled", true);

    public static final ForgeConfigSpec.BooleanValue LIGHTNING_LEAF_FIRE_ENABLED = BUILDER
            .comment("Allows lightning to ignite leaves. Turning this off also puts out existing leaf fires.")
            .define("arena.environment.leafFire.enabled", true);

    public static final ForgeConfigSpec.IntValue QUICKSAND_WALK_SPEED_PERCENT = BUILDER
            .comment("Walking speed on the bed of quicksand, in percent of walking on sand. Sinking through it is",
                    "slower still. Applies immediately.")
            .defineInRange("arena.environment.quicksand.walkSpeedPercent", 25, 1, 100);

    public static final ForgeConfigSpec.DoubleValue QUICKSAND_SINK_SPEED = BUILDER
            .comment("Speed at which entities sink through quicksand to its bed, in blocks per second.",
                    "Applies immediately.")
            .defineInRange("arena.environment.quicksand.sinkSpeedBlocksPerSecond", 1.0, 0.1, 5.0);

    public static final ForgeConfigSpec.DoubleValue QUICKSAND_CLIMB_SPEED = BUILDER
            .comment("Speed at which entities climb up while pushing against an edge in quicksand and holding jump,",
                    "in blocks per second; climbing is the only way out. Applies immediately.")
            .defineInRange("arena.environment.quicksand.climbSpeedBlocksPerSecond", 1.0, 0.1, 5.0);

    /** Damage-free transport during arena expansion. */
    public static final ForgeConfigSpec.DoubleValue LIGHTNING_SPAWN_PUSH_SPEED = ElementalConfigValues
            .spawnPushSpeed(BUILDER, 20.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_SPAWN_PUSH_EDGE_DISTANCE = ElementalConfigValues
            .spawnPushEdgeDistance(BUILDER, 8.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_SPAWN_PUSH_LIFT_HEIGHT = ElementalConfigValues
            .spawnPushLiftHeight(BUILDER, 2.0);

    /** Lightning boss movement and teleport planning. */
    public static final ForgeConfigSpec.DoubleValue LIGHTNING_MOVEMENT_EDGE_DISTANCE = ElementalConfigValues
            .movementEdgeDistance(BUILDER, 2.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_TELEPORT_INTERVAL_MIN = BUILDER
            .comment("Minimum seconds the boss waits after a teleport when a player is in the arena.")
            .defineInRange("boss.movement.teleport.intervalMinSeconds", 1.5, 0.05, 10.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_TELEPORT_INTERVAL_MAX = BUILDER
            .comment("Maximum seconds the boss waits after a teleport when a player is in the arena.",
                    "If set below the minimum, the minimum is used.")
            .defineInRange("boss.movement.teleport.intervalMaxSeconds", 3.0, 0.05, 10.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_IDLE_INTERVAL_MIN = BUILDER
            .comment("Minimum seconds the boss waits after a teleport when the arena is empty.")
            .defineInRange("boss.movement.idle.intervalMinSeconds", 2.0, 0.1, 15.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_IDLE_INTERVAL_MAX = BUILDER
            .comment("Maximum seconds the boss waits after a teleport when the arena is empty.",
                    "If set below the minimum, the minimum is used.")
            .defineInRange("boss.movement.idle.intervalMaxSeconds", 5.0, 0.1, 15.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_MOVEMENT_ORBIT_DISTANCE = BUILDER
            .comment("Preferred horizontal distance from the selected player when choosing a teleport destination.")
            .defineInRange("boss.movement.orbitDistanceBlocks", 16.0, 1.0, 64.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_TELEPORT_WARNING = BUILDER
            .comment("Seconds of warning sparks and time for the short walk before teleporting.",
                    "0 skips the warning and the walk.")
            .defineInRange("boss.movement.teleport.warningSeconds", 0.75, 0.0, 2.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_TELEPORT_PLAYER_DISTANCE = BUILDER
            .comment("Minimum distance in blocks from a normal teleport destination to a living, non-spectator player.",
                    "A recovery jump can land closer if no safe destination meets this distance.")
            .defineInRange("boss.movement.teleport.playerDistanceBlocks", 4.0, 0.0, 32.0);

    /** Defensive reactions during ordinary movement and attack charges. */
    public static final ForgeConfigSpec.BooleanValue LIGHTNING_CRACKLE_ENABLED = BUILDER
            .comment("Allows recurring defensive crackles during ordinary combat movement.")
            .define("boss.defense.crackleEnabled", true);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_CRACKLE_INTERVAL_MIN = BUILDER
            .comment("Minimum seconds between the starts of defensive crackles.")
            .defineInRange("boss.defense.crackleIntervalMinSeconds", 2.0, 0.5, 15.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_CRACKLE_INTERVAL_MAX = BUILDER
            .comment("Maximum seconds between the starts of defensive crackles.",
                    "If set below the minimum, the minimum is used.")
            .defineInRange("boss.defense.crackleIntervalMaxSeconds", 3.0, 0.5, 15.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_CRACKLE_DURATION = BUILDER
            .comment("Seconds the defensive crackle lasts.")
            .defineInRange("boss.defense.crackleSeconds", 1.0, 0.4, 3.0);

    public static final ForgeConfigSpec.BooleanValue LIGHTNING_CHARGE_RETALIATION_ENABLED = BUILDER
            .comment("Allows melee retaliation while the boss charges an attack.")
            .define("boss.defense.chargeRetaliationEnabled", true);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_CRACKLE_DAMAGE = BUILDER
            .comment("Damage dealt on a melee hit during a defensive crackle or while the boss is charging an attack.",
                    "0 makes the shock harmless.")
            .defineInRange("boss.defense.crackleDamage", 2.0, 0.0, 8.0);

    public static final ForgeConfigSpec.BooleanValue LIGHTNING_DODGE_ENABLED = BUILDER
            .comment("Allows the boss to dodge incoming player projectiles by teleporting.")
            .define("boss.defense.dodgeEnabled", true);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_DODGE_COOLDOWN = BUILDER
            .comment("Minimum seconds between defensive teleports triggered by incoming player projectiles.")
            .defineInRange("boss.defense.dodgeCooldownSeconds", 3.0, 1.0, 20.0);

    /** Random arena strikes during combat, storm buildup and idle periods. */
    public static final ForgeConfigSpec.BooleanValue LIGHTNING_AMBIENT_STRIKES_ENABLED = BUILDER
            .comment("Allows random lightning during combat, arena buildup and idle storms.")
            .define("arena.environment.ambientLightning.enabled", true);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_AMBIENT_INTERVAL = BUILDER
            .comment("Seconds between groups of random arena strikes.")
            .defineInRange("arena.environment.ambientLightning.intervalSeconds", 0.5, 0.25, 5.0);

    public static final ForgeConfigSpec.IntValue LIGHTNING_AMBIENT_STRIKE_COUNT = BUILDER
            .comment("Random strike locations per interval.",
                    "Strikes are cosmetic when no players are participating.")
            .defineInRange("arena.environment.ambientLightning.strikesPerInterval", 2, 1, 4);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_AMBIENT_WARNING = BUILDER
            .comment("Seconds that branching ground lines warn of an incoming strike.")
            .defineInRange("arena.environment.ambientLightning.warningSeconds", 1.75, 0.25, 3.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_AMBIENT_CENTER_RADIUS = BUILDER
            .comment("Radius in blocks of the inner ring where a strike deals full damage.")
            .defineInRange("arena.environment.ambientLightning.centerRadiusBlocks", 1.0, 0.25, 4.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_AMBIENT_EDGE_WIDTH = BUILDER
            .comment("Width in blocks beyond the inner ring that grants Speed I and deals reduced damage.")
            .defineInRange("arena.environment.ambientLightning.edgeWidthBlocks", 1.5, 0.25, 5.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_AMBIENT_HIT_HEIGHT = BUILDER
            .comment("How many blocks above the marked surface a strike can hit. Solid cover blocks the hit.")
            .defineInRange("arena.environment.ambientLightning.hitHeightBlocks", 3.0, 0.5, 8.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_AMBIENT_CENTER_DAMAGE = BUILDER
            .comment("Damage in the inner ring, in health points before armor and difficulty scaling.")
            .defineInRange("arena.environment.ambientLightning.centerDamage", 6.0, 0.0, 20.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_AMBIENT_WATER_DAMAGE = BUILDER
            .comment("Damage in health points to players touching connected water when lightning strikes it.",
                    "Only water within the arena conducts. 0 disables water damage.")
            .defineInRange("arena.environment.ambientLightning.waterDamage", 10.0, 0.0, 24.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_AMBIENT_EDGE_DAMAGE_PERCENT = BUILDER
            .comment("Percentage of the inner ring's damage dealt in the outer ring.")
            .defineInRange("arena.environment.ambientLightning.edgeDamagePercent", 25.0, 0.0, 75.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_AMBIENT_SPEED_DURATION = BUILDER
            .comment("Seconds of Speed I at the edge of a random strike. Other boss lightning hits grant half.",
                    "Entering lingering ground sparks also grants half. 0 disables the speed bonus.")
            .defineInRange("arena.environment.ambientLightning.speedBonusSeconds", 6.0, 0.0, 16.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_AMBIENT_GROUND_SPARK_DURATION = BUILDER
            .comment(
                    "Seconds the impact area keeps sparking and grants Speed I to new entrants. 0 disables the aftereffect.")
            .defineInRange("arena.environment.ambientLightning.groundSparkSeconds", 2.0, 0.0, 4.0);

    /** Local gusts that share a changing wind direction. */
    public static final ForgeConfigSpec.BooleanValue LIGHTNING_WIND_ENABLED = BUILDER
            .comment("Enables continuous wind in formed arenas and stronger gusts during combat.")
            .define("arena.environment.wind.enabled", true);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_WIND_DIRECTION_MIN = BUILDER
            .comment("Minimum seconds between changes in wind direction.")
            .defineInRange("arena.environment.wind.directionMinSeconds", 8.0, 3.0, 30.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_WIND_DIRECTION_MAX = BUILDER
            .comment("Maximum seconds between changes in wind direction.",
                    "If set below the minimum, the minimum is used.")
            .defineInRange("arena.environment.wind.directionMaxSeconds", 14.0, 3.0, 30.0);

    public static final ForgeConfigSpec.BooleanValue LIGHTNING_WIND_MEDIUM_GUSTS_ENABLED = BUILDER
            .comment("Allows medium gusts during combat.")
            .define("arena.environment.wind.mediumGustsEnabled", true);

    public static final ForgeConfigSpec.BooleanValue LIGHTNING_WIND_LARGE_GUSTS_ENABLED = BUILDER
            .comment("Allows large gusts during combat.")
            .define("arena.environment.wind.largeGustsEnabled", true);

    public static final ForgeConfigSpec.IntValue LIGHTNING_WIND_LARGE_CHANCE = BUILDER
            .comment(
                    "Chance in percent of selecting a large gust. If the selected size is disabled, the gust is skipped.")
            .defineInRange("arena.environment.wind.largeGustChancePercent", 12, 0, 30);

    /** Recovery between special attacks. */
    public static final ForgeConfigSpec.DoubleValue LIGHTNING_ATTACK_PAUSE_MIN = BUILDER
            .comment("Minimum rest seconds between attacks. Normal teleports are allowed during rest.",
                    "An announced teleport finishes before the next attack. NoAI and an empty arena pause the timer.")
            .defineInRange("boss.attacks.pauseMinSeconds", 4.0, 0.05, 30.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_ATTACK_PAUSE_MAX = BUILDER
            .comment("Maximum rest seconds between special attacks. If set below the minimum, the minimum is used.")
            .defineInRange("boss.attacks.pauseMaxSeconds", 7.0, 0.05, 30.0);

    /** Lightning row salvos. */
    public static final ForgeConfigSpec.BooleanValue LIGHTNING_LINE_ENABLED = BUILDER
            .comment("Enables the attack that fires multiple lightning rows after each jump.")
            .define("boss.attacks.line.enabled", true);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_LINE_COOLDOWN = BUILDER
            .comment("Combat seconds after the last row is launched before this special attack is ready again.")
            .defineInRange("boss.attacks.line.cooldownSeconds", 20.0, 1.0, 120.0);

    public static final ForgeConfigSpec.IntValue LIGHTNING_LINE_POSITION_COUNT_MIN = BUILDER
            .comment("Minimum number of firing positions per attack. The boss fires one salvo at each position.")
            .defineInRange("boss.attacks.line.positionCountMin", 16, 1, 24);

    public static final ForgeConfigSpec.IntValue LIGHTNING_LINE_POSITION_COUNT_MAX = BUILDER
            .comment("Maximum number of firing positions in one attack. If set below the minimum, the minimum is used.")
            .defineInRange("boss.attacks.line.positionCountMax", 16, 1, 24);

    public static final ForgeConfigSpec.IntValue LIGHTNING_LINE_ROW_COUNT_MIN = BUILDER
            .comment("Minimum number of simultaneous lightning rows in a salvo.")
            .defineInRange("boss.attacks.line.rowCountMin", 3, 1, 12);

    public static final ForgeConfigSpec.IntValue LIGHTNING_LINE_ROW_COUNT_MAX = BUILDER
            .comment(
                    "Maximum number of simultaneous lightning rows in a salvo. If set below the minimum, the minimum is used.")
            .defineInRange("boss.attacks.line.rowCountMax", 5, 1, 12);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_LINE_CHARGE_DURATION = BUILDER
            .comment("Seconds the Sheeper charges before teleporting to the first firing position.")
            .defineInRange("boss.attacks.line.chargeSeconds", 1.5, 0.25, 3.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_LINE_TELEPORT_DISTANCE = BUILDER
            .comment("Preferred minimum horizontal distance to the closest player at a firing position, in blocks.",
                    "Distance from the previous position takes priority. The boss can land closer if needed.")
            .defineInRange("boss.attacks.line.teleportDistanceBlocks", 20.0, 1.0, 64.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_LINE_PREVIOUS_POSITION_DISTANCE = BUILDER
            .comment("Preferred minimum horizontal distance from the previous firing position, in blocks.",
                    "Shorter jumps are allowed if the arena has no suitable landing farther away.")
            .defineInRange("boss.attacks.line.previousPositionDistanceBlocks", 20.0, 1.0, 64.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_LINE_SPEED = BUILDER
            .comment("Speed at which each row travels toward the arena edge, in blocks per second.")
            .defineInRange("boss.attacks.line.speedBlocksPerSecond", 18.0, 8.0, 36.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_LINE_DAMAGE = BUILDER
            .comment("Health points at the center of a lightning impact, before armor and difficulty scaling.",
                    "The outer block deals half damage. Each row can damage a player once. 0 disables damage.")
            .defineInRange("boss.attacks.line.damage", 5.0, 0.0, 24.0);

    /** Direct teleports followed by individual expanding rings. */
    public static final ForgeConfigSpec.BooleanValue LIGHTNING_RING_ENABLED = BUILDER
            .comment("Enables the special attack with rapid teleports and expanding ground rings.")
            .define("boss.attacks.ring.enabled", true);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_RING_COOLDOWN = BUILDER
            .comment("Combat seconds after the last ring finishes before the ring attack is ready again.")
            .defineInRange("boss.attacks.ring.cooldownSeconds", 20.0, 1.0, 120.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_RING_WARNING = BUILDER
            .comment("Seconds of warning before the first teleport. 0 skips the opening warning.")
            .defineInRange("boss.attacks.ring.warningSeconds", 0.8, 0.0, 2.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_RING_CHARGE = BUILDER
            .comment("Seconds the boss charges after each landing before releasing one ring.")
            .defineInRange("boss.attacks.ring.chargeSeconds", 1.0, 0.1, 1.5);

    public static final ForgeConfigSpec.IntValue LIGHTNING_RING_COUNT_MIN = BUILDER
            .comment("Minimum ring waves per attack, with a teleport attempted before each wave.")
            .defineInRange("boss.attacks.ring.countMin", 4, 1, 16);

    public static final ForgeConfigSpec.IntValue LIGHTNING_RING_COUNT_MAX = BUILDER
            .comment("Maximum ring waves per attack. If set below the minimum, the minimum is used.")
            .defineInRange("boss.attacks.ring.countMax", 8, 1, 16);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_RING_INTERVAL = BUILDER
            .comment("Minimum seconds between ring releases, including the next jump and charge.",
                    "The jump and charge are allowed to finish if they take longer than this interval.")
            .defineInRange("boss.attacks.ring.intervalSeconds", 3.0, 0.5, 8.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_RING_SPEED = BUILDER
            .comment("Outward speed in blocks per second. Rings finish at the arena boundary.")
            .defineInRange("boss.attacks.ring.speedBlocksPerSecond", 18.0, 8.0, 36.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_RING_WIDTH = BUILDER
            .comment("Radial thickness of the visible ring and its damage band in blocks.")
            .defineInRange("boss.attacks.ring.widthBlocks", 0.75, 0.1, 2.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_RING_HIT_HEIGHT = BUILDER
            .comment("Damage height above the local ground in blocks; jumping above it avoids the ring.")
            .defineInRange("boss.attacks.ring.hitHeightBlocks", 0.35, 0.05, 1.25);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_RING_DAMAGE = BUILDER
            .comment("Damage in health points before armor and difficulty scaling. Each ring can damage a player once.")
            .defineInRange("boss.attacks.ring.damage", 6.0, 0.0, 24.0);

    /** Wandering tornado special attack. */
    public static final ForgeConfigSpec.BooleanValue LIGHTNING_TORNADO_ENABLED = BUILDER
            .comment("Enables the tornado special attack.")
            .define("boss.attacks.tornado.enabled", true);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_TORNADO_COOLDOWN = BUILDER
            .comment("Combat seconds after the tornado dissipates before this attack is ready again.")
            .defineInRange("boss.attacks.tornado.cooldownSeconds", 25.0, 1.0, 120.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_TORNADO_TELEPORT_DISTANCE = BUILDER
            .comment("Preferred horizontal distance in blocks to the nearest player when choosing the launch position.",
                    "The Sheeper can teleport closer if terrain or other players limit the available positions.")
            .defineInRange("boss.attacks.tornado.teleportDistanceBlocks", 24.0, 1.0, 64.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_TORNADO_TELEPORT_CENTER_RADIUS = BUILDER
            .comment(
                    "Radius in blocks around the arena center where the Sheeper first looks for a tornado launch position.",
                    "It checks the rest of the arena if it cannot find a safe destination there.")
            .defineInRange("boss.attacks.tornado.teleportCenterRadiusBlocks", 15.0, 1.0, 64.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_TORNADO_LAUNCH_INTERVAL = BUILDER
            .comment("Seconds between consecutive tornado launches from the same position.")
            .defineInRange("boss.attacks.tornado.launchIntervalSeconds", 0.5, 0.1, 2.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_TORNADO_DURATION = BUILDER
            .comment("Seconds each tornado remains active after launch before it starts dissolving.")
            .defineInRange("boss.attacks.tornado.durationSeconds", 20.0, 4.0, 22.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_TORNADO_DISSOLVE = BUILDER
            .comment("Seconds the funnels take to dissolve while players still caught inside descend gradually.")
            .defineInRange("boss.attacks.tornado.dissolveSeconds", 1.25, 0.5, 2.5);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_TORNADOS_PER_1000_BLOCKS = BUILDER
            .comment("Tornadoes per 1,000 square blocks of arena floor, rounded to 1 to 12 per attack.",
                    "At an arena radius of 50 blocks, 1.25 gives 10 tornadoes and values from 1.47 reach the cap.")
            .defineInRange("boss.attacks.tornado.countPer1000SquareBlocks", 1.25, 0.1, 2.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_TORNADO_RADIUS = BUILDER
            .comment("Funnel radius in blocks, before tapering at the base. Small arenas reduce it as needed.")
            .defineInRange("boss.attacks.tornado.radiusBlocks", 4.5, 2.0, 9.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_TORNADO_HEIGHT = BUILDER
            .comment("Maximum funnel height in blocks above the ground, limited by the arena ceiling.")
            .defineInRange("boss.attacks.tornado.heightBlocks", 10.0, 4.0, 16.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_TORNADO_SPEED = BUILDER
            .comment("Travel speed of the moving funnel in blocks per second.")
            .defineInRange("boss.attacks.tornado.speedBlocksPerSecond", 6.5, 2.0, 9.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_TORNADO_LAUNCH_DISTANCE = BUILDER
            .comment(
                    "Horizontal distance in blocks from the launch point at which the tornado settles to its usual speed.",
                    "0 disables the initial speed boost.")
            .defineInRange("boss.attacks.tornado.launchDistanceBlocks", 10.0, 0.0, 24.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_TORNADO_STRENGTH = BUILDER
            .comment("Multiplier for the tornado's pull, sideways drift and lift. 0 disables forced movement.")
            .defineInRange("boss.attacks.tornado.windMultiplier", 1.0, 0.0, 1.8);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_TORNADO_DAMAGE = BUILDER
            .comment("Health points dealt during one damage interval before armor and difficulty scaling.",
                    "0 disables direct tornado damage.")
            .defineInRange("boss.attacks.tornado.damage", 4.0, 0.0, 16.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_TORNADO_DAMAGE_INTERVAL = BUILDER
            .comment("Minimum seconds between tornado hits on the same player.")
            .defineInRange("boss.attacks.tornado.damageIntervalSeconds", 3.0, 0.5, 6.0);

    /** Targeted ground lightning fan. */
    public static final ForgeConfigSpec.BooleanValue LIGHTNING_FAN_ENABLED = BUILDER
            .comment("Enables the ground lightning fan attack.")
            .define("boss.attacks.fan.enabled", true);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_FAN_COOLDOWN = BUILDER
            .comment("Combat seconds after the attack ends before it can start again.")
            .defineInRange("boss.attacks.fan.cooldownSeconds", 20.0, 1.0, 120.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_FAN_PREPARATION = BUILDER
            .comment("Seconds for the opening charge and ascent. Capped at half the duration before landing.")
            .defineInRange("boss.attacks.fan.preparationSeconds", 2.0, 0.1, 5.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_FAN_DURATION_MIN = BUILDER
            .comment("Minimum seconds from opening charge through the last shot, before landing.")
            .defineInRange("boss.attacks.fan.durationMinSeconds", 8.0, 0.5, 15.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_FAN_DURATION_MAX = BUILDER
            .comment(
                    "Maximum seconds from opening charge through the last shot, before landing. At least durationMinSeconds.")
            .defineInRange("boss.attacks.fan.durationMaxSeconds", 12.0, 0.5, 15.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_FAN_LEAD = BUILDER
            .comment("Maximum starting gap in blocks between the central ground impact and the targeted player.")
            .defineInRange("boss.attacks.fan.leadDistanceBlocks", 4.0, 1.0, 10.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_FAN_SPEED = BUILDER
            .comment("Maximum speed in blocks per second at which the ground impacts follow the target.")
            .defineInRange("boss.attacks.fan.speedBlocksPerSecond", 5.2, 2.0, 12.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_FAN_TRACKING_RESPONSE = BUILDER
            .comment("Aim response time in seconds. Larger values make the ground impacts react more slowly.")
            .defineInRange("boss.attacks.fan.trackingResponseSeconds", 0.3, 0.05, 2.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_FAN_DAMAGE = BUILDER
            .comment("Damage in health points on contact with a bolt or its ground impact, at most once per second.")
            .defineInRange("boss.attacks.fan.damagePerSecond", 6.0, 0.0, 24.0);

    /** Lightning rod special attack. */
    public static final ForgeConfigSpec.BooleanValue LIGHTNING_ROD_ENABLED = BUILDER
            .comment("Enables the lightning rod special attack.")
            .define("boss.attacks.lightningRod.enabled", true);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_ROD_COOLDOWN = BUILDER
            .comment("Combat seconds before the lightning rod is ready, both at fight start and after each use.")
            .defineInRange("boss.attacks.lightningRod.cooldownSeconds", 60.0, 1.0, 120.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_ROD_CHARGE_DURATION = BUILDER
            .comment("Seconds the Sheeper builds its charge after arriving at the center, before the calm phase.")
            .defineInRange("boss.attacks.lightningRod.chargeSeconds", 12.0, 2.0, 30.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_ROD_SHELTER_RADIUS = BUILDER
            .comment("Radius of the shelter spheres in blocks, limited by the arena sides and ceiling.")
            .defineInRange("boss.attacks.lightningRod.shelterRadiusBlocks", 7.0, 2.0, 12.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_ROD_SHELTER_DENSITY = BUILDER
            .comment("Shelter spheres per 1,000 square blocks of arena floor.",
                    "At a radius of 50 blocks, a value of 0.38 gives three shelters where terrain permits.")
            .defineInRange("boss.attacks.lightningRod.sheltersPer1000SquareBlocks", 0.38, 0.01, 1.0);

    public static final ForgeConfigSpec.BooleanValue LIGHTNING_ROD_WIND_BOOST_ENABLED = BUILDER
            .comment("Strengthens the wind and makes it rotate continuously during Lightning Rod.")
            .define("boss.attacks.lightningRod.windBoostEnabled", true);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_ROD_WIND_MULTIPLIER = BUILDER
            .comment("Multiplier for the arena-wide wind while the Lightning Rod is active.")
            .defineInRange("boss.attacks.lightningRod.windMultiplier", 3.0, 1.0, 6.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_ROD_CALM_DURATION = BUILDER
            .comment(
                    "Seconds after the charge ends before the final barrage. Storm sounds are quieter during this time.")
            .defineInRange("boss.attacks.lightningRod.calmBeforeStrikeSeconds", 2.0, 0.15, 4.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_ROD_FINALE_DURATION = BUILDER
            .comment("Seconds the final lightning barrage lasts.")
            .defineInRange("boss.attacks.lightningRod.finaleSeconds", 4.0, 0.5, 6.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_ROD_FINALE_DAMAGE = BUILDER
            .comment("Damage in health points every quarter second on electrified ground outside shelter spheres.",
                    "The barrage hits airborne players half as often. Armor and difficulty apply. 0 disables damage.")
            .defineInRange("boss.attacks.lightningRod.finaleDamage", 6.0, 0.0, 16.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_ROD_GROUND_FADE_DURATION = BUILDER
            .comment("Seconds the ground stays dangerous while its lightning fades after the last strike.",
                    "0 ends the ground charge immediately.")
            .defineInRange("boss.attacks.lightningRod.groundFadeSeconds", 1.5, 0.0, 3.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_ROD_SHELTER_DISSOLVE_DURATION = BUILDER
            .comment("Seconds the shelter spheres take to fade after the final bolt.",
                    "The spheres protect players until the ground charge ends.")
            .defineInRange("boss.attacks.lightningRod.shelterDissolveSeconds", 2.0, 0.5, 3.0);

    public static final ForgeConfigSpec.IntValue TARGET_AREA = BUILDER
            .comment("Approximate horizontal area within the lightning arena rim in blocks squared.",
                    "Used while arena.randomAreaEnabled is false. An arena code with an area takes precedence.",
                    "New arenas capture this area when their layout is selected.")
            .defineInRange("arena.targetArea", 10000, ArenaSizeLimits.MIN_AREA, ArenaSizeLimits.MAX_AREA);

    public static final ForgeConfigSpec.BooleanValue RANDOM_AREA_ENABLED = BUILDER
            .comment("Whether each new lightning arena draws its area from arena.randomMinArea to arena.randomMaxArea",
                    "instead of using arena.targetArea. The area is drawn from the arena seed, so the arena code",
                    "reproduces it. An arena code with an area takes precedence.",
                    "Changes apply to portals activated afterwards. Existing arenas keep their area.")
            .define("arena.randomAreaEnabled", false);

    public static final ForgeConfigSpec.IntValue RANDOM_MIN_AREA = BUILDER
            .comment("Smallest randomly drawn lightning arena area in blocks squared, inclusive.",
                    "Must not exceed arena.randomMaxArea; otherwise the range between both values is used and a warning is logged.",
                    "Changes apply to portals activated afterwards.")
            .defineInRange("arena.randomMinArea", 5000, ArenaSizeLimits.MIN_AREA, ArenaSizeLimits.MAX_AREA);

    public static final ForgeConfigSpec.IntValue RANDOM_MAX_AREA = BUILDER
            .comment("Largest randomly drawn lightning arena area in blocks squared, inclusive.",
                    "Equal minimum and maximum always give that area. Changes apply to portals activated afterwards.")
            .defineInRange("arena.randomMaxArea", 15000, ArenaSizeLimits.MIN_AREA, ArenaSizeLimits.MAX_AREA);

    public static final ForgeConfigSpec.IntValue WATER_PERCENT = BUILDER
            .comment("Share of a lightning arena's interior outside the central clearing that rivers and the lake",
                    "cover together in the forest, island and void layouts, in percent; the sea around the island does",
                    "not count. In the void layout a river may fall over the edge.",
                    "0 disables them. The desert layout has its own share, arena.terrain.desertWaterPercent.",
                    "New arenas capture this value when their layout is selected; the same arena code gives a",
                    "different landscape if this value differs.")
            .defineInRange("arena.terrain.waterPercent", 15, 0, LightningArenaSettings.MAX_WATER_PERCENT);

    public static final ForgeConfigSpec.IntValue DESERT_WATER_PERCENT = BUILDER
            .comment("Share of the desert layout's interior outside the central clearing that its oases' rivers and",
                    "lake cover together, in percent; the quicksand around it does not count. 0 disables them.",
                    "New arenas capture this value when their layout is selected; the same arena code gives a",
                    "different landscape if this value differs.")
            .defineInRange("arena.terrain.desertWaterPercent", 15, 0, LightningArenaSettings.MAX_WATER_PERCENT);

    public static final ForgeConfigSpec.BooleanValue FOREST_LAYOUT_ENABLED = BUILDER
            .comment("Whether new lightning arenas may use the forest layout: an alpine valley enclosed by mountains.",
                    "The layout is drawn from the arena seed among the enabled layouts, so the same arena code gives",
                    "the same layout where the same layouts are enabled. If no layout is enabled, the forest layout",
                    "is used. Changes apply to portals activated afterwards. Existing arenas keep their layout.")
            .define("arena.layouts.forestEnabled", true);

    public static final ForgeConfigSpec.BooleanValue ISLAND_LAYOUT_ENABLED = BUILDER
            .comment("Whether new lightning arenas may use the island layout: an island alone in the open sea that",
                    "fades into fog. Changes apply to portals activated afterwards. Existing arenas keep their layout.")
            .define("arena.layouts.islandEnabled", true);

    public static final ForgeConfigSpec.BooleanValue DESERT_LAYOUT_ENABLED = BUILDER
            .comment("Whether new lightning arenas may use the desert layout: a sand desert with oases, surrounded by",
                    "quicksand up to the fog. Changes apply to portals activated afterwards. Existing arenas keep",
                    "their layout.")
            .define("arena.layouts.desertEnabled", true);

    public static final ForgeConfigSpec.BooleanValue VOID_LAYOUT_ENABLED = BUILDER
            .comment("Whether new lightning arenas may use the void layout: a devastated plateau above the void, where",
                    "players who fall over the edge die. Changes apply to portals activated afterwards. Existing arenas",
                    "keep their layout.")
            .define("arena.layouts.voidEnabled", true);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private LightningSheeperConfig() {
    }

    /** Returns the layouts that new lightning arenas may use; empty if all are disabled. */
    public static List<LightningArenaVariant> enabledLayouts() {
        List<LightningArenaVariant> layouts = new ArrayList<>();
        if (FOREST_LAYOUT_ENABLED.get()) {
            layouts.add(LightningArenaVariant.FOREST);
        }
        if (ISLAND_LAYOUT_ENABLED.get()) {
            layouts.add(LightningArenaVariant.ISLAND);
        }
        if (DESERT_LAYOUT_ENABLED.get()) {
            layouts.add(LightningArenaVariant.DESERT);
        }
        if (VOID_LAYOUT_ENABLED.get()) {
            layouts.add(LightningArenaVariant.VOID);
        }
        return layouts;
    }

    /**
     * Returns the current water share for a new lightning arena of a layout.
     *
     * @param layout the arena's layout
     * @return the share in percent
     */
    public static int waterPercent(LightningArenaVariant layout) {
        return layout == LightningArenaVariant.DESERT ? DESERT_WATER_PERCENT.get() : WATER_PERCENT.get();
    }

    /** Returns the current area settings for new lightning arenas. */
    public static ArenaAreaSettings areaSettings() {
        return new ArenaAreaSettings(TARGET_AREA.get(), RANDOM_AREA_ENABLED.get(), RANDOM_MIN_AREA.get(),
                RANDOM_MAX_AREA.get());
    }

    @SubscribeEvent
    public static void onLoad(ModConfigEvent.Loading event) {
        warnAboutInvertedAreaRange(event.getConfig());
        warnAboutNoLayout(event.getConfig());
    }

    @SubscribeEvent
    public static void onReload(ModConfigEvent.Reloading event) {
        warnAboutInvertedAreaRange(event.getConfig());
        warnAboutNoLayout(event.getConfig());
    }

    private static void warnAboutNoLayout(ModConfig config) {
        if (config.getSpec() == SPEC && enabledLayouts().isEmpty()) {
            SheeperMod.LOGGER.warn("{}: no lightning arena layout is enabled under arena.layouts; "
                    + "new lightning arenas use the forest layout.", FILE_NAME);
        }
    }

    private static void warnAboutInvertedAreaRange(ModConfig config) {
        if (config.getSpec() == SPEC && RANDOM_MIN_AREA.get() > RANDOM_MAX_AREA.get()) {
            SheeperMod.LOGGER.warn("{}: arena.randomMinArea {} exceeds arena.randomMaxArea {}; "
                    + "random lightning arena areas use the range between both values.", FILE_NAME,
                    RANDOM_MIN_AREA.get(), RANDOM_MAX_AREA.get());
        }
    }
}
