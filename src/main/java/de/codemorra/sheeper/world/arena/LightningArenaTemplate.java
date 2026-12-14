package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.block.ArenaBarrierBlock;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The materials of the lightning arena's forest layout on the shared {@link BasinArenaTemplate}: an alpine valley in
 * the lava mountains' basin, its floor on three {@link ValleyTerraces levels}. In the crater lake's place a grassy
 * clearing surrounds a stone circle on a level plateau; {@link ValleyWater} lays rivers with wooden bridges and a lake
 * flush with the floor's levels, fed by waterfalls and cascading between levels; the mountains rise steeply, stone with grass
 * on low gentle slopes and snow that covers the higher steps and whitens the peaks; a ring of monoliths stands on the
 * clearing ({@link ValleyStoneCircle}), small stones lie scattered on the valley floor, one or two rock outcrops stand
 * where the forest leaves room ({@link ValleyOutcrops}) and the portal cave opens at floor level.
 */
final class LightningArenaTemplate extends BasinArenaTemplate {
    /** Share of the interior that the clearing covers, in percent (test value). */
    static final int CLEARING_PERCENT = 12;
    /** Lowest snow line, on the mountains' inner edge (test value). */
    static final int SNOW_LINE = LavaArenaLayout.FLOOR + 34;
    /** How far the snow line rises towards the outer mountains, in blocks (test value). */
    private static final int SNOW_LINE_RISE = 10;
    /** How far the snow line wanders up and down along the range, in blocks (test value). */
    private static final int SNOW_LINE_WANDER = 6;
    /** Mountain columns this far above the snow line are peaks, white all over (test value). */
    private static final int PEAK_ABOVE_SNOW_LINE = 8;
    /** Gentle slopes carry grass only this far below the snow line, in blocks (test value). */
    private static final int GRASS_BELOW_SNOW = 4;
    /** Side of the floor cells that hold at most one small stone each, in blocks (test value). */
    private static final int STONE_CELL = 11;
    /** Share of floor cells with a small stone, in percent (test value). */
    private static final int STONE_PERCENT = 20;
    /** Share of grass floor columns that carry grass or a fern, in thousandths (test value). */
    private static final int PLANT_PER_MILLE = 120;
    /** Meadows cover the ground where the meadow noise exceeds this value; their plants grow denser (test values). */
    private static final double MEADOW_FROM = 0.6;
    private static final int MEADOW_PER_MILLE = 420;
    /** Share of meadow plants outside the clearing that grow two blocks tall, in percent (test value). */
    private static final int TALL_PERCENT = 30;
    /** Flower patches cover the ground where the flower noise exceeds this value (test values). */
    private static final double FLOWERS_FROM = 0.68;
    private static final int FLOWERS_PER_MILLE = 300;
    /** Share of the short plants outside the flower patches that are flowers, in percent (test value). */
    private static final int SCATTERED_FLOWER_PERCENT = 12;
    /**
     * Podzol around a trunk: at this share on the trunk's column, falling off evenly to none at the reach, so the
     * patches fray out round (test values).
     */
    private static final int PODZOL_PERCENT = 90;
    private static final double PODZOL_REACH = 3;
    /** Share of podzol columns under the leaves that carry a mushroom, in percent (test value). */
    private static final int MUSHROOM_PERCENT = 8;
    /** Share of fallen log blocks with a moss carpet on top, in percent (test value). */
    private static final int LOG_MOSS_PERCENT = 40;
    /** Lily pads float where the lily noise exceeds this value, on this share of those lake columns (test values). */
    private static final double LILY_FROM = 0.6;
    private static final int LILY_PERCENT = 35;

    private final ValleyForest forest;
    private final ValleyStoneCircle circle;
    private final ValleyOutcrops outcrops;

