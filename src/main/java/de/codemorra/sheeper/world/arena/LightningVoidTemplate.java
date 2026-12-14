package de.codemorra.sheeper.world.arena;

import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.WallTorchBlock;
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
 * crying obsidian stands near the center ({@link ValleyStoneCircle}). The grass is broken by patches of podzol of
 * varied size, denser in some parts of the plateau than in others; sparse grass and dead bushes grow on it, no flowers.
 * The layout's own biome darkens the grass with a brownish tone, the foliage and the water.
 *
 * <p>The floating rock shows veins of obsidian and some crying obsidian. Inside it lies a built shrine like the desert's
 * temple: a straight corridor and a rectangular hall with flat ceilings, walls of deepslate bricks, partly cracked,
 * with bands of polished deepslate, a ceiling of deepslate tiles and a floor of polished deepslate with cracked tiles.
 * Pillars of chiseled deepslate stand along the hall's side walls and carry soul torches; two soul lanterns hang on
 * chains before the portal, whose frame is obsidian with crying obsidian in its corners. Rubble of cobbled deepslate
 * lies along the walls.
 */
final class LightningVoidTemplate extends LightningBasinTemplate {
    /** Dark rock: mostly deepslate, then cobbled deepslate and some tuff (test values). */
    private static final Block[] ROCK = { Blocks.DEEPSLATE, Blocks.DEEPSLATE, Blocks.DEEPSLATE, Blocks.DEEPSLATE,
            Blocks.COBBLED_DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.TUFF };
    /** The shrine's walls between its bands: deepslate bricks, partly cracked, and some tiles (test values). */
    private static final Block[] MASONRY = { Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS,
            Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES };
    /** Every this many blocks above the cave floor a band of polished deepslate runs along the shrine's walls. */
    private static final int BAND_STEP = 4;
    /** Share of the shrine's floor of cracked tiles, in percent (test value). */
    private static final int CRACKED_FLOOR_PERCENT = 25;
    /**
     * The hall's pillars stand against its side walls every this many rows, the first one row in front of the
     * portal's row, as in the desert's temple; soul torches hang on their inner faces this high above the floor.
     */
    private static final int PILLAR_STEP = 3;
    private static final int PILLAR_OFFSET = 1;
    private static final int TORCH_HEIGHT = 3;
    /** Share of the cave floor's columns along a wall with rubble, in percent (test value). */
    private static final int RUBBLE_PERCENT = 12;
    /**
     * Veins of obsidian run through the floating rock where their noise, at this feature size and slanting with the
     * height, exceeds the value; this share of them, in percent, is crying obsidian (test values).
     */
    private static final double VEIN_SCALE = 3;
    private static final double VEIN_FROM = 0.72;
    private static final int CRYING_VEIN_PERCENT = 20;
    /**
     * Soil lies under the grass only this many columns inside the rim, so no soil shows in the edge's face; nearer the
     * edge the grass lies directly on rock (test value).
     */
    private static final float SOIL_FROM_RIM = 3;
    private static final Block[] MONOLITH = { Blocks.OBSIDIAN, Blocks.OBSIDIAN, Blocks.OBSIDIAN, Blocks.OBSIDIAN,
            Blocks.CRYING_OBSIDIAN };

