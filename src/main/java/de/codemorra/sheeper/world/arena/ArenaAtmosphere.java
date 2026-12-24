package de.codemorra.sheeper.world.arena;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;

/**
 * Local presentation settings for an arena, independent of world weather.
 *
 * @param fogTint factor per channel on the fog colour's brightness; white keeps it grey
 * @param lightTint factor per channel on the light map; white keeps it neutral
 * @param fogDensity haze strength; 0 keeps the vanilla fog distance, 1 is the full haze
 * @param fogLight factor on the tinted fog colour; 1 keeps it, 0 turns it black; above 1 brightens
 *     it, each channel capped at 1
 * @param ambientLight share by which the light map is lifted towards full brightness everywhere, 0 to 1
 */
public record ArenaAtmosphere(Vec3 fogTint, Vec3 lightTint, double fogDensity, double fogLight, double ambientLight) {
    private static final Vec3 WHITE = new Vec3(1, 1, 1);
    /** The arena dimension's usual ambient light, which keeps its open arenas evenly lit. */
    private static final double AMBIENT_LIGHT = 0.28;
    public static final ArenaAtmosphere NEUTRAL = new ArenaAtmosphere(WHITE, WHITE, 0, 1, AMBIENT_LIGHT);
    // Reddish like a late afternoon, but light enough that steps and lava edges stay readable.
    public static final ArenaAtmosphere LAVA = new ArenaAtmosphere(new Vec3(1.0, 0.62, 0.45),
            new Vec3(1.0, 0.88, 0.76), 1, 1, AMBIENT_LIGHT);
    public static final ArenaAtmosphere LAVA_CAVE = new ArenaAtmosphere(new Vec3(1.0, 0.62, 0.45),
            new Vec3(1.0, 0.93, 0.86), 0.4, 1, AMBIENT_LIGHT);
    /**
     * The haze and the sky behind it are the void's pitch black; the light is cooler and a little dimmer than the lava
     * arena's, so the plateau hangs in the darkness (test values).
     */
    public static final ArenaAtmosphere LAVA_VOID = new ArenaAtmosphere(LAVA.fogTint, new Vec3(0.96, 0.9, 0.86), 1, 0,
            0.24);
    /**
     * Under the cave layout's rock ceiling: less ambient light and a darker haze, so the lava, the lavafalls and the
     * magma veins light the cave; a warmer, more orange light, as if it came from the lava, and a deeper red haze
     * (test values).
     */
    public static final ArenaAtmosphere LAVA_ROOFED = new ArenaAtmosphere(new Vec3(1.0, 0.5, 0.33),
            new Vec3(1.0, 0.84, 0.66), 1, 0.5, 0.2);

    /**
     * Forest: a clear, slightly bluish haze in the slightly warm light of the early afternoon, a little brighter than
     * the dimension's usual light, as on a bright day under a thin cloud cover (test values).
     */
    public static final ArenaAtmosphere LIGHTNING_FOREST = new ArenaAtmosphere(new Vec3(0.86, 0.92, 1.0),
            new Vec3(1.0, 0.98, 0.94), 0.3, 1.05, 0.33);
    /**
     * Island: a clear, light blue sky and thin haze in the full, fresh light of a sunny morning, less golden than the
     * desert's afternoon; without skylight in the dimension the ambient light alone makes it as bright as the
     * overworld at noon (test values).
     */
    public static final ArenaAtmosphere LIGHTNING_ISLAND = new ArenaAtmosphere(new Vec3(0.82, 0.92, 1.0),
            new Vec3(1.0, 0.96, 0.88), 0.2, 1.15, 0.85);
    /** Desert: a warm, sandy haze in the full, golden light of the afternoon, as bright as the island (test values). */
    public static final ArenaAtmosphere LIGHTNING_DESERT = new ArenaAtmosphere(new Vec3(1.0, 0.88, 0.7),
            new Vec3(1.0, 0.93, 0.78), 0.45, 0.9, LIGHTNING_ISLAND.ambientLight);
    /** Void: the lava void's pitch black haze, which hides the world's end, in a cool, slightly dimmer light. */
    public static final ArenaAtmosphere LIGHTNING_VOID = new ArenaAtmosphere(WHITE, new Vec3(0.9, 0.93, 0.98), 1, 0,
            0.24);