    private static final Block[] ROCK = { Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.STONE,
            Blocks.ANDESITE, Blocks.ANDESITE, Blocks.COBBLESTONE };
    private static final Block[] FLOOR = { Blocks.GRASS_BLOCK, Blocks.GRASS_BLOCK, Blocks.GRASS_BLOCK,
            Blocks.GRASS_BLOCK, Blocks.GRASS_BLOCK, Blocks.GRASS_BLOCK, Blocks.GRASS_BLOCK, Blocks.GRASS_BLOCK,
            Blocks.GRASS_BLOCK, Blocks.GRASS_BLOCK, Blocks.GRASS_BLOCK, Blocks.GRASS_BLOCK, Blocks.PODZOL,
            Blocks.COARSE_DIRT };
    private static final Block[] FOOT = { Blocks.GRASS_BLOCK, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT,
            Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE };
    private static final Block[] BED = { Blocks.GRAVEL, Blocks.GRAVEL, Blocks.CLAY, Blocks.DIRT };
    private static final Block[] STONE = { Blocks.MOSSY_COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE,
            Blocks.STONE, Blocks.ANDESITE };
    private static final Block[] FLOWERS = { Blocks.CORNFLOWER, Blocks.AZURE_BLUET, Blocks.OXEYE_DAISY,
            Blocks.DANDELION, Blocks.POPPY, Blocks.LILY_OF_THE_VALLEY };
    private static final Block[] MONOLITH = { Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.ANDESITE,
            Blocks.ANDESITE, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE };
    private static final Block[] OUTCROP = { Blocks.STONE, Blocks.STONE, Blocks.ANDESITE, Blocks.ANDESITE,
            Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE };
    private static final Block[] MOSSY = { Blocks.MOSSY_COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.MOSS_BLOCK,
            Blocks.STONE, Blocks.COBBLESTONE };

    /**
     * @param waterPercent share of the interior outside the clearing for rivers and the lake, in percent
     * @param seed the arena seed
     */
    LightningArenaTemplate(LightningArenaVariant variant, int area, int waterPercent, long seed) {
        super(variant.templateId(), new LavaArenaLayout(LavaArenaVariant.MOUNTAINS, area,
                new LavaTerrain(CLEARING_PERCENT, waterPercent, true, true, false, 0), variant.generationSeed(seed),
                BasinFeatures.VALLEY));
        circle = new ValleyStoneCircle(layout, (x, z) -> layout.isCraterLake(x, z)
                && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN && !layout.valleyWater().isDeck(x, z),
                variant.generationSeed(seed));
        forest = new ValleyForest(layout, this::isForestFloor, this::isClearing, variant.generationSeed(seed));
        outcrops = new ValleyOutcrops(layout, forest, (x, z) -> isClearing(x, z) || stoneHeight(x, z) > 0,
                variant.generationSeed(seed));
    }

    /** Returns how many requested water columns found no room; 0 if the water share was met. */
    int waterShortfall() {
        return layout.valleyWater().shortfall();
    }

    /** Returns whether a column's top block is soil that a spruce grows on, without a floor stone. */
    private boolean isForestFloor(int x, int z) {
        int ground = layout.groundAt(x, z);
        Block top = solid(x, ground, z, ground);
        boolean soil = top == Blocks.GRASS_BLOCK || top == Blocks.PODZOL || top == Blocks.COARSE_DIRT;
        return soil && (layout.mountainDepth(x, z) > 0 || isClearing(x, z) || stoneHeight(x, z) == 0);
    }

    /**
     * Returns whether a column belongs to the clearing around the stone circle, on the level floor in the crater lake's
     * place.
     */
    boolean isClearing(int x, int z) {
        return circle.isClearing(x, z);
    }

    @Override
    protected BlockState fluid() {
        return Blocks.WATER.defaultBlockState();
    }

    @Override
    protected ArenaPortalBlock.Type portalType() {
        return ArenaPortalBlock.Type.LIGHTNING;
    }

    @Override
    protected ArenaBarrierBlock.Element barrierElement() {
        return ArenaBarrierBlock.Element.LIGHTNING;
    }

    @Override
    protected Block portalFrame() {
        return Blocks.MOSSY_COBBLESTONE;
    }

    @Override
    protected Block stairs() {
        return Blocks.STONE_BRICK_STAIRS;
    }