    /**
     * Podzol breaks the grass where its noise, a coarse and a finer octave at these feature sizes, exceeds a threshold
     * that wanders across the plateau at the third feature size between the base and the base plus the spread, so its
     * patches vary in size and lie denser in some parts than in others (test values).
     */
    private static final double PODZOL_SCALE = 10;
    private static final double PODZOL_DETAIL_SCALE = 4;
    private static final double PODZOL_REGION_SCALE = 32;
    private static final double PODZOL_FROM = 0.55;
    private static final double PODZOL_SPREAD = 0.2;
    /** A podzol column needs at least this many of its four side neighbors in podzol, so no single blocks stand alone. */
    private static final int PODZOL_NEIGHBORS = 2;
    /** Share of grass columns with grass and with a dead bush, in thousandths (test values). */
    private static final int GRASS_PER_MILLE = 80;
    private static final int GRASS_DEAD_BUSH_PER_MILLE = 8;
    /** Share of podzol columns with a dead bush, in thousandths (test value). */
    private static final int DEAD_BUSH_PER_MILLE = 40;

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
        return Blocks.OBSIDIAN;
    }

    /** Obsidian, with crying obsidian in the corners, which touch the portal's opening only diagonally. */
    @Override
    protected Block portalFrame(int x, int y, int z) {
        LavaArenaEntrance entrance = layout.entrance();
        for (Direction side : Direction.values()) {
            if (entrance.portalAt(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ())
                    == LavaArenaEntrance.PORTAL_OPENING) {
                return Blocks.OBSIDIAN;
            }
        }
        return Blocks.CRYING_OBSIDIAN;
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

    /** The shrine's walls: deepslate bricks with a band of polished deepslate every few blocks above the cave floor. */
    private Block masonry(int x, int y, int z) {
        if (Math.floorMod(y - layout.entrance().caveFloor(), BAND_STEP) == BAND_STEP - 1) {
            return Blocks.POLISHED_DEEPSLATE;
        }
        return pick(MASONRY, layout.hash(x ^ (y << 20), z, 21));
    }

    /** The floating rock's own rock, with veins of obsidian and some crying obsidian. */
    private Block floatingRock(int x, int y, int z) {
        if (layout.noise(115, (x + 0.7 * y) / VEIN_SCALE, (z - 0.5 * y) / VEIN_SCALE) > VEIN_FROM) {
            return Math.floorMod(layout.hash(x ^ (y << 20), z, 111), 100) < CRYING_VEIN_PERCENT
                    ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN;
        }
        return mountainRock(x, y, z);
    }

    /**
     * The built shrine: a floor of polished deepslate with cracked tiles, a ceiling of deepslate tiles and walls of
     * masonry where they touch the cave's air; null elsewhere.
     */
    @Override
    protected Block caveRock(int x, int y, int z, long roll) {
        LavaArenaEntrance entrance = layout.entrance();
        byte kind = layout.entranceAt(x, z);
        int caveFloor = entrance.caveFloor();
        if (kind == LavaArenaEntrance.CAVE && y <= caveFloor) {
            if (y < caveFloor) {
                return Blocks.DEEPSLATE_TILES;
            }
            return Math.floorMod(layout.hash(x, z, 112), 100) < CRACKED_FLOOR_PERCENT
                    ? Blocks.CRACKED_DEEPSLATE_TILES : Blocks.POLISHED_DEEPSLATE;
        }
        if (kind != LavaArenaEntrance.CAVE && kind != LavaArenaEntrance.CAVE_ROCK) {
            return null;
        }
        if (entrance.isCaveAir(x, y - 1, z)) {
            return Blocks.DEEPSLATE_TILES;
        }
        return touchesCaveAir(x, y, z) ? masonry(x, y, z) : null;
    }

    /**
     * Pillars of chiseled deepslate along the hall's side walls with a soul torch on each one's inner face, soul
     * lanterns on chains before the portal and rubble along the walls; otherwise air.
     */
    @Override
    protected BlockState caveAir(int x, int y, int z) {
        LavaArenaEntrance entrance = layout.entrance();
        int fixture = entrance.fixtureAt(x, y, z);
        if (fixture == LavaArenaEntrance.LANTERN) {
            return Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        }
        if (fixture == LavaArenaEntrance.CHAIN) {
            return Blocks.CHAIN.defaultBlockState();
        }
        int lateral = layout.shape().lateral(x, z);
        boolean tunnel = entrance.isTunnel(x, z);
        int wallLeft = tunnel ? entrance.mouthLeft() : LavaArenaEntrance.BUILT_HALL_LEFT;
        int wallRight = tunnel ? entrance.mouthRight() : LavaArenaEntrance.BUILT_HALL_RIGHT;
        boolean againstWall = lateral == wallLeft || lateral == wallRight;
        boolean pillarRow = !tunnel
                && Math.floorMod(entrance.back() - layout.shape().axial(x, z), PILLAR_STEP) == PILLAR_OFFSET;
        if (pillarRow && againstWall) {
            return Blocks.CHISELED_DEEPSLATE.defaultBlockState();
        }
        if (pillarRow && (lateral == wallLeft + 1 || lateral == wallRight - 1)
                && y == entrance.caveFloor() + TORCH_HEIGHT) {
            // Facing away from the pillar it hangs on, into the hall.
            int sign = lateral == wallLeft + 1 ? 1 : -1;
            Direction facing = Direction.fromNormal(-layout.shape().outZ() * sign, 0, layout.shape().outX() * sign);
            return Blocks.SOUL_WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, facing);
        }
        if (againstWall && y == entrance.caveFloor() + 1 && !entrance.isNearBarrier(x, z) && !entrance.isLanding(x, z)
                && Math.floorMod(layout.hash(x, z, 113), 100) < RUBBLE_PERCENT) {
            return Blocks.COBBLED_DEEPSLATE_SLAB.defaultBlockState();
        }
        return Blocks.AIR.defaultBlockState();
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
            // The shrine's masonry where it touches the cave's air; the rest is the floating rock's.
            Block cave = caveRock(x, y, z, roll);
            return cave != null ? cave : floatingRock(x, y, z);
        }
        if (entrance != LavaArenaEntrance.OPEN && entrance != LavaArenaEntrance.APRON) {
            // Terrace, landings, worn steps, the railing's base and the arch below them.
            return y == ground ? Blocks.POLISHED_DEEPSLATE : mountainRock(x, y, z);
        }
        if (layout.mountainDepth(x, z) > 0 && layout.shape().isInBulge(x, z)) {
            // The floating rock around the cave.
            return floatingRock(x, y, z);
        }
        if (y == ground && stands.isPatch(x, z)) {
            return Blocks.OBSIDIAN;
        }
        // The plateau: grass where the ground lies gentle, on a thin soil away from the edge; the crumbling ring and
        // steep ground are bare rock.
        boolean grass = layout.shape().distanceToRim(x, z) >= 0 && isGentle(x, z, ground);
        if (y == ground) {
            return grass ? cover(x, z) : mountainRock(x, y, z);
        }
        boolean soil = grass && layout.shape().distanceToRim(x, z) >= SOIL_FROM_RIM;
        return soil && y >= ground - 2 ? Blocks.DIRT : mountainRock(x, y, z);
    }

    /** Returns the top block of a column of the plateau's floor: grass, or podzol in its patches. */
    private Block cover(int x, int z) {
        if (!isPodzol(x, z)) {
            return Blocks.GRASS_BLOCK;
        }
        int neighbors = 0;
        for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
            if (isPodzol(x + step[0], z + step[1])) {
                neighbors++;
            }
        }
        return neighbors >= PODZOL_NEIGHBORS ? Blocks.PODZOL : Blocks.GRASS_BLOCK;
    }

    /** Returns whether the podzol's noise reaches the threshold at a column, before single columns are dropped. */
    private boolean isPodzol(int x, int z) {
        double value = 0.7 * layout.noise(111, x / PODZOL_SCALE, z / PODZOL_SCALE)
                + 0.3 * layout.noise(113, x / PODZOL_DETAIL_SCALE, z / PODZOL_DETAIL_SCALE);
        double threshold = PODZOL_FROM + PODZOL_SPREAD * layout.noise(114, x / PODZOL_REGION_SCALE,
                z / PODZOL_REGION_SCALE);
        return value > threshold;
    }

    /**
     * Bridges, the stone circle, the obsidian pillars with their fallen capitals, the trees, seagrass in the lake and
     * rivers, and sparse grass and dead bushes on the floor.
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
        if (y != ground + 1 || layout.entranceAt(x, z) != LavaArenaEntrance.OPEN || layout.isLava(x, z)
                || layout.valleyWater().isDeck(x, z) || stands.isPatch(x, z)) {
            return null;
        }
        Block top = solid(x, ground, z, ground);
        long roll = Math.floorMod(layout.hash(x, z, 110), 1000);
        if (top == Blocks.GRASS_BLOCK) {
            return roll < GRASS_PER_MILLE ? Blocks.GRASS.defaultBlockState()
                    : roll < GRASS_PER_MILLE + GRASS_DEAD_BUSH_PER_MILLE ? Blocks.DEAD_BUSH.defaultBlockState() : null;
        }
        return top == Blocks.PODZOL && roll < DEAD_BUSH_PER_MILLE
                ? Blocks.DEAD_BUSH.defaultBlockState() : null;
    }
}
