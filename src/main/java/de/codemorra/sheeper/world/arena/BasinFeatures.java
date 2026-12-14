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
 *        lava forms; needs a floor-level cave, except above the void, where the cave lies in the floating rock
 * @param steepFoot whether the mountains' foot is narrower and rises one block per column instead of gently
 * @param islandRange whether the island layout's sea holds a stretch of mountains on the portal side and islands
 *        around the fog edge; without them only open sea surrounds the island, and the portal cave lies in a rock
 *        standing in the sea at the island's edge. Only the island layout uses it
 * @param quicksand whether the sea around an open island is quicksand rather than water: the coast is a sand shore
 *        all around without cliffs, no river flows into it, and its bed lies one, two, then three blocks below the
 *        shore by row from it, without rock formations. Its portal cave is a built ruin standing in the quicksand,
 *        with remnants of walls instead of further rocks on the edge. Only an open island uses it
 * @param builtCave whether the portal cave is built, as in a ruin: a straight corridor as wide as the portal and a
 *        rectangular hall with flat ceilings, rather than natural rock; a floor-level one then gets the raised
 *        cave's lanterns, which the layout's template may show
 */
record BasinFeatures(boolean craterLake, boolean rockFormations, boolean raisedCave, boolean valleyWater,
        boolean steepFoot, boolean islandRange, boolean quicksand, boolean builtCave) {
    /** Everything, with a built portal hall: the lava arena. */
    static final BasinFeatures ALL = new BasinFeatures(true, true, true, false, false, true, false, true);
    /** A calm valley with a built portal hall: the lightning arena's forest. */
    static final BasinFeatures VALLEY = new BasinFeatures(false, false, false, true, true, true, false, true);
    /**
     * An island alone in the open sea, its floor on the valley's levels, with a built portal hall: the lightning
     * arena's island.
     */
    static final BasinFeatures OPEN_ISLAND = new BasinFeatures(false, false, false, true, false, false, false, true);
    /** Land surrounded by quicksand up to the fog, its floor on the valley's levels: the lightning arena's desert. */
    static final BasinFeatures QUICKSAND = new BasinFeatures(false, false, false, true, false, false, true, true);
    /**
     * A plateau above the void on the valley's levels, with the lava void's floating rock, arch and stairway and a built
     * hall inside the rock: the lightning arena's void.
     */
    static final BasinFeatures VOID_PLATEAU = new BasinFeatures(false, false, true, true, false, true, false, true);
}
