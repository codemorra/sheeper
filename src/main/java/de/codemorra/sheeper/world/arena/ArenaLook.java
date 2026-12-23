package de.codemorra.sheeper.world.arena;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/**
 * How bosses and their effects look in an arena's layout. It changes nothing but the look and comes from the biome, so
 * server and client agree on it without further data.
 */
public enum ArenaLook {
    /** The boss's own colours, also outside every arena. */
    NORMAL,
    /** Everything purple. */
    VOID,
    /** All colours of the rainbow. */
    RAINBOW;

    /**
     * @param level the level, on either side
     * @param pos a position in the arena
     * @return the look of the layout there
     */
    public static ArenaLook at(Level level, BlockPos pos) {
        Holder<Biome> biome = level.getBiome(pos);
        return ArenaBiomes.isRainbow(biome) ? RAINBOW : ArenaBiomes.isVoid(biome) ? VOID : NORMAL;
    }
}
