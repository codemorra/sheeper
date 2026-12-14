package de.codemorra.sheeper.world.arena;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * The materials of the lightning arena's island layout on the shared {@link BasinArenaTemplate}: an island alone in
 * the open sea that fades into fog, without the lava island's mountains and the islands around it. Its grassy floor
 * lies on three {@link ValleyTerraces levels} one block apart, rising from the beaches towards the center and the
 * cliffs; its {@link IslandCoast coast} mixes sandy beaches, flush with the sea and one step higher further in, with cliffs
 * of rock, hollowed at the waterline, whose edge is topped with bare rock in places and with grass in others. The sea
 * lies shallow in front of the beaches and deep in front of the cliffs, on an undulating bed of sand patched with
 * gravel, stone and clay; before the cliffs mossy rock formations rise from it towards the surface.
 * {@link ValleyWater} lays a lake and rivers inland with oak bridges; on some islands rivers flow into the sea, over a
 * beach at the sea's level or down a cliff. The portal cave opens at floor level in a bare, mossy rock of stone and
 * andesite standing in the sea at the island's edge; up to two more such rocks stand elsewhere on the coast. Oaks and
 * birches grow on the grass ({@link ValleyForest}), a stone circle stands near the island's center
 * ({@link ValleyStoneCircle}), grass and flowers grow on the grass, single stones lie along the cliffs' edges; tufts of
 * grass reach into the beach's upper sand, driftwood and dead bushes lie on the sand; seagrass grows in patches in the
 * shallow sea, kelp further out.
 */
final class LightningIslandTemplate extends LightningBasinTemplate {
    private static final Block[] ROCK = { Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.ANDESITE,
            Blocks.ANDESITE };
    /** The bed of the island's lake and rivers. */
    private static final Block[] BED = { Blocks.SAND, Blocks.GRAVEL, Blocks.GRAVEL, Blocks.CLAY, Blocks.DIRT };
    /** The rock formations rising from the sea's bed before the cliffs. */
    private static final Block[] REEF = { Blocks.STONE, Blocks.STONE, Blocks.ANDESITE, Blocks.ANDESITE,
            Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE };
    /** Where its noise exceeds this value, a cliff's edge is topped with grass rather than bare rock (test value). */
    private static final double CLIFF_GRASS_FROM = 0.5;
    /** A cliff's rock reaches this far inland from the sea at its edge, plus up to the wander (test values). */
    private static final double CLIFF_EDGE = 1.5;
    private static final double CLIFF_EDGE_WANDER = 2.5;
    private static final Block[] MONOLITH = { Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.ANDESITE,
            Blocks.ANDESITE, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE };
    private static final Block[] FLOWERS = { Blocks.DANDELION, Blocks.POPPY, Blocks.OXEYE_DAISY, Blocks.AZURE_BLUET,
            Blocks.CORNFLOWER };
    /** Single stones along a cliff's edge: blocks, or a slab as a low step. */
    private static final Block[] CLIFF_STONE = { Blocks.STONE, Blocks.ANDESITE, Blocks.COBBLESTONE,
            Blocks.MOSSY_COBBLESTONE, Blocks.STONE_SLAB, Blocks.ANDESITE_SLAB };
    /** Columns of a cliff's edge, by their distance to the sea, and the share of them with a stone (test values). */
    private static final double CLIFF_STONE_EDGE = 1.5;
    private static final int CLIFF_STONE_PERCENT = 12;
    /** Grass reaches into the beach's upper sand this many columns from its inner edge, on this share (test values). */
    private static final double BEACH_GRASS_REACH = 3;
    private static final int BEACH_GRASS_PERCENT = 40;
    /** Share of sand columns with a dead bush, in thousandths (test value). */
    private static final int DEAD_BUSH_PER_MILLE = 15;
    /**
     * Driftwood: cells of this side hold at most one piece, on this share of them, one to this many logs long, this
     * share of them stripped (test values).
     */
    private static final int DRIFT_CELL = 16;
    private static final int DRIFT_PERCENT = 30;
    private static final int DRIFT_MAX_LENGTH = 3;
    private static final int DRIFT_STRIPPED_PERCENT = 40;
    /** The sea's sandy bed turns to gravel, stone or clay where their noise exceeds these values (test values). */
    private static final double GRAVEL_FROM = 0.68;
    private static final double STONE_FROM = 0.72;
    private static final double CLAY_FROM = 0.74;
    /**
     * Seagrass grows in the sea up to this deep where its noise exceeds the value, on this share of those columns; this
     * share of it grows two blocks tall where the sea is deep enough (test values).
     */
    private static final int SEAGRASS_DEPTH = 3;
    private static final double SEAGRASS_FROM = 0.5;
    private static final int SEAGRASS_PERCENT = 45;
    private static final int TALL_SEAGRASS_PERCENT = 30;
    /** Kelp grows in the sea from this deep, on this share of its columns, in thousandths (test values). */
    private static final int KELP_DEPTH = 4;
    private static final int KELP_PER_MILLE = 25;

