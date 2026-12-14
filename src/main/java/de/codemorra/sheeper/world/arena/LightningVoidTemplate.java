package de.codemorra.sheeper.world.arena;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The materials of the lightning arena's void layout on the shared {@link BasinArenaTemplate}: a devastated plateau
 * above the void with the lava void's structure – a crumbling edge, a jagged underside, floating debris around and
 * above it and the portal cave in a floating rock, joined to the plateau by a rock arch with a railed stairway – in
 * dark rock of deepslate, cobbled deepslate and some tuff. Its grassy floor lies on the forest valley's three
 * {@link ValleyTerraces levels} two blocks apart with their slopes; grass covers a thin soil only away from the edge,
 * so the edge and its crumbling ring show bare rock. {@link ValleyWater} lays a lake inland and rivers with dark oak
 * bridges; a river may run on to the edge and fall over it into the void. On half of the spots where other layouts
 * grow trees stand obsidian pillars ({@link DesertPillars}), intact under a capital of crying obsidian or broken with
 * it fallen beside them, each on a patch of obsidian in the ground; on the other half grow trees with the round crown
 * of an oak or a birch, of acacia leaves, on a dark trunk of spruce or dark oak. A stone circle of obsidian with some
 * crying obsidian stands near the center ({@link ValleyStoneCircle}). The layout's own biome darkens the grass with a
 * brownish tone, the foliage and the water.
 */
final class LightningVoidTemplate extends LightningBasinTemplate {
    /** Dark rock: mostly deepslate, then cobbled deepslate and some tuff (test values). */
    private static final Block[] ROCK = { Blocks.DEEPSLATE, Blocks.DEEPSLATE, Blocks.DEEPSLATE, Blocks.DEEPSLATE,
            Blocks.COBBLED_DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.TUFF };
    /** The portal cave's floor and walls where they touch its air: weathered, without moss. */
    private static final Block[] CAVE = { Blocks.COBBLED_DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.DEEPSLATE,
            Blocks.TUFF };
    /**
     * Soil lies under the grass only this many columns inside the rim, so no soil shows in the edge's face; nearer the
     * edge the grass lies directly on rock (test value).
     */
    private static final float SOIL_FROM_RIM = 3;
    private static final Block[] MONOLITH = { Blocks.OBSIDIAN, Blocks.OBSIDIAN, Blocks.OBSIDIAN, Blocks.OBSIDIAN,
            Blocks.CRYING_OBSIDIAN };

    private final ValleyStoneCircle circle;
    private final DesertPillars stands;

    /**
     * @param area the interior's target area
     * @param waterPercent share of the interior outside the clearing for rivers and the lake, in percent
     * @param seed the arena seed
     */
    LightningVoidTemplate(int area, int waterPercent, long seed) {
        super(LightningArenaVariant.VOID.templateId(), new LavaArenaLayout(LavaArenaVariant.VOID, area,
                new LavaTerrain(CLEARING_PERCENT, waterPercent, true, true, false, 0),
                LightningArenaVariant.VOID.generationSeed(seed), BasinFeatures.VOID_PLATEAU));
        long generationSeed = LightningArenaVariant.VOID.generationSeed(seed);
        circle = new ValleyStoneCircle(layout, (x, z) -> layout.isCraterLake(x, z)
                && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN && !layout.valleyWater().isDeck(x, z),
                generationSeed);
        stands = new DesertPillars(layout, circle::isClearing, (x, z) -> false, generationSeed,
                DesertPillars.Kind.VOID);
    }

    /** Returns the pillars, for the strikes that will hit them and their obsidian patches. */
    DesertPillars pillars() {
        return stands;
    }

    @Override
    protected Block planks() {
        return Blocks.DARK_OAK_PLANKS;
    }

    @Override
    protected Block woodStairs() {
        return Blocks.DARK_OAK_STAIRS;
    }

    @Override
    protected Block woodSlab() {
        return Blocks.DARK_OAK_SLAB;
    }

    @Override
    protected Block fence() {
        return Blocks.DARK_OAK_FENCE;
    }

    @Override
    protected Block portalFrame() {
        return Blocks.CHISELED_DEEPSLATE;
    }

    @Override
    protected Block stairs() {
        return Blocks.COBBLED_DEEPSLATE_STAIRS;
    }

    @Override
    protected Block railingWall() {
        return Blocks.COBBLED_DEEPSLATE_WALL;
    }

