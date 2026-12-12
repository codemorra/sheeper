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
 * @param fogLight factor on the tinted fog colour; 1 keeps it, 0 turns it black
 */
public record ArenaAtmosphere(Vec3 fogTint, Vec3 lightTint, double fogDensity, double fogLight) {
    private static final Vec3 WHITE = new Vec3(1, 1, 1);
    public static final ArenaAtmosphere NEUTRAL = new ArenaAtmosphere(WHITE, WHITE, 0, 1);
    // Reddish like a late afternoon, but light enough that steps and lava edges stay readable.
    public static final ArenaAtmosphere LAVA = new ArenaAtmosphere(new Vec3(1.0, 0.62, 0.45),
            new Vec3(1.0, 0.88, 0.76), 1, 1);
    public static final ArenaAtmosphere LAVA_CAVE = new ArenaAtmosphere(new Vec3(1.0, 0.62, 0.45),
            new Vec3(1.0, 0.93, 0.86), 0.4, 1);
    /** Lit like the lava arena, but the haze and the sky behind it are the void's pitch black. */
    public static final ArenaAtmosphere LAVA_VOID = new ArenaAtmosphere(LAVA.fogTint, LAVA.lightTint, 1, 0);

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
        return biome.is(ArenaBiomes.LAVA_CAVE) ? LAVA_CAVE : NEUTRAL;
    }

    /** Returns the atmosphere a fraction of the way towards another one. */
    public ArenaAtmosphere lerp(ArenaAtmosphere target, double delta) {
        return new ArenaAtmosphere(fogTint.lerp(target.fogTint, delta), lightTint.lerp(target.lightTint, delta),
                fogDensity + (target.fogDensity - fogDensity) * delta, fogLight + (target.fogLight - fogLight) * delta);
    }
}