    private final ValleyStoneCircle circle;
    private final ValleyForest forest;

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
        long generationSeed = LightningArenaVariant.ISLAND.generationSeed(seed);
        circle = new ValleyStoneCircle(layout, (x, z) -> layout.isCraterLake(x, z)
                && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN && !layout.valleyWater().isDeck(x, z),
                generationSeed);
        forest = new ValleyForest(layout, this::isTreeFloor, circle::isClearing, generationSeed,
                ValleyForest.Kind.BROADLEAF);
    }

    /** Returns whether a column's top block is grass that a tree grows on, away from the beach and the cliffs' edge. */
    private boolean isTreeFloor(int x, int z) {
        int ground = layout.groundAt(x, z);
        return solid(x, ground, z, ground) == Blocks.GRASS_BLOCK && !isBeach(x, z, ground)
                && layout.seaDistance(x, z) > CLIFF_EDGE + CLIFF_EDGE_WANDER;
    }

    /** Returns whether a column belongs to a beach's sand, where tufts of grass may grow. */
    private boolean isBeach(int x, int z, int ground) {
        return ground <= LavaArenaLayout.LAVA_LEVEL + 1 && layout.coast().isBeach(x, z, layout.coastDistance(x, z));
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
        int hollow = layout.coast().hollowTop(x, z);
        if (y <= hollow && y >= layout.coast().hollowBottom()) {
            // The sea reaching into a cliff's hollow.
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
            if (layout.isReef(x, z)) {
                return pick(REEF, roll);
            }
            if (y < ground - 2) {
                return Blocks.STONE;
            }
            if (layout.noise(38, x / 6.0, z / 6.0) > STONE_FROM) {
                return pick(ROCK, roll);
            }
            return y == ground && layout.noise(67, x / 5.0, z / 5.0) > GRAVEL_FROM ? Blocks.GRAVEL
                    : y == ground && layout.noise(68, x / 6.0, z / 6.0) > CLAY_FROM ? Blocks.CLAY : Blocks.SAND;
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
        if (isBeach(x, z, ground)) {
            if (y == ground && isBeachGrass(x, z, ground)) {
                return Blocks.GRASS_BLOCK;
            }
            return y >= ground - 2 ? Blocks.SAND : y >= ground - 4 ? Blocks.SANDSTONE : Blocks.STONE;
        }
        if (layout.coast().isCliff(x, z)) {
            // Rock along the edge, topped with bare rock in places and grass in others; grass with a thin soil behind it.
            double edge = CLIFF_EDGE + CLIFF_EDGE_WANDER * layout.noise(92, x / 4.0, z / 4.0);
            if (seaDistance <= edge) {
                return y == ground && layout.noise(37, x / 8.0, z / 8.0) > CLIFF_GRASS_FROM ? Blocks.GRASS_BLOCK
                        : mountainRock(x, y, z);
            }
            return y == ground ? Blocks.GRASS_BLOCK : y == ground - 1 ? Blocks.DIRT : mountainRock(x, y, z);
        }
        return y == ground ? Blocks.GRASS_BLOCK : soil(y, ground);
    }

    /** Returns whether tufts of grass reach into the beach's upper sand at a column, near the grass behind it. */
    private boolean isBeachGrass(int x, int z, int ground) {
        return ground == LavaArenaLayout.LAVA_LEVEL + 1
                && layout.coastDistance(x, z) > layout.coast().sandWidth(x, z) - BEACH_GRASS_REACH
                && Math.floorMod(layout.hash(x, z, 35), 100) < BEACH_GRASS_PERCENT;
    }

    /**
     * Bridges, the oaks and birches, the stone circle, seagrass and kelp in the sea, driftwood and dead bushes on the
     * sand, stones along the cliffs' edges, grass and flowers on the grass.
     */
    @Override
    protected BlockState decoration(int x, int y, int z, int ground) {
        BlockState bridge = bridge(x, y, z);
        if (bridge != null) {
            return bridge;
        }
        if (forest.isTrunk(x, z) && y <= forest.trunkTop(x, z)) {
            return (forest.isBirchTrunk(x, z) ? Blocks.BIRCH_LOG : Blocks.OAK_LOG).defaultBlockState();
        }
        if (forest.isLeaves(x, y, z)) {
            return (forest.isBirchLeaves(x, y, z) ? Blocks.BIRCH_LEAVES : Blocks.OAK_LEAVES).defaultBlockState()
                    .setValue(LeavesBlock.PERSISTENT, true);
        }
        if (y - ground <= circle.heightAt(x, z)) {
            return pick(MONOLITH, layout.hash(x ^ (y << 20), z, 25)).defaultBlockState();
        }
        if (layout.isSea(x, z)) {
            return seaPlant(x, y, z, ground);
        }
        if (y > ground + 2 || layout.entranceAt(x, z) != LavaArenaEntrance.OPEN || layout.isLava(x, z)
                || layout.valleyWater().isDeck(x, z) || layout.isCaveHill(x, z)) {
            return null;
        }
        Block top = solid(x, ground, z, ground);
        if (top == Blocks.SAND) {
            Direction.Axis drift = y == ground + 1 ? driftwoodAt(x, z) : null;
            if (drift != null) {
                return (isStripped(x, z) ? Blocks.STRIPPED_OAK_LOG : Blocks.OAK_LOG).defaultBlockState()
                        .setValue(RotatedPillarBlock.AXIS, drift);
            }
            return y == ground + 1 && Math.floorMod(layout.hash(x, z, 36), 1000) < DEAD_BUSH_PER_MILLE
                    ? Blocks.DEAD_BUSH.defaultBlockState() : null;
        }
        if (y == ground + 1 && layout.coast().isCliff(x, z) && layout.seaDistance(x, z) <= CLIFF_STONE_EDGE
                && Math.floorMod(layout.hash(x, z, 37), 100) < CLIFF_STONE_PERCENT) {
            return pick(CLIFF_STONE, layout.hash(x, z, 38)).defaultBlockState();
        }
        return top == Blocks.GRASS_BLOCK ? plant(x, y, z, ground, circle.isClearing(x, z), false, FLOWERS) : null;
    }

    /**
     * Returns the plant of a sea column at a height, or null: seagrass in patches where the sea lies shallow before a
     * beach, partly two blocks tall, and single stalks of kelp where it lies deep, ending below its surface.
     */
    private BlockState seaPlant(int x, int y, int z, int ground) {
        int surface = layout.lavaTopAt(x, z);
        int depth = surface - ground;
        if (y > surface) {
            return null;
        }
        if (depth >= KELP_DEPTH && Math.floorMod(layout.hash(x, z, 39), 1000) < KELP_PER_MILLE) {
            int top = ground + 1 + (int) Math.floorMod(layout.hash(x, z, 40), depth - 1);
            return y < top ? Blocks.KELP_PLANT.defaultBlockState() : y == top ? Blocks.KELP.defaultBlockState() : null;
        }
        if (depth > SEAGRASS_DEPTH || layout.noise(69, x / 6.0, z / 6.0) <= SEAGRASS_FROM
                || Math.floorMod(layout.hash(x, z, 41), 100) >= SEAGRASS_PERCENT) {
            return null;
        }
        if (depth >= 2 && Math.floorMod(layout.hash(x, z, 42), 100) < TALL_SEAGRASS_PERCENT) {
            return y > ground + 2 ? null : Blocks.TALL_SEAGRASS.defaultBlockState().setValue(DoublePlantBlock.HALF,
                    y == ground + 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
        }
        return y == ground + 1 ? Blocks.SEAGRASS.defaultBlockState() : null;
    }

    /**
     * Returns the axis of the driftwood lying on a sand column, or null without: each cell holds at most one piece,
     * kept off the cell's edge, which lies only where all its columns are sand of one height.
     */
    private Direction.Axis driftwoodAt(int x, int z) {
        int cellX = Math.floorDiv(x, DRIFT_CELL);
        int cellZ = Math.floorDiv(z, DRIFT_CELL);
        long roll = layout.hash(cellX, cellZ, 33);
        if (Math.floorMod(roll, 100) >= DRIFT_PERCENT) {
            return null;
        }
        int startX = cellX * DRIFT_CELL + 1 + (int) Math.floorMod(roll >> 8, DRIFT_CELL - DRIFT_MAX_LENGTH - 1);
        int startZ = cellZ * DRIFT_CELL + 1 + (int) Math.floorMod(roll >> 16, DRIFT_CELL - DRIFT_MAX_LENGTH - 1);
        int length = 1 + (int) Math.floorMod(roll >> 24, DRIFT_MAX_LENGTH);
        boolean alongX = ((roll >> 30) & 1) == 0;
        int along = alongX ? x - startX : z - startZ;
        if ((alongX ? z != startZ : x != startX) || along < 0 || along >= length) {
            return null;
        }
        int ground = layout.groundAt(startX, startZ);
        for (int i = 0; i < length; i++) {
            int cx = alongX ? startX + i : startX;
            int cz = alongX ? startZ : startZ + i;
            if (cx >= layout.width() || cz >= layout.width() || layout.groundAt(cx, cz) != ground
                    || layout.entranceAt(cx, cz) != LavaArenaEntrance.OPEN || layout.isLava(cx, cz)
                    || layout.valleyWater().isDeck(cx, cz) || layout.isCaveHill(cx, cz)
                    || solid(cx, ground, cz, ground) != Blocks.SAND) {
                return null;
            }
        }
        return alongX ? Direction.Axis.X : Direction.Axis.Z;
    }

    /** Returns whether the driftwood of a column's cell is stripped of its bark, the same for all its logs. */
    private boolean isStripped(int x, int z) {
        return Math.floorMod(layout.hash(Math.floorDiv(x, DRIFT_CELL), Math.floorDiv(z, DRIFT_CELL), 34), 100)
                < DRIFT_STRIPPED_PERCENT;
    }
}