    @Override
    protected Block railingWall() {
        return Blocks.MOSSY_STONE_BRICK_WALL;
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
        if (isClearing(x, z)) {
            return y == ground ? Blocks.GRASS_BLOCK : soil(y, ground);
        }
        ValleyWater water = layout.valleyWater();
        if (water.isDeck(x, z) && !layout.isLava(x, z)) {
            // A bridge on a bank or on ground between two arms: the deck covers the ground or replaces its top.
            if (y == water.deck(x, z)) {
                return Blocks.SPRUCE_PLANKS;
            }
            // Grass where a worn bridge leaves the bank open.
            return y == ground && water.part(x, z) == ValleyWater.Part.NONE ? Blocks.GRASS_BLOCK
                    : y == ground ? Blocks.DIRT : soil(y, ground);
        }
        if (layout.isLava(x, z)) {
            return y >= ground - 1 ? pick(BED, roll) : Blocks.STONE;
        }
        // Without the outcrops, while the forest asks for the floor, no column holds one.
        if (outcrops != null && outcrops.isRock(x, z) && y == ground) {
            return pick(OUTCROP, roll);
        }
        byte entrance = layout.entranceAt(x, z);
        int caveFloor = layout.entrance().caveFloor();
        if (entrance == LavaArenaEntrance.CAVE && y <= caveFloor) {
            return y >= caveFloor - 1 ? pick(MOSSY, roll) : Blocks.STONE;
        }
        boolean cave = entrance == LavaArenaEntrance.CAVE || entrance == LavaArenaEntrance.CAVE_ROCK;
        if (cave && touchesCaveAir(x, y, z)) {
            return pick(MOSSY, roll);
        }
        // Above the cave the mountain keeps its surface, so the cave leaves no bare patch among the snow.
        if (!cave && entrance != LavaArenaEntrance.OPEN && entrance != LavaArenaEntrance.APRON) {
            // Terrace, landings, worn steps and the railing's base.
            return y == ground ? Blocks.STONE_BRICKS : Blocks.STONE;
        }
        if (layout.isCaveHill(x, z) && layout.mountainDepth(x, z) < layout.footWidth(x, z)) {
            // The rock around the cave where it stands out into the valley or on the foot: grass only on level spots.
            if (y >= ground - 1 && ground < snowLine(x, z, layout.mountainDepth(x, z)) && isGentle(x, z, ground)) {
                return y == ground ? Blocks.GRASS_BLOCK : Blocks.DIRT;
            }
            return y >= ground - 1 ? pick(MOSSY, roll) : mountainRock(x, y, z);
        }
        if (layout.falls().isFall(x, z)) {
            // The groove's bed below the waterfall.
            return y >= ground - 1 ? Blocks.MOSSY_COBBLESTONE : mountainRock(x, y, z);
        }
        if (layout.forms().isBridge(x, z)) {
            // Cobble stands out from the grass, so crossings are easy to spot.
            return y >= ground - 1 ? Blocks.COBBLESTONE : Blocks.STONE;
        }
        float depth = layout.mountainDepth(x, z);
        if (depth > 0) {
            int snowLine = snowLine(x, z, depth);
            if (ground >= snowLine && y >= snowBottom(x, z, ground, snowLine)) {
                return Blocks.SNOW_BLOCK;
            }
            if (depth < layout.footWidth(x, z)) {
                return y == ground ? pick(FOOT, roll) : y >= ground - 2 ? Blocks.DIRT : mountainRock(x, y, z);
            }
            if (y >= ground - 2 && ground < snowLine - GRASS_BELOW_SNOW && isGentle(x, z, ground)) {
                return y == ground ? Blocks.GRASS_BLOCK : Blocks.DIRT;
            }
            return mountainRock(x, y, z);
        }
        return y == ground ? floorTop(x, z, roll) : soil(y, ground);
    }

    /** Returns the top block of the valley floor: mostly podzol close to the trunks, otherwise mixed soil. */
    private Block floorTop(int x, int z, long roll) {
        // Without the forest, while the forest itself asks for the floor, every column has its mixed soil.
        double toTrunk = forest == null ? -1 : forest.trunkDistance(x, z);
        if (toTrunk >= 0 && toTrunk < PODZOL_REACH && Math.floorMod(layout.hash(x, z, 26), 100)
                < PODZOL_PERCENT * (1 - toTrunk / PODZOL_REACH)) {
            return Blocks.PODZOL;
        }
        return pick(FLOOR, roll);
    }

