package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * The materials of the lightning arena's desert layout on the shared {@link BasinArenaTemplate}: a sand desert
 * surrounded by quicksand up to the fog. It shares the island layout's ground plan, so its sand lies on the same
 * {@link ValleyTerraces levels} one block apart, rising from the shore towards the center, but its edge is a sand
 * shore all around, running flush into the quicksand. The quicksand's top layer is a slab, half a block below the
 * shore, which sets the border apart; its bed lies one, two, then three blocks below the shore by row from it.
 * Sand slabs soften most steps between the levels into half steps. Water lies only inland, in the oases' lake and
 * rivers ({@link ValleyWater}), with acacia bridges. The portal cave opens in a sandstone rock standing in the
 * quicksand at the desert's edge; up to two more such rocks stand elsewhere on the edge.
 */
final class LightningDesertTemplate extends LightningBasinTemplate {
    /** The rocks at the edge, a stand-in until the portal ruin is built. */
    private static final Block[] ROCK = { Blocks.SANDSTONE, Blocks.SANDSTONE, Blocks.SANDSTONE,
            Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE };
    /**
     * A sand slab softens a step up to a neighboring level where its noise, at this feature size, exceeds the value,
     * so most steps come as half steps in long stretches and some stay whole (test values).
     */
    private static final double SLAB_SCALE = 6;
    private static final double SLAB_FROM = 0.3;

    /**
     * @param area the interior's target area
     * @param waterPercent share of the interior outside the clearing for the oases' rivers and lake, in percent
     * @param seed the arena seed
     */
    LightningDesertTemplate(int area, int waterPercent, long seed) {
        super(LightningArenaVariant.DESERT.templateId(), new LavaArenaLayout(LavaArenaVariant.ISLAND, area,
                new LavaTerrain(CLEARING_PERCENT, waterPercent, true, true, false, 0),
                LightningArenaVariant.DESERT.generationSeed(seed), BasinFeatures.QUICKSAND));
    }

    @Override
    protected Block planks() {
        return Blocks.ACACIA_PLANKS;
    }

    @Override
    protected Block woodStairs() {
        return Blocks.ACACIA_STAIRS;
    }

    @Override
    protected Block woodSlab() {
        return Blocks.ACACIA_SLAB;
    }

    @Override
    protected Block fence() {
        return Blocks.ACACIA_FENCE;
    }

    @Override
    protected Block mountainRock(int x, int y, int z) {
        return pick(ROCK, layout.hash(x ^ (y << 20), z, 20));
    }

    @Override
    protected Block fallRoof(int x, int y, int z) {
        return mountainRock(x, y, z);
    }

    /** The quicksand around the desert, its top layer a slab; elsewhere the oases' water. */
    @Override
    protected BlockState fluidAt(int x, int y, int z) {
        if (!layout.isSea(x, z)) {
            return fluid();
        }
        return y == layout.lavaTopAt(x, z)
                ? ModBlocks.QUICKSAND_SLAB.get().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM)
                : ModBlocks.QUICKSAND.get().defaultBlockState();
    }

    @Override
    protected Block solid(int x, int y, int z, int ground) {
        long roll = layout.hash(x ^ (y << 20), z, 20);
        Block bridge = bridgeGround(x, y, z, ground);
        if (bridge != null) {
            // Sand where a worn bridge leaves the bank open, as everywhere outside the oases' green.
            return bridge == Blocks.GRASS_BLOCK || bridge == Blocks.DIRT ? Blocks.SAND : bridge;
        }
        if (layout.isLava(x, z) && !layout.isSea(x, z)) {
            return y >= ground - 1 ? waterBed(x, z, Blocks.SAND, Blocks.CLAY) : sandBelow(y, ground);
        }
        if (layout.isSea(x, z)) {
            return sandBelow(y, ground);
        }
        Block caveRock = caveRock(x, y, z, roll);
        if (caveRock != null) {
            return caveRock;
        }
        byte entrance = layout.entranceAt(x, z);
        if (layout.isCaveHill(x, z) || entrance == LavaArenaEntrance.CAVE || entrance == LavaArenaEntrance.CAVE_ROCK) {
            return mountainRock(x, y, z);
        }
        return sandBelow(y, ground);
    }

    /** Sand in the top three blocks of a column, so no sand lies over air, then sandstone and deeper stone. */
    private static Block sandBelow(int y, int ground) {
        return y >= ground - 2 ? Blocks.SAND : y >= ground - 4 ? Blocks.SANDSTONE : Blocks.STONE;
    }

    /** Bridges and the sand slabs on the steps between the levels; no plants yet. */
    @Override
    protected BlockState decoration(int x, int y, int z, int ground) {
        BlockState bridge = bridge(x, y, z);
        if (bridge != null) {
            return bridge;
        }
        if (y == ground + 1 && isOpenSand(x, z) && besideHigherSand(x, z, ground)
                && layout.noise(97, x / SLAB_SCALE, z / SLAB_SCALE) > SLAB_FROM) {
            return ModBlocks.SAND_SLAB.get().defaultBlockState();
        }
        return null;
    }

    /** Returns whether a column is open sand ground: no water, quicksand, bridge or rock. */
    private boolean isOpenSand(int x, int z) {
        return layout.shape().contains(x, z) && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN
                && !layout.isLava(x, z) && !layout.valleyWater().isDeck(x, z) && !layout.isCaveHill(x, z);
    }

    /** Returns whether open sand one block higher lies beside a column, so a slab halves the step up to it. */
    private boolean besideHigherSand(int x, int z, int ground) {
        for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
            int nx = x + step[0];
            int nz = z + step[1];
            if (isOpenSand(nx, nz) && layout.groundAt(nx, nz) == ground + 1) {
                return true;
            }
        }
        return false;
    }
}
