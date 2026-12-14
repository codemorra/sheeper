package de.codemorra.sheeper.world.arena;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The materials of the lightning arena's island layout on the shared {@link BasinArenaTemplate}: an island alone in
 * the open sea that fades into fog, without the lava island's mountains and the islands around it. Its grassy floor
 * lies on three {@link ValleyTerraces levels} one block apart, rising from the beaches towards the center and the
 * cliffs; its {@link IslandCoast coast} mixes sandy beaches, flush with the sea and one step higher further in, with cliffs
 * of rock, hollowed at the waterline, whose edge is topped with rock on a stone cliff and with grass on a grass cliff.
 * The sea lies shallow on sand in front of the beaches and deep on gravel and rock in front of the cliffs.
 * {@link ValleyWater} lays a lake and rivers inland with oak bridges; on some islands rivers flow into the sea, over a
 * beach at the sea's level or down a cliff. The portal cave opens at floor level in a bare, mossy rock of stone and
 * andesite standing in the sea at the island's edge; up to two more such rocks stand elsewhere on the coast.
 */
final class LightningIslandTemplate extends LightningBasinTemplate {
    private static final Block[] ROCK = { Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.ANDESITE,
            Blocks.ANDESITE };
    /** The bed of the island's lake and rivers. */
    private static final Block[] BED = { Blocks.SAND, Blocks.GRAVEL, Blocks.GRAVEL, Blocks.CLAY, Blocks.DIRT };
    /** The sea's bed in front of the cliffs. */
    private static final Block[] CLIFF_BED = { Blocks.GRAVEL, Blocks.GRAVEL, Blocks.STONE, Blocks.ANDESITE };
    /** A cliff's rock reaches this far inland from the sea at its edge, plus up to the wander (test values). */
    private static final double CLIFF_EDGE = 1.5;
    private static final double CLIFF_EDGE_WANDER = 2.5;
    /** The top of the rocks on the coast: bare rock with patches of moss and gravel. */
    private static final Block[] ROCK_TOP = { Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.ANDESITE,
            Blocks.ANDESITE, Blocks.MOSSY_COBBLESTONE, Blocks.MOSS_BLOCK, Blocks.MOSS_BLOCK, Blocks.GRAVEL };
    /** The walls of the rocks on the coast above the sea: rock with some moss. */
    private static final Block[] ROCK_FACE = { Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.ANDESITE,
            Blocks.ANDESITE, Blocks.MOSSY_COBBLESTONE };

    /**
     * @param area the interior's target area
     * @param waterPercent share of the interior outside the clearing for rivers and the lake, in percent
     * @param seed the arena seed
     */
    LightningIslandTemplate(int area, int waterPercent, long seed) {
        super(LightningArenaVariant.ISLAND.templateId(), new LavaArenaLayout(LavaArenaVariant.ISLAND, area,
                new LavaTerrain(CLEARING_PERCENT, waterPercent, true, true, false, 0),
                LightningArenaVariant.ISLAND.generationSeed(seed), BasinFeatures.OPEN_ISLAND));
    }

    @Override
    protected Block planks() {
        return Blocks.OAK_PLANKS;
    }

    @Override
    protected Block woodStairs() {
        return Blocks.OAK_STAIRS;
    }

    @Override
    protected Block woodSlab() {
        return Blocks.OAK_SLAB;
    }

    @Override
    protected Block fence() {
        return Blocks.OAK_FENCE;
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
        Block bridge = bridgeGround(x, y, z, ground);
        if (bridge != null) {
            return bridge;
        }
        if (layout.isLava(x, z) && !layout.isSea(x, z)) {
            return y >= ground - 1 ? pick(BED, roll) : Blocks.STONE;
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
            // The rocks on the coast: bare and mossy, without soil.
            if (y == ground) {
                return pick(ROCK_TOP, roll);
            }
            return y > LavaArenaLayout.LAVA_LEVEL ? pick(ROCK_FACE, roll) : mountainRock(x, y, z);
        }
        float seaDistance = layout.seaDistance(x, z);
        if (ground <= LavaArenaLayout.LAVA_LEVEL + 1 && layout.coast().isBeach(x, z, layout.coastDistance(x, z))) {
            return y >= ground - 2 ? Blocks.SAND : y >= ground - 4 ? Blocks.SANDSTONE : Blocks.STONE;
        }
        if (layout.coast().isCliff(x, z)) {
            // Rock along the edge, topped with rock or grass by the cliff's kind; grass with a thin soil behind it.
            double edge = CLIFF_EDGE + CLIFF_EDGE_WANDER * layout.noise(92, x / 4.0, z / 4.0);
            if (seaDistance <= edge) {
                return y == ground && coast == IslandCoast.Kind.GRASS_CLIFF ? Blocks.GRASS_BLOCK : mountainRock(x, y, z);
            }
            return y == ground ? Blocks.GRASS_BLOCK : y == ground - 1 ? Blocks.DIRT : mountainRock(x, y, z);
        }
        return y == ground ? Blocks.GRASS_BLOCK : soil(y, ground);
    }

    /** The bridges; trees, the stone circle and the island's plants follow. */
    @Override
    protected BlockState decoration(int x, int y, int z, int ground) {
        return bridge(x, y, z);
    }
}