    /**
     * Reef: a clear blue-green haze over the water, a mist in the air under the roof and around its holes, in the
     * slightly warm light of the late afternoon (test values).
     */
    public static final ArenaAtmosphere WATER_REEF = new ArenaAtmosphere(new Vec3(0.72, 0.96, 1.0),
            new Vec3(0.96, 0.98, 0.93), 1.2, 1, AMBIENT_LIGHT);
    /** Sunken hall: a dimmer, greenish haze and light, a little less ambient light (test values). */
    public static final ArenaAtmosphere WATER_HALL = new ArenaAtmosphere(new Vec3(0.66, 0.9, 0.76),
            new Vec3(0.88, 0.97, 0.9), 1.2, 0.7, 0.24);
    /**
     * Grotto: dark, with a deep blue haze and little ambient light, so its glowing blocks stand out; the fog under
     * water darkens with the haze (test values).
     */
    public static final ArenaAtmosphere WATER_GROTTO = new ArenaAtmosphere(new Vec3(0.5, 0.72, 0.9),
            new Vec3(0.84, 0.92, 1.0), 1.4, 0.4, 0.18);

    /**
     * Water void: a thin, dark blue-black haze in cool, dim light, so the plateaus' lights stand out in the dark water
     * (test values).
     */
    public static final ArenaAtmosphere WATER_VOID = new ArenaAtmosphere(new Vec3(0.4, 0.55, 0.8),
            new Vec3(0.84, 0.9, 1.0), 0.3, 0.25, 0.2);

    /**
     * Rainbow layouts of every element: a thin haze in neutral light, much brighter than the other arenas, so their
     * colourful world looks cheerful even in its shade; the client gives the haze its rainbow colour, so the fog tint
     * here stays white (test values).
     */
    public static final ArenaAtmosphere RAINBOW = new ArenaAtmosphere(WHITE, WHITE, 0.3, 1.2, 0.6);

    /** Returns the atmosphere of a lightning arena's layout, before its weather. */
    public static ArenaAtmosphere lightning(LightningArenaVariant layout) {
        return switch (layout) {
            case FOREST -> LIGHTNING_FOREST;
            case RAINBOW -> RAINBOW;
            case ISLAND -> LIGHTNING_ISLAND;
            case DESERT -> LIGHTNING_DESERT;
            case VOID -> LIGHTNING_VOID;
        };
    }

    /**
     * Returns the atmosphere that belongs to a biome.
     *
     * @param biome the biome at the camera
     * @return the arena's atmosphere, or {@link #NEUTRAL} outside every arena
     */
    public static ArenaAtmosphere of(Holder<Biome> biome) {
        if (biome.is(ArenaBiomes.LAVA)) {
            return LAVA;
        }
        if (biome.is(ArenaBiomes.LAVA_ROOFED)) {
            return LAVA_ROOFED;
        }
        if (biome.is(ArenaBiomes.LAVA_VOID)) {
            return LAVA_VOID;
        }
        if (biome.is(ArenaBiomes.WATER)) {
            return WATER_REEF;
        }
        if (biome.is(ArenaBiomes.WATER_HALL)) {
            return WATER_HALL;
        }
        if (biome.is(ArenaBiomes.WATER_GROTTO)) {
            return WATER_GROTTO;
        }
        if (biome.is(ArenaBiomes.WATER_VOID)) {
            return WATER_VOID;
        }
        if (ArenaBiomes.isRainbow(biome)) {
            return RAINBOW;
        }
        return biome.is(ArenaBiomes.LAVA_CAVE) ? LAVA_CAVE : NEUTRAL;
    }

    /** Returns this atmosphere with another ambient light. */
    public ArenaAtmosphere withAmbientLight(double light) {
        return new ArenaAtmosphere(fogTint, lightTint, fogDensity, fogLight, light);
    }

    /** Returns the atmosphere a fraction of the way towards another one. */
    public ArenaAtmosphere lerp(ArenaAtmosphere target, double delta) {
        return new ArenaAtmosphere(fogTint.lerp(target.fogTint, delta), lightTint.lerp(target.lightTint, delta),
                fogDensity + (target.fogDensity - fogDensity) * delta, fogLight + (target.fogLight - fogLight) * delta,
                ambientLight + (target.ambientLight - ambientLight) * delta);
    }
}
