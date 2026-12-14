package de.codemorra.sheeper.world.arena;

/**
 * The parts of the shared basin that an element's arena uses.
 *
 * @param craterLake whether the central crater lake holds fluid in its sunken hollow with a broken rim; without it the
 *        crater's columns stay level floor, which the element may use as a clearing
 * @param rockFormations whether rock formations such as spires, basalt groups and floes stand in the basin
 * @param raisedCave whether the portal cave lies raised in the mountain wall with a terrace, a railed stairway and
 *        hanging lanterns; without it the cave opens at floor level in a rock hill a little out in the valley, onto
 *        the valley floor as it lies, with a torch on each side of its mouth
 * @param valleyWater whether the floor lies on the three levels of {@link ValleyTerraces} and {@link ValleyWater} lays
 *        rivers and a lake flush with them, covering the terrain's further share, instead of the gentle relief and the
 *        lava forms; needs a floor-level cave
 * @param steepFoot whether the mountains' foot is narrower and rises one block per column instead of gently
 */
record BasinFeatures(boolean craterLake, boolean rockFormations, boolean raisedCave, boolean valleyWater,
        boolean steepFoot) {
    /** Everything: the lava arena. */
    static final BasinFeatures ALL = new BasinFeatures(true, true, true, false, false);
    /** A calm valley: the lightning arena's forest. */
    static final BasinFeatures VALLEY = new BasinFeatures(false, false, false, true, true);
}