    /**
     * Bridges with their railings and torches, the spruces and fallen logs, the stone circle on the clearing, small
     * stones on the valley floor outside the clearing, plants and flowers on the grass, mushrooms on the podzol under the
     * spruces, lily pads on the lake.
     */
    @Override
    protected BlockState decoration(int x, int y, int z, int ground) {
        ValleyWater water = layout.valleyWater();
        int deck = water.isDeck(x, z) ? water.deck(x, z) : Integer.MIN_VALUE;
        if (y == deck) {
            Direction facing = Direction.fromNormal(water.facingX(x, z), 0, water.facingZ(x, z));
            return switch (water.part(x, z)) {
                case NONE -> Blocks.AIR.defaultBlockState();
                case POST -> Blocks.SPRUCE_PLANKS.defaultBlockState();
                case STEP -> Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing);
                case EDGE -> Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing)
                        .setValue(StairBlock.HALF, Half.TOP);
                case SLAB -> Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
            };
        }
        if (y == deck + 2 && water.hasTorch(x, z) && water.isRail(x, z)) {
            return Blocks.TORCH.defaultBlockState();
        }
        if (forest.isTrunk(x, z) && y <= forest.trunkTop(x, z)) {
            return Blocks.SPRUCE_LOG.defaultBlockState();
        }
        if (forest.isLeaves(x, y, z)) {
            return Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        }
        if (forest.isLog(x, z) && y == ground + 1) {
            return Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS,
                    forest.isLogAlongX(x, z) ? Direction.Axis.X : Direction.Axis.Z);
        }
        if (forest.isLog(x, z) && y == ground + 2 && Math.floorMod(layout.hash(x, z, 27), 100) < LOG_MOSS_PERCENT) {
            return Blocks.MOSS_CARPET.defaultBlockState();
        }
        if (y - ground <= circle.heightAt(x, z)) {
            return pick(MONOLITH, layout.hash(x ^ (y << 20), z, 25)).defaultBlockState();
        }
        if (y > ground && y - ground <= outcrops.heightAt(x, z)) {
            return pick(OUTCROP, layout.hash(x ^ (y << 20), z, 32)).defaultBlockState();
        }
        if (y == deck + 1 && water.isRail(x, z)) {
            return Blocks.SPRUCE_FENCE.defaultBlockState()
                    .setValue(FenceBlock.NORTH, water.isRail(x, z - 1))
                    .setValue(FenceBlock.SOUTH, water.isRail(x, z + 1))
                    .setValue(FenceBlock.WEST, water.isRail(x - 1, z))
                    .setValue(FenceBlock.EAST, water.isRail(x + 1, z));
        }
        if (water.isLake(x, z)) {
            // No lily pad where water cascades into the lake.
            return isLilyPad(x, z) && y == layout.lavaTopAt(x, z) + 1 && layout.cascadeTopAt(x, z) == y - 1
                    ? Blocks.LILY_PAD.defaultBlockState() : null;
        }
        if (y <= ground || y > ground + 2 || layout.entranceAt(x, z) != LavaArenaEntrance.OPEN
                || layout.mountainDepth(x, z) > 0 || layout.isLava(x, z) || water.isDeck(x, z)) {
            return null;
        }
        Block top = solid(x, ground, z, ground);
        int stone = isClearing(x, z) ? 0 : stoneHeight(x, z);
        if (top == Blocks.GRASS_BLOCK && y - ground <= stone) {
            return pick(STONE, layout.hash(x ^ (y << 20), z, 21)).defaultBlockState();
        }
        if (stone > 0 || circle.heightAt(x, z) > 0 || forest.isLog(x, z) || forest.isTrunk(x, z)
                || outcrops.isRock(x, z)) {
            return null;
        }
        if (top == Blocks.PODZOL) {
            return y == ground + 1 ? mushroom(x, z) : null;
        }
        return top == Blocks.GRASS_BLOCK ? plant(x, y, z, ground) : null;
    }

    /**
     * Returns the plant of a grass column at a height, or null: denser flowers in their patches and some scattered
     * everywhere, each column its own kind so they mix; denser grass and ferns on meadows, partly two blocks tall outside
     * the clearing; sparse grass and ferns elsewhere.
     */
    private BlockState plant(int x, int y, int z, int ground) {
        boolean flowers = layout.noise(64, x / 7.0, z / 7.0) > FLOWERS_FROM;
        boolean meadow = layout.noise(63, x / 9.0, z / 9.0) > MEADOW_FROM;
        long roll = Math.floorMod(layout.hash(x, z, 24), 1000);
        if (roll >= (flowers ? FLOWERS_PER_MILLE : meadow ? MEADOW_PER_MILLE : PLANT_PER_MILLE)) {
            return null;
        }
        boolean fern = roll % 3 == 0;
        // Tall plants stay off the clearing and sparse, so they hide no mobs on the open ground.
        boolean tall = !flowers && meadow && !isClearing(x, z)
                && Math.floorMod(layout.hash(x, z, 29), 100) < TALL_PERCENT;
        if (tall) {
            Block block = fern ? Blocks.LARGE_FERN : Blocks.TALL_GRASS;
            return block.defaultBlockState().setValue(DoublePlantBlock.HALF,
                    y == ground + 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
        }
        if (y != ground + 1) {
            return null;
        }
        long flower = Math.floorMod(layout.hash(x, z, 30), 100L * FLOWERS.length);
        if (flowers ? roll % 4 != 0 : flower / FLOWERS.length < SCATTERED_FLOWER_PERCENT) {
            return pick(FLOWERS, flower % FLOWERS.length).defaultBlockState();
        }
        return fern ? Blocks.FERN.defaultBlockState() : Blocks.GRASS.defaultBlockState();
    }

    /** Returns a brown or red mushroom on a podzol column under the leaves, or null. */
    private BlockState mushroom(int x, int z) {
        long roll = Math.floorMod(layout.hash(x, z, 28), 300);
        if (forest.trunkDistance(x, z) < 1 || roll % 100 >= MUSHROOM_PERCENT) {
            return null;
        }
        return roll / 100 == 0 ? Blocks.RED_MUSHROOM.defaultBlockState() : Blocks.BROWN_MUSHROOM.defaultBlockState();
    }

    /** Returns whether a lily pad floats on a lake column. */
    private boolean isLilyPad(int x, int z) {
        return !layout.falls().isFall(x, z) && layout.noise(66, x / 6.0, z / 6.0) > LILY_FROM
                && Math.floorMod(layout.hash(x, z, 31), 100) < LILY_PERCENT;
    }

    @Override
    public ResourceKey<Biome> biomeAt(int x, int y, int z) {
        return ArenaBiomes.LIGHTNING;
    }

    /**
     * Returns the height of the small stone on a floor column, 0 without one. Each floor cell holds at most one stone:
     * a block or two high, sometimes with a lower block beside it.
     */
    private int stoneHeight(int x, int z) {
        int cellX = Math.floorDiv(x, STONE_CELL);
        int cellZ = Math.floorDiv(z, STONE_CELL);
        long roll = layout.hash(cellX, cellZ, 22);
        if (Math.floorMod(roll, 100) >= STONE_PERCENT) {
            return 0;
        }
        // Keep the stone off the cell's edge so stones of neighboring cells never touch.
        int centerX = cellX * STONE_CELL + 1 + (int) Math.floorMod(roll >> 8, STONE_CELL - 2);
        int centerZ = cellZ * STONE_CELL + 1 + (int) Math.floorMod(roll >> 16, STONE_CELL - 2);
        if (x == centerX && z == centerZ) {
            return 1 + (int) Math.floorMod(roll >> 24, 2);
        }
        int side = (int) Math.floorMod(roll >> 28, 6);
        int[][] steps = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        return side < steps.length && x == centerX + steps[side][0] && z == centerZ + steps[side][1] ? 1 : 0;
    }

    /**
     * Returns the snow line at a mountain column: lowest on the inner edge, so the peaks facing the arena wear snow
     * down to their middle heights, rising towards the outer mountains. It wanders up and down along the range, so
     * the snow does not end at one height.
     */
    private int snowLine(int x, int z, float depth) {
        double wander = (layout.noise(60, x / 12.0, z / 12.0) - 0.5) * 2 * SNOW_LINE_WANDER;
        return SNOW_LINE + (int) Math.min(SNOW_LINE_RISE, depth * 0.4f) + (int) Math.round(wander)
                + (int) Math.floorMod(layout.hash(x, z, 23), 3) - 1;
    }

    /**
     * Returns the lowest snow block of a mountain column at or above the snow line: the snow reaches deeper the higher
     * the column lies, so the faces of the upper steps are white too, and on the peaks it covers the whole face down to
     * the lowest neighbor.
     */
    private int snowBottom(int x, int z, int ground, int snowLine) {
        if (ground < snowLine + PEAK_ABOVE_SNOW_LINE) {
            return ground - (ground - snowLine) / 2;
        }
        int lowest = ground;
        for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
            int nx = x + step[0];
            int nz = z + step[1];
            if (nx >= 0 && nz >= 0 && nx < layout.width() && nz < layout.width()) {
                lowest = Math.min(lowest, layout.groundAt(nx, nz));
            }
        }
        return Math.min(ground, lowest + 1);
    }

    /** Dirt below the top three blocks of soil, stone deeper down. */
    private static Block soil(int y, int top) {
        return y >= top - 3 ? Blocks.DIRT : Blocks.STONE;
    }

    /** Returns whether a mountain column rises at most one block above or below its neighbors, so grass can hold. */
    private boolean isGentle(int x, int z, int ground) {
        for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
            int nx = x + step[0];
            int nz = z + step[1];
            if (layout.shape().contains(nx, nz) && Math.abs(layout.groundAt(nx, nz) - ground) > 1) {
                return false;
            }
        }
        return true;
    }

    private boolean touchesCaveAir(int x, int y, int z) {
        LavaArenaEntrance cave = layout.entrance();
        return cave.isCaveAir(x + 1, y, z) || cave.isCaveAir(x - 1, y, z) || cave.isCaveAir(x, y + 1, z)
                || cave.isCaveAir(x, y - 1, z) || cave.isCaveAir(x, y, z + 1) || cave.isCaveAir(x, y, z - 1);
    }
}
