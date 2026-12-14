package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * The materials of the lightning arena's desert layout on the shared {@link BasinArenaTemplate}: a sand desert
 * surrounded by quicksand up to the fog. It shares the island layout's ground plan, so its sand lies on the same
 * {@link ValleyTerraces levels} one block apart, rising from the shore towards the center, but its edge is a sand
 * shore all around, running flush into the quicksand. The quicksand's top layer is a slab, half a block below the
 * shore, which sets the border apart; its bed lies one, two, then three blocks below the shore by row from it.
 * Sand slabs soften most steps between the levels into half steps. Water lies only inland, in the oases' lake and
 * rivers ({@link ValleyWater}), with acacia bridges.
 *
 * <p>The portal lies in a temple ruin standing in the quicksand at the desert's edge: a rectangular building of
 * sandstone with bands of smooth sandstone and a crumbling crown, sand drifted against its walls and lying on its
 * roof. A portico of two pillars under a broken lintel stands before its mouth; inside, a straight corridor leads
 * into a hall lined with pillars of chiseled sandstone that carry torches, sand heaped along the walls and the portal framed in chiseled
 * sandstone. Up to two remnants of walls stand elsewhere on the edge.
 */
final class LightningDesertTemplate extends LightningBasinTemplate {
    /** The ruin's masonry between its bands. */
    private static final Block[] MASONRY = { Blocks.SANDSTONE, Blocks.SANDSTONE, Blocks.SANDSTONE,
            Blocks.CUT_SANDSTONE };
    /** Every this many blocks above the cave floor a band of smooth sandstone runs around the ruin's walls. */
    private static final int BAND_STEP = 4;
    /** Share of a crumbled wall's tops that end in a slab, in percent (test value). */
    private static final int CROWN_SLAB_PERCENT = 40;
    /** Sand lies on the ruin's roof where its noise exceeds this value (test value). */
    private static final double ROOF_SAND_FROM = 0.6;
    /**
     * The hall's pillars stand against its side walls every this many rows, the first one row in front of the
     * portal's row, so the twelve rows of the hall end with one free row at each end; torches hang on their inner
     * faces this high above the floor.
     */
    private static final int PILLAR_STEP = 3;
    private static final int PILLAR_OFFSET = 1;
    private static final int TORCH_HEIGHT = 3;
    /** Share of the cave floor's columns along a wall with a heap of sand, in percent (test value). */
    private static final int HEAP_PERCENT = 12;
    /** The portico's pillars stand this many rows in front of the mouth, under a lintel one block above the corridor. */
    private static final int PORTICO_DEPTH = 3;
    /**
     * Sand drifts against the ruin's outer walls: a block next to them where its noise exceeds the first value, a slab
     * on it beyond the second, and a slab one column further out beyond the third (test values).
     */
    private static final double DRIFT_FROM = 0.45;
    private static final double DRIFT_TOP_FROM = 0.7;
    private static final double DRIFT_OUTER_FROM = 0.55;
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
        return masonry(x, y, z);
    }

    @Override
    protected Block portalFrame() {
        return Blocks.CHISELED_SANDSTONE;
    }

    /** The ruin's walls: sandstone, with a band of smooth sandstone every few blocks above the cave floor. */
    private Block masonry(int x, int y, int z) {
        if (y > LavaArenaLayout.LAVA_LEVEL && Math.floorMod(y - layout.entrance().caveFloor(), BAND_STEP) == BAND_STEP - 1) {
            return Blocks.SMOOTH_SANDSTONE;
        }
        return pick(MASONRY, layout.hash(x ^ (y << 20), z, 20));
    }

    /** The built cave: a floor of cut sandstone, a ceiling of smooth sandstone and walls of masonry. */
    @Override
    protected Block caveRock(int x, int y, int z, long roll) {
        LavaArenaEntrance entrance = layout.entrance();
        byte kind = layout.entranceAt(x, z);
        int caveFloor = entrance.caveFloor();
        if (kind == LavaArenaEntrance.CAVE && y <= caveFloor) {
            return y == caveFloor ? Blocks.CUT_SANDSTONE : Blocks.SANDSTONE;
        }
        if (kind != LavaArenaEntrance.CAVE && kind != LavaArenaEntrance.CAVE_ROCK) {
            return null;
        }
        if (entrance.isCaveAir(x, y - 1, z)) {
            return Blocks.SMOOTH_SANDSTONE;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int nx = x + side.getStepX();
            int nz = z + side.getStepZ();
            if (entrance.isCaveAir(nx, y, nz)) {
                return masonry(x, y, z);
            }
        }
        return null;
    }

    /**
     * Pillars of chiseled sandstone along the hall's side walls with a torch on each one's inner face, and heaps of
     * sand along the walls; otherwise air.
     */
    @Override
    protected BlockState caveAir(int x, int y, int z) {
        LavaArenaEntrance entrance = layout.entrance();
        int lateral = layout.shape().lateral(x, z);
        boolean tunnel = entrance.isTunnel(x, z);
        int wallLeft = tunnel ? entrance.mouthLeft() : LavaArenaEntrance.BUILT_HALL_LEFT;
        int wallRight = tunnel ? entrance.mouthRight() : LavaArenaEntrance.BUILT_HALL_RIGHT;
        boolean againstWall = lateral == wallLeft || lateral == wallRight;
        boolean pillarRow = !tunnel
                && Math.floorMod(entrance.back() - layout.shape().axial(x, z), PILLAR_STEP) == PILLAR_OFFSET;
        if (pillarRow && againstWall) {
            return Blocks.CHISELED_SANDSTONE.defaultBlockState();
        }
        if (pillarRow && (lateral == wallLeft + 1 || lateral == wallRight - 1)
                && y == entrance.caveFloor() + TORCH_HEIGHT) {
            // Facing away from the pillar it hangs on, into the hall.
            int sign = lateral == wallLeft + 1 ? 1 : -1;
            Direction facing = Direction.fromNormal(-layout.shape().outZ() * sign, 0, layout.shape().outX() * sign);
            return Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, facing);
        }
        if (againstWall && y == entrance.caveFloor() + 1 && !entrance.isNearBarrier(x, z) && !entrance.isLanding(x, z)
                && Math.floorMod(layout.hash(x, z, 44), 100) < HEAP_PERCENT) {
            return ModBlocks.SAND_SLAB.get().defaultBlockState();
        }
        return Blocks.AIR.defaultBlockState();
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
        if (isRuin(x, z)) {
            return ruin(x, y, z, ground);
        }
        return sandBelow(y, ground);
    }

    /** Returns whether a column belongs to the portal ruin or a remnant. */
    private boolean isRuin(int x, int z) {
        if (!layout.shape().contains(x, z)) {
            return false;
        }
        byte entrance = layout.entranceAt(x, z);
        return layout.isCaveHill(x, z) || entrance == LavaArenaEntrance.CAVE || entrance == LavaArenaEntrance.CAVE_ROCK;
    }

    /**
     * Returns a block of the ruin's masonry: on top sand in patches on the roof, and on the crumbled outer walls
     * sometimes a slab.
     */
    private Block ruin(int x, int y, int z, int ground) {
        if (y != ground) {
            return masonry(x, y, z);
        }
        boolean outer = false;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            outer |= !isRuin(x + side.getStepX(), z + side.getStepZ());
        }
        if (outer) {
            return Math.floorMod(layout.hash(x, z, 45), 100) < CROWN_SLAB_PERCENT ? Blocks.SANDSTONE_SLAB
                    : masonry(x, y, z);
        }
        return layout.noise(46, x / 4.0, z / 4.0) > ROOF_SAND_FROM ? Blocks.SAND : Blocks.SMOOTH_SANDSTONE;
    }

    /** Sand in the top three blocks of a column, so no sand lies over air, then sandstone and deeper stone. */
    private static Block sandBelow(int y, int ground) {
        return y >= ground - 2 ? Blocks.SAND : y >= ground - 4 ? Blocks.SANDSTONE : Blocks.STONE;
    }

    /** Bridges, the portico, sand drifted against the ruin and the sand slabs on the steps between the levels. */
    @Override
    protected BlockState decoration(int x, int y, int z, int ground) {
        BlockState bridge = bridge(x, y, z);
        if (bridge != null) {
            return bridge;
        }
        BlockState portico = portico(x, y, z, ground);
        if (portico != null) {
            return portico;
        }
        BlockState drift = drift(x, y, z, ground);
        if (drift != null) {
            return drift;
        }
        if (y == ground + 1 && isOpenSand(x, z) && besideHigherSand(x, z, ground)
                && layout.noise(97, x / SLAB_SCALE, z / SLAB_SCALE) > SLAB_FROM) {
            return ModBlocks.SAND_SLAB.get().defaultBlockState();
        }
        return null;
    }

    /**
     * Returns a block of the portico in front of the ruin's mouth, or null: a pillar of cut sandstone with a chiseled
     * capital on each side of the way out, and a lintel of smooth sandstone across them and back to the facade,
     * broken at one column.
     */
    private BlockState portico(int x, int y, int z, int ground) {
        LavaArenaEntrance entrance = layout.entrance();
        int axial = layout.shape().axial(x, z);
        int lateral = layout.shape().lateral(x, z);
        int front = entrance.mouth() - PORTICO_DEPTH;
        int left = entrance.mouthLeft() - 1;
        int right = entrance.mouthRight() + 1;
        int lintel = entrance.caveFloor() + LavaArenaEntrance.TUNNEL_HEIGHT + 1;
        if (axial < front || axial >= entrance.mouth() || lateral < left || lateral > right || y > lintel
                || !isOpenSand(x, z)) {
            return null;
        }
        boolean side = lateral == left || lateral == right;
        if (axial == front && side && y < lintel) {
            return (y == lintel - 1 ? Blocks.CHISELED_SANDSTONE : Blocks.CUT_SANDSTONE).defaultBlockState();
        }
        int broken = left + 1 + (int) Math.floorMod(layout.hash(entrance.mouth(), entrance.back(), 47), right - left - 1);
        if (y == lintel && (side || axial == front && lateral != broken)) {
            return Blocks.SMOOTH_SANDSTONE.defaultBlockState();
        }
        return null;
    }

    /** Returns sand drifted against the ruin's outer walls at a column, or null. */
    private BlockState drift(int x, int y, int z, int ground) {
        if (y > ground + 2 || !isOpenSand(x, z) || inFrontOfMouth(x, z)) {
            return null;
        }
        boolean beside = false;
        boolean near = false;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int nx = x + side.getStepX();
            int nz = z + side.getStepZ();
            beside |= isRuin(nx, nz);
            near |= isRuin(nx + side.getStepX(), nz + side.getStepZ());
        }
        double noise = layout.noise(48, x / 3.0, z / 3.0);
        if (beside && noise > DRIFT_FROM) {
            return y == ground + 1 ? Blocks.SAND.defaultBlockState()
                    : y == ground + 2 && noise > DRIFT_TOP_FROM ? ModBlocks.SAND_SLAB.get().defaultBlockState() : null;
        }
        return near && !beside && y == ground + 1 && noise > DRIFT_OUTER_FROM
                ? ModBlocks.SAND_SLAB.get().defaultBlockState() : null;
    }

    /** Returns whether a column lies on the way out of the ruin, between its mouth and beyond the portico. */
    private boolean inFrontOfMouth(int x, int z) {
        LavaArenaEntrance entrance = layout.entrance();
        int axial = layout.shape().axial(x, z);
        int lateral = layout.shape().lateral(x, z);
        return axial < entrance.mouth() && axial >= entrance.mouth() - PORTICO_DEPTH - 2
                && lateral >= entrance.mouthLeft() - 1 && lateral <= entrance.mouthRight() + 1;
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