    @Override
    public ResourceKey<Biome> biomeAt(int x, int y, int z) {
        return ArenaBiomes.LIGHTNING_VOID;
    }

    @Override
    protected Block mountainRock(int x, int y, int z) {
        return pick(ROCK, layout.hash(x ^ (y << 20), z, 20));
    }

    @Override
    protected Block fallRoof(int x, int y, int z) {
        return mountainRock(x, y, z);
    }

    /** The raised portal cave in the floating rock: weathered dark rock without moss. */
    @Override
    protected Block caveRock(int x, int y, int z, long roll) {
        byte entrance = layout.entranceAt(x, z);
        int caveFloor = layout.entrance().caveFloor();
        if (entrance == LavaArenaEntrance.CAVE && y <= caveFloor) {
            return y >= caveFloor - 1 ? pick(CAVE, roll) : mountainRock(x, y, z);
        }
        return entrance == LavaArenaEntrance.CAVE || entrance == LavaArenaEntrance.CAVE_ROCK
                ? pick(CAVE, roll) : null;
    }

    @Override
    protected Block solid(int x, int y, int z, int ground) {
        long roll = layout.hash(x ^ (y << 20), z, 20);
        Block bridge = bridgeGround(x, y, z, ground);
        if (bridge != null) {
            return bridge;
        }
        if (layout.isLava(x, z)) {
            return y >= ground - 1 ? waterBed(x, z, Blocks.GRAVEL, Blocks.CLAY, Blocks.DIRT) : mountainRock(x, y, z);
        }
        byte entrance = layout.entranceAt(x, z);
        if (entrance == LavaArenaEntrance.CAVE || entrance == LavaArenaEntrance.CAVE_ROCK) {
            // The rock touching the cave's air is the cave's; the rest is the floating rock's.
            Block cave = touchesCaveAir(x, y, z) || entrance == LavaArenaEntrance.CAVE ? caveRock(x, y, z, roll) : null;
            return cave != null ? cave : mountainRock(x, y, z);
        }
        if (entrance != LavaArenaEntrance.OPEN && entrance != LavaArenaEntrance.APRON) {
            // Terrace, landings, worn steps, the railing's base and the arch below them.
            return y == ground ? Blocks.POLISHED_DEEPSLATE : mountainRock(x, y, z);
        }
        if (layout.mountainDepth(x, z) > 0 && layout.shape().isInBulge(x, z)) {
            // The floating rock around the cave.
            return mountainRock(x, y, z);
        }
        if (y == ground && stands.isPatch(x, z)) {
            return Blocks.OBSIDIAN;
        }
        // The plateau: grass where the ground lies gentle, on a thin soil away from the edge; the crumbling ring and
        // steep ground are bare rock.
        boolean grass = layout.shape().distanceToRim(x, z) >= 0 && isGentle(x, z, ground);
        if (y == ground) {
            return grass ? Blocks.GRASS_BLOCK : mountainRock(x, y, z);
        }
        boolean soil = grass && layout.shape().distanceToRim(x, z) >= SOIL_FROM_RIM;
        return soil && y >= ground - 2 ? Blocks.DIRT : mountainRock(x, y, z);
    }

    /**
     * Bridges, the stone circle, the obsidian pillars with their fallen capitals, the trees and seagrass in the lake
     * and rivers; the floor stays bare until its decoration.
     */
    @Override
    protected BlockState decoration(int x, int y, int z, int ground) {
        BlockState bridge = bridge(x, y, z);
        if (bridge != null) {
            return bridge;
        }
        if (y - ground <= circle.heightAt(x, z)) {
            return pick(MONOLITH, layout.hash(x ^ (y << 20), z, 25)).defaultBlockState();
        }
        DesertPillars.Part pillar = stands.pillarAt(x, y, z);
        if (pillar != DesertPillars.Part.NONE) {
            return (pillar == DesertPillars.Part.CAPITAL ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN).defaultBlockState();
        }
        if (y == ground + 1 && stands.isFallenCapital(x, z)) {
            return Blocks.CRYING_OBSIDIAN.defaultBlockState();
        }
        if (stands.isLog(x, y, z)) {
            return (stands.isSecondWood(x, z) ? Blocks.DARK_OAK_LOG : Blocks.SPRUCE_LOG).defaultBlockState();
        }
        if (stands.isLeaves(x, y, z)) {
            return Blocks.ACACIA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        }
        if (layout.valleyWater().isWater(x, z)) {
            return seagrass(x, y, z, ground);
        }
        return null;
    }
}
