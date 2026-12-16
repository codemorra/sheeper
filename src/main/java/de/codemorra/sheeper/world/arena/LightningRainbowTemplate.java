package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.block.ArenaBarrierBlock;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WallSide;

/**
 * The lightning arena's rainbow layout: the forest's valley built of arena wool in large colour patches, its floor on
 * the island's three levels one block apart with a lake and rivers inland, ringed by plateaus that rise in a cliff at
 * the rim, with the wall behind them up to a crest above the ceiling. Barrier blocks stand on the plateaus' edge up to
 * the ceiling, so visitors stay on the floor; the portal hall lies in the wall behind the plateaus, reached through a
 * cut in the ring. Bridges are wool slabs, stairs and walls; the hall and the portal's barrier are the rainbow
 * layouts' own, and the whole arena lies in their lightning biome.
 */
final class LightningRainbowTemplate extends LightningBasinTemplate {
    /**
     * @param waterPercent share of the interior outside the clearing for rivers and the lake, in percent
     * @param seed the arena seed
     */
    LightningRainbowTemplate(int area, int waterPercent, long seed) {
        super(LightningArenaVariant.RAINBOW.templateId(), new LavaArenaLayout(LightningArenaVariant.RAINBOW.skeleton(),
                area, new LavaTerrain(CLEARING_PERCENT, waterPercent, true, true, false, 0),
                LightningArenaVariant.RAINBOW.generationSeed(seed), LightningArenaVariant.RAINBOW.features()));
    }

    /** Barrier blocks above the columns along the ring's edge, up to the ceiling; otherwise as the valley places it. */
    @Override
    public BlockState blockAt(int x, int y, int z) {
        if (layout.isRingBarrier(x, z) && y > layout.groundAt(x, z) && y <= ArenaBoundary.CEILING) {
            return Blocks.BARRIER.defaultBlockState();
        }
        return super.blockAt(x, y, z);
    }

    @Override
    protected Block planks() {
        return ArenaColors.wool(DyeColor.WHITE);
    }

    @Override
    protected Block woodStairs() {
        return ModBlocks.getArenaWoolStairs(DyeColor.WHITE);
    }

    @Override
    protected Block woodSlab() {
        return ModBlocks.getArenaWoolSlab(DyeColor.WHITE);
    }

    @Override
    protected Block fence() {
        return ModBlocks.getArenaWoolWall(DyeColor.WHITE);
    }

    @Override
    protected Block planks(int x, int y, int z) {
        return rainbowWool(x, y, z);
    }

    @Override
    protected Block woodStairs(int x, int y, int z) {
        return ModBlocks.getArenaWoolStairs(rainbowColor(x, y, z));
    }

    @Override
    protected Block woodSlab(int x, int y, int z) {
        return ModBlocks.getArenaWoolSlab(rainbowColor(x, y, z));
    }

    /** A wool wall, its post standing up wherever the railing does not run straight through. */
    @Override
    protected BlockState bridgeRail(int x, int y, int z, boolean north, boolean south, boolean west, boolean east) {
        boolean straight = north && south && !west && !east || west && east && !north && !south;
        return ModBlocks.getArenaWoolWall(rainbowColor(x, y, z)).defaultBlockState()
                .setValue(WallBlock.UP, !straight)
                .setValue(WallBlock.NORTH_WALL, north ? WallSide.LOW : WallSide.NONE)
                .setValue(WallBlock.SOUTH_WALL, south ? WallSide.LOW : WallSide.NONE)
                .setValue(WallBlock.WEST_WALL, west ? WallSide.LOW : WallSide.NONE)
                .setValue(WallBlock.EAST_WALL, east ? WallSide.LOW : WallSide.NONE);
    }

    @Override
    protected Block portalFrame() {
        return ArenaColors.wool(DyeColor.WHITE);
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
    public ResourceKey<Biome> biomeAt(int x, int y, int z) {
        return ArenaBiomes.LIGHTNING_RAINBOW;
    }

    @Override
    protected Block mountainRock(int x, int y, int z) {
        return rainbowWool(x, y, z);
    }

    @Override
    protected Block fallRoof(int x, int y, int z) {
        return rainbowWool(x, y, z);
    }

    @Override
    protected Block caveRock(int x, int y, int z, long roll) {
        return hallRock(PortalHallStyle.RAINBOW, x, y, z);
    }

    @Override
    protected BlockState caveAir(int x, int y, int z) {
        return hallAir(PortalHallStyle.RAINBOW, x, y, z);
    }

    /**
     * Wool everywhere: the hall in its style, otherwise the land, the water's beds and the bridges' banks, whose deck
     * is wool too, in patches.
     */
    @Override
    protected Block solid(int x, int y, int z, int ground) {
        Block hall = caveRock(x, y, z, 0);
        return hall != null ? hall : rainbowWool(x, y, z);
    }

    /** The bridges with their railings and torches; the valley's contents follow in a later step. */
    @Override
    protected BlockState decoration(int x, int y, int z, int ground) {
        return bridge(x, y, z);
    }
}
