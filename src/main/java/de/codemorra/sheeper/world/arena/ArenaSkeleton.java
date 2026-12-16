package de.codemorra.sheeper.world.arena;

/**
 * The shared ground plan that arena layouts build on: outline, rim, height structure and where the portal cave lies.
 * A layout picks one skeleton and adds its own parameters ({@link BasinFeatures}) and blocks; a change to a skeleton
 * changes every layout built on it, a change to a layout's parameters only that layout.
 */
enum ArenaSkeleton {
    /** A basin enclosed by rim mountains, with the portal cave in a bulge of the range. */
    MOUNTAINS,
    /** Land in an open sea that fades into fog, optionally with a stretch of mountains on the portal side. */
    ISLAND,
    /** A plateau above the void with a crumbling edge and the portal cave in a floating rock in front of it. */
    VOID,
    /** A basin under a rock ceiling, enclosed by a wall that opens in bays into the fog. */
    CAVE;

    /**
     * Returns the seed from which the skeleton generates a layout's arena. The mountains keep the seed itself; the salt
     * follows the declaration order, so new skeletons go at the end.
     */
    long generationSeed(long seed) {
        return seed ^ ordinal() * 0x9e3779b97f4a7c15L;
    }
}
