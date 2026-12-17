package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.block.ArenaBarrierBlock;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WallSide;

/**
 * The lightning arena's rainbow layout: the forest's valley built of arena wool in large colour patches, its floor on
 * the island's three levels one block apart with a lake and rivers inland, ringed by plateaus that rise in a cliff at
 * the rim, with the wall behind them up to a crest above the ceiling. Barrier blocks stand on the plateaus' edge up to
 * the ceiling, but for the leaves of plateau crowns reaching into their plane, so visitors stay on the floor; the
 * portal hall lies in the wall behind the plateaus, reached through a cut in the ring. Bridges are wool slabs, stairs
 * and walls; the hall and the portal's barrier are the rainbow layouts' own, and the whole arena lies in their
 * lightning biome.
 * <p>
 * Its contents follow the forest's, of wool: a stone circle on the clearing whose monoliths are concrete in
 * rainbow bands from their foot ({@link ValleyStoneCircle}); trees with brown trunks and round crowns of one colour
 * each on the floor and on the plateaus, among fallen brown logs with carpet on them ({@link ValleyForest}); small
 * stones of one colour each on the floor; one or two outcrops in rainbow bands ({@link ValleyOutcrops}); and flowers
 * where the forest grows grass, tall ones where it grows tall grass.
 */
final class LightningRainbowTemplate extends LightningBasinTemplate {
    private static final Block[] FLOWERS = { Blocks.DANDELION, Blocks.POPPY, Blocks.BLUE_ORCHID, Blocks.ALLIUM,
            Blocks.AZURE_BLUET, Blocks.RED_TULIP, Blocks.ORANGE_TULIP, Blocks.WHITE_TULIP, Blocks.PINK_TULIP,
            Blocks.OXEYE_DAISY, Blocks.CORNFLOWER, Blocks.LILY_OF_THE_VALLEY };
    private static final Block[] TALL_FLOWERS = { Blocks.SUNFLOWER, Blocks.LILAC, Blocks.ROSE_BUSH, Blocks.PEONY };
    /** Share of fallen log blocks with a carpet on top, in percent, as the forest's moss (test value). */
    private static final int LOG_CARPET_PERCENT = 40;

    private final ValleyStoneCircle circle;
    private final ValleyForest forest;
    private final ValleyOutcrops outcrops;

    /**
     * @param waterPercent share of the interior outside the clearing for rivers and the lake, in percent
     * @param seed the arena seed
     */
    LightningRainbowTemplate(int area, int waterPercent, long seed) {
        super(LightningArenaVariant.RAINBOW.templateId(), new LavaArenaLayout(LightningArenaVariant.RAINBOW.skeleton(),
                area, new LavaTerrain(CLEARING_PERCENT, waterPercent, true, true, false, 0),
                LightningArenaVariant.RAINBOW.generationSeed(seed), LightningArenaVariant.RAINBOW.features()));
        long generationSeed = LightningArenaVariant.RAINBOW.generationSeed(seed);
        circle = new ValleyStoneCircle(layout, (x, z) -> layout.isCraterLake(x, z)
                && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN && !layout.valleyWater().isDeck(x, z),
                generationSeed);
        forest = new ValleyForest(layout, this::isForestFloor, this::isClearing, generationSeed,
                ValleyForest.Kind.ROUND);
        outcrops = new ValleyOutcrops(layout, forest, (x, z) -> isClearing(x, z) || stoneHeight(x, z) > 0,
                generationSeed);
    }

    /**
     * Returns whether a tree may grow on a column: anywhere on the plateaus off the barrier's columns, and on the
     * floor without a small stone.
     */
    private boolean isForestFloor(int x, int z) {
        return !layout.isRingBarrier(x, z) && (layout.mountainDepth(x, z) > 0 || stoneHeight(x, z) == 0);
    }

    private boolean isClearing(int x, int z) {
        return circle.isClearing(x, z);
    }

