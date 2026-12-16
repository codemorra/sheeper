package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.block.ArenaBarrierBlock;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * What the lightning arena's layouts share on the {@link BasinArenaTemplate}: water as their fluid, the lightning
 * portal and barrier, a built portal cave, the wooden bridges of {@link ValleyWater} in the layout's
 * wood, grass and flowers on the floor and the reported water shortfall.
 */
abstract class LightningBasinTemplate extends BasinArenaTemplate {
    /** Share of the interior that the clearing around the stone circle covers, in percent (test value). */
    static final int CLEARING_PERCENT = 12;

    /** Side of the floor cells that hold at most one small stone each, in blocks (test value). */
    protected static final int STONE_CELL = 11;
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
     * Seagrass grows in the water up to this deep where its noise exceeds the value, on this share of those columns;
     * this share of it grows two blocks tall where the water is deep enough (test values).
     */
    private static final int SEAGRASS_DEPTH = 3;
    private static final double SEAGRASS_FROM = 0.5;
    private static final int SEAGRASS_PERCENT = 45;
    private static final int TALL_SEAGRASS_PERCENT = 30;
    /** The patches of a water bed: noise salts from this one, their feature size and threshold (test values). */
    private static final int BED_PATCH_SALT = 43;
    private static final double BED_PATCH_SCALE = 5;
    private static final double BED_PATCH_FROM = 0.64;
    protected static final Block[] MOSSY = { Blocks.MOSSY_COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.MOSS_BLOCK,
            Blocks.STONE, Blocks.COBBLESTONE };

    LightningBasinTemplate(ResourceLocation id, LavaArenaLayout layout) {
        super(id, layout);
    }

