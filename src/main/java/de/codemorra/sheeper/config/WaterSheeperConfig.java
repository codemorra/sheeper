package de.codemorra.sheeper.config;

import java.util.ArrayList;
import java.util.List;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.world.arena.ArenaAreaSettings;
import de.codemorra.sheeper.world.arena.ArenaSizeLimits;
import de.codemorra.sheeper.world.arena.WaterArenaVariant;
import de.codemorra.sheeper.world.arena.WaterArenaAir;
import de.codemorra.sheeper.world.arena.WaterDepthSettings;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;

/** World-specific water boss and arena settings. */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class WaterSheeperConfig {
    public static final String FILE_NAME = "sheeper/water.toml";
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    /** Water boss attributes and health scaling. */
    public static final ForgeConfigSpec.DoubleValue WATER_MAX_HEALTH = ElementalConfigValues
            .bossMaxHealth(BUILDER, 300.0);

    public static final ForgeConfigSpec.DoubleValue WATER_SIZE = ElementalConfigValues.bossSize(BUILDER, 2.0);

    public static final ForgeConfigSpec.DoubleValue WATER_HEALTH_PER_ADDITIONAL_PLAYER = ElementalConfigValues
            .additionalPlayerHealth(BUILDER, 50.0);

    public static final ForgeConfigSpec.DoubleValue WATER_BOSS_BAR_DISTANCE = ElementalConfigValues
            .bossBarDistance(BUILDER, 10.0);

    /** Virtual water arena dimensions and entry timing (arena). */
    public static final ForgeConfigSpec.DoubleValue WATER_COMBAT_RADIUS = ElementalConfigValues
            .arenaRadius(BUILDER, 50.0);

    public static final ForgeConfigSpec.IntValue WATER_ARENA_HEIGHT = BUILDER
            .comment("Blocks from the boss's spawn point up to the arena's virtual water surface.",
                    "Applies to new arenas.")
            .defineInRange("arena.heightBlocks", 12, 4, 24);

    public static final ForgeConfigSpec.IntValue WATER_ARENA_DEPTH = BUILDER
            .comment("Blocks from the boss's spawn point down to the arena floor.",
                    "Applies to new arenas.")
            .defineInRange("arena.depthBlocks", 10, 0, 32);

    public static final ForgeConfigSpec.DoubleValue WATER_COMBAT_ENTRY_DELAY = BUILDER
            .comment("Seconds after the first player enters the ready arena before the projectile phase begins.")
            .defineInRange("arena.entryDelaySeconds", 2.0, 0.0, 10.0);

    public static final ForgeConfigSpec.DoubleValue WATER_ARENA_DRAIN_DURATION = ElementalConfigValues
            .arenaDrainDuration(BUILDER, 8.0,
                    "Seconds for the virtual water level to sink after the boss disappears.",
                    "Affected players descend gently and remain protected from fall damage until landing.");

    /** Soft lateral arena boundary. */
    public static final ForgeConfigSpec.DoubleValue WATER_BOUNDARY_SLOWDOWN_WIDTH = ElementalConfigValues
            .boundaryWidth(BUILDER, 1.5);

    public static final ForgeConfigSpec.DoubleValue WATER_BOUNDARY_SLOWDOWN_PERCENT = ElementalConfigValues
            .boundarySlowdownPercent(BUILDER, 70.0);

    public static final ForgeConfigSpec.DoubleValue WATER_ARENA_BUILD_DURATION = BUILDER
            .comment("Seconds for the arena water and bubble front to expand from the center before combat begins.",
                    "Captured when the arena starts forming.")
            .defineInRange("arena.buildDurationSeconds", 5.0, 0.5, 30.0);

    /** Empty-arena grace and boss recovery. */
    public static final ForgeConfigSpec.BooleanValue WATER_EMPTY_ARENA_RECOVERY_ENABLED = BUILDER
            .comment("Allows the boss to heal in an empty arena and reset the fight after full recovery.")
            .define("boss.recovery.enabled", true);

    public static final ForgeConfigSpec.DoubleValue WATER_EMPTY_ARENA_GRACE = ElementalConfigValues
            .recoveryGrace(BUILDER, 10.0);

    public static final ForgeConfigSpec.DoubleValue WATER_EMPTY_ARENA_REGENERATION = ElementalConfigValues
            .recoveryRate(BUILDER, 5.0);

    /** Damage-free transport during arena expansion. */
    public static final ForgeConfigSpec.DoubleValue WATER_SPAWN_PUSH_SPEED = ElementalConfigValues
            .spawnPushSpeed(BUILDER, 20.0);

    public static final ForgeConfigSpec.DoubleValue WATER_SPAWN_PUSH_EDGE_DISTANCE = ElementalConfigValues
            .spawnPushEdgeDistance(BUILDER, 8.0);

    public static final ForgeConfigSpec.DoubleValue WATER_SPAWN_PUSH_LIFT_HEIGHT = ElementalConfigValues
            .spawnPushLiftHeight(BUILDER, 2.0);

    /** Water boss movement. */
    public static final ForgeConfigSpec.DoubleValue WATER_MOVEMENT_EDGE_DISTANCE = ElementalConfigValues
            .movementEdgeDistance(BUILDER, 2.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MOVEMENT_INTERVAL_MIN = BUILDER
            .comment("Minimum seconds between local circling waypoints.")
            .defineInRange("boss.movement.intervalMinSeconds", 1.0, 0.05, 10.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MOVEMENT_INTERVAL_MAX = BUILDER
            .comment("Maximum seconds between circling waypoints. If set below the minimum, the minimum is used.")
            .defineInRange("boss.movement.intervalMaxSeconds", 2.0, 0.05, 10.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MOVEMENT_SPEED = BUILDER
            .comment("Navigation speed multiplier for approaching and circling players. 0 disables movement.")
            .defineInRange("boss.movement.speedMultiplier", 1.0, 0.0, 3.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MOVEMENT_ORBIT_DISTANCE = BUILDER
            .comment("Preferred distance for circling the selected player in blocks.",
                    "Approaching players shrink the circle instead of making the boss retreat.")
            .defineInRange("boss.movement.orbitDistanceBlocks", 10.0, 1.0, 64.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MOVEMENT_HEIGHT_OFFSET = BUILDER
            .comment("Preferred height offset in blocks from the selected player's center while circling underwater.",
                    "Negative values aim below the player. Circling stays inside the arena volume.")
            .defineInRange("boss.movement.heightOffsetBlocks", 1.0, -2.0, 3.0);

    public static final ForgeConfigSpec.BooleanValue WATER_MOVEMENT_SPRINT_ENABLED = BUILDER
            .comment("Allows short swimming sprints while the boss circles a target.")
            .define("boss.movement.sprintEnabled", true);

    public static final ForgeConfigSpec.DoubleValue WATER_MOVEMENT_SPRINT_CHANCE_PERCENT = BUILDER
            .comment("Percentage chance of a sprint when choosing a waypoint after the sprint cooldown.",
                    "0 disables sprints. At 100 every eligible waypoint starts a sprint.")
            .defineInRange("boss.movement.sprintChancePercent", 25.0, 0.0, 100.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MOVEMENT_SPRINT_MULTIPLIER = BUILDER
            .comment("Additional navigation speed multiplier during short water sprints.")
            .defineInRange("boss.movement.sprintSpeedMultiplier", 2.0, 1.0, 4.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MOVEMENT_SPRINT_DURATION = BUILDER
            .comment("Water sprint duration in seconds; 0 disables sprints.")
            .defineInRange("boss.movement.sprintSeconds", 0.75, 0.0, 5.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MOVEMENT_SPRINT_COOLDOWN = BUILDER
            .comment("Minimum time in seconds after a sprint before another sprint can begin.")
            .defineInRange("boss.movement.sprintCooldownSeconds", 6.0, 0.0, 60.0);

    /** Quiet movement without combat participants. */
    public static final ForgeConfigSpec.DoubleValue WATER_IDLE_SPEED = BUILDER
            .comment("Idle speed relative to normal navigation speed; no sprint boosts. 0 disables idle swimming.")
            .defineInRange("boss.movement.idle.speedMultiplier", 0.5, 0.0, 1.0);

    public static final ForgeConfigSpec.DoubleValue WATER_IDLE_INTERVAL_MIN = BUILDER
            .comment("Minimum seconds between idle swim plans. Active routes finish before choosing another.")
            .defineInRange("boss.movement.idle.intervalMinSeconds", 2.0, 0.1, 10.0);

    public static final ForgeConfigSpec.DoubleValue WATER_IDLE_INTERVAL_MAX = BUILDER
            .comment("Maximum seconds between idle swim plans. If set below the minimum, the minimum is used.")
            .defineInRange("boss.movement.idle.intervalMaxSeconds", 5.0, 0.1, 15.0);

    /** Water boss close-range approach. */
    public static final ForgeConfigSpec.DoubleValue WATER_CLOSE_RANGE_DISTANCE = BUILDER
            .comment("Distance in blocks between body centers at which the boss enters melee mode and approaches.",
                    "Projectiles and new beams are suppressed inside; exceeding this same distance resumes ranged combat.")
            .defineInRange("boss.movement.closeRange.distanceBlocks", 8.0, 0.1, 20.0);

    public static final ForgeConfigSpec.DoubleValue WATER_CLOSE_RANGE_STOP_DISTANCE = BUILDER
            .comment("Distance in blocks between body centers where the boss stops approaching in melee mode.",
                    "Limited below melee entry distance and within enabled proximity push reach; approaching players cause no retreat.")
            .defineInRange("boss.movement.closeRange.stopDistanceBlocks", 2.0, 0.1, 10.0);

    /** Water boss proximity attack and the launch speeds shared with mines. */
    public static final ForgeConfigSpec.BooleanValue WATER_PROXIMITY_PUSH_ENABLED = BUILDER
            .comment("Allows the boss to damage and push players who stay too close.")
            .define("boss.attacks.proximityPush.enabled", true);

    public static final ForgeConfigSpec.DoubleValue WATER_PROXIMITY_PUSH_RADIUS = BUILDER
            .comment("Radius in blocks within which players can trigger and are hit by a proximity push.",
                    "Leaving resets the timer. NoAI pauses timers; 0 disables pushes.")
            .defineInRange("boss.attacks.proximityPush.radiusBlocks", 5.5, 0.0, 10.0);

    public static final ForgeConfigSpec.DoubleValue WATER_PROXIMITY_PUSH_DELAY = BUILDER
            .comment(
                    "Continuous proximity seconds for any player to trigger a push against everyone in range.",
                    "A push resets all nearby players' timers.")
            .defineInRange("boss.attacks.proximityPush.delaySeconds", 2.0, 0.05, 10.0);

    public static final ForgeConfigSpec.DoubleValue WATER_PROXIMITY_PUSH_DAMAGE = BUILDER
            .comment("Damage per proximity push in health points; 2 = one heart. 0 disables damage, keeping knockback.")
            .defineInRange("boss.attacks.proximityPush.damage", 3.66, 0.0, 20.0);

    public static final ForgeConfigSpec.DoubleValue WATER_PROXIMITY_PUSH_STRENGTH = BUILDER
            .comment("Horizontal launch velocity in blocks per tick away from the boss or an exploding mine.",
                    "0 disables horizontal launch from these attacks.")
            .defineInRange("boss.attacks.knockback.horizontalSpeedBlocksPerTick", 2.0, 0.0, 3.9);

    public static final ForgeConfigSpec.DoubleValue WATER_PROXIMITY_PUSH_UPWARD_STRENGTH = BUILDER
            .comment("Upward launch velocity in blocks per tick from proximity pushes and mine blasts.",
                    "0 disables upward launch from these attacks.")
            .defineInRange("boss.attacks.knockback.upwardSpeedBlocksPerTick", 1.0, 0.0, 3.9);

    /** Defensive bubble dodge. */
    public static final ForgeConfigSpec.BooleanValue WATER_DODGE_ENABLED = BUILDER
            .comment("Allows the boss to evade incoming player projectiles as a bubble cloud.")
            .define("boss.defense.dodgeEnabled", true);

    public static final ForgeConfigSpec.DoubleValue WATER_DODGE_COOLDOWN = BUILDER
            .comment("Minimum seconds between defensive bubble dodges.")
            .defineInRange("boss.defense.dodgeCooldownSeconds", 3.0, 1.0, 20.0);

    /** Air supply and arena fountains. */
    public static final ForgeConfigSpec.DoubleValue WATER_AIR_STATIONS_PER_1000_BLOCKS = BUILDER
            .comment("Air fountains per 1,000 square blocks of arena floor. Applies when placing new fountains.",
                    "For example, a value of 2 gives about 15 fountains at an arena radius of 50 blocks. Maximum: 48.")
            .defineInRange("arena.environment.air.fountainsPer1000SquareBlocks", 2.0, 0.1, 8.0);

    public static final ForgeConfigSpec.DoubleValue WATER_AIR_DURATION = BUILDER
            .comment("Seconds a full air bar lasts in a Water Sheeper arena without breathing bonuses.")
            .defineInRange("arena.environment.air.durationSeconds", 40.0, 20.0, 120.0);

    /** Water projectile attack. */
    public static final ForgeConfigSpec.BooleanValue WATER_PROJECTILE_ENABLED = BUILDER
            .comment("Allows the boss to fire water projectiles.",
                    "Movement, target changes and the timing of special attacks continue when disabled.")
            .define("boss.attacks.projectile.enabled", true);

    public static final ForgeConfigSpec.DoubleValue WATER_PROJECTILE_DAMAGE = BUILDER
            .comment("Base damage per water projectile in health points (2 = one heart); difficulty and armor apply.")
            .defineInRange("boss.attacks.projectile.damage", 4.88, 0.0, 20.0);

    public static final ForgeConfigSpec.DoubleValue WATER_PROJECTILE_SPEED_PER_SECOND = BUILDER
            .comment("Constant water projectile speed in blocks per second, including underwater.")
            .defineInRange("boss.attacks.projectile.speedBlocksPerSecond", 16.0, 1.0, 60.0);

    public static final ForgeConfigSpec.DoubleValue WATER_PROJECTILE_KNOCKBACK = BUILDER
            .comment("Additional velocity in the projectile's flight direction on an accepted hit.")
            .defineInRange("boss.attacks.projectile.knockback", 0.5, 0.0, 3.0);

    public static final ForgeConfigSpec.DoubleValue WATER_PROJECTILE_INTERVAL = BUILDER
            .comment("Seconds between default projectile shots while moving around the selected player.")
            .defineInRange("boss.attacks.projectile.intervalSeconds", 1.25, 0.05, 10.0);

    public static final ForgeConfigSpec.DoubleValue WATER_PROJECTILE_DURATION_MIN = BUILDER
            .comment("Minimum seconds for each of the two projectile intervals.",
                    "The boss can switch targets between intervals without pausing.")
            .defineInRange("boss.attacks.projectile.phaseIntervalMinSeconds", 8.0, 0.05, 60.0);

    public static final ForgeConfigSpec.DoubleValue WATER_PROJECTILE_DURATION_MAX = BUILDER
            .comment("Maximum seconds for each projectile interval; lower values use phaseIntervalMinSeconds.")
            .defineInRange("boss.attacks.projectile.phaseIntervalMaxSeconds", 12.0, 0.05, 60.0);

    public static final ForgeConfigSpec.DoubleValue WATER_PROJECTILE_LIFETIME = BUILDER
            .comment("Maximum flight duration in seconds; range is speedBlocksPerSecond multiplied by lifetimeSeconds.")
            .defineInRange("boss.attacks.projectile.lifetimeSeconds", 5.0, 0.05, 10.0);

    /** Continuous water beam attack. */
    public static final ForgeConfigSpec.BooleanValue WATER_BEAM_ENABLED = BUILDER
            .comment("Enables the water beam special attack.")
            .define("boss.attacks.beam.enabled", true);

    public static final ForgeConfigSpec.DoubleValue WATER_BEAM_COOLDOWN = BUILDER
            .comment("Seconds after a beam ends before another beam may start.")
            .defineInRange("boss.attacks.beam.cooldownSeconds", 20.0, 1.0, 120.0);

    public static final ForgeConfigSpec.DoubleValue WATER_BEAM_RECOVERY = BUILDER
            .comment("Seconds after the beam ends before the boss resumes its normal attacks.")
            .defineInRange("boss.attacks.beam.recoverySeconds", 2.0, 0.1, 5.0);

    public static final ForgeConfigSpec.DoubleValue WATER_BEAM_SIGHT_SEARCH = BUILDER
            .comment("Maximum time in seconds to look for a clear shot before choosing another attack.",
                    "Set to 0 to skip the search when the target is behind cover.")
            .defineInRange("boss.attacks.beam.sightSearchSeconds", 3.0, 0.0, 10.0);

    public static final ForgeConfigSpec.DoubleValue WATER_BEAM_PREPARATION = BUILDER
            .comment("Stationary warning seconds before firing; eyes gradually turn red.")
            .defineInRange("boss.attacks.beam.preparationSeconds", 2.0, 0.1, 5.0);

    public static final ForgeConfigSpec.DoubleValue WATER_BEAM_DURATION_MIN = BUILDER
            .comment("Minimum firing duration in seconds, excluding preparation.")
            .defineInRange("boss.attacks.beam.durationMinSeconds", 5.0, 0.5, 15.0);

    public static final ForgeConfigSpec.DoubleValue WATER_BEAM_DURATION_MAX = BUILDER
            .comment("Maximum firing duration in seconds. If set below the minimum, the minimum is used.")
            .defineInRange("boss.attacks.beam.durationMaxSeconds", 8.0, 0.5, 15.0);

    public static final ForgeConfigSpec.DoubleValue WATER_BEAM_RANGE = BUILDER
            .comment("Maximum beam reach in blocks. Solid blocks and the arena boundary can shorten it.")
            .defineInRange("boss.attacks.beam.rangeBlocks", 50.0, 1.0, 128.0);

    public static final ForgeConfigSpec.DoubleValue WATER_BEAM_EXTENSION = BUILDER
            .comment("Seconds for the beam to extend from the mouth to its full range.")
            .defineInRange("boss.attacks.beam.extensionSeconds", 0.5, 0.05, 2.0);

    public static final ForgeConfigSpec.DoubleValue WATER_BEAM_TRACKING_RESPONSE = BUILDER
            .comment("Aim response time in seconds; larger values make player tracking slower.")
            .defineInRange("boss.attacks.beam.trackingResponseSeconds", 0.5, 0.05, 2.0);

    public static final ForgeConfigSpec.DoubleValue WATER_BEAM_DAMAGE_PER_SECOND = BUILDER
            .comment(
                    "Beam damage in health points on first contact, then at least one second after the last accepted beam hit.")
            .defineInRange("boss.attacks.beam.damagePerSecond", 4.88, 0.0, 20.0);

    /** Water mine attack. */
    public static final ForgeConfigSpec.BooleanValue WATER_MINES_ENABLED = BUILDER
            .comment("Enables the water mine special attack.")
            .define("boss.attacks.mines.enabled", true);

    public static final ForgeConfigSpec.DoubleValue WATER_MINES_COOLDOWN = BUILDER
            .comment("Cooldown in seconds after the last mine pressure wave ends.")
            .defineInRange("boss.attacks.mines.cooldownSeconds", 20.0, 1.0, 120.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MINES_RECOVERY = BUILDER
            .comment("Seconds after the last mine pressure wave ends before the boss resumes its normal attacks.")
            .defineInRange("boss.attacks.mines.recoverySeconds", 2.0, 0.1, 5.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MINES_DURATION_MIN = BUILDER
            .comment("Minimum seconds during which new water mines appear.")
            .defineInRange("boss.attacks.mines.durationMinSeconds", 20.0, 0.5, 60);

    public static final ForgeConfigSpec.DoubleValue WATER_MINES_DURATION_MAX = BUILDER
            .comment("Maximum seconds during which new water mines appear. Values below the minimum use the minimum.")
            .defineInRange("boss.attacks.mines.durationMaxSeconds", 25.0, 0.5, 60);

    public static final ForgeConfigSpec.DoubleValue WATER_MINES_COUNT_MULTIPLIER = BUILDER
            .comment("Scales how many mines the boss attempts to place without changing attack duration.",
                    "1 uses the standard rate, 0.5 halves it, and 2 doubles it.")
            .defineInRange("boss.attacks.mines.countMultiplier", 1.0, 0.25, 2.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MINES_DAMAGE = BUILDER
            .comment("Damage per mine in health points before armor. 2 health points equal one heart.")
            .defineInRange("boss.attacks.mines.damage", 2.5, 0.0, 10.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MINES_DIAMETER = BUILDER
            .comment(
                    "Mine bubble diameter in blocks at detonation. Larger mines need more room and have a wider damage area and pressure wave.")
            .defineInRange("boss.attacks.mines.diameterBlocks", 2.5, 0.75, 6.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MINES_FUSE = BUILDER
            .comment("Seconds from a mine appearing until it explodes.")
            .defineInRange("boss.attacks.mines.fuseSeconds", 2.2, 0.2, 5.0);

    /** Maelstrom preparation. */
    public static final ForgeConfigSpec.BooleanValue WATER_MAELSTROM_ENABLED = BUILDER
            .comment("Enables the Maelstrom special attack.")
            .define("boss.attacks.maelstrom.enabled", true);

    public static final ForgeConfigSpec.DoubleValue WATER_MAELSTROM_COOLDOWN = BUILDER
            .comment("Seconds before Maelstrom becomes ready, both at encounter start and after each use.",
                    "The initial countdown starts with the first combat participant; full recovery restarts it.")
            .defineInRange("boss.attacks.maelstrom.cooldownSeconds", 60.0, 1.0, 300.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MAELSTROM_RECOVERY = BUILDER
            .comment("Seconds after impact that the boss stays still and is vulnerable.")
            .defineInRange("boss.attacks.maelstrom.recoverySeconds", 2.0, 0.1, 5.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MAELSTROM_MELEE_DELAY = BUILDER
            .comment("Continuous melee-mode seconds required before starting Maelstrom while in close range.")
            .defineInRange("boss.attacks.maelstrom.meleeDelaySeconds", 5.0, 0.0, 30.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MAELSTROM_CENTER_SPEED = BUILDER
            .comment("Navigation speed multiplier while moving to the arena center for Maelstrom.")
            .defineInRange("boss.attacks.maelstrom.centerSpeedMultiplier", 3.0, 0.1, 4.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MAELSTROM_CENTER_TIMEOUT = BUILDER
            .comment("Maximum center-approach seconds before aborting safely and releasing damage immunity.")
            .defineInRange("boss.attacks.maelstrom.centerTimeoutSeconds", 15.0, 1.0, 30.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MAELSTROM_ROTATION_DURATION = BUILDER
            .comment("Initial stationary rotation seconds before ascent and suction begin.")
            .defineInRange("boss.attacks.maelstrom.rotationSeconds", 2.0, 0.1, 5.0);

    /** Maelstrom ascent and staged horizontal pull. */
    public static final ForgeConfigSpec.DoubleValue WATER_MAELSTROM_ASCENT_DURATION = BUILDER
            .comment("Seconds of slow ascent with weak suction after the initial rotation.")
            .defineInRange("boss.attacks.maelstrom.ascentSeconds", 3.0, 0.1, 10.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MAELSTROM_ASCENT_HEIGHT = BUILDER
            .comment("Rise above the preparation position in blocks; water surface and solid ceilings limit ascent.")
            .defineInRange("boss.attacks.maelstrom.ascentHeightBlocks", 3.0, 0.0, 8.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MAELSTROM_MEDIUM_DURATION = BUILDER
            .comment("Seconds of medium suction and faster rotation after ascent.")
            .defineInRange("boss.attacks.maelstrom.mediumPullSeconds", 2.0, 0.1, 10.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MAELSTROM_STRONG_DURATION = BUILDER
            .comment("Seconds of strongest suction and fastest rotation before impact.")
            .defineInRange("boss.attacks.maelstrom.strongPullSeconds", 2.0, 0.1, 10.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MAELSTROM_WEAK_PULL = BUILDER
            .comment("Weak inward acceleration in blocks per tick squared during ascent; players can swim away.")
            .defineInRange("boss.attacks.maelstrom.weakPullBlocksPerTickSquared", 0.01, 0.0, 0.1);

    public static final ForgeConfigSpec.DoubleValue WATER_MAELSTROM_MEDIUM_PULL = BUILDER
            .comment("Medium inward acceleration in blocks per tick squared.",
                    "Values below the weak pull use the weak pull instead.")
            .defineInRange("boss.attacks.maelstrom.mediumPullBlocksPerTickSquared", 0.02, 0.0, 0.1);

    public static final ForgeConfigSpec.DoubleValue WATER_MAELSTROM_STRONG_PULL = BUILDER
            .comment("Strong inward acceleration in blocks per tick squared.",
                    "Values below the effective medium pull use that acceleration instead.")
            .defineInRange("boss.attacks.maelstrom.strongPullBlocksPerTickSquared", 0.04, 0.0, 0.1);

    public static final ForgeConfigSpec.DoubleValue WATER_MAELSTROM_PULL_SPEED_LIMIT = BUILDER
            .comment("Maximum inward speed reached through suction, in blocks per second.",
                    "Faster existing motion is not slowed; vertical and tangential motion remain unchanged.")
            .defineInRange("boss.attacks.maelstrom.pullSpeedLimitBlocksPerSecond", 5.0, 0.1, 10.0);

    /** Maelstrom impact, outgoing wave and protected outer ring. */
    public static final ForgeConfigSpec.DoubleValue WATER_MAELSTROM_SLAM_SPEED = BUILDER
            .comment("Downward slam speed in blocks per second; solid terrain stops the descent.")
            .defineInRange("boss.attacks.maelstrom.slamSpeedBlocksPerSecond", 24.0, 4.0, 64.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MAELSTROM_WAVE_SPEED = BUILDER
            .comment("Outward pressure-wave speed in blocks per second across the arena.")
            .defineInRange("boss.attacks.maelstrom.waveSpeedBlocksPerSecond", 20.0, 5.0, 60.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MAELSTROM_TRANSPORT_SPEED = BUILDER
            .comment("Player transport speed toward the arena edge in blocks per second, preserving swimming height.")
            .defineInRange("boss.attacks.maelstrom.transportSpeedBlocksPerSecond", 20.0, 2.0, 40.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MAELSTROM_DAMAGE = BUILDER
            .comment("Normal mob damage per second from wave contact until the wave ends; 2 = one heart.",
                    "Damage is applied every 0.5 seconds; armor and shields apply normally.")
            .defineInRange("boss.attacks.maelstrom.damagePerSecond", 7.32, 0.0, 20.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MAELSTROM_SAFE_OUTER_WIDTH = BUILDER
            .comment("Width of the outer arena ring protected from wave damage and forced transport, in blocks.",
                    "Limited to half the arena radius. Reaching the ring releases affected players; 0 disables protection.")
            .defineInRange("boss.attacks.maelstrom.safeOuterWidthBlocks", 8.0, 0.0, 32.0);

    public static final ForgeConfigSpec.IntValue TARGET_AREA = BUILDER
            .comment("Approximate horizontal area of the water arena's fight zone in blocks squared.",
                    "Used while arena.randomAreaEnabled is false. An arena code with an area takes precedence.",
                    "New arenas capture this area when their layout is selected.")
            .defineInRange("arena.targetArea", 10000, ArenaSizeLimits.MIN_AREA, ArenaSizeLimits.MAX_AREA);

    public static final ForgeConfigSpec.BooleanValue RANDOM_AREA_ENABLED = BUILDER
            .comment("Whether each new water arena draws its area from arena.randomMinArea to arena.randomMaxArea",
                    "instead of using arena.targetArea. The area is drawn from the arena seed, so the arena code",
                    "reproduces it. An arena code with an area takes precedence.",
                    "Changes apply to portals activated afterwards. Existing arenas keep their area.")
            .define("arena.randomAreaEnabled", false);

    public static final ForgeConfigSpec.IntValue RANDOM_MIN_AREA = BUILDER
            .comment("Smallest randomly drawn water arena area in blocks squared, inclusive.",
                    "Must not exceed arena.randomMaxArea; otherwise the range between both values is used and a warning is logged.",
                    "Changes apply to portals activated afterwards.")
            .defineInRange("arena.randomMinArea", 5000, ArenaSizeLimits.MIN_AREA, ArenaSizeLimits.MAX_AREA);

    public static final ForgeConfigSpec.IntValue RANDOM_MAX_AREA = BUILDER
            .comment("Largest randomly drawn water arena area in blocks squared, inclusive.",
                    "Equal minimum and maximum always give that area. Changes apply to portals activated afterwards.")
            .defineInRange("arena.randomMaxArea", 15000, ArenaSizeLimits.MIN_AREA, ArenaSizeLimits.MAX_AREA);

    public static final ForgeConfigSpec.IntValue WATER_DEPTH = BUILDER
            .comment("Blocks from the water arena's surface down to the deepest point of the floor where the fight",
                    "takes place. Not the same as arena.depthBlocks, which belongs to the water boss's own arena.",
                    "Used while arena.randomWaterDepthEnabled is false. An arena code with a depth takes precedence.",
                    "New arenas capture this depth when their layout is selected. Existing arenas keep their depth.")
            .defineInRange("arena.waterDepthBlocks", 26, WaterDepthSettings.MIN_DEPTH, WaterDepthSettings.MAX_DEPTH);

    public static final ForgeConfigSpec.BooleanValue RANDOM_WATER_DEPTH_ENABLED = BUILDER
            .comment("Whether each new water arena draws its depth from arena.randomMinWaterDepthBlocks to",
                    "arena.randomMaxWaterDepthBlocks instead of using arena.waterDepthBlocks. The depth is drawn from",
                    "the arena seed, so the same seed reproduces it. An arena code with a depth takes precedence.",
                    "Changes apply to portals activated afterwards. Existing arenas keep their depth.")
            .define("arena.randomWaterDepthEnabled", false);

    public static final ForgeConfigSpec.IntValue RANDOM_MIN_WATER_DEPTH = BUILDER
            .comment("Smallest randomly drawn water arena depth in blocks, inclusive.",
                    "Must not exceed arena.randomMaxWaterDepthBlocks; otherwise the range between both values is used",
                    "and a warning is logged. Changes apply to portals activated afterwards.")
            .defineInRange("arena.randomMinWaterDepthBlocks", 20, WaterDepthSettings.MIN_DEPTH,
                    WaterDepthSettings.MAX_DEPTH);

    public static final ForgeConfigSpec.IntValue RANDOM_MAX_WATER_DEPTH = BUILDER
            .comment("Largest randomly drawn water arena depth in blocks, inclusive.",
                    "Equal minimum and maximum always give that depth. Changes apply to portals activated afterwards.")
            .defineInRange("arena.randomMaxWaterDepthBlocks", 32, WaterDepthSettings.MIN_DEPTH,
                    WaterDepthSettings.MAX_DEPTH);

    public static final ForgeConfigSpec.IntValue AIR_VENT_DENSITY = BUILDER
            .comment("How many air vents new water arenas get, in percent of the highest sensible density",
                    "(one vent per " + WaterArenaAir.AREA_PER_VENT_AT_FULL_DENSITY + " blocks squared of floor). 0 places no vents;",
                    "where the floor offers no room, fewer vents are placed. A player in the water column above a vent",
                    "regains air and rises gently. New arenas capture this value; existing arenas keep their vents.")
            .defineInRange("arena.environment.airVents.densityPercent", 50, 0, 100);

    public static final ForgeConfigSpec.DoubleValue AIR_SUPPLY_SECONDS = BUILDER
            .comment("Seconds a full air bar lasts under water in a water arena without breathing bonuses; vanilla",
                    "lasts 15 seconds. Respiration and drowning damage keep working as usual. Not the same as",
                    "arena.environment.air.durationSeconds, which belongs to the water boss's own arena.",
                    "Changes apply at once.")
            .defineInRange("arena.environment.airSupplySeconds", 40.0, 15.0, 120.0);

    public static final ForgeConfigSpec.BooleanValue REEF_LAYOUT_ENABLED = BUILDER
            .comment("Whether new water arenas may use the reef layout: a reef lagoon in a closed rock shell whose",
                    "vaulted roof curves in from the walls and a few pillars, open only in a few holes. The layout",
                    "is drawn from the arena seed among the enabled layouts, so the same arena code gives the same",
                    "layout where the same layouts are enabled. If no layout is",
                    "enabled, the reef layout is used. Changes apply to portals activated afterwards. Existing arenas",
                    "keep their layout.")
            .define("arena.layouts.reefEnabled", true);

    public static final ForgeConfigSpec.BooleanValue HALL_LAYOUT_ENABLED = BUILDER
            .comment("Whether new water arenas may use the sunken hall layout: a flooded, ruined hall of pillars under",
                    "a ceiling on the water with a few broken pockets of air and a sunken fountain ring in the middle,",
                    "left through an opening in the wall at the portal's end. Drawn from the arena seed like",
                    "the other layouts. Changes apply to portals activated afterwards. Existing arenas keep their",
                    "layout.")
            .define("arena.layouts.hallEnabled", true);

    public static final ForgeConfigSpec.BooleanValue GROTTO_LAYOUT_ENABLED = BUILDER
            .comment("Whether new water arenas may use the grotto layout: a flooded, closed cave of chambers under a",
                    "rock ceiling hanging into the water, with pillars, dripstone and a few domes of air, lit only by",
                    "glow lichen, sea pickles and glow berries. Drawn from the arena seed like the other",
                    "layouts. Changes apply to portals activated afterwards. Existing arenas keep their layout.")
            .define("arena.layouts.grottoEnabled", true);

    public static final ForgeConfigSpec.BooleanValue RAINBOW_LAYOUT_ENABLED = BUILDER
            .comment("Whether new water arenas may use the rainbow layout: the grotto in coloured wool, without",
                    "seagrass or kelp, in bluer water under a rainbow sky. Drawn from the arena seed like the other",
                    "layouts. Changes apply to portals activated afterwards. Existing arenas keep their layout.")
            .define("arena.layouts.rainbowEnabled", true);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private WaterSheeperConfig() {
    }

    /** Returns the layouts that new water arenas may use; empty if all are disabled. */
    public static List<WaterArenaVariant> enabledLayouts() {
        List<WaterArenaVariant> layouts = new ArrayList<>();
        if (REEF_LAYOUT_ENABLED.get()) {
            layouts.add(WaterArenaVariant.REEF);
        }
        if (HALL_LAYOUT_ENABLED.get()) {
            layouts.add(WaterArenaVariant.HALL);
        }
        if (GROTTO_LAYOUT_ENABLED.get()) {
            layouts.add(WaterArenaVariant.GROTTO);
        }
        if (RAINBOW_LAYOUT_ENABLED.get()) {
            layouts.add(WaterArenaVariant.RAINBOW);
        }
        return layouts;
    }

    /** Returns the current area settings for new water arenas. */
    public static ArenaAreaSettings areaSettings() {
        return new ArenaAreaSettings(TARGET_AREA.get(), RANDOM_AREA_ENABLED.get(), RANDOM_MIN_AREA.get(),
                RANDOM_MAX_AREA.get());
    }

    /** Returns the current depth settings for new water arenas. */
    public static WaterDepthSettings depthSettings() {
        return new WaterDepthSettings(WATER_DEPTH.get(), RANDOM_WATER_DEPTH_ENABLED.get(),
                RANDOM_MIN_WATER_DEPTH.get(), RANDOM_MAX_WATER_DEPTH.get());
    }

    @SubscribeEvent
    public static void onLoad(ModConfigEvent.Loading event) {
        warnAboutInvertedRanges(event.getConfig());
        warnAboutNoLayout(event.getConfig());
    }

    @SubscribeEvent
    public static void onReload(ModConfigEvent.Reloading event) {
        warnAboutInvertedRanges(event.getConfig());
        warnAboutNoLayout(event.getConfig());
    }

    private static void warnAboutNoLayout(ModConfig config) {
        if (config.getSpec() == SPEC && enabledLayouts().isEmpty()) {
            SheeperMod.LOGGER.warn("{}: no water arena layout is enabled under arena.layouts; "
                    + "new water arenas use the reef layout.", FILE_NAME);
        }
    }

    private static void warnAboutInvertedRanges(ModConfig config) {
        if (config.getSpec() != SPEC) {
            return;
        }
        if (RANDOM_MIN_AREA.get() > RANDOM_MAX_AREA.get()) {
            SheeperMod.LOGGER.warn("{}: arena.randomMinArea {} exceeds arena.randomMaxArea {}; "
                    + "random water arena areas use the range between both values.", FILE_NAME,
                    RANDOM_MIN_AREA.get(), RANDOM_MAX_AREA.get());
        }
        if (RANDOM_MIN_WATER_DEPTH.get() > RANDOM_MAX_WATER_DEPTH.get()) {
            SheeperMod.LOGGER.warn("{}: arena.randomMinWaterDepthBlocks {} exceeds arena.randomMaxWaterDepthBlocks {}; "
                    + "random water arena depths use the range between both values.", FILE_NAME,
                    RANDOM_MIN_WATER_DEPTH.get(), RANDOM_MAX_WATER_DEPTH.get());
        }
    }
}
