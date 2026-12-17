package de.codemorra.sheeper.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Local tint, particle, fog, and sound preferences. */
public final class SheeperClientConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    /** Mutton tint for player skins and the local viewport (tint). */
    public static final ForgeConfigSpec.BooleanValue SKIN_TINT_ENABLED = BUILDER
            .comment("Show the red player-skin effect, including on other players.")
            .define("tint.skinEnabled", true);

    public static final ForgeConfigSpec.BooleanValue SCREEN_TINT_ENABLED = BUILDER
            .comment("Show the red viewport effect for your own player.")
            .define("tint.screenEnabled", true);

    public static final ForgeConfigSpec.DoubleValue RAW_TINT_STRENGTH = BUILDER
            .comment("Raw mutton tint multiplier for skin and viewport. 0 hides the tint.")
            .defineInRange("tint.rawStrengthMultiplier", 1.0, 0.0, 2.0);

    public static final ForgeConfigSpec.DoubleValue COOKED_TINT_STRENGTH = BUILDER
            .comment("Cooked mutton tint multiplier for skin and viewport. 0 hides the tint.",
                    "0.25 applies a quarter of the unscaled tint intensity.")
            .defineInRange("tint.cookedStrengthMultiplier", 0.25, 0.0, 2.0);

    /** Pulse timing in seconds, measured at 90% response or amplitude decay. */
    public static final ForgeConfigSpec.DoubleValue PULSE_ATTACK_SECONDS = BUILDER
            .comment("Seconds to close 90% of the gap to a rising tint target. 0 responds immediately.")
            .defineInRange("tint.pulseAttackSeconds", pulseSeconds(1.0D - 0.85D), 0.0, 120.0);

    public static final ForgeConfigSpec.DoubleValue PULSE_RELEASE_SECONDS = BUILDER
            .comment("Seconds to close 90% of the gap to a falling tint target. 0 responds immediately.")
            .defineInRange("tint.pulseReleaseSeconds", pulseSeconds(1.0D - 0.12D), 0.0, 120.0);

    public static final ForgeConfigSpec.DoubleValue PULSE_DECAY_SECONDS = BUILDER
            .comment("Seconds for a pulse to lose 90% of its amplitude. 0 removes the pulse immediately.")
            .defineInRange("tint.pulseDecaySeconds", pulseSeconds(0.94D), 0.0, 120.0);

    public static final ForgeConfigSpec.DoubleValue FADE_SECONDS = BUILDER
            .comment("Final tint fade in seconds. 0 ends the tint immediately.",
                    "The duration is captured at the start of each fade.")
            .defineInRange("tint.finalFadeSeconds", 2.0, 0.0, 10.0);

    /** Mutton vapor (particles). */
    public static final ForgeConfigSpec.BooleanValue PARTICLES_ENABLED = BUILDER
            .comment("Show mutton vapor from internal explosions and the cooked mutton effect.",
                    "Minecraft's Minimal particle setting also hides it.")
            .define("particles.enabled", true);

    public static final ForgeConfigSpec.DoubleValue RAW_PARTICLE_SIZE = BUILDER
            .comment("Raw vapor size multiplier. 0 hides raw vapor.")
            .defineInRange("particles.rawSizeMultiplier", 1.0, 0.0, 5.0);

    public static final ForgeConfigSpec.DoubleValue COOKED_PARTICLE_SIZE = BUILDER
            .comment("Cooked vapor size multiplier for the green stream and orange-red sequences.",
                    "0 hides both kinds of cooked vapor.")
            .defineInRange("particles.cookedSizeMultiplier", 1.3, 0.0, 5.0);

    public static final ForgeConfigSpec.IntValue RAW_PUFF_COUNT = BUILDER
            .comment("Puffs per outlet for each new raw internal-explosion sequence. 0 hides these sequences.")
            .defineInRange("particles.rawPuffsPerOutlet", 3, 0, 20);

    public static final ForgeConfigSpec.IntValue COOKED_PUFF_COUNT = BUILDER
            .comment("Orange-red rear puffs per new cooked internal-explosion sequence. 0 hides these sequences.",
                    "The continuous green stream has its own interval.")
            .defineInRange("particles.cookedPuffsPerExplosion", 3, 0, 20);

    public static final ForgeConfigSpec.DoubleValue PUFF_INTERVAL_SECONDS = BUILDER
            .comment("Seconds between puffs, captured at the start of each internal-explosion sequence.")
            .defineInRange("particles.sequenceIntervalSeconds", 0.1, 0.05, 1.0);

    public static final ForgeConfigSpec.DoubleValue COOKED_STREAM_INTERVAL_SECONDS = BUILDER
            .comment("Seconds between green rear puffs during the cooked effect.")
            .defineInRange("particles.cookedStreamIntervalSeconds", 0.2, 0.05, 5.0);

    /** Shared warning and mutton sound levels (sound). */
    public static final ForgeConfigSpec.DoubleValue WARNING_VOLUME = BUILDER
            .comment("Local volume multiplier for Sheeper fuse bleats, cooking warnings, and wool priming.",
                    "1 preserves normal volume; 0 mutes only these warnings.")
            .defineInRange("sound.warningVolumeMultiplier", 1.0, 0.0, 4.0);

    public static final ForgeConfigSpec.DoubleValue RAW_INTERNAL_EXPLOSION_VOLUME = BUILDER
            .comment("Local volume multiplier for raw internal explosions (normally quiet). 0 mutes them.")
            .defineInRange("sound.rawInternalExplosionVolumeMultiplier", 1.0, 0.0, 4.0);

    public static final ForgeConfigSpec.DoubleValue COOKED_INTERNAL_EXPLOSION_VOLUME = BUILDER
            .comment("Local volume multiplier for cooked internal explosions (normally quieter). 0 mutes them.")
            .defineInRange("sound.cookedInternalExplosionVolumeMultiplier", 1.0, 0.0, 4.0);

    /** Local water arena presentation. */
    public static final ForgeConfigSpec.DoubleValue WATER_FOG_DISTANCE = BUILDER
            .comment("Base distance in blocks over which arena water fog becomes dense. Higher values improve visibility.")
            .defineInRange("arenas.water.fog.distanceBlocks", 32.0, 16.0, 96.0);

    public static final ForgeConfigSpec.DoubleValue WATER_FOG_INTENSITY = BUILDER
            .comment("Density multiplier for water arena fog. Higher values make it denser. 0 hides it.")
            .defineInRange("arenas.water.fog.densityMultiplier", 1.0, 0.0, 3.0);

    public static final ForgeConfigSpec.DoubleValue WATER_HAZE_INTENSITY = BUILDER
            .comment("Density multiplier for the haze in the air of the water arenas' layouts. Higher values make it",
                    "denser. 0 hides it; the fog under water stays.")
            .defineInRange("arenas.water.fog.hazeDensityMultiplier", 1.0, 0.0, 3.0);

    public static final ForgeConfigSpec.DoubleValue WATER_TINT_STRENGTH = BUILDER
            .comment("Strength multiplier for the light and haze colour of the water arenas' layouts. 0 keeps neutral",
                    "colours; the colour of the water and of its fog comes from the layout's biome.")
            .defineInRange("arenas.water.tint.strengthMultiplier", 1.0, 0.0, 2.0);

    /** When the reef's shafts of daylight show (D182). */
    public enum LightShafts {
        /** Only without a shader pack, which draws light shafts of its own; OptiFine's internal shader is none. */
        AUTO,
        ON,
        OFF
    }

    public static final ForgeConfigSpec.EnumValue<LightShafts> WATER_LIGHT_SHAFTS = BUILDER
            .comment("When the reef shows its shafts of daylight through the roof's holes: AUTO only without an active",
                    "shader pack (OptiFine or Oculus), which usually draws light shafts of its own, also with OptiFine's",
                    "internal shader; ON always; OFF never. Takes effect immediately.")
            .defineEnum("arenas.water.lightShafts.mode", LightShafts.AUTO);

    /** Local lava arena presentation; ash and ambient sounds follow the vanilla particle and sound settings. */
    public static final ForgeConfigSpec.DoubleValue LAVA_FOG_INTENSITY = BUILDER
            .comment("Density multiplier for the haze in lava arenas. Higher values make it denser. 0 hides it.")
            .defineInRange("arenas.lava.fog.densityMultiplier", 1.0, 0.0, 3.0);

    public static final ForgeConfigSpec.DoubleValue LAVA_TINT_STRENGTH = BUILDER
            .comment("Strength multiplier for the reddish light and fog colour in lava arenas. 0 keeps neutral colours.")
            .defineInRange("arenas.lava.tint.strengthMultiplier", 1.0, 0.0, 2.0);

    /** Presentation of the lightning arena itself. */
    public static final ForgeConfigSpec.DoubleValue LIGHTNING_FOG_INTENSITY = BUILDER
            .comment("Density multiplier for the boss storm's fog. 0 hides the fog. Daylight shading is independent.")
            .defineInRange("arenas.lightning.fog.densityMultiplier", 1.0, 0.0, 3.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_HAZE_INTENSITY = BUILDER
            .comment("Density multiplier for the haze of the layouts and their weather in lightning arenas, including",
                    "the forest's mist. Higher values make it denser. 0 hides it; the fog at the arena's edge stays.")
            .defineInRange("arenas.lightning.fog.hazeDensityMultiplier", 1.0, 0.0, 3.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_TINT_STRENGTH = BUILDER
            .comment("Strength multiplier for the light and fog colour of the layouts and their weather in lightning",
                    "arenas. 0 keeps neutral colours.")
            .defineInRange("arenas.lightning.tint.strengthMultiplier", 1.0, 0.0, 2.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_WIND_LINE_DENSITY = BUILDER
            .comment("Multiplier for the number of background wind lines in lightning arenas. 0 hides them.")
            .defineInRange("arenas.lightning.particles.windLineDensityMultiplier", 2.0, 0.0, 3.0);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_STORM_RUMBLE_VOLUME = BUILDER
            .comment("Local volume multiplier for ambient thunder inside lightning arenas. 0 mutes it.")
            .defineInRange("arenas.lightning.sound.rumbleVolumeMultiplier", 0.6, 0.0, 4.0);

    /** Presentation shared by the rainbow layouts of all elements. */
    public static final ForgeConfigSpec.BooleanValue RAINBOW_ANIMATED = BUILDER
            .comment("Animates the colours of the rainbow layouts of all elements: the rainbow sky, the haze's and the",
                    "water fog's changing colours. false shows them in fixed colours. Takes effect immediately.")
            .define("arenas.rainbow.colors.animated", true);

    public static final ForgeConfigSpec.BooleanValue RAINBOW_MUSIC = BUILDER
            .comment("Plays the note block melody of the rainbow layouts of all elements, in the ambient sound",
                    "category, and pauses the game's music meanwhile. false plays the game's music there as in other",
                    "arenas.",
                    "Takes effect immediately.")
            .define("arenas.rainbow.sound.musicEnabled", true);

    /** Lightning attack cues. */
    public static final ForgeConfigSpec.DoubleValue LIGHTNING_RING_ARC_SPACING = BUILDER
            .comment("Target spacing in blocks between visible lightning arcs on a ring wave. Lower values show more arcs.")
            .defineInRange("lightning.particles.ringArcSpacingBlocks", 1.55, 0.75, 3.1);

    public static final ForgeConfigSpec.DoubleValue LIGHTNING_ATTACK_IMPACT_VOLUME = BUILDER
            .comment("Local volume multiplier for electrical impacts and special attack cues. 0 mutes these sounds.")
            .defineInRange("lightning.sound.impactVolumeMultiplier", 0.8, 0.0, 4.0);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    /** Converts an exponential per-update retention factor to its 90% duration. */
    private static double pulseSeconds(double retainedFraction) {
        return Math.log(0.1D) / (20.0D * Math.log(retainedFraction));
    }

    /** Per-update retention for a pulse configured by its 90% decay duration. */
    public static double pulseRetention(double seconds) {
        return seconds <= 0.0D ? 0.0D : Math.exp(Math.log(0.1D) / (20.0D * seconds));
    }

    private SheeperClientConfig() {
    }
}
