package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.block.ArenaBarrierBlock;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The materials of the lightning arena's forest layout on the shared {@link BasinArenaTemplate}: an alpine valley in
 * the lava mountains' basin. The crater lake's place lies level as a grassy clearing, the side lakes and rivers hold
 * water and the lavafalls become waterfalls; the mountains are stone with grass on low gentle slopes and snow on the
 * peaks, small stones lie scattered on the valley floor and the portal cave opens at floor level.
 */
final class LightningArenaTemplate extends BasinArenaTemplate {
    /** Share of the interior that the clearing covers, in percent (test value). */
    static final int CLEARING_PERCENT = 12;
    /** Lowest snow line, on the mountains' inner edge (test value). */
    static final int SNOW_LINE = LavaArenaLayout.FLOOR + 28;
    /** How far the snow line rises towards the outer mountains, in blocks (test value). */
    private static final int SNOW_LINE_RISE = 16;
    /** Gentle slopes carry grass only this far below the snow line, in blocks (test value). */
    private static final int GRASS_BELOW_SNOW = 4;
    /** Side of the floor cells that hold at most one small stone each, in blocks (test value). */
    private static final int STONE_CELL = 11;
    /** Share of floor cells with a small stone, in percent (test value). */
    private static final int STONE_PERCENT = 20;
    /** Share of grass floor columns that carry grass or a fern, in thousandths (test value). */
    private static final int PLANT_PER_MILLE = 120;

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
    private static final Block[] MOSSY = { Blocks.MOSSY_COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.MOSS_BLOCK,
            Blocks.STONE, Blocks.COBBLESTONE };

    /**
     * @param waterPercent share of the interior outside the clearing for ponds and streams, in percent
     * @param seed the arena seed
     */
    LightningArenaTemplate(LightningArenaVariant variant, int area, int waterPercent, long seed) {
        super(variant.templateId(), new LavaArenaLayout(LavaArenaVariant.MOUNTAINS, area,
                new LavaTerrain(CLEARING_PERCENT, waterPercent, true, true, false, 0), variant.generationSeed(seed),
                BasinFeatures.VALLEY));
    }

    /** Returns whether a column belongs to the clearing, the level floor in the crater lake's place. */
    boolean isClearing(int x, int z) {
        return layout.isCraterLake(x, z);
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
        if (layout.isLava(x, z)) {
            return y >= ground - 1 ? pick(BED, roll) : Blocks.STONE;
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
            if (y == ground && ground >= snowLine) {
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
        return y == ground ? pick(FLOOR, roll) : soil(y, ground);
    }

    /** Small stones on the valley floor outside the clearing, grass and ferns on the grass. */
    @Override
    protected BlockState decoration(int x, int y, int z, int ground) {
        if (y <= ground || y > ground + 2 || layout.entranceAt(x, z) != LavaArenaEntrance.OPEN
                || layout.mountainDepth(x, z) > 0 || solid(x, ground, z, ground) != Blocks.GRASS_BLOCK) {
            return null;
        }
        int stone = isClearing(x, z) ? 0 : stoneHeight(x, z);
        if (y - ground <= stone) {
            return pick(STONE, layout.hash(x ^ (y << 20), z, 21)).defaultBlockState();
        }
        if (y != ground + 1 || stone > 0) {
            return null;
        }
        long roll = layout.hash(x, z, 24) % 1000;
        if (roll >= PLANT_PER_MILLE) {
            return null;
        }
        return roll % 3 == 0 ? Blocks.FERN.defaultBlockState() : Blocks.GRASS.defaultBlockState();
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
     * down to their middle heights, rising towards the outer mountains.
     */
    private int snowLine(int x, int z, float depth) {
        return SNOW_LINE + (int) Math.min(SNOW_LINE_RISE, depth * 0.4f)
                + (int) Math.floorMod(layout.hash(x, z, 23), 3) - 1;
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
