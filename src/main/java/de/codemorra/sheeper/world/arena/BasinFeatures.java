package de.codemorra.sheeper.world.arena;

/**
 * The parameters a layout gives its {@link ArenaSkeleton}: the parts of the shared basin that it uses. Each layout
 * declares its own in its template (the lava layouts use {@link #ALL}), so changing one layout's parameters never
 * changes another layout.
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
 * @param flatFloor whether the floor beyond the crater lake's surroundings lies on three broad terraces one block
 *        apart instead of its gentle relief; the crater's surroundings, the banks sloping down to lava and the
 *        mountains' foot keep theirs. Not with {@code valleyWater}, whose levels take the floor's place
 * @param plateauRing whether a ring of plateaus replaces the mountains' climbable foot: a cliff at the rim, a plateau
 *        whose height above the floor varies along the ring, then the wall up to a lower crest that still rises above
 *        the arena's ceiling; the floor-level cave lies in the wall behind the plateaus, reached through a cut in the
 *        ring at floor level. With {@code valleyWater}, the valley's three levels lie one block apart, as an island's,
 *        and the water stays inland: rivers rise as springs and keep away from the rim, as on an island
 * @param portalTemple whether the portal cave is a {@link PortalTemple} instead of a tunnel and a hall; needs a built cave
 */
record BasinFeatures(boolean craterLake, boolean rockFormations, boolean raisedCave, boolean valleyWater,
        boolean steepFoot, boolean islandRange, boolean quicksand, boolean builtCave, boolean flatFloor,
        boolean plateauRing, boolean portalTemple) {
    /** Everything, with a built portal hall: the lava arena. */
    static final BasinFeatures ALL = new BasinFeatures(true, true, true, false, false, true, false, true);

    /** The parameters without the ones added later, which keep their defaults: the floor keeps its relief. */
    BasinFeatures(boolean craterLake, boolean rockFormations, boolean raisedCave, boolean valleyWater,
            boolean steepFoot, boolean islandRange, boolean quicksand, boolean builtCave) {
        this(craterLake, rockFormations, raisedCave, valleyWater, steepFoot, islandRange, quicksand, builtCave, false,
                false, false);
    }

    /** Returns these parameters with the floor beyond the crater's surroundings on three terraces. */
    BasinFeatures withFlatFloor() {
        return new BasinFeatures(craterLake, rockFormations, raisedCave, valleyWater, steepFoot, islandRange,
                quicksand, builtCave, true, plateauRing, portalTemple);
    }

    /** Returns these parameters with a ring of plateaus in place of the mountains' foot. */
    BasinFeatures withPlateauRing() {
        return new BasinFeatures(craterLake, rockFormations, raisedCave, valleyWater, steepFoot, islandRange,
                quicksand, builtCave, flatFloor, true, portalTemple);
    }

    /** Returns these parameters with a portal temple in place of the built hall. */
    BasinFeatures withPortalTemple() {
        return new BasinFeatures(craterLake, rockFormations, raisedCave, valleyWater, steepFoot, islandRange,
                quicksand, builtCave, flatFloor, plateauRing, true);
    }
}
