package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.block.ArenaBarrierBlock;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The water arena's rainbow layout: the grotto's cave built of arena wool. Walls, ceiling, floor, the portal temple and
 * its frame lie in large colour patches; pillars, boulders, stalactites and stalagmites in stacked rainbow bands, the
 * dripping forms ending in a wool wall as their tip. Seagrass and kelp do not grow; glow lichen, glow berries, sea
 * pickles, the sea lanterns around the exit, the portal and its white barrier stay, and the whole arena lies in the
 * rainbow layouts' biome, whose water is bluer than the grotto's.
 */
final class WaterRainbowTemplate extends WaterGrottoTemplate {
    /** Blocks per band of a pillar. */
    private static final int PILLAR_BAND = 2;

    /**
     * @param area the interior's target area
     * @param depth blocks from the water surface down to the deepest point of the cave's floor
     * @param ventPercent the air vent density in percent of the highest sensible density
     * @param seed the arena seed
     */
    WaterRainbowTemplate(int area, int depth, int ventPercent, long seed) {
        super(WaterArenaVariant.RAINBOW, area, depth, ventPercent, seed);
    }

    @Override
    protected Block mountainRock(int x, int y, int z) {
        return rainbowWool(x, y, z);
    }

    @Override
    protected Block floorBlock(int x, int y, int z) {
        return rainbowWool(x, y, z);
    }

    @Override
    protected Block boulder(int x, int y, int z, int up) {
        return ArenaColors.wool(ArenaColors.band(up, 1));
    }

    @Override
    protected Block stalactiteRoot(int x, int y, int z) {
        return rainbowWool(x, y, z);
    }

    @Override
    protected Block pillar(int x, int y, int z, int up) {
        return ArenaColors.wool(ArenaColors.band(up, PILLAR_BAND));
    }

    @Override
    protected boolean hasPlants() {
        return false;
    }

    /** A wool post in rainbow bands from its root, its tip a wool wall; waterlogged under water. */
    @Override
    protected BlockState dripstone(Direction tip, int fromRoot, int length, boolean water) {
        if (fromRoot < length - 1) {
            return ArenaColors.wool(ArenaColors.band(fromRoot, 1)).defaultBlockState();
        }
        return ModBlocks.getArenaWoolWall(ArenaColors.band(fromRoot, 1)).defaultBlockState()
                .setValue(BlockStateProperties.WATERLOGGED, water);
    }

    @Override
    protected Block portalFrame(int x, int y, int z) {
        return rainbowWool(x, y, z);
    }

    @Override
    protected Block stairs(int x, int y, int z) {
        return ModBlocks.getArenaWoolStairs(rainbowColor(x, y, z));
    }

    @Override
    protected Block railingWall(int x, int y, int z) {
        return ModBlocks.getArenaWoolWall(rainbowColor(x, y, z));
    }

    @Override
    protected ArenaBarrierBlock.Element barrierElement() {
        return ArenaBarrierBlock.Element.RAINBOW;
    }

    @Override
    protected PortalTempleStyle templeStyle() {
        return PortalTempleStyle.RAINBOW;
    }
}