    /**
     * Returns the height of the small stone on a floor column, 0 without one. Each floor cell holds at most one stone:
     * a block or two high, sometimes with a lower block beside it.
     */
    protected int stoneHeight(int x, int z) {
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

    /** Returns the wood of the bridges: planks, stairs, slab and fence. */
    protected abstract Block planks();

    protected abstract Block woodStairs();

    protected abstract Block woodSlab();

    protected abstract Block fence();

    /** Returns the bridge's planks at a block: {@link #planks()} unless a layout varies them. */
    protected Block planks(int x, int y, int z) {
        return planks();
    }

    /** Returns the bridge's stairs at a block: {@link #woodStairs()} unless a layout varies them. */
    protected Block woodStairs(int x, int y, int z) {
        return woodStairs();
    }

    /** Returns the bridge's slab at a block: {@link #woodSlab()} unless a layout varies it. */
    protected Block woodSlab(int x, int y, int z) {
        return woodSlab();
    }

    /**
     * Returns the bridge's railing at a block, joined towards the railing beside it on each side: the layout's
     * {@link #fence()} unless a layout varies it.
     */
    protected BlockState bridgeRail(int x, int y, int z, boolean north, boolean south, boolean west, boolean east) {
        return fence().defaultBlockState().setValue(FenceBlock.NORTH, north).setValue(FenceBlock.SOUTH, south)
                .setValue(FenceBlock.WEST, west).setValue(FenceBlock.EAST, east);
    }

    /**
     * Returns the block of a bridge column on a bank or on ground between two arms, at or below its ground, or null off
     * such columns: the deck covers the ground or replaces its top, and grass shows where a worn bridge leaves the bank
     * open.
     */
    protected Block bridgeGround(int x, int y, int z, int ground) {
        ValleyWater water = layout.valleyWater();
        if (!water.isDeck(x, z) || layout.isLava(x, z)) {
            return null;
        }
        if (y == water.deck(x, z)) {
            return planks(x, y, z);
        }
        return y == ground && water.part(x, z) == ValleyWater.Part.NONE ? Blocks.GRASS_BLOCK
                : y == ground ? Blocks.DIRT : soil(y, ground);
    }

    /** Returns the block of a bridge above the ground: its deck, railing and torches, or null off the bridges. */
    protected BlockState bridge(int x, int y, int z) {
        ValleyWater water = layout.valleyWater();
        if (!water.isDeck(x, z)) {
            return null;
        }
        int deck = water.deck(x, z);
        if (y == deck) {
            Direction facing = Direction.fromNormal(water.facingX(x, z), 0, water.facingZ(x, z));
            return switch (water.part(x, z)) {
                case NONE -> Blocks.AIR.defaultBlockState();
                case POST -> planks(x, y, z).defaultBlockState();
                case STEP -> woodStairs(x, y, z).defaultBlockState().setValue(StairBlock.FACING, facing);
                case EDGE -> woodStairs(x, y, z).defaultBlockState().setValue(StairBlock.FACING, facing)
                        .setValue(StairBlock.HALF, Half.TOP);
                case SLAB -> woodSlab(x, y, z).defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
            };
        }
        if (y == deck + 2 && water.hasTorch(x, z) && water.isRail(x, z)) {
            return torch().defaultBlockState();
        }
        if (y == deck + 1 && water.isRail(x, z)) {
            return bridgeRail(x, y, z, water.isRail(x, z - 1), water.isRail(x, z + 1), water.isRail(x - 1, z),
                    water.isRail(x + 1, z));
        }
        return null;
    }

    /** Returns how many requested water columns found no room; 0 if the water share was met. */
    int waterShortfall() {
        return layout.valleyWater().shortfall();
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
    public ResourceKey<Biome> biomeAt(int x, int y, int z) {
        return ArenaBiomes.LIGHTNING;
    }

    /**
     * Returns the block of the built portal cave at or below its floor or in its rock where it touches the cave's air,
     * or null elsewhere, where the layout's own rock lies.
     */
    protected abstract Block caveRock(int x, int y, int z, long roll);

    /** Returns whether a column rises at most one block above or below its neighbors, so grass can hold. */
    protected boolean isGentle(int x, int z, int ground) {
        for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
            int nx = x + step[0];
            int nz = z + step[1];
            if (layout.shape().contains(nx, nz) && Math.abs(layout.groundAt(nx, nz) - ground) > 1) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns the seagrass of a water column at a height, or null: in patches where the water lies shallow, partly two
     * blocks tall, always below the surface. Kelp grows only in the sea, as in vanilla.
     */
    protected BlockState seagrass(int x, int y, int z, int ground) {
        int depth = layout.lavaTopAt(x, z) - ground;
        // Not in a fall's column, where the water runs rather than stands.
        if (y <= ground || y > layout.lavaTopAt(x, z) || depth > SEAGRASS_DEPTH || layout.falls().isFall(x, z)
                || layout.noise(69, x / 6.0, z / 6.0) <= SEAGRASS_FROM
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
     * Returns the bed of a lake or river at a column, as in vanilla: a base material broken by larger patches of the
     * others, each patch a block of one material across several columns, rather than a different block per column.
     *
     * @param base the material where no patch lies
     * @param patches the patches' materials, the earlier ones taking precedence where patches overlap
     */
    protected Block waterBed(int x, int z, Block base, Block... patches) {
        for (int i = 0; i < patches.length; i++) {
            if (layout.noise(BED_PATCH_SALT + i, x / BED_PATCH_SCALE, z / BED_PATCH_SCALE) > BED_PATCH_FROM) {
                return patches[i];
            }
        }
        return base;
    }

    /** Dirt below the top three blocks of soil, stone deeper down. */
    protected static Block soil(int y, int top) {
        return y >= top - 3 ? Blocks.DIRT : Blocks.STONE;
    }

    /**
     * Returns the plant of a grass column at a height, or null: denser flowers in their patches and some scattered
     * everywhere, each column its own kind so they mix; denser grass, and ferns where they grow, on meadows, partly two
     * blocks tall outside the clearing; sparse grass elsewhere.
     *
     * @param clearing whether the column belongs to the clearing, where no tall plants grow
     * @param ferns whether a third of the grass grows as ferns
     * @param flowers the layout's flowers
     */
    protected BlockState plant(int x, int y, int z, int ground, boolean clearing, boolean ferns, Block[] flowers) {
        boolean patch = layout.noise(64, x / 7.0, z / 7.0) > FLOWERS_FROM;
        boolean meadow = layout.noise(63, x / 9.0, z / 9.0) > MEADOW_FROM;
        long roll = Math.floorMod(layout.hash(x, z, 24), 1000);
        if (roll >= (patch ? FLOWERS_PER_MILLE : meadow ? MEADOW_PER_MILLE : PLANT_PER_MILLE)) {
            return null;
        }
        boolean fern = ferns && roll % 3 == 0;
        // Tall plants stay off the clearing and sparse, so they hide no mobs on the open ground.
        boolean tall = !patch && meadow && !clearing && Math.floorMod(layout.hash(x, z, 29), 100) < TALL_PERCENT;
        if (tall) {
            Block block = fern ? Blocks.LARGE_FERN : Blocks.TALL_GRASS;
            return block.defaultBlockState().setValue(DoublePlantBlock.HALF,
                    y == ground + 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
        }
        if (y != ground + 1) {
            return null;
        }
        long flower = Math.floorMod(layout.hash(x, z, 30), 100L * flowers.length);
        if (patch ? roll % 4 != 0 : flower / flowers.length < SCATTERED_FLOWER_PERCENT) {
            return pick(flowers, flower % flowers.length).defaultBlockState();
        }
        return fern ? Blocks.FERN.defaultBlockState() : Blocks.GRASS.defaultBlockState();
    }
}
