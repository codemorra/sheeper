package de.codemorra.sheeper.world.arena;

/**
 * The terrain settings that a lava arena captures when its layout is selected: the crater lake's share of the
 * interior, the further lava forms and the geyser density. They are stored with the reservation, so later config changes never alter an
 * existing arena.
 *
 * @param craterLakePercent share of the interior covered by the central crater lake, in percent
 * @param lavaPercent share of the interior outside the crater lake covered by further lava forms, in percent; 0
 *        disables them
 * @param lakes whether side lakes may appear
 * @param rivers whether lava rivers near the edge may appear
 * @param puddles whether small lava puddles may appear all over the floor
 * @param areaPerGeyser interior area in blocks squared per geyser; 0 for no geysers
 */
public record LavaTerrain(int craterLakePercent, int lavaPercent, boolean lakes, boolean rivers, boolean puddles,
        int areaPerGeyser) {
    /** Default for tests and saved arenas without further lava: only the crater lake, and no geysers. */
    public static LavaTerrain craterOnly(int craterLakePercent) {
        return new LavaTerrain(craterLakePercent, 0, false, false, false, 0);
    }

    /**
     * @throws IllegalArgumentException if a share or the geyser density lies outside {@link LavaArenaLimits}
     */
    public LavaTerrain {
        if (!LavaArenaLimits.allowsCraterLakePercent(craterLakePercent)) {
            throw new IllegalArgumentException("Invalid crater lake share: " + craterLakePercent);
        }
        if (!LavaArenaLimits.allowsLavaPercent(lavaPercent)) {
            throw new IllegalArgumentException("Invalid further lava share: " + lavaPercent);
        }
        if (!LavaArenaLimits.allowsAreaPerGeyser(areaPerGeyser)) {
            throw new IllegalArgumentException("Invalid area per geyser: " + areaPerGeyser);
        }
    }

    /** Returns whether any further lava form appears: a positive share and at least one enabled form. */
    public boolean hasFurtherLava() {
        return lavaPercent > 0 && (lakes || rivers || puddles);
    }
}
