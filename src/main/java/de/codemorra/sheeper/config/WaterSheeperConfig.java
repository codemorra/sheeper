package de.codemorra.sheeper.config;

import java.util.ArrayList;
import java.util.List;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.world.arena.ArenaAreaSettings;
import de.codemorra.sheeper.world.arena.ArenaSizeLimits;
import de.codemorra.sheeper.world.arena.WaterArenaVariant;
import de.codemorra.sheeper.world.arena.WaterArenaAir;
import de.codemorra.sheeper.world.arena.WaterArenaLimits;
import de.codemorra.sheeper.world.arena.WaterDepthSettings;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;

/** World-specific settings of the regular Water Sheeper, the water boss and water arenas. */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class WaterSheeperConfig {
    public static final String FILE_NAME = "sheeper/water.toml";
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    /** Regular Water Sheeper. */
    public static final ForgeConfigSpec.DoubleValue MOB_MAX_HEALTH = BUILDER
            .comment("Maximum health in health points (2 = one heart).",
                    "Applies when the mob is created or loaded. Saved health is capped at the new maximum.")
            .defineInRange("mob.maxHealth", 20.0, 8.0, 60.0);

    public static final ForgeConfigSpec.DoubleValue MOB_FOLLOW_RANGE = BUILDER
            .comment("Base target acquisition and pursuit range in blocks.",
                    "Like other hostile mobs, each spawned Water Sheeper receives vanilla's random spawn bonus of up to",
                    "11.5 percent, so its effective range varies slightly around this value.",
                    "Applies when the mob is created or loaded.")
            .defineInRange("mob.followRange", 24.0, 8.0, 48.0);

    public static final ForgeConfigSpec.DoubleValue MOB_MOVEMENT_SPEED_MULTIPLIER = BUILDER
            .comment("Multiplier for the mob's base movement speed in water and on land (1.0 = unmodified).",
                    "Applies when the mob is created or loaded.")
            .defineInRange("mob.movementSpeedMultiplier", 1.0, 0.5, 2.0);

    public static final ForgeConfigSpec.DoubleValue MOB_CORE_CHANCE_PERCENT = BUILDER
            .comment("Percent chance that a Water Sheeper killed by a player drops a Water Core, before Looting.",
                    "At most one core drops per mob. 0 disables the drop. Changes apply to mobs that die afterwards.")
            .defineInRange("mob.drops.coreChancePercent", 5.0, 0.0, 100.0);

    public static final ForgeConfigSpec.DoubleValue MOB_CORE_LOOTING_BONUS_PERCENT = BUILDER
            .comment("Additional percentage points of Water Core drop chance per Looting level.",
                    "The total chance is limited to 100 percent. Changes apply to mobs that die afterwards.")
            .defineInRange("mob.drops.coreLootingBonusPercent", 2.0, 0.0, 100.0);

    public static final ForgeConfigSpec.DoubleValue MOB_PROJECTILE_DAMAGE = BUILDER
            .comment("Damage of a water shot in health points (2 = one heart).",
                    "0 disables the damage but not the knockback. Changes apply to newly fired shots.")
            .defineInRange("mob.attacks.projectile.damage", 3.0, 0.0, 12.0);

    public static final ForgeConfigSpec.DoubleValue MOB_PROJECTILE_KNOCKBACK = BUILDER
            .comment("Speed in blocks per tick that a hit adds in the shot's direction. 0 disables the knockback.",
                    "Changes apply to shots already in flight.")
            .defineInRange("mob.attacks.projectile.knockback", 0.3, 0.0, 3.0);

    public static final ForgeConfigSpec.DoubleValue MOB_PROJECTILE_RANGE_BLOCKS = BUILDER
            .comment("Maximum firing distance and travel distance of a water shot in blocks.",
                    "Target acquisition uses mob.followRange independently. The mob pursues its target within follow",
                    "range when it is too far to shoot. Changes apply to movement and firing decisions and to newly",
                    "fired shots.")
            .defineInRange("mob.attacks.projectile.rangeBlocks", 16.0, 4.0, 48.0);

    public static final ForgeConfigSpec.DoubleValue MOB_PROJECTILE_SPEED_BLOCKS_PER_SECOND = BUILDER
            .comment("Speed of a water shot in blocks per second, the same in water and in the air.",
                    "Changes apply to newly fired shots.")
            .defineInRange("mob.attacks.projectile.speedBlocksPerSecond", 14.0, 4.0, 40.0);

    public static final ForgeConfigSpec.DoubleValue MOB_PROJECTILE_COOLDOWN_SECONDS = BUILDER
            .comment("Minimum time between shots in seconds. Changes apply when the next shot starts a cooldown.")
            .defineInRange("mob.attacks.projectile.cooldownSeconds", 3.0, 1.0, 10.0);
    public static final ForgeConfigSpec.DoubleValue MOB_PUSHBACK_RADIUS_BLOCKS = BUILDER
            .comment("Distance in blocks between the centers of the mob and a player within which the player triggers",
                    "and is hit by the pushback, along a clear line. It does no damage. 0 disables it.",
                    "Changes apply at once.")
            .defineInRange("mob.attacks.pushback.radiusBlocks", 3.5, 0.0, 8.0);
    public static final ForgeConfigSpec.DoubleValue MOB_PUSHBACK_DELAY_SECONDS = BUILDER
            .comment("Seconds a player must stay within the radius without a break to trigger the pushback against",
                    "everyone in it. 0 pushes at once. Changes apply at once.")
            .defineInRange("mob.attacks.pushback.delaySeconds", 1.0, 0.0, 10.0);
    public static final ForgeConfigSpec.DoubleValue MOB_PUSHBACK_COOLDOWN_SECONDS = BUILDER
            .comment("Minimum time between two pushbacks in seconds. 0 leaves only the delay.",
                    "Changes apply when the next pushback starts a cooldown.")
            .defineInRange("mob.attacks.pushback.cooldownSeconds", 3.0, 0.0, 30.0);
    public static final ForgeConfigSpec.DoubleValue MOB_PUSHBACK_KNOCKBACK = BUILDER
            .comment("Speed in blocks per tick at which players are pushed away from the mob. In water this carries",
                    "them about five times as many blocks. 0 stops them without pushing. Changes apply at once.")
            .defineInRange("mob.attacks.pushback.knockback", 1.0, 0.0, 3.0);

    /** Water boss attributes and health scaling. */
    public static final ForgeConfigSpec.DoubleValue WATER_MAX_HEALTH = ElementalConfigValues
            .bossMaxHealth(BUILDER, 300.0);

    public static final ForgeConfigSpec.DoubleValue WATER_SIZE = ElementalConfigValues.bossSize(BUILDER, 2.0);

    public static final ForgeConfigSpec.DoubleValue WATER_HEALTH_PER_ADDITIONAL_PLAYER = ElementalConfigValues
            .additionalPlayerHealth(BUILDER, 50.0,
                    "Extra percentage of solo health per additional player who joins the fight. 0 disables scaling.",
                    "Every distinct player counts once, also one replacing a player who left. The count lasts until",
                    "the boss has fully recovered. Scaling preserves the remaining health percentage.");

    public static final ForgeConfigSpec.BooleanValue WATER_EXCEED_HEALTH_LIMIT = BUILDER
            .comment("Lets scaled health exceed Minecraft's limit of 1024 health points.",
                    "Beyond it the real health stays at 1024 and damage and healing shrink in proportion, so the",
                    "boss bar shows the true percentage. false caps scaled health at 1024. Applies at once.")
            .define("boss.healthScaling.exceedHealthLimit", true);

    public static final ForgeConfigSpec.DoubleValue WATER_BOSS_BAR_DISTANCE = ElementalConfigValues
            .bossBarDistance(BUILDER, 10.0);

    /** Round of regular mobs before the boss. */
    public static final ForgeConfigSpec.IntValue WATER_PRE_ROUND_MOB_COUNT = BUILDER
            .comment("Number of Water Sheepers in a fresh water arena, whatever the number of players. The boss comes once",
                    "all of them are gone. Starts when the first player arrives through the portal, once per arena.",
                    "0 brings the boss as soon as a player leaves the portal cave.",
                    "Changes apply to rounds started afterwards.")
            .defineInRange("boss.preRound.mobCount", 6, 0, 20);

    /** Fight timing (arena). */
    public static final ForgeConfigSpec.DoubleValue WATER_COMBAT_ENTRY_DELAY = BUILDER
            .comment("Seconds after the first player enters the boss's arena before its first attack",
                    "begins, counted while players are in the arena outside its portal cave. Starts again when the",
                    "boss resets after a full recovery. 0 starts the first attack at once.")
            .defineInRange("arena.entryDelaySeconds", 2.0, 0.0, 10.0);

    /** Boss recovery once every fighter has left. */
    public static final ForgeConfigSpec.BooleanValue WATER_EMPTY_ARENA_RECOVERY_ENABLED = BUILDER
            .comment("Allows the boss to heal once every fighter has left its fight; entry stays locked until it has",
                    "fully recovered, which resets the fight. false keeps its health, and the fight waits for the",
                    "next players without locking entry. Applies at once.")
            .define("boss.recovery.enabled", true);

    public static final ForgeConfigSpec.DoubleValue WATER_EMPTY_ARENA_REGENERATION = BUILDER
            .comment("Percentage of maximum health restored per second, from the moment every fighter has left.",
                    "Full recovery resets the fight. Applies at once.")
            .defineInRange("boss.recovery.healthPercentPerSecond", 5.0, 0.1, 25.0);

    /** Water boss movement. */
    public static final ForgeConfigSpec.DoubleValue WATER_MOVEMENT_INTERVAL_MIN = BUILDER
            .comment("Minimum seconds between local circling waypoints.")
            .defineInRange("boss.movement.intervalMinSeconds", 1.0, 0.05, 10.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MOVEMENT_INTERVAL_MAX = BUILDER
            .comment("Maximum seconds between circling waypoints. If set below the minimum, the minimum is used.")
            .defineInRange("boss.movement.intervalMaxSeconds", 2.0, 0.05, 10.0);

    public static final ForgeConfigSpec.DoubleValue WATER_MOVEMENT_SPEED = BUILDER
            .comment("Navigation speed multiplier for approaching and circling players. 0 disables movement.",
                    "Each severed tail segment slows all of the boss's movement further, see boss.body.")
            .defineInRange("boss.movement.speedMultiplier", 1.65, 0.0, 3.0);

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
                    "Limited below melee entry distance and within enabled tail spin reach.",
                    "Approaching players cause no retreat.")
            .defineInRange("boss.movement.closeRange.stopDistanceBlocks", 2.0, 0.1, 10.0);

    /** Water boss tail spin against players who stay close, and the trident strike that replaces it without a tail. */
    public static final ForgeConfigSpec.BooleanValue WATER_TAIL_SPIN_ENABLED = BUILDER
            .comment("Allows the boss to damage and knock away players who stay too close: with a tail spin or,",
                    "once its tail is gone, with a trident strike.")
            .define("boss.attacks.tailSpin.enabled", true);

    public static final ForgeConfigSpec.DoubleValue WATER_TAIL_SPIN_RADIUS = BUILDER
            .comment("Radius in blocks around the body and every remaining tail segment within which players trigger",
                    "and are hit by a tail spin or trident strike. Leaving resets the timer. NoAI pauses timers;",
                    "0 disables tail spins and trident strikes.")
            .defineInRange("boss.attacks.tailSpin.radiusBlocks", 5.5, 0.0, 10.0);

    public static final ForgeConfigSpec.DoubleValue WATER_TAIL_SPIN_DELAY = BUILDER
            .comment("Seconds any player must stay close without a break to trigger a tail spin against all in range.",
                    "A tail spin resets all players' timers. A trident strike uses the same time, but hits only the",
                    "player who has stayed longest and resets only that player's timer.")
            .defineInRange("boss.attacks.tailSpin.delaySeconds", 2.0, 0.05, 10.0);

    public static final ForgeConfigSpec.DoubleValue WATER_TAIL_SPIN_COOLDOWN = BUILDER
            .comment("Minimum seconds between two tail spins or trident strikes; a timer that runs out earlier waits.",
                    "0 disables this.")
            .defineInRange("boss.attacks.tailSpin.cooldownSeconds", 3.0, 0.0, 30.0);

    public static final ForgeConfigSpec.DoubleValue WATER_TAIL_SPIN_DAMAGE = BUILDER
            .comment("Damage per tail spin or trident strike in health points; 2 = one heart.",
                    "0 disables damage, keeping knockback.")
            .defineInRange("boss.attacks.tailSpin.damage", 3.66, 0.0, 20.0);

    public static final ForgeConfigSpec.DoubleValue WATER_TAIL_SPIN_HORIZONTAL_SPEED = BUILDER
            .comment("Horizontal launch velocity in blocks per tick away from the boss with 3 remaining tail segments.",
                    "Every segment more or less changes it by a third, up to 3.9. 0 disables horizontal launch.")
            .defineInRange("boss.attacks.tailSpin.horizontalSpeedBlocksPerTick", 2.0, 0.0, 3.9);

    public static final ForgeConfigSpec.DoubleValue WATER_TAIL_SPIN_UPWARD_SPEED = BUILDER
            .comment("Upward launch velocity in blocks per tick with 3 remaining tail segments; downward for players",
                    "below the boss. Every segment more or less changes it by a third, up to 3.9. 0 disables it.")
            .defineInRange("boss.attacks.tailSpin.upwardSpeedBlocksPerTick", 1.0, 0.0, 3.9);

    public static final ForgeConfigSpec.DoubleValue WATER_TRIDENT_STRIKE_HORIZONTAL_SPEED = BUILDER
            .comment("Horizontal launch velocity in blocks per tick away from the boss from trident strikes, which",
                    "replace tail spins once the tail is gone; boss.attacks.tailSpin sets everything else about them.",
                    "0 disables horizontal launch.")
            .defineInRange("boss.attacks.tridentStrike.horizontalSpeedBlocksPerTick", 1.33, 0.0, 3.9);

    public static final ForgeConfigSpec.DoubleValue WATER_TRIDENT_STRIKE_UPWARD_SPEED = BUILDER
            .comment("Upward launch velocity in blocks per tick from trident strikes; downward for players below the",
                    "boss. 0 disables it.")
            .defineInRange("boss.attacks.tridentStrike.upwardSpeedBlocksPerTick", 0.67, 0.0, 3.9);

    /** Water boss body. */
    public static final ForgeConfigSpec.DoubleValue WATER_SEVER_THRESHOLD = BUILDER
            .comment("Share of the boss's maximum health in percent that hits on its last attached tail segment must",
                    "remove to sever it. Segments come off one at a time from the tail's end; damage beyond the share",
                    "does not carry over to the next segment, and hits on other parts only cost health.",
                    "At least 1, so the tail always matters; at most 19, so five segments cost less than full health.",
                    "Applies at once; severed segments stay severed until the boss fully recovers.")
            .defineInRange("boss.body.severThresholdPercent", 6.0, 1.0, 19.0);

    public static final ForgeConfigSpec.DoubleValue WATER_SPEED_LOSS_PER_SEGMENT = BUILDER
            .comment("Percent of its full speed the boss loses with each severed tail segment, in every movement:",
                    "circling, sprinting, idling, returning home, sinking for the water orb and travelling as bubbles.",
                    "Only its way to the center for the maelstrom keeps the full speed.",
                    "0 keeps the speed; at most 19, so the boss keeps some speed without its tail. Applies at once.")
            .defineInRange("boss.body.speedLossPercentPerSegment", 10.0, 0.0, 19.0);

    /** Defensive evasion of projectiles. */
    public static final ForgeConfigSpec.BooleanValue WATER_DODGE_ENABLED = BUILDER
            .comment("Allows the boss to dodge incoming player projectiles; switches no other movement.",
                    "It takes no damage while it dodges.")
            .define("boss.defense.dodgeEnabled", true);

    public static final ForgeConfigSpec.DoubleValue WATER_DODGE_COOLDOWN = BUILDER
            .comment("Seconds from the end of a dodge until the next one may start, while the whole tail is attached.")
            .defineInRange("boss.defense.dodgeCooldownSeconds", 2.0, 1.0, 20.0);

    public static final ForgeConfigSpec.DoubleValue WATER_DODGE_COOLDOWN_PER_SEGMENT = BUILDER
            .comment("Seconds added to the dodge cooldown per severed tail segment. 0 keeps the cooldown.",
                    "Applies from the next dodge.")
            .defineInRange("boss.defense.dodgeCooldownPerSegmentSeconds", 0.6, 0.0, 5.0);

    /** Alternating volleys of projectiles and beams between two special attacks. */
    public static final ForgeConfigSpec.IntValue WATER_ATTACKS_MIN = BUILDER
            .comment("Minimum number of normal attacks before each special attack. Volleys of projectiles and water",
                    "beams alternate; chance decides which comes first at the start of a fight and after each special.",
                    "Applies after the next special.")
            .defineInRange("boss.attacks.defaultPhase.attacksMin", 4, 1, 20);

    public static final ForgeConfigSpec.IntValue WATER_ATTACKS_MAX = BUILDER
            .comment("Maximum number of normal attacks before each special attack. If set below the minimum, the",
                    "minimum is used. While no special attack is ready, further single attacks follow.")
            .defineInRange("boss.attacks.defaultPhase.attacksMax", 6, 1, 20);

    public static final ForgeConfigSpec.DoubleValue WATER_TARGET_SEARCH = BUILDER
            .comment("Seconds the boss waits and looks for a player it can see outside close range before it gives up",
                    "the attack. That counts as two attacks, so special attacks still reach players who hide or stay",
                    "close. 0 gives up at once. Applies at once.")
            .defineInRange("boss.attacks.defaultPhase.targetSearchSeconds", 10.0, 0.0, 60.0);

    /** Water projectile attack. */
    public static final ForgeConfigSpec.BooleanValue WATER_PROJECTILE_ENABLED = BUILDER
            .comment("Allows the boss to fire water projectiles.",
                    "When disabled, they are left out but still count toward the next special attack.")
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
            .comment("Seconds between two projectiles of a volley. The arm draws back for the last 0.4 seconds before",
                    "each throw as a warning; a shorter interval shortens it.")
            .defineInRange("boss.attacks.projectile.intervalSeconds", 1.25, 0.05, 10.0);

    public static final ForgeConfigSpec.IntValue WATER_PROJECTILE_SHOTS_MIN = BUILDER
            .comment("Minimum number of projectiles per volley, all at the same player. Applies from the next volley.")
            .defineInRange("boss.attacks.projectile.shotsMin", 4, 1, 30);

    public static final ForgeConfigSpec.IntValue WATER_PROJECTILE_SHOTS_MAX = BUILDER
            .comment("Maximum number of projectiles per volley. If set below the minimum, the minimum is used.")
            .defineInRange("boss.attacks.projectile.shotsMax", 6, 1, 30);

    public static final ForgeConfigSpec.DoubleValue WATER_PROJECTILE_RECOVERY = BUILDER
            .comment("Seconds of pause after the last projectile of a volley. 0 starts the next attack at once.")
            .defineInRange("boss.attacks.projectile.recoverySeconds", 1.0, 0.0, 5.0);

    public static final ForgeConfigSpec.DoubleValue WATER_PROJECTILE_LIFETIME = BUILDER
            .comment("Maximum flight duration in seconds; range is speedBlocksPerSecond multiplied by lifetimeSeconds.")
            .defineInRange("boss.attacks.projectile.lifetimeSeconds", 5.0, 0.05, 10.0);

    /** Continuous water beam attack. */
    public static final ForgeConfigSpec.BooleanValue WATER_BEAM_ENABLED = BUILDER
            .comment("Allows the boss to fire water beams.",
                    "When disabled, they are left out but still count toward the next special attack.")
            .define("boss.attacks.beam.enabled", true);

    public static final ForgeConfigSpec.DoubleValue WATER_BEAM_RECOVERY = BUILDER
            .comment("Seconds of pause after each water beam.")
            .defineInRange("boss.attacks.beam.recoverySeconds", 1.0, 0.1, 5.0);

    public static final ForgeConfigSpec.DoubleValue WATER_BEAM_PREPARATION = BUILDER
            .comment("Warning seconds before firing, while a ball of water grows at the trident's tip.")
            .defineInRange("boss.attacks.beam.preparationSeconds", 1.0, 0.1, 5.0);

    public static final ForgeConfigSpec.DoubleValue WATER_BEAM_DURATION_MIN = BUILDER
            .comment("Minimum firing duration in seconds, excluding preparation.")
            .defineInRange("boss.attacks.beam.durationMinSeconds", 4.0, 0.5, 15.0);

    public static final ForgeConfigSpec.DoubleValue WATER_BEAM_DURATION_MAX = BUILDER
            .comment("Maximum firing duration in seconds. If set below the minimum, the minimum is used.")
            .defineInRange("boss.attacks.beam.durationMaxSeconds", 6.0, 0.5, 15.0);

    public static final ForgeConfigSpec.DoubleValue WATER_BEAM_MOVEMENT_SPEED_PERCENT = BUILDER
            .comment("Percent of its swimming speed the boss keeps from the beam's warning to its end, without",
                    "sprinting. 0 makes it stand still. Applies at once.")
            .defineInRange("boss.attacks.beam.movementSpeedPercent", 50.0, 0.0, 100.0);

    public static final ForgeConfigSpec.DoubleValue WATER_BEAM_RANGE = BUILDER
            .comment("Maximum beam reach in blocks. Solid blocks and the arena boundary can shorten it.")
            .defineInRange("boss.attacks.beam.rangeBlocks", 50.0, 1.0, 128.0);

    public static final ForgeConfigSpec.DoubleValue WATER_BEAM_EXTENSION = BUILDER
            .comment("Seconds for the beam to extend from the trident's tip to its full range.")
            .defineInRange("boss.attacks.beam.extensionSeconds", 0.5, 0.05, 2.0);

    public static final ForgeConfigSpec.DoubleValue WATER_BEAM_TRACKING_RESPONSE = BUILDER
            .comment("Aim response time in seconds; larger values make player tracking slower.")
            .defineInRange("boss.attacks.beam.trackingResponseSeconds", 0.5, 0.05, 2.0);

    public static final ForgeConfigSpec.DoubleValue WATER_BEAM_DAMAGE_PER_SECOND = BUILDER
            .comment(
                    "Beam damage in health points on first contact, then at least one second after the last accepted beam hit.")
            .defineInRange("boss.attacks.beam.damagePerSecond", 3.0, 0.0, 20.0);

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

    public static final ForgeConfigSpec.DoubleValue WATER_MINES_HORIZONTAL_SPEED = BUILDER
            .comment("Horizontal launch velocity in blocks per tick away from an exploding mine, by its pressure wave.",
                    "0 disables horizontal launch from mines.")
            .defineInRange("boss.attacks.mines.horizontalSpeedBlocksPerTick", 2.0, 0.0, 3.9);

    public static final ForgeConfigSpec.DoubleValue WATER_MINES_UPWARD_SPEED = BUILDER
            .comment("Upward launch velocity in blocks per tick from a mine's pressure wave.",
                    "0 disables upward launch from mines.")
            .defineInRange("boss.attacks.mines.upwardSpeedBlocksPerTick", 1.0, 0.0, 3.9);

    /** Water orb attack. */
    public static final ForgeConfigSpec.BooleanValue WATER_ORB_ENABLED = BUILDER
            .comment("Enables the water orb special attack: the boss stands still and holds an orb above its trident,",
                    "from which beams wander through the arena without aiming at anyone. Terrain gives cover.",
                    "Switching it off ends a running orb.")
            .define("boss.attacks.waterOrb.enabled", true);

    public static final ForgeConfigSpec.DoubleValue WATER_ORB_COOLDOWN = BUILDER
            .comment("Cooldown in seconds after the orb's beams end. The orb is ready at the start of a fight.")
            .defineInRange("boss.attacks.waterOrb.cooldownSeconds", 30.0, 1.0, 300.0);

    public static final ForgeConfigSpec.DoubleValue WATER_ORB_PREPARATION = BUILDER
            .comment("Warning seconds during which the orb grows before its beams appear. Applies from the next orb.")
            .defineInRange("boss.attacks.waterOrb.preparationSeconds", 2.0, 0.1, 5.0);

    public static final ForgeConfigSpec.DoubleValue WATER_ORB_DURATION = BUILDER
            .comment("Seconds the orb's beams last. Applies from the next orb.")
            .defineInRange("boss.attacks.waterOrb.durationSeconds", 10.0, 0.5, 60.0);

    public static final ForgeConfigSpec.DoubleValue WATER_ORB_RECOVERY = BUILDER
            .comment("Seconds after the orb's beams end before the boss resumes its normal attacks.")
            .defineInRange("boss.attacks.waterOrb.recoverySeconds", 2.0, 0.1, 5.0);

    public static final ForgeConfigSpec.IntValue WATER_ORB_BEAM_COUNT = BUILDER
            .comment("Number of beams. Three quarters of them stay within 30 degrees above or below the horizontal,",
                    "the others wander in all directions; all of them keep apart from each other.",
                    "Applies from the next orb.")
            .defineInRange("boss.attacks.waterOrb.beamCount", 16, 1, 32);

    public static final ForgeConfigSpec.DoubleValue WATER_ORB_BEAM_DIAMETER = BUILDER
            .comment("Thickness of the beams in blocks. Above 2.5 the orb grows with it and needs more open water.",
                    "Applies from the next orb.")
            .defineInRange("boss.attacks.waterOrb.beamDiameterBlocks", 1.25, 0.5, 6.0);

    public static final ForgeConfigSpec.DoubleValue WATER_ORB_BEAM_SPEED = BUILDER
            .comment("How fast each beam turns, in degrees per second. 0 keeps the beams still.",
                    "Applies from the next orb.")
            .defineInRange("boss.attacks.waterOrb.beamSpeedDegreesPerSecond", 35.0, 0.0, 90.0);

    public static final ForgeConfigSpec.DoubleValue WATER_ORB_RANGE = BUILDER
            .comment("Maximum reach of the beams in blocks. Solid blocks and the arena boundary can shorten it.",
                    "Applies from the next orb.")
            .defineInRange("boss.attacks.waterOrb.rangeBlocks", 50.0, 1.0, 128.0);

    public static final ForgeConfigSpec.DoubleValue WATER_ORB_DAMAGE_PER_SECOND = BUILDER
            .comment("Damage in health points on first contact with a beam, then at least one second after the last",
                    "accepted hit, however many beams touch the player. 0 disables damage. Applies at once.")
            .defineInRange("boss.attacks.waterOrb.damagePerSecond", 4.0, 0.0, 20.0);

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
            .comment("Navigation speed multiplier while moving to the arena center for Maelstrom.",
                    "Severed tail segments do not slow this way.")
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

    /** Highest configurable ascent in blocks, which also bounds a saved one. */
    public static final double MAX_MAELSTROM_ASCENT = 24;
    public static final ForgeConfigSpec.DoubleValue WATER_MAELSTROM_ASCENT_HEIGHT = BUILDER
            .comment("Rise above the preparation position in blocks; water surface and solid ceilings limit ascent.",
                    "The boss dives back down to the ground from there, so this also sets the length of its dive.")
            .defineInRange("boss.attacks.maelstrom.ascentHeightBlocks", 12.0, 0.0, MAX_MAELSTROM_ASCENT);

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

    public static final ForgeConfigSpec.IntValue RANDOM_MIN_AREA = BUILDER
            .comment("Smallest area in blocks squared, inclusive, that new water arenas draw for their fight zone.",
                    "The area is drawn from the arena seed, so the arena code reproduces it; an arena code with an",
                    "area takes precedence. Equal minimum and maximum always give that area. Must not exceed",
                    "arena.randomMaxArea; otherwise the range between both values is used and a warning is logged.",
                    "Changes apply to portals activated afterwards. Existing arenas keep their area.")
            .defineInRange("arena.randomMinArea", 8000, ArenaSizeLimits.MIN_AREA, ArenaSizeLimits.MAX_AREA);

    public static final ForgeConfigSpec.IntValue RANDOM_MAX_AREA = BUILDER
            .comment("Largest area in blocks squared, inclusive, that new water arenas draw; see arena.randomMinArea.",
                    "Changes apply to portals activated afterwards.")
            .defineInRange("arena.randomMaxArea", 14000, ArenaSizeLimits.MIN_AREA, ArenaSizeLimits.MAX_AREA);

    public static final ForgeConfigSpec.IntValue RANDOM_MIN_WATER_DEPTH = BUILDER
            .comment("Smallest depth in blocks, inclusive, that new water arenas draw: the distance from the surface",
                    "down to the deepest point of the floor where the fight takes place. Not the same as",
                    "arena.depthBlocks, which belongs to the water boss's own arena. The depth is drawn from the arena",
                    "seed, so the same seed reproduces it; an arena code with a depth takes precedence. Equal minimum",
                    "and maximum always give that depth. Must not exceed arena.randomMaxWaterDepthBlocks; otherwise",
                    "the range between both values is used and a warning is logged.",
                    "Changes apply to portals activated afterwards. Existing arenas keep their depth.")
            .defineInRange("arena.randomMinWaterDepthBlocks", 20, WaterDepthSettings.MIN_DEPTH,
                    WaterDepthSettings.MAX_DEPTH);

    public static final ForgeConfigSpec.IntValue RANDOM_MAX_WATER_DEPTH = BUILDER
            .comment("Largest depth in blocks, inclusive, that new water arenas draw; see arena.randomMinWaterDepthBlocks.",
                    "Changes apply to portals activated afterwards.")
            .defineInRange("arena.randomMaxWaterDepthBlocks", 32, WaterDepthSettings.MIN_DEPTH,
                    WaterDepthSettings.MAX_DEPTH);

    public static final ForgeConfigSpec.IntValue AIR_VENT_DENSITY = BUILDER
            .comment("How many air vents new water arenas get, in percent of the highest sensible density",
                    "(one vent per " + WaterArenaAir.AREA_PER_VENT_AT_FULL_DENSITY + " blocks squared of floor). 0 places no vents;",
                    "where the floor offers no room, fewer vents are placed. The void layout, whose water holds no other",
                    "air, uses at least " + WaterArenaLimits.MIN_VOID_VENT_PERCENT + " and gets at least one vent per plateau.",
                    "A player in the water column above a vent regains air and rises gently. New arenas capture this",
                    "value; existing arenas keep their vents.")
            .defineInRange("arena.environment.airVents.densityPercent", 50, 0, 100);

    public static final ForgeConfigSpec.DoubleValue AIR_SUPPLY_SECONDS = BUILDER
            .comment("Seconds a full air bar lasts under water in a water arena without breathing bonuses; vanilla",
                    "lasts 15 seconds. Respiration and drowning damage keep working as usual. Not the same as",
                    "arena.environment.air.durationSeconds, which belongs to the water boss's own arena.",
                    "Changes apply at once.")
            .defineInRange("arena.environment.airSupplySeconds", 40.0, 15.0, 120.0);

    public static final ForgeConfigSpec.BooleanValue REEF_LAYOUT_ENABLED = BUILDER
            .comment("Whether new water arenas may use the reef layout: a reef lagoon in a closed rock shell whose",
                    "vaulted roof curves in from the walls and a few pillars, open only in a few holes.",
                    "Random arenas draw their layout among the enabled layouts; a configured core with a disabled layout",
                    "is refused. If no layout is enabled, random arenas use the reef layout. Changes apply to portals",
                    "activated afterwards. Existing arenas keep their layout.")
            .define("arena.layouts.reefEnabled", true);

    public static final ForgeConfigSpec.BooleanValue HALL_LAYOUT_ENABLED = BUILDER
            .comment("Whether new water arenas may use the sunken hall layout: a flooded, ruined hall of pillars under",
                    "a ceiling on the water with a few broken pockets of air and a sunken fountain ring in the middle,",
                    "left through an opening in the wall at the portal's end. Drawn like the other layouts. Changes",
                    "apply to portals activated afterwards. Existing arenas keep their layout.")
            .define("arena.layouts.hallEnabled", true);

    public static final ForgeConfigSpec.BooleanValue GROTTO_LAYOUT_ENABLED = BUILDER
            .comment("Whether new water arenas may use the grotto layout: a flooded, closed cave of chambers under a",
                    "rock ceiling hanging into the water, with pillars, dripstone and a few domes of air, lit only by",
                    "glow lichen, sea pickles and glow berries. Drawn like the other",
                    "layouts. Changes apply to portals activated afterwards. Existing arenas keep their layout.")
            .define("arena.layouts.grottoEnabled", true);

    public static final ForgeConfigSpec.BooleanValue VOID_LAYOUT_ENABLED = BUILDER
            .comment("Whether new water arenas may use the void layout: a round arena flooded from floor to ceiling,",
                    "with small floating plateaus over its lower half, inside a ring of water that darkens into black",
                    "and drowns, enclosed by barriers. A special layout, drawn like the rainbow layout. Changes apply",
                    "to portals activated afterwards. Existing arenas keep their layout.")
            .define("arena.layouts.voidEnabled", true);

    public static final ForgeConfigSpec.BooleanValue RAINBOW_LAYOUT_ENABLED = BUILDER
            .comment("Whether new water arenas may use the rainbow layout: the grotto in coloured wool, without",
                    "seagrass or kelp, in bluer water under a rainbow sky. Drawn like the other",
                    "layouts. Changes apply to portals activated afterwards. Existing arenas keep their layout.")
            .define("arena.layouts.rainbowEnabled", true);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private WaterSheeperConfig() {
    }

    /** Returns the layouts that new water arenas may use; empty if all are disabled. */
    public static List<WaterArenaVariant> enabledLayouts() {
        // In the order players see them listed: the special layouts last, the void before the rainbow.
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
        if (VOID_LAYOUT_ENABLED.get()) {
            layouts.add(WaterArenaVariant.VOID);
        }
        if (RAINBOW_LAYOUT_ENABLED.get()) {
            layouts.add(WaterArenaVariant.RAINBOW);
        }
        return layouts;
    }

    /** Returns the current area settings for new water arenas. */
    public static ArenaAreaSettings areaSettings() {
        return new ArenaAreaSettings(RANDOM_MIN_AREA.get(), RANDOM_MAX_AREA.get());
    }

    /** Returns the current depth settings for new water arenas. */
    public static WaterDepthSettings depthSettings() {
        return new WaterDepthSettings(RANDOM_MIN_WATER_DEPTH.get(), RANDOM_MAX_WATER_DEPTH.get());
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
