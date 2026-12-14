package de.codemorra.sheeper.world.arena;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The materials of the lightning arena's island layout on the shared {@link BasinArenaTemplate}: an island alone in
 * the open sea that fades into fog, without the lava island's mountains and the islands around it. Its grassy floor
 * lies on the three {@link ValleyTerraces levels} of the forest valley; its {@link IslandCoast coast} mixes sandy
 * beaches that rise gently from the sea's level over the lowest level with stone cliffs, rocky at their edge and
 * hollowed at the waterline, and grass cliffs, grassy up to it. The land rises from the beaches towards the center and
 * the cliffs. The sea lies shallow on sand in front of the beaches and deep on gravel and rock in front of the cliffs. The portal cave opens at floor level in a rock
 * headland of stone and andesite on the shore, with moss and grass on top, that drops in a cliff to the sea.
 */
final class LightningIslandTemplate extends LightningBasinTemplate {
    private static final Block[] ROCK = { Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.ANDESITE,
            Blocks.ANDESITE };
    /** The sea's bed in front of the cliffs. */
    private static final Block[] CLIFF_BED = { Blocks.GRAVEL, Blocks.GRAVEL, Blocks.STONE, Blocks.ANDESITE };
    /** Sand covers the lowest level this far in from the sea along a beach, plus up to the wander (test values). */
    private static final double BEACH_SAND = 12;
    private static final double BEACH_SAND_WANDER = 6;
    /** A stone cliff's rock reaches this far inland from the sea at its edge, plus up to the wander (test values). */
    private static final double CLIFF_EDGE = 1.5;
    private static final double CLIFF_EDGE_WANDER = 2.5;
    /** The headland's surface: its rock with some moss. */
    private static final Block[] HEADLAND = { Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.ANDESITE,
            Blocks.ANDESITE, Blocks.MOSSY_COBBLESTONE, Blocks.MOSS_BLOCK };

    /**
     * @param area the interior's target area
     * @param seed the arena seed
     */
    LightningIslandTemplate(int area, long seed) {
        // Water on the island follows with its own rules.
        super(LightningArenaVariant.ISLAND.templateId(), new LavaArenaLayout(LavaArenaVariant.ISLAND, area,
                new LavaTerrain(CLEARING_PERCENT, 0, true, true, false, 0),
                LightningArenaVariant.ISLAND.generationSeed(seed), BasinFeatures.OPEN_ISLAND));
    }

    @Override
    protected Block mountainRock(int x, int y, int z) {
        return pick(ROCK, layout.hash(x ^ (y << 20), z, 20));
    }

    @Override
    protected Block fallRoof(int x, int y, int z) {
        return mountainRock(x, y, z);
    }

    @Override
    protected Block solid(int x, int y, int z, int ground) {
        long roll = layout.hash(x ^ (y << 20), z, 20);
        IslandCoast.Kind coast = layout.coast().kindAt(x, z);
        int hollow = layout.coast().hollowTop(x, z);
        if (y <= hollow && y >= layout.coast().hollowBottom()) {
            // The sea reaching into a stone cliff's hollow.
            return y <= LavaArenaLayout.LAVA_LEVEL ? Blocks.WATER : Blocks.AIR;
        }
        if (layout.isLava(x, z)) {
            if (coast != IslandCoast.Kind.BEACH) {
                return y >= ground - 1 ? pick(CLIFF_BED, roll) : Blocks.STONE;
            }
            return y >= ground - 2 ? Blocks.SAND : Blocks.STONE;
        }
        Block caveRock = caveRock(x, y, z, roll);
        if (caveRock != null) {
            return caveRock;
        }
        byte entrance = layout.entranceAt(x, z);
        if (layout.isCaveHill(x, z) || entrance == LavaArenaEntrance.CAVE || entrance == LavaArenaEntrance.CAVE_ROCK) {
            // The headland's rock: grass holds only on its level spots.
            if (y >= ground - 1 && isGentle(x, z, ground)) {
                return y == ground ? Blocks.GRASS_BLOCK : Blocks.DIRT;
            }
            return y == ground ? pick(HEADLAND, roll) : mountainRock(x, y, z);
        }
        if (coast == IslandCoast.Kind.BEACH && (layout.mountainDepth(x, z) > 0 || ground < LavaArenaLayout.FLOOR
                || ground == LavaArenaLayout.FLOOR && layout.shoreDistance(x, z)
                        <= BEACH_SAND + BEACH_SAND_WANDER * layout.noise(95, x / 8.0, z / 8.0))) {
            // The beach, from the sea up over the lowest level.
            return y >= ground - 2 ? Blocks.SAND : y >= ground - 4 ? Blocks.SANDSTONE : Blocks.STONE;
        }
        if (coast == IslandCoast.Kind.STONE_CLIFF && layout.mountainDepth(x, z) > 0) {
            // Bare rock along the edge, grass with a thin soil behind it; the face below is rock.
            double edge = CLIFF_EDGE + CLIFF_EDGE_WANDER * layout.noise(92, x / 4.0, z / 4.0);
            if (layout.shoreDistance(x, z) <= edge) {
                return mountainRock(x, y, z);
            }
            return y == ground ? Blocks.GRASS_BLOCK : y == ground - 1 ? Blocks.DIRT : mountainRock(x, y, z);
        }
        return y == ground ? Blocks.GRASS_BLOCK : soil(y, ground);
    }

    /** No decoration yet: trees, the stone circle and the island's plants follow. */
    @Override
    protected BlockState decoration(int x, int y, int z, int ground) {
        return null;
    }
}
