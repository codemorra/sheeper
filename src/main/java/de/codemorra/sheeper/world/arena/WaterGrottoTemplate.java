package de.codemorra.sheeper.world.arena;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import de.codemorra.sheeper.block.PortalInscriptionBlock;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.TallSeagrassBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;

/**
 * The water arena's grotto layout (D147): a fully flooded, closed cave on the basin's outline. A main chamber around
 * the middle and three to five side chambers of different sizes run into each other, their walls wandering in bays, and
 * a wide passage leads from the main chamber to the portal temple. The rock ceiling lies on the water and hangs down
 * into it in lobes, with stalactites; a few rock pillars reach from the floor to the ceiling, and a few domes of air open
 * under it. The floor undulates in gravel, sand and clay, rising towards the walls, with outcrops of rock and
 * stalagmites, loose rocks, sparse seagrass and short kelp. The walls step back in shallow recesses under overhangs
 * without crevices to hide in, the rock lies in layers with patches of dripstone, deepslate at the bottom and streaks
 * of calcite. In the middle a clearing at full depth lies inside a gapped ring of boulders and dripstone. Light comes
 * only from glow lichen in patches on the rock, groups of sea pickles and glow berries in the domes. Air vents lie
 * buried under open floor, spread evenly. The basin's raised portal temple, a ruin half given back to the cave, lies
 * behind the passage, its floor halfway down the water: a dry opening one block deep in the cave wall, framed by sea lanterns
 * and glow lichen, leads to its barrier, so swimmers step out of the water onto land before it.
 */
