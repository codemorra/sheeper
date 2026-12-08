package de.codemorra.sheeper.world.arena;

/**
 * The terrain settings that a lava arena captures when its layout is selected: the crater lake's share of the
 * interior and the further lava forms. They are stored with the reservation, so later config changes never alter an
 * existing arena.
 *
 * @param craterLakePercent share of the interior covered by the central crater lake, in percent
 * @param lavaPercent share of the interior outside the crater lake covered by further lava forms, in percent; 0
 *        disables them
 * @param lakes whether side lakes may appear
 * @param rivers whether lava rivers near the edge may appear
 * @param puddles whether small lava puddles may appear all over the floor
 */
public record LavaTerrain(int craterLakePercent, int lavaPercent, boolean lakes, boolean rivers, boolean puddles) {
    /** Default for tests and saved arenas without further lava: only the crater lake. */
    public static LavaTerrain craterOnly(int craterLakePercent) {
        return new LavaTerrain(craterLakePercent, 0, false, false, false);
    }

    /**
     * @throws IllegalArgumentException if a share lies outside {@link LavaArenaLimits}
     */
    public LavaTerrain {
        if (!LavaArenaLimits.allowsCraterLakePercent(craterLakePercent)) {
            throw new IllegalArgumentException("Invalid crater lake share: " + craterLakePercent);
        }
        if (!LavaArenaLimits.allowsLavaPercent(lavaPercent)) {
            throw new IllegalArgumentException("Invalid further lava share: " + lavaPercent);
        }
    }

    /** Returns whether any further lava form appears: a positive share and at least one enabled form. */
    public boolean hasFurtherLava() {
        return lavaPercent > 0 && (lakes || rivers || puddles);
    }
}