    /**
     * Barrier blocks above the columns along the ring's edge, up to the ceiling, but where a plateau tree's crown
     * reaches into the barrier's plane, whose leaves close it as well; otherwise as the valley places it.
     */
    @Override
    public BlockState blockAt(int x, int y, int z) {
        if (layout.isRingBarrier(x, z) && y > layout.groundAt(x, z) && y <= ArenaBoundary.CEILING
                && forest.leavesTrunk(x, y, z) < 0) {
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
     * Wool everywhere: the hall in its style, the outcrops' flush blocks in their lowest band, otherwise the land, the
     * water's beds and the bridges' banks, whose deck is wool too, in patches.
     */
    @Override
    protected Block solid(int x, int y, int z, int ground) {
        Block hall = caveRock(x, y, z, 0);
        if (hall != null) {
            return hall;
        }
        // Without the outcrops, while the forest asks for the floor, no column holds one.
        if (outcrops != null && outcrops.isRock(x, z) && y == ground) {
            return ArenaColors.wool(ArenaColors.band(0, 1));
        }
        return rainbowWool(x, y, z);
    }

    /**
     * Bridges with their railings and torches, the trees and fallen logs, the stone circle on the clearing, the
     * outcrops, small stones on the floor outside the clearing and flowers on the floor and the plateaus.
     */
    @Override
    protected BlockState decoration(int x, int y, int z, int ground) {
        BlockState bridge = bridge(x, y, z);
        if (bridge != null) {
            return bridge;
        }
        if (forest.isTrunk(x, z) && y <= forest.trunkTop(x, z)) {
            return ArenaColors.wool(DyeColor.BROWN).defaultBlockState();
        }
        int trunk = forest.leavesTrunk(x, y, z);
        if (trunk >= 0) {
            long roll = layout.hash(trunk / layout.width(), trunk % layout.width(), 36);
            return ArenaColors.wool(ArenaColors.RAINBOW[(int) Math.floorMod(roll, ArenaColors.RAINBOW.length)])
                    .defaultBlockState();
        }
        if (forest.isLog(x, z) && y == ground + 1) {
            return ArenaColors.wool(DyeColor.BROWN).defaultBlockState();
        }
        if (forest.isLog(x, z) && y == ground + 2
                && Math.floorMod(layout.hash(x, z, 27), 100) < LOG_CARPET_PERCENT) {
            return ArenaColors.carpet(rainbowColor(x, y, z)).defaultBlockState();
        }
        if (y > ground && y - ground <= circle.heightAt(x, z)) {
            return ArenaColors.concrete(ArenaColors.band(y - ground - 1, 1)).defaultBlockState();
        }
        if (y > ground && y - ground <= outcrops.heightAt(x, z)) {
            return ArenaColors.wool(ArenaColors.band(y - ground, 1)).defaultBlockState();
        }
        boolean plateau = layout.isRingPlateau(x, z);
        if (y <= ground || y > ground + 2 || layout.entranceAt(x, z) != LavaArenaEntrance.OPEN
                || layout.mountainDepth(x, z) > 0 && !plateau || layout.isLava(x, z)
                || layout.valleyWater().isDeck(x, z)) {
            return null;
        }
        int stone = isClearing(x, z) || plateau ? 0 : stoneHeight(x, z);
        if (y - ground <= stone) {
            return ArenaColors.wool(stoneColor(x, y, z)).defaultBlockState();
        }
        if (stone > 0 || circle.heightAt(x, z) > 0 || forest.isLog(x, z) || forest.isTrunk(x, z)
                || outcrops.isRock(x, z)) {
            return null;
        }
        return flower(x, y, z, ground, isClearing(x, z));
    }

    /**
     * Returns a small stone's colour: one per floor cell, as the forest places one stone per cell, never the colour of
     * the floor's patch around it, so it stands out.
     */
    private DyeColor stoneColor(int x, int y, int z) {
        long roll = layout.hash(Math.floorDiv(x, STONE_CELL), Math.floorDiv(z, STONE_CELL), 37);
        int cell = (int) Math.floorMod(roll, ArenaColors.RAINBOW.length);
        DyeColor color = ArenaColors.RAINBOW[cell];
        return color == rainbowColor(x, y - 1, z) ? ArenaColors.RAINBOW[(cell + 1) % ArenaColors.RAINBOW.length]
                : color;
    }

    /**
     * Returns a flower where the forest grows a plant, or null: a tall flower in place of tall grass, otherwise one of
     * the small flowers, each column its own kind so they mix.
     */
    private BlockState flower(int x, int y, int z, int ground, boolean clearing) {
        BlockState plant = plant(x, y, z, ground, clearing, false, FLOWERS);
        if (plant == null) {
            return null;
        }
        if (plant.hasProperty(DoublePlantBlock.HALF)) {
            return pick(TALL_FLOWERS, layout.hash(x, z, 38)).defaultBlockState().setValue(DoublePlantBlock.HALF,
                    plant.getValue(DoublePlantBlock.HALF));
        }
        return pick(FLOWERS, layout.hash(x, z, 39)).defaultBlockState();
    }
}