class WaterGrottoTemplate extends WaterArenaTemplate {
    /** The temple, half given back to the cave: rough stone with remains of bricks, dripstone and glow lichen. */
    private static final PortalTempleStyle TEMPLE = new PortalTempleStyle(
            new Block[] { Blocks.COBBLESTONE, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.TUFF, Blocks.TUFF,
                    Blocks.ANDESITE, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS },
            Blocks.CRACKED_STONE_BRICKS,
            new Block[] { Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.TUFF, Blocks.ANDESITE },
            new Block[] { Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.COBBLESTONE,
                    Blocks.ANDESITE },
            Blocks.STONE, new Block[] { Blocks.COBBLESTONE, Blocks.TUFF, Blocks.ANDESITE, Blocks.DRIPSTONE_BLOCK },
            Blocks.DRIPSTONE_BLOCK, Blocks.CRACKED_STONE_BRICKS, Blocks.COBBLESTONE_STAIRS, Blocks.COBBLESTONE_SLAB,
            new Block[] { Blocks.CANDLE }, Blocks.DARK_PRISMARINE, null, Blocks.GLOW_LICHEN,
            Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN),
            PortalInscriptionBlock.Style.CAVE);

    /** The rock lies in layers of these, a few blocks thick each, speckled with the loose stones. */
    private static final Block[] LAYERS = { Blocks.STONE, Blocks.ANDESITE, Blocks.STONE, Blocks.TUFF, Blocks.STONE,
            Blocks.ANDESITE, Blocks.TUFF, Blocks.STONE };
    private static final Block[] SPECKLE = { Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.ANDESITE,
            Blocks.TUFF, Blocks.COBBLED_DEEPSLATE };
    private static final Block[] DEEP = { Blocks.DEEPSLATE, Blocks.DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.TUFF };
    private static final Block[] SEDIMENT = { Blocks.GRAVEL, Blocks.SAND, Blocks.CLAY };
    private static final Block[] BOULDER = { Blocks.STONE, Blocks.ANDESITE, Blocks.TUFF, Blocks.DRIPSTONE_BLOCK,
            Blocks.COBBLESTONE };

    private static final byte OUTSIDE = 0;
    /** The portal temple and its rock behind the cave wall, placed by the layout as they are. */
    private static final byte HALL_ROCK = 1;
    /** The cave wall in the portal temple's mouth, where the dry opening leads through it to the barrier. */
    private static final byte PASSAGE = 2;
    private static final byte ROCK = 3;
    private static final byte INTERIOR = 4;

    /** The rock around the cave is at least this thick (test value). */
    private static final int WALL_THICKNESS = 4;
    private static final int ENTRANCE_SHELL = 3;
    /**
     * Side chambers: between these counts, at this share of the main chamber's radius from its middle plus up to the
     * span, with this share of its radius plus up to the span; none within this angle of the passage (test values).
     */
    private static final int MIN_SIDE_CHAMBERS = 3;
    private static final int SIDE_CHAMBER_SPAN = 3;
    private static final double SIDE_DISTANCE = 0.8;
    private static final double SIDE_DISTANCE_SPAN = 0.25;
    private static final double SIDE_RADIUS = 0.45;
    private static final double SIDE_RADIUS_SPAN = 0.25;
    private static final double PASSAGE_ANGLE = 0.6;
    /** The passage from the main chamber to the portal temple is about this wide on either side (test value). */
    private static final double PASSAGE_RADIUS = 5;
    /** The walls wander by up to these many blocks at two sizes, the smaller one forming bays (test values). */
    private static final double WALL_WANDER = 10;
    private static final double BAY_WANDER = 6;
    /**
     * Recesses and overhangs: the rock's first row beside the cave gives way where their noise exceeds the value at
     * least two blocks high, from the floor up to this far below the water's top; only one deep, so they hide nobody
     * (test values).
     */
    private static final double NICHE_FROM = 0.58;
    private static final int NICHE_BELOW_SURFACE = 2;
    /** The rock: patches of dripstone and streaks of calcite above these noise values, speckles, deepslate below. */
    private static final double DRIPSTONE_PATCH_FROM = 0.72;
    private static final double CALCITE_STREAK = 0.035;
    private static final int SPECKLE_PERCENT = 14;
    private static final double DEEP_LAYER = 3;
    /** The clearing's radius by the area, within bounds; its ring of boulders and dripstone (test values). */
    private static final double CLEARING_SHARE = 0.1;
    private static final double MIN_CLEARING = 9;
    private static final double MAX_CLEARING = 12;
    private static final double RING_WIDTH = 3;
    private static final int RING_GAPS = 3;
    private static final double RING_GAP_WIDTH = 4;
    private static final double BOULDER_FROM = 0.42;
    private static final int RING_STALAGMITE_PERCENT = 30;
    private static final int RING_PICKLE_PERCENT = 25;
    /** Seagrass on the ring's floor and, sparser, in the clearing, a share of it tall (test values). */
    private static final int RING_SEAGRASS_PERCENT = 30;
    private static final int CLEARING_SEAGRASS_PERCENT = 18;
    private static final int CENTRE_TALL_SEAGRASS_PERCENT = 25;
    /**
     * The floor rises from the full depth in swells and ripples and towards the walls in a foot, over this reach from
     * the clearing's ring; it keeps at least this much water above it (test values).
     */
    private static final double FLOOR_SWELL = 6;
    private static final double FLOOR_RIPPLE = 2;
    private static final double FOOT_HEIGHT = 5;
    private static final double FOOT_REACH = 5;
    private static final double CLEARING_FADE = 8;
    private static final int MIN_WATER = 8;
    /** Outcrops of rock rise up to this high above the floor where their noise exceeds the value (test values). */
    private static final double OUTCROP_FROM = 0.76;
    private static final double OUTCROP_HEIGHT = 3;
    /**
     * The ceiling hangs into the water in lobes up to this deep where their noise exceeds the value, and droops
     * towards the walls; it leaves at least this much room above the floor (test values).
     */
    private static final double LOBE_DEPTH = 6;
    private static final double LOBE_FROM = 0.55;
    private static final double WALL_DROOP = 3;
    private static final double DROOP_REACH = 4;
    private static final int MIN_HEADROOM = 6;
    /** The ceiling's face is rough by up to this many blocks downwards (test value). */
    private static final double CEILING_RELIEF = 2;
    /**
     * Over the clearing the ceiling stays on the water in its middle and steps down this many times towards the ring
     * and beyond, its steps ragged, with a gentler relief (test values).
     */
    private static final int CENTRE_STEPS = 3;
    private static final double CENTRE_STEP_FROM = 0.35;
    private static final double CENTRE_STEP_WANDER = 4;
    private static final double CENTRE_RELIEF = 1;
    /**
     * Domes of air: one per this much area, at least two and at most this many, with this radius plus up to the span,
     * up to this high above the water (test values).
     */
    private static final int AREA_PER_DOME = 4000;
    private static final int MAX_DOMES = 5;
    private static final double DOME_RADIUS = 3;
    private static final double DOME_RADIUS_SPAN = 2;
    private static final int DOME_HEIGHT = 5;
    private static final double DOME_SPACING = 15;
    /** Pillars: one per this much area, two to five, with this radius plus up to the span, flaring at their ends. */
    private static final int AREA_PER_PILLAR = 5000;
    private static final int MAX_PILLARS = 5;
    private static final double PILLAR_RADIUS = 2;
    private static final double PILLAR_RADIUS_SPAN = 1.5;
    private static final double PILLAR_FLARE = 2.5;
    private static final double PILLAR_FLARE_REACH = 5;
    private static final double PILLAR_SPACING = 18;
    /** Shares of columns with stalactites and stalagmites, up to these lengths (test values). */
    private static final int STALACTITE_PERCENT = 7;
    private static final int STALACTITE_MAX = 4;
    private static final int STALAGMITE_PERCENT = 2;
    private static final int STALAGMITE_MAX = 3;
    /** Light: glow lichen where its noise exceeds the value, sea pickles in groups. */
    private static final double LICHEN_FROM = 0.68;
    private static final int LICHEN_PERCENT = 55;
    private static final double PICKLE_FROM = 0.75;
    private static final int PICKLE_PERCENT = 35;
    /**
     * Growth, sparser than in the other layouts: seagrass, a little tall, groves of kelp up to this share of the water
     * and this long, and loose rocks (test values).
     */
    private static final int SEAGRASS_PERCENT = 7;
    private static final int TALL_SEAGRASS_PERCENT = 2;
    private static final double KELP_FROM = 0.74;
    private static final int KELP_PERCENT = 25;
    private static final double KELP_SHARE = 0.4;
    private static final int KELP_MAX = 6;
    private static final int LOOSE_ROCK_PERCENT = 2;
    private static final int BERRY_VINE_PERCENT = 35;
    private static final int BERRY_PERCENT = 40;
    /** Air vents: spacing, candidates per vent and gaps to the walls (test values). */
    private static final double VENT_SPACING = 8;
    private static final int VENT_CANDIDATES = 24;
    private static final int VENT_WALL_GAP = 3;
    /** Lobes, outcrops and decoration keep this far from the way out; the floor there stays below the opening. */
    private static final double EXIT_GAP = 8;
    /** The rock reaches this far above the arena's ceiling and above the highest dome. */
    private static final int ROOF_ABOVE_CEILING = 3;

    private record Dome(int axial, int lateral, double radius) {
    }

    private record Pillar(int axial, int lateral, double radius) {
    }

    /** The y of the deepest floor, at full depth. */
    private final int bottom;
    private final int roofTop;
    private final int mouth;
    private final double clearing;
    private final double[] ringGaps = new double[RING_GAPS];
    private final List<Dome> domes = new ArrayList<>();
    private final List<Pillar> pillars = new ArrayList<>();

    private final PortalTempleBlocks temple = new PortalTempleBlocks(layout, templeStyle());
    private final byte[][] kind;
    /** For interior columns: the floor's top, the top of a boulder on it, and the ceiling's lowest y. */
    private final short[][] floorTop;
    private final short[][] groundTop;
    private final short[][] underside;
    private final boolean[][] outcrop;
    /** The pillar near an interior column plus one, or 0. */
    private final byte[][] nearPillar;
    /** Lengths of the dripstone hanging from the ceiling, rising from the ground and the glow berries in a dome. */
    private final byte[][] stalactite;
    private final byte[][] stalagmite;
    private final byte[][] berryVine;
    private final byte[][] pickles;
    /** Seagrass (1), tall seagrass (2) or kelp up to its length (3 and more, the length plus 2); 0 for none. */
    private final byte[][] growth;
    /** For the rock's first row beside the cave: the highest ground and lowest ceiling of the cave's columns beside. */
    private final short[][] nicheFloor;
    private final short[][] nicheCeiling;
    private final boolean[][] vent;
    private int interiorArea;

    /**
     * @param area the interior's target area
     * @param depth blocks from the water surface down to the deepest point of the cave's floor
     * @param ventPercent the air vent density in percent of the highest sensible density
     * @param seed the arena seed
     */
    WaterGrottoTemplate(int area, int depth, int ventPercent, long seed) {
        this(WaterArenaVariant.GROTTO, area, depth, ventPercent, seed);
    }

    /**
     * @param variant the layout built on the grotto's cave, which gives its template ID, biome and generation seed
     * @param area the interior's target area
     * @param depth blocks from the water surface down to the deepest point of the cave's floor
     * @param ventPercent the air vent density in percent of the highest sensible density
     * @param seed the arena seed
     */
    protected WaterGrottoTemplate(WaterArenaVariant variant, int area, int depth, int ventPercent, long seed) {
        // The raised portal temple's floor lies halfway down the water, so swimmers leave the water through its mouth.
        super(variant, new LavaArenaLayout(variant.skeleton(), area,
                new LavaTerrain(LavaArenaLimits.MIN_CRATER_LAKE_PERCENT, 0, false, false, false, 0),
                variant.generationSeed(seed), variant.features()), depth,
                LavaArenaEntrance.CAVE_FLOOR + depth / 2);
        long generationSeed = variant.generationSeed(seed);
        SplittableRandom random = new SplittableRandom(generationSeed ^ 0x3c6ef372fe94f82bL);
        LavaArenaEntrance entrance = layout.entrance();
        int width = layout.width();
        bottom = surface() - depth;
        roofTop = Math.max(depth + ArenaBoundary.CEILING, surface() + DOME_HEIGHT) + ROOF_ABOVE_CEILING;
        mouth = entrance.mouth();
        clearing = Math.max(MIN_CLEARING, Math.min(MAX_CLEARING, CLEARING_SHARE * Math.sqrt(area)));
        for (int i = 0; i < RING_GAPS; i++) {
            ringGaps[i] = (i + random.nextDouble() * 0.6) * 2 * Math.PI / RING_GAPS;
        }

        boolean[][] interior = carve(random, area);
        kind = new byte[width][width];
        boolean[][] way = new boolean[width][width];
        float[][] toInterior = LavaArenaLayout.distanceToNearest(interior, true);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                byte hall = layout.entranceAt(x, z);
                int axial = axial(x, z);
                int lateral = lateral(x, z);
                if (interior[x][z]) {
                    kind[x][z] = INTERIOR;
                    interiorArea++;
                } else if (axial == mouth && lateral >= entrance.mouthLeft() - 3
                        && lateral <= entrance.mouthRight() + 3) {
                    kind[x][z] = PASSAGE;
                } else if (axial <= mouth && toInterior[x][z] <= WALL_THICKNESS + 0.5) {
                    // The cave's rock replaces the portal temple's rock in front of its barrier.
                    kind[x][z] = ROCK;
                } else if (hall == LavaArenaEntrance.CAVE || hall == LavaArenaEntrance.CAVE_ROCK) {
                    kind[x][z] = HALL_ROCK;
                }
                way[x][z] = kind[x][z] == HALL_ROCK || kind[x][z] == PASSAGE;
            }
        }
        float[][] entranceDistance = LavaArenaLayout.distanceToNearest(way, true);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (kind[x][z] == OUTSIDE && (toInterior[x][z] <= WALL_THICKNESS + 0.5
                        || entranceDistance[x][z] <= ENTRANCE_SHELL)) {
                    kind[x][z] = ROCK;
                }
            }
        }

        floorTop = new short[width][width];
        groundTop = new short[width][width];
        underside = new short[width][width];
        outcrop = new boolean[width][width];
        nearPillar = new byte[width][width];
        stalactite = new byte[width][width];
        stalagmite = new byte[width][width];
        berryVine = new byte[width][width];
        pickles = new byte[width][width];
        growth = new byte[width][width];
        nicheFloor = new short[width][width];
        nicheCeiling = new short[width][width];
        vent = new boolean[width][width];
        float[][] toWall = LavaArenaLayout.distanceToNearest(interior, false);
        planDomes(random, area, toWall);
        planPillars(random, area, toWall);
        shapeFloorAndCeiling(toWall);
        boundNiches();
        placeVents(ventPercent, toWall, new SplittableRandom(generationSeed ^ 0x5be0cd19137e2179L));
        decorate();
    }

    /**
     * Carves the cave's plan: the main chamber, the side chambers and the passage to the portal temple, their walls
     * wandering; scaled until the plan holds about the target area, then kept to the part connected with the middle.
     *
     * @return the interior's columns
     * @throws IllegalStateException if the cave does not fit the basin's footprint
     */
    private boolean[][] carve(SplittableRandom random, int area) {
        int sides = MIN_SIDE_CHAMBERS + random.nextInt(SIDE_CHAMBER_SPAN);
        double offset = random.nextDouble() * 2 * Math.PI;
        double[][] side = new double[sides][3];
        for (int i = 0; i < sides; i++) {
            double angle = offset + (i + (random.nextDouble() - 0.5) * 0.5) * 2 * Math.PI / sides;
            angle = Math.IEEEremainder(angle, 2 * Math.PI);
            if (Math.abs(angle) < PASSAGE_ANGLE) {
                // Keeps the side chambers off the passage.
                angle = Math.copySign(PASSAGE_ANGLE, angle == 0 ? 1 : angle);
            }
            side[i][0] = angle;
            side[i][1] = SIDE_DISTANCE + random.nextDouble() * SIDE_DISTANCE_SPAN;
            side[i][2] = SIDE_RADIUS + random.nextDouble() * SIDE_RADIUS_SPAN;
        }
        int limit = layout.shape().center() - 2 - WALL_THICKNESS;
        if (mouth >= limit) {
            throw new IllegalStateException("Grotto exceeds its footprint");
        }
        double low = 4;
        double high = limit;
        boolean[][] plan = null;
        for (int step = 0; step < 24; step++) {
            double scale = (low + high) / 2;
            plan = plan(scale, side, limit);
            if (count(plan) < area) {
                low = scale;
            } else {
                high = scale;
            }
        }
        plan = plan(high, side, limit);
        return connected(smooth(plan));
    }

    /**
     * Smooths the plan's outline: drops inlets and spurs of the cave too narrow to swim into, then fills gaps and spurs
     * of rock too thin to stand, so the walls leave no crevice to hide in.
     */
    private boolean[][] smooth(boolean[][] plan) {
        boolean[][] smooth = erode(dilate(dilate(erode(plan))));
        int width = layout.width();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                // The closing never reaches past the plan's limits; the water before the opening stays.
                smooth[x][z] = smooth[x][z] && (plan[x][z] || hasPlanNeighbour(plan, x, z))
                        && axial(x, z) < mouth || plan[x][z] && axial(x, z) >= mouth - 2;
            }
        }
        return smooth;
    }

    private boolean hasPlanNeighbour(boolean[][] plan, int x, int z) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int nx = x + side.getStepX();
            int nz = z + side.getStepZ();
            if (nx >= 0 && nz >= 0 && nx < layout.width() && nz < layout.width() && plan[nx][nz]) {
                return true;
            }
        }
        return false;
    }

    private boolean[][] erode(boolean[][] mask) {
        return grow(mask, false);
    }

    private boolean[][] dilate(boolean[][] mask) {
        return grow(mask, true);
    }

    /** Spreads a mask's true or false columns by one to their eight neighbours; the plan's own edge counts as rock. */
    private boolean[][] grow(boolean[][] mask, boolean spreadTrue) {
        int width = layout.width();
        boolean[][] grown = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                boolean value = mask[x][z];
                for (int dx = -1; dx <= 1 && value != spreadTrue; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        int nx = x + dx;
                        int nz = z + dz;
                        boolean neighbour = nx >= 0 && nz >= 0 && nx < width && nz < width && mask[nx][nz];
                        if (neighbour == spreadTrue) {
                            value = spreadTrue;
                            break;
                        }
                    }
                }
                grown[x][z] = value;
            }
        }
        return grown;
    }

    /** Returns the plan's columns at a scale: where the nearest chamber or the passage reaches, its walls wandering. */
    private boolean[][] plan(double scale, double[][] side, int limit) {
        int width = layout.width();
        LavaArenaEntrance entrance = layout.entrance();
        boolean[][] plan = new boolean[width][width];
        double passageEnd = mouth - 1;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                int axial = axial(x, z);
                int lateral = lateral(x, z);
                if (axial >= mouth || StrictMath.hypot(axial, lateral) > limit) {
                    continue;
                }
                if (axial >= mouth - 2 && lateral >= entrance.mouthLeft() - 1
                        && lateral <= entrance.mouthRight() + 1) {
                    // Water right in front of the opening.
                    plan[x][z] = true;
                    continue;
                }
                // How far inside the nearest chamber or the passage a column lies, in blocks.
                double reach = scale - StrictMath.hypot(axial, lateral);
                for (double[] chamber : side) {
                    double ca = StrictMath.cos(chamber[0]) * chamber[1] * scale;
                    double cl = StrictMath.sin(chamber[0]) * chamber[1] * scale;
                    reach = Math.max(reach, chamber[2] * scale - StrictMath.hypot(axial - ca, lateral - cl));
                }
                double along = Math.max(0, Math.min(passageEnd, axial));
                double passage = PASSAGE_RADIUS - StrictMath.hypot(axial - along, lateral - 0.5);
                double wander = WALL_WANDER * (layout.noise(501, x / 10.0, z / 10.0) - 0.5)
                        + BAY_WANDER * (layout.noise(502, x / 4.0, z / 4.0) - 0.5);
                reach = Math.max(reach + wander, passage + wander * 0.3);
                plan[x][z] = reach > 0;
            }
        }
        return plan;
    }

    private static int count(boolean[][] plan) {
        int count = 0;
        for (boolean[] row : plan) {
            for (boolean column : row) {
                count += column ? 1 : 0;
            }
        }
        return count;
    }

    /** Returns the plan's columns connected to the middle, dropping loose pieces the wandering walls cut off. */
    private boolean[][] connected(boolean[][] plan) {
        int width = layout.width();
        boolean[][] kept = new boolean[width][width];
        int start = layout.shape().center();
        ArrayDeque<int[]> open = new ArrayDeque<>();
        kept[start][start] = plan[start][start];
        open.add(new int[] { start, start });
        while (!open.isEmpty()) {
            int[] column = open.poll();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                int nx = column[0] + side.getStepX();
                int nz = column[1] + side.getStepZ();
                if (nx >= 0 && nz >= 0 && nx < width && nz < width && plan[nx][nz] && !kept[nx][nz]) {
                    kept[nx][nz] = true;
                    open.add(new int[] { nx, nz });
                }
            }
        }
        return kept;
    }

    private int axial(int x, int z) {
        return layout.shape().axial(x, z);
    }

    private int lateral(int x, int z) {
        return layout.shape().lateral(x, z);
    }

    private double middleDistance(int x, int z) {
        return StrictMath.hypot(axial(x, z), lateral(x, z));
    }

    private double exitDistance(int x, int z) {
        return StrictMath.hypot(axial(x, z) - (mouth - 1), lateral(x, z) - 0.5);
    }

    private boolean isInterior(int x, int z) {
        return x >= 0 && z >= 0 && x < layout.width() && z < layout.width() && kind[x][z] == INTERIOR;
    }

    /** Returns how far a column lies outside the clearing's ring, as a share of the fade: 0 inside, 1 beyond it. */
    private double clearingFade(int x, int z) {
        return Math.max(0, Math.min(1, (middleDistance(x, z) - clearing - RING_WIDTH) / CLEARING_FADE));
    }

    /** The clearing inside the ring of boulders and dripstone. */
    @Override
    double homeRadius() {
        return clearing;
    }

    /** Returns whether a column belongs to the clearing's ring, outside its gaps. */
    private boolean isRing(int x, int z) {
        double distance = middleDistance(x, z);
        if (distance < clearing || distance >= clearing + RING_WIDTH) {
            return false;
        }
        double angle = StrictMath.atan2(lateral(x, z), axial(x, z));
        double halfGap = RING_GAP_WIDTH / 2 / clearing;
        for (double gap : ringGaps) {
            if (Math.abs(Math.IEEEremainder(angle - gap, 2 * Math.PI)) < halfGap) {
                return false;
            }
        }
        return true;
    }

    /** Plans the domes of air under the ceiling: apart, away from the walls, the clearing and the exit. */
    private void planDomes(SplittableRandom random, int area, float[][] toWall) {
        int wanted = Math.max(2, Math.min(MAX_DOMES, Math.round(area / (float) AREA_PER_DOME)));
        int width = layout.width();
        for (int attempt = 0; attempt < wanted * 200 && domes.size() < wanted; attempt++) {
            int x = random.nextInt(width);
            int z = random.nextInt(width);
            double radius = DOME_RADIUS + random.nextDouble() * DOME_RADIUS_SPAN;
            if (!isInterior(x, z) || toWall[x][z] < radius + 3 || middleDistance(x, z) < clearing + RING_WIDTH + 4
                    || exitDistance(x, z) < 2 * EXIT_GAP) {
                continue;
            }
            int axial = axial(x, z);
            int lateral = lateral(x, z);
            if (domes.stream().allMatch(dome -> StrictMath.hypot(dome.axial - axial, dome.lateral - lateral)
                    >= DOME_SPACING)) {
                domes.add(new Dome(axial, lateral, radius));
            }
        }
    }

    /** Returns how high a dome of air reaches above the water at a column, 0 outside the domes. */
    private int domeHeight(int x, int z) {
        int axial = axial(x, z);
        int lateral = lateral(x, z);
        for (Dome dome : domes) {
            double ragged = dome.radius * (0.8 + 0.4 * layout.noise(503, x / 2.0, z / 2.0));
            double share = 1 - StrictMath.hypot(axial - dome.axial, lateral - dome.lateral) / ragged;
            if (share > 0) {
                return Math.max(2, (int) Math.round(DOME_HEIGHT * Math.sqrt(share)));
            }
        }
        return 0;
    }

    private boolean nearDome(int x, int z, double margin) {
        int axial = axial(x, z);
        int lateral = lateral(x, z);
        for (Dome dome : domes) {
            if (StrictMath.hypot(axial - dome.axial, lateral - dome.lateral) < dome.radius * 1.2 + margin) {
                return true;
            }
        }
        return false;
    }

    /** Plans the pillars: apart, away from the walls, the clearing, the domes and the exit. */
    private void planPillars(SplittableRandom random, int area, float[][] toWall) {
        int wanted = Math.max(2, Math.min(MAX_PILLARS, Math.round(area / (float) AREA_PER_PILLAR)));
        int width = layout.width();
        for (int attempt = 0; attempt < wanted * 200 && pillars.size() < wanted; attempt++) {
            int x = random.nextInt(width);
            int z = random.nextInt(width);
            double radius = PILLAR_RADIUS + random.nextDouble() * PILLAR_RADIUS_SPAN;
            if (!isInterior(x, z) || toWall[x][z] < radius + PILLAR_FLARE + 4
                    || middleDistance(x, z) < clearing + RING_WIDTH + radius + PILLAR_FLARE + 4
                    || exitDistance(x, z) < 2 * EXIT_GAP || nearDome(x, z, radius + PILLAR_FLARE + 2)) {
                continue;
            }
            int axial = axial(x, z);
            int lateral = lateral(x, z);
            if (pillars.stream().allMatch(pillar -> StrictMath.hypot(pillar.axial - axial, pillar.lateral - lateral)
                    >= PILLAR_SPACING)) {
                pillars.add(new Pillar(axial, lateral, radius));
            }
        }
        int reach = (int) Math.ceil(PILLAR_RADIUS + PILLAR_RADIUS_SPAN + PILLAR_FLARE + 1);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                for (int i = 0; i < pillars.size(); i++) {
                    Pillar pillar = pillars.get(i);
                    if (StrictMath.hypot(axial(x, z) - pillar.axial, lateral(x, z) - pillar.lateral) <= reach) {
                        nearPillar[x][z] = (byte) (i + 1);
                    }
                }
            }
        }
    }

    /**
     * Shapes each interior column: the floor rising from the full depth in swells and towards the walls, flat in the
     * clearing and below the opening in front of the exit, with outcrops of rock and the ring's boulders; the ceiling
     * on the water, hanging into it in lobes and towards the walls, higher in the domes.
     */
    private void shapeFloorAndCeiling(float[][] toWall) {
        int width = layout.width();
        int mouthFloor = layout.entrance().caveFloor() + depth;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (kind[x][z] != INTERIOR) {
                    continue;
                }
                double fade = clearingFade(x, z);
                double exitFade = Math.max(0, Math.min(1, (exitDistance(x, z) - EXIT_GAP) / EXIT_GAP));
                double rise = (FLOOR_SWELL * layout.noise(510, x / 14.0, z / 14.0)
                        + FLOOR_RIPPLE * layout.noise(511, x / 5.0, z / 5.0)
                        + FOOT_HEIGHT * Math.max(0, 1 - toWall[x][z] / FOOT_REACH)) * fade;
                int floor = Math.min(bottom + (int) Math.round(rise), surface() - MIN_WATER);
                if (exitDistance(x, z) < EXIT_GAP) {
                    floor = Math.min(floor, mouthFloor);
                }
                double outcropNoise = layout.noise(512, x / 6.0, z / 6.0);
                if (outcropNoise > OUTCROP_FROM && fade >= 1 && exitFade > 0) {
                    floor = Math.min(surface() - MIN_WATER, floor
                            + (int) Math.ceil(OUTCROP_HEIGHT * (outcropNoise - OUTCROP_FROM) / (1 - OUTCROP_FROM)));
                    outcrop[x][z] = true;
                }
                floorTop[x][z] = (short) floor;
                int ground = floor;
                if (isRing(x, z) && layout.noise(540, x / 2.5, z / 2.5) > BOULDER_FROM) {
                    ground += 1 + (int) Math.round(2 * layout.noise(541, x / 2.0, z / 2.0));
                }
                groundTop[x][z] = (short) ground;
                int dome = domeHeight(x, z);
                double hang = 0;
                if (dome == 0) {
                    double lobe = LOBE_DEPTH
                            * Math.max(0, (layout.noise(520, x / 9.0, z / 9.0) - LOBE_FROM) / (1 - LOBE_FROM));
                    // The droop stays at the exit too, so the wall meets the ceiling in steps there as well.
                    hang = lobe * Math.min(fade, exitFade) + WALL_DROOP * Math.max(0, 1 - toWall[x][z] / DROOP_REACH)
                            + CEILING_RELIEF * layout.noise(521, x / 3.0, z / 3.0) * fade
                            + (1 - fade) * centreHang(x, z);
                    if (nearDome(x, z, 1)) {
                        hang = 0;
                    }
                }
                int ceiling = surface() + 1 + dome - (int) Math.round(hang);
                underside[x][z] = (short) Math.max(ceiling, Math.min(surface() + 1, ground + MIN_HEADROOM));
            }
        }
    }

    /**
     * Returns how far the ceiling hangs over the clearing: on the water in its middle, in ragged steps lower towards
     * the ring and beyond, with a gentle relief.
     */
    private double centreHang(int x, int z) {
        double reach = clearing + RING_WIDTH + CLEARING_FADE;
        double wandering = middleDistance(x, z) + CENTRE_STEP_WANDER * (layout.noise(522, x / 5.0, z / 5.0) - 0.5);
        double share = (wandering / reach - CENTRE_STEP_FROM) / (1 - CENTRE_STEP_FROM);
        int step = (int) Math.floor(CENTRE_STEPS * Math.max(0, Math.min(1, share)));
        return step + CENTRE_RELIEF * layout.noise(523, x / 3.0, z / 3.0);
    }

    /**
     * Places air vents under open floor by their density, spread evenly: each at the spot farthest from the others
     * among a few random candidates; where the floor offers no room, fewer.
     */
    private void placeVents(int percent, float[][] toWall, SplittableRandom random) {
        int width = layout.width();
        int wanted = Math.round(interiorArea * percent / 100f / WaterArenaAir.AREA_PER_VENT_AT_FULL_DENSITY);
        List<int[]> spots = new ArrayList<>();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (kind[x][z] == INTERIOR && !outcrop[x][z] && nearPillar[x][z] == 0
                        && groundTop[x][z] == floorTop[x][z] && toWall[x][z] >= VENT_WALL_GAP
                        && middleDistance(x, z) >= clearing + RING_WIDTH + 2 && exitDistance(x, z) >= EXIT_GAP) {
                    spots.add(new int[] { x, z });
                }
            }
        }
        List<int[]> placed = new ArrayList<>();
        while (placed.size() < wanted) {
            int[] best = null;
            double bestDistance = VENT_SPACING;
            for (int i = 0; i < VENT_CANDIDATES && !spots.isEmpty(); i++) {
                int[] spot = spots.get(random.nextInt(spots.size()));
                double nearest = Double.MAX_VALUE;
                for (int[] other : placed) {
                    nearest = Math.min(nearest, StrictMath.hypot(other[0] - spot[0], other[1] - spot[1]));
                }
                if (nearest >= bestDistance) {
                    best = spot;
                    bestDistance = nearest;
                }
            }
            if (best == null) {
                return;
            }
            placed.add(best);
            vent[best[0]][best[1]] = true;
        }
    }

    /**
     * Chooses each interior column's dripstone, glow berries, sea pickles and growth: stalactites under the ceiling and
     * stalagmites on the ground, many of them on the clearing's ring; glow berries in the domes; sea pickles in groups
     * and around the ring; loose rocks, sparse seagrass and groves of short kelp; only seagrass in the clearing and
     * between the ring's boulders. Nothing in front of the exit, near the pillars or over a vent.
     */
    private void decorate() {
        int width = layout.width();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (kind[x][z] != INTERIOR || vent[x][z] || nearPillar[x][z] != 0 || exitDistance(x, z) < EXIT_GAP) {
                    continue;
                }
                if (middleDistance(x, z) < clearing) {
                    centreGrass(x, z, CLEARING_SEAGRASS_PERCENT);
                    continue;
                }
                long roll = layout.hash(x, z, 504);
                int room = underside[x][z] - groundTop[x][z] - 1;
                int dome = underside[x][z] - surface() - 1;
                boolean ring = middleDistance(x, z) < clearing + RING_WIDTH;
                if (dome > 0) {
                    if (Math.floorMod(roll, 100) < BERRY_VINE_PERCENT && dome > 2) {
                        berryVine[x][z] = (byte) (1 + Math.floorMod(roll >> 8, dome - 2));
                    }
                } else if (!ring && Math.floorMod(roll, 100) < STALACTITE_PERCENT && room > 6) {
                    stalactite[x][z] = (byte) (1 + Math.floorMod(roll >> 8, Math.min(STALACTITE_MAX, room - 6)));
                }
                int rising = ring ? RING_STALAGMITE_PERCENT : STALAGMITE_PERCENT;
                int longest = Math.min(ring ? STALAGMITE_MAX + 2 : STALAGMITE_MAX, room - 4 - stalactite[x][z]);
                if (Math.floorMod(roll >> 16, 100) < rising && longest > 0) {
                    stalagmite[x][z] = (byte) (1 + Math.floorMod(roll >> 24, longest));
                } else if (ring ? Math.floorMod(roll >> 32, 100) < RING_PICKLE_PERCENT
                        : layout.noise(560, x / 5.0, z / 5.0) > PICKLE_FROM
                                && Math.floorMod(roll >> 32, 100) < PICKLE_PERCENT) {
                    pickles[x][z] = (byte) (1 + Math.floorMod(roll >> 40, SeaPickleBlock.MAX_PICKLES));
                } else if (!ring) {
                    grow(x, z, layout.hash(x, z, 509));
                } else if (groundTop[x][z] == floorTop[x][z]) {
                    centreGrass(x, z, RING_SEAGRASS_PERCENT);
                }
            }
        }
    }

    /** Chooses seagrass, some of it tall, for a share of the clearing's or the ring's floor. */
    private void centreGrass(int x, int z, int percent) {
        long roll = layout.hash(x, z, 511);
        if (Math.floorMod(roll, 100) < percent) {
            growth[x][z] = (byte) (Math.floorMod(roll >> 8, 100) < CENTRE_TALL_SEAGRASS_PERCENT ? 2 : 1);
        }
    }

    /** Chooses a column's loose rock, seagrass or kelp, if any; kelp never reaches near the water's top. */
    private void grow(int x, int z, long roll) {
        int percent = (int) Math.floorMod(roll, 100);
        if (percent < LOOSE_ROCK_PERCENT && underside[x][z] - groundTop[x][z] > MIN_HEADROOM) {
            groundTop[x][z]++;
            return;
        }
        int water = Math.min(surface(), underside[x][z] - 1) - groundTop[x][z];
        if (layout.noise(561, x / 7.0, z / 7.0) > KELP_FROM && Math.floorMod(roll >> 8, 100) < KELP_PERCENT
                && underside[x][z] <= surface() + 1) {
            double share = KELP_SHARE * (0.4 + 0.6 * layout.noise(562, x / 2.0, z / 2.0));
            int length = Math.min(KELP_MAX, Math.min(water - 3, (int) Math.round(water * share)));
            if (length >= 2) {
                growth[x][z] = (byte) (length + 2);
            }
            return;
        }
        int grass = (int) Math.floorMod(roll >> 16, 100);
        if (grass < SEAGRASS_PERCENT && water >= 3) {
            growth[x][z] = (byte) (grass < TALL_SEAGRASS_PERCENT ? 2 : 1);
        }
    }

    /**
     * Records, for the rock's first row beside the cave, the highest ground and the lowest ceiling of the cave's
     * columns beside it, between which recesses may hollow the rock.
     */
    private void boundNiches() {
        int width = layout.width();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (kind[x][z] != ROCK || exitDistance(x, z) < EXIT_GAP + 2) {
                    continue;
                }
                int ground = Integer.MIN_VALUE;
                int ceiling = Integer.MAX_VALUE;
                // Only beside the cave's columns at the sides, so a recess always opens fully to the water.
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    int nx = x + side.getStepX();
                    int nz = z + side.getStepZ();
                    if (isInterior(nx, nz)) {
                        ground = Math.max(ground, groundTop[nx][nz]);
                        ceiling = Math.min(ceiling, underside[nx][nz]);
                    }
                }
                if (ground != Integer.MIN_VALUE) {
                    nicheFloor[x][z] = (short) ground;
                    nicheCeiling[x][z] = (short) Math.min(ceiling, surface() + 1 - NICHE_BELOW_SURFACE);
                }
            }
        }
    }

    /**
     * Returns whether a block of the rock's first row beside the cave gives way to a recess or under an overhang: in
     * patches of its noise at least two blocks high, between the ground and the ceiling beside it, always under water.
     */
    private boolean isNiche(int x, int y, int z) {
        if (nicheFloor[x][z] == 0 || y <= nicheFloor[x][z] || y >= nicheCeiling[x][z] || !isRecess(x, y, z)) {
            return false;
        }
        return y - 1 > nicheFloor[x][z] && isRecess(x, y - 1, z) || y + 1 < nicheCeiling[x][z] && isRecess(x, y + 1, z);
    }

    private boolean isRecess(int x, int y, int z) {
        return layout.noise(590, (x + 0.3 * y) / 5.0, (z - 0.2 * y) / 5.0) > NICHE_FROM;
    }

    @Override
    public int area() {
        return interiorArea;
    }

    @Override
    public boolean containsColumn(int x, int z) {
        return x >= 0 && z >= 0 && x < layout.width() && z < layout.width() && kind[x][z] != OUTSIDE;
    }

    @Override
    public boolean isInsideShell(int x, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!containsColumn(x + dx, z + dz)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The portal temple and the cave wall with the dry opening into it, the only way out. */
    @Override
    public boolean protectsEntrance(int x, int y, int z) {
        return containsColumn(x, z) && (kind[x][z] == HALL_ROCK || kind[x][z] == PASSAGE);
    }

    /** The basin's boundary, its ceiling raised where the domes of air reach above it. */
    @Override
    public ArenaBoundary boundary(BlockPos origin) {
        ArenaBoundary lifted = super.boundary(origin);
        int ceiling = Math.max(lifted.ceiling(), origin.getY() + surface() + DOME_HEIGHT + 1);
        return new ArenaBoundary(lifted.minX(), lifted.minZ(), lifted.maxX(), lifted.maxZ(), lifted.bottom(), ceiling,
                lifted.edge(), lifted.voidEdge(), lifted.roofed());
    }

    @Override
    public BlockState blockAt(int x, int y, int z) {
        if (!containsColumn(x, z)) {
            return Blocks.AIR.defaultBlockState();
        }
        byte columnKind = kind[x][z];
        if (columnKind == HALL_ROCK) {
            BlockState lifted = liftedBlock(x, y, z);
            // The temple's rock reaches at least up to the roof, so the cave stays closed around it, and fills what
            // the lifting would flood where the layout's ground lies below the water's top.
            boolean open = lifted.isAir() || lifted.equals(fluid());
            return open && y <= roofTop && !layout.entrance().isCaveAir(x, y - depth, z)
                    && layout.entrance().portalAt(x, y - depth, z) == LavaArenaEntrance.NO_PORTAL
                    ? mountainRock(x, y, z).defaultBlockState() : lifted;
        }
        if (y == 0) {
            return Blocks.BEDROCK.defaultBlockState();
        }
        if (y > roofTop) {
            return Blocks.AIR.defaultBlockState();
        }
        if (columnKind == PASSAGE) {
            return passageBlock(x, y, z);
        }
        if (columnKind == ROCK) {
            if (isNiche(x, y, z)) {
                return fluid();
            }
            return mountainRock(x, y, z).defaultBlockState();
        }
        return interiorBlock(x, y, z);
    }

    /**
     * Returns a block of the cave wall in the portal temple's mouth: air where the mouth leads through it, sea lanterns
     * framing the opening all around, marking the way out (D151), else rock.
     */
    private BlockState passageBlock(int x, int y, int z) {
        int lateral = lateral(x, z);
        if (isOpening(lateral, y)) {
            // Dry, so players step out of the water onto land before the barrier slows them (as in D145).
            return Blocks.AIR.defaultBlockState();
        }
        for (int dl = -1; dl <= 1; dl++) {
            for (int dy = -1; dy <= 1; dy++) {
                if (isOpening(lateral + dl, y + dy)) {
                    return Blocks.SEA_LANTERN.defaultBlockState();
                }
            }
        }
        return mountainRock(x, y, z).defaultBlockState();
    }

    /** Returns whether the portal temple's mouth has air at this lateral position and height; the opening goes on. */
    private boolean isOpening(int lateral, int y) {
        ArenaShape shape = layout.shape();
        return y > depth && layout.entrance().isCaveAir(shape.columnX(mouth, lateral), y - depth,
                shape.columnZ(mouth, lateral));
    }

    /** Returns whether a block of the interior is water or air: between the ground and the ceiling, off the pillars. */
    private boolean isOpen(int x, int y, int z) {
        return isInterior(x, z) && y > groundTop[x][z] && y < underside[x][z] && !isPillar(x, y, z);
    }

    /**
     * Returns whether a block is rock: around the cave outside its niches, in the cave wall outside the opening, below
     * an interior column's ground, in its ceiling or in a pillar.
     */
    private boolean isRock(int x, int y, int z) {
        if (x < 0 || z < 0 || x >= layout.width() || z >= layout.width()) {
            return false;
        }
        return switch (kind[x][z]) {
            case ROCK -> !isNiche(x, y, z);
            case PASSAGE -> !isOpening(lateral(x, z), y);
            case INTERIOR -> !isOpen(x, y, z);
            default -> false;
        };
    }

    /** Returns whether a block belongs to a pillar: within its radius, flaring towards the floor and the ceiling. */
    private boolean isPillar(int x, int y, int z) {
        int index = nearPillar[x][z];
        if (index == 0) {
            return false;
        }
        Pillar pillar = pillars.get(index - 1);
        double flare = PILLAR_FLARE * (Math.max(0, 1 - (y - groundTop[x][z]) / PILLAR_FLARE_REACH)
                + Math.max(0, 1 - (underside[x][z] - 1 - y) / PILLAR_FLARE_REACH));
        double wobble = 1.2 * (layout.noise(531, (x + 0.7 * y) / 2.5, (z - 0.5 * y) / 2.5) - 0.5);
        return StrictMath.hypot(axial(x, z) - pillar.axial, lateral(x, z) - pillar.lateral)
                <= pillar.radius + flare + wobble;
    }

    private BlockState interiorBlock(int x, int y, int z) {
        if (y == 1 && vent[x][z]) {
            // Buried on the bedrock, so nobody sees it; its bubbles rise from the floor above it.
            return ModBlocks.AIR_VENT.get().defaultBlockState();
        }
        int floor = floorTop[x][z];
        if (y < floor) {
            return mountainRock(x, y, z).defaultBlockState();
        }
        if (y == floor) {
            return floorBlock(x, y, z).defaultBlockState();
        }
        if (y <= groundTop[x][z]) {
            return boulder(x, y, z, y - floor - 1).defaultBlockState();
        }
        if (y >= underside[x][z]) {
            if (y == underside[x][z] && stalactite[x][z] > 0) {
                return stalactiteRoot(x, y, z).defaultBlockState();
            }
            return mountainRock(x, y, z).defaultBlockState();
        }
        if (isPillar(x, y, z)) {
            return pillar(x, y, z, y - groundTop[x][z] - 1).defaultBlockState();
        }
        boolean water = y <= surface();
        BlockState decoration = decorationAt(x, y, z, water);
        if (decoration != null) {
            return decoration;
        }
        return water ? fluid() : Blocks.AIR.defaultBlockState();
    }

    /**
     * Returns a block of a boulder or loose rock on the floor.
     *
     * @param up blocks above the floor's top block, from 0
     */
    protected Block boulder(int x, int y, int z, int up) {
        return pick(BOULDER, layout.hash(x ^ (y << 20), z, 506));
    }

    /** Returns the ceiling's block from which a stalactite hangs. */
    protected Block stalactiteRoot(int x, int y, int z) {
        return Blocks.DRIPSTONE_BLOCK;
    }

    /**
     * Returns a block of a pillar between the ground and the ceiling.
     *
     * @param up blocks above the column's ground, from 0
     */
    protected Block pillar(int x, int y, int z, int up) {
        return mountainRock(x, y, z);
    }

    /** Returns whether seagrass and kelp grow in the cave. */
    protected boolean hasPlants() {
        return true;
    }

    /** Returns the floor's top block: gravel in the clearing, rock on outcrops, patches of sediment elsewhere. */
    protected Block floorBlock(int x, int y, int z) {
        if (outcrop[x][z]) {
            return mountainRock(x, y, z);
        }
        if (middleDistance(x, z) < clearing + RING_WIDTH) {
            return Blocks.GRAVEL;
        }
        double patch = layout.noise(550, x / 10.0, z / 10.0);
        return SEDIMENT[patch < 0.4 ? 0 : patch < 0.75 ? 1 : 2];
    }

    /** Returns the dripstone, glow berries, sea pickles or glow lichen at a block of water or air, or null. */
    private BlockState decorationAt(int x, int y, int z, boolean water) {
        int hanging = stalactite[x][z];
        if (hanging > 0 && y >= underside[x][z] - hanging) {
            return dripstone(Direction.DOWN, underside[x][z] - 1 - y, hanging, water);
        }
        int vine = berryVine[x][z];
        if (vine > 0 && y >= underside[x][z] - vine) {
            boolean berries = Math.floorMod(layout.hash(x ^ (y << 20), z, 507), 100) < BERRY_PERCENT;
            return y == underside[x][z] - vine ? Blocks.CAVE_VINES.defaultBlockState()
                    .setValue(GrowingPlantHeadBlock.AGE, GrowingPlantHeadBlock.MAX_AGE).setValue(CaveVines.BERRIES,
                            berries)
                    : Blocks.CAVE_VINES_PLANT.defaultBlockState().setValue(CaveVines.BERRIES, berries);
        }
        int rising = stalagmite[x][z];
        if (rising > 0 && y <= groundTop[x][z] + rising) {
            return dripstone(Direction.UP, y - groundTop[x][z] - 1, rising, water);
        }
        if (pickles[x][z] > 0 && y == groundTop[x][z] + 1) {
            return Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, (int) pickles[x][z]);
        }
        BlockState grown = water && hasPlants() ? growthAt(x, y, z) : null;
        return grown != null ? grown : lichen(x, y, z, water);
    }

    /** Returns the seagrass or kelp at a block of water above a column's ground, or null. */
    private BlockState growthAt(int x, int y, int z) {
        int above = y - groundTop[x][z];
        int plant = growth[x][z];
        if (plant == 1) {
            return above == 1 ? Blocks.SEAGRASS.defaultBlockState() : null;
        }
        if (plant == 2) {
            return above > 2 ? null : Blocks.TALL_SEAGRASS.defaultBlockState().setValue(TallSeagrassBlock.HALF,
                    above == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
        }
        int length = plant - 2;
        if (plant < 3 || above < 1 || above > length) {
            return null;
        }
        // Fully grown, so it never grows longer.
        return above < length ? Blocks.KELP_PLANT.defaultBlockState()
                : Blocks.KELP.defaultBlockState().setValue(KelpBlock.AGE, KelpBlock.MAX_AGE);
    }

    /**
     * Returns a block of a stalactite or stalagmite: pointed dripstone, counted from its root, tapering to its tip;
     * waterlogged under water.
     */
    protected BlockState dripstone(Direction tip, int fromRoot, int length, boolean water) {
        DripstoneThickness thickness = fromRoot == length - 1 ? DripstoneThickness.TIP
                : fromRoot == length - 2 ? DripstoneThickness.FRUSTUM
                : fromRoot == 0 ? DripstoneThickness.BASE : DripstoneThickness.MIDDLE;
        return Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(PointedDripstoneBlock.TIP_DIRECTION, tip)
                .setValue(PointedDripstoneBlock.THICKNESS, thickness)
                .setValue(BlockStateProperties.WATERLOGGED, water);
    }

    /**
     * Returns glow lichen at a block of water or air in its patches, on every face of rock beside it or above it, and
     * always around the opening to the portal temple, marking the way out; not on the floor, nor elsewhere in front of
     * the exit; or null.
     */
    private BlockState lichen(int x, int y, int z, boolean water) {
        if (!isExitFrame(x, y, z) && (layout.noise(570, (x + 0.5 * y) / 5.0, (z - 0.3 * y) / 5.0) <= LICHEN_FROM
                || Math.floorMod(layout.hash(x ^ (y << 20), z, 508), 100) >= LICHEN_PERCENT
                || exitDistance(x, z) < EXIT_GAP)) {
            return null;
        }
        BlockState lichen = null;
        for (Direction side : Direction.values()) {
            if (side == Direction.DOWN || !isRock(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ())) {
                continue;
            }
            BlockState base = lichen == null ? Blocks.GLOW_LICHEN.defaultBlockState()
                    .setValue(BlockStateProperties.WATERLOGGED, water) : lichen;
            lichen = base.setValue(MultifaceBlock.getFaceProperty(side), true);
        }
        return lichen;
    }

    /** Returns whether a block of water lies on the cave wall around the opening, within two blocks of its edge. */
    private boolean isExitFrame(int x, int y, int z) {
        int lateral = lateral(x, z);
        if (axial(x, z) != mouth - 1 || isOpening(lateral, y)) {
            return false;
        }
        for (int dl = -2; dl <= 2; dl++) {
            for (int dy = -2; dy <= 2; dy++) {
                if (isOpening(lateral + dl, y + dy)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Returns the rock: deepslate at the bottom, patches of dripstone and thin streaks of calcite, otherwise layers a
     * few blocks thick speckled with loose stones.
     */
    private Block rock(int x, int y, int z) {
        long roll = layout.hash(x ^ (y << 20), z, 583);
        if (y < bottom + DEEP_LAYER * (1 + layout.noise(584, x / 8.0, z / 8.0))) {
            return pick(DEEP, roll);
        }
        if (layout.noise(581, (x + 0.5 * y) / 5.0, (z - 0.4 * y) / 5.0) > DRIPSTONE_PATCH_FROM) {
            return Blocks.DRIPSTONE_BLOCK;
        }
        if (Math.abs(layout.noise(582, (x + 0.3 * y) / 7.0, (z + 0.6 * y) / 7.0) - 0.5) < CALCITE_STREAK) {
            return Blocks.CALCITE;
        }
        if (Math.floorMod(roll >> 8, 100) < SPECKLE_PERCENT) {
            return pick(SPECKLE, roll >> 16);
        }
        int band = Math.floorDiv(y + (int) Math.round(3 * layout.noise(580, x / 12.0, z / 12.0)), 3);
        return LAYERS[Math.floorMod(band, LAYERS.length)];
    }

    @Override
    protected Block portalFrame() {
        return Blocks.MOSSY_COBBLESTONE;
    }

    @Override
    protected Block portalFrame(int x, int y, int z) {
        return isPortalCorner(x, y, z) ? Blocks.DRIPSTONE_BLOCK : portalFrame();
    }

    @Override
    protected Block stairs() {
        return Blocks.COBBLESTONE_STAIRS;
    }

    @Override
    protected Block railingWall() {
        return Blocks.COBBLESTONE_WALL;
    }

    @Override
    protected Block mountainRock(int x, int y, int z) {
        return rock(x, y, z);
    }

    @Override
    protected Block fallRoof(int x, int y, int z) {
        return mountainRock(x, y, z);
    }

    /** The temple's rock, in the layout's coordinates: masonry where it touches the temple's air, rock elsewhere. */
    @Override
    protected Block solid(int x, int y, int z, int ground) {
        Block masonry = temple.rock(x, y, z);
        return masonry != null ? masonry : mountainRock(x, y, z);
    }

    @Override
    protected BlockState caveAir(int x, int y, int z) {
        return temple.air(x, y, z);
    }

    @Override
    protected BlockState decoration(int x, int y, int z, int ground) {
        return null;
    }

    /** Returns the portal temple's materials. */
    protected PortalTempleStyle templeStyle() {
        return TEMPLE;
    }

    @Override
    PortalTempleBlocks temple() {
        return temple;
    }
}
