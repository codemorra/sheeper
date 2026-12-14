package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.block.ArenaBarrierBlock;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the lightning arena's layouts share on the {@link BasinArenaTemplate}: water as their fluid, the lightning
 * portal and barrier, the mossy portal cave at floor level and the reported water shortfall.
 */
abstract class LightningBasinTemplate extends BasinArenaTemplate {
    /** Share of the interior that the clearing around the stone circle covers, in percent (test value). */
    static final int CLEARING_PERCENT = 12;

    protected static final Block[] MOSSY = { Blocks.MOSSY_COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.MOSS_BLOCK,
            Blocks.STONE, Blocks.COBBLESTONE };

    LightningBasinTemplate(ResourceLocation id, LavaArenaLayout layout) {
        super(id, layout);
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
     * Returns the block of the floor-level portal cave at or below its floor or in its rock where it touches the cave's
     * air, or null elsewhere: mossy rock, as the cave of every lightning layout.
     */
    protected Block caveRock(int x, int y, int z, long roll) {
        byte entrance = layout.entranceAt(x, z);
        int caveFloor = layout.entrance().caveFloor();
        if (entrance == LavaArenaEntrance.CAVE && y <= caveFloor) {
            return y >= caveFloor - 1 ? pick(MOSSY, roll) : Blocks.STONE;
        }
        boolean cave = entrance == LavaArenaEntrance.CAVE || entrance == LavaArenaEntrance.CAVE_ROCK;
        return cave && touchesCaveAir(x, y, z) ? pick(MOSSY, roll) : null;
    }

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

    /** Dirt below the top three blocks of soil, stone deeper down. */
    protected static Block soil(int y, int top) {
        return y >= top - 3 ? Blocks.DIRT : Blocks.STONE;
    }

    private boolean touchesCaveAir(int x, int y, int z) {
        LavaArenaEntrance cave = layout.entrance();
        return cave.isCaveAir(x + 1, y, z) || cave.isCaveAir(x - 1, y, z) || cave.isCaveAir(x, y + 1, z)
                || cave.isCaveAir(x, y - 1, z) || cave.isCaveAir(x, y, z + 1) || cave.isCaveAir(x, y, z - 1);
    }
}
