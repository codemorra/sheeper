package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import de.codemorra.sheeper.block.PortalInscriptionBlock;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TallSeagrassBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * The water arena's sunken hall layout (D146): a flooded ruin of stone bricks, calcite and copper in its aged variants,
 * a rectangle aligned with the portal's axis and centred on the basin's centre. Pillars stand on a grid of bays and
 * pilasters where its lines meet the walls. The decorated ceiling lies right on the water: calcite ribs over the grid's
 * lines, coffers framed in copper with a copper medallion; in a fifth of the bays it has broken up into a pocket of
 * air. In the middle a clearing without pillars holds a sunken fountain: a low, gapped ring wall with a copper edge
 * around a mosaic floor, a few corals on it. Some pillars have fallen: a stump stands on the floor, a remnant hangs
 * from the ceiling and the shaft lies beside them among rubble. Stones are missing in walls and pillars, the floor of
 * tiles has broken open one or two levels deep, drifts of sand and gravel and loose slabs and stairs lie about; sparse
 * seagrass, a few groves of kelp, sea pickles and corals on the rubble; sea lanterns glow in some pillars and
 * pilasters. Air vents lie buried under the floor, spread evenly. The basin's raised portal temple lies behind the near
 * short side, its floor halfway down the water, its mouth the end wall of the middle bay at that end: a dry opening
 * framed in copper, marked by a copper mosaic between four lit pillars: the water ends at the wall's face, and swimmers
 * step out of it onto the opening's dry floor, one block before the hall's barrier.
 */
final class WaterHallTemplate extends WaterArenaTemplate {
    /** Copper aged to its later stages, mostly oxidized. */
    private static final Block[] AGED_CUT_COPPER = { Blocks.EXPOSED_CUT_COPPER, Blocks.WEATHERED_CUT_COPPER,
            Blocks.WEATHERED_CUT_COPPER, Blocks.OXIDIZED_CUT_COPPER, Blocks.OXIDIZED_CUT_COPPER,
            Blocks.OXIDIZED_CUT_COPPER };
    private static final Block[] AGED_COPPER = { Blocks.EXPOSED_COPPER, Blocks.WEATHERED_COPPER,
            Blocks.OXIDIZED_COPPER, Blocks.OXIDIZED_COPPER };
    /** The temple: weathered stone bricks with calcite, and aged copper in ceilings, pilasters and the floor. */
    private static final PortalTempleStyle TEMPLE = new PortalTempleStyle(
            new Block[] { Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS,
                    Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS,
                    Blocks.CALCITE, Blocks.OXIDIZED_CUT_COPPER },
            Blocks.OXIDIZED_CUT_COPPER,
            new Block[] { Blocks.OXIDIZED_CUT_COPPER, Blocks.WEATHERED_CUT_COPPER, Blocks.CRACKED_STONE_BRICKS,
                    Blocks.MOSSY_STONE_BRICKS },
            new Block[] { Blocks.POLISHED_ANDESITE, Blocks.POLISHED_ANDESITE, Blocks.CALCITE,
                    Blocks.CRACKED_STONE_BRICKS },
            Blocks.STONE, new Block[] { Blocks.OXIDIZED_CUT_COPPER, Blocks.OXIDIZED_CUT_COPPER,
                    Blocks.WEATHERED_CUT_COPPER, Blocks.CRACKED_STONE_BRICKS },
            Blocks.OXIDIZED_COPPER, Blocks.CHISELED_STONE_BRICKS, Blocks.OXIDIZED_CUT_COPPER_STAIRS,
            Blocks.OXIDIZED_CUT_COPPER_SLAB, new Block[] { Blocks.CANDLE }, Blocks.DARK_PRISMARINE, null, null, null,
            PortalInscriptionBlock.Style.COPPER);

    private static final Block[] MASONRY = { Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS,
            Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS,
            Blocks.CRACKED_STONE_BRICKS, Blocks.POLISHED_ANDESITE, Blocks.ANDESITE };
    /** Where a brick has fallen out of the masonry, the rough rock behind it. */
    private static final Block[] BARE = { Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.STONE,
            Blocks.ANDESITE };
    private static final Block[] ROCK = { Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.ANDESITE };
    private static final Block[] RUBBLE = { Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.STONE_BRICKS,
            Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.ANDESITE, Blocks.CALCITE };
    /** The floor where it has broken open: rubble, gravel and the rock below. */
    private static final Block[] BROKEN_FLOOR = { Blocks.GRAVEL, Blocks.COBBLESTONE, Blocks.STONE,
            Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE };
    private static final Block[] COFFER = { Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.POLISHED_ANDESITE,
            Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS };
    /** Loose pieces lying on the floor and the rubble. */
    private static final Block[] SLABS = { Blocks.STONE_BRICK_SLAB, Blocks.STONE_BRICK_SLAB,
            Blocks.MOSSY_STONE_BRICK_SLAB, Blocks.COBBLESTONE_SLAB, Blocks.WEATHERED_CUT_COPPER_SLAB,
            Blocks.OXIDIZED_CUT_COPPER_SLAB };
    private static final Block[] STAIRS = { Blocks.STONE_BRICK_STAIRS, Blocks.MOSSY_STONE_BRICK_STAIRS,
            Blocks.OXIDIZED_CUT_COPPER_STAIRS, Blocks.WEATHERED_CUT_COPPER_STAIRS };
    private static final Block[] CORAL_PLANTS = { Blocks.TUBE_CORAL, Blocks.BRAIN_CORAL, Blocks.BUBBLE_CORAL,
            Blocks.FIRE_CORAL, Blocks.HORN_CORAL };
    private static final Block[] CORAL_FANS = { Blocks.TUBE_CORAL_FAN, Blocks.BRAIN_CORAL_FAN,
            Blocks.BUBBLE_CORAL_FAN, Blocks.FIRE_CORAL_FAN, Blocks.HORN_CORAL_FAN };

    private static final byte OUTSIDE = 0;
    /** The portal temple and its rock, placed by the layout as they are. */
    private static final byte HALL_ROCK = 1;
    /** The end wall in the portal temple's mouth, where the dry opening leads through it to the barrier. */
    private static final byte PASSAGE = 2;
    /** The hall's walls, and the masonry around the portal temple. */
    private static final byte WALL = 3;
    private static final byte INTERIOR = 4;

    /** What lies on the floor of a column, up to its top; 0, the arrays' default, for the bare floor. */
    private static final byte SAND = 1;
    private static final byte GRAVEL = 2;
    private static final byte RUBBLE_MOUND = 3;
    private static final byte FALLEN_SHAFT = 4;
    private static final byte RING_WALL = 5;

    /** What grows or lies on a column's top; 0 for nothing. */
    private static final byte SEAGRASS = 1;
    private static final byte TALL_SEAGRASS = 2;
    private static final byte KELP = 3;
    private static final byte CORAL = 4;
    private static final byte CORAL_FAN = 5;
    private static final byte PICKLES = 6;
    private static final byte SLAB = 7;
    private static final byte STAIR = 8;

    /**
     * The walls are this thick, but for the end wall in the portal temple's mouth, and the masonry around the portal
     * hall reaches this far (test values).
     */
    private static final int WALL_THICKNESS = 3;
    private static final int ENTRANCE_SHELL = 3;
    /** The pillars stand about this far apart, centre to centre (test value). */
    private static final double BAY = 11;
    /** Pillars, pilasters and the ribs over them are three blocks wide. */
    private static final int RIB_HALF = 1;
    /** The rock reaches this far above the arena's ceiling and above the highest pocket of air. */
    private static final int ROOF_ABOVE_CEILING = 3;
    /** The copper mosaic on the exit bay's floor reaches this far from its middle (test value). */
    private static final double MOSAIC_RADIUS = 3.5;
    /** The clearing's radius by the area, within bounds (test values). */
    private static final double CLEARING_SHARE = 0.1;
    private static final double MIN_CLEARING = 9;
    private static final double MAX_CLEARING = 12;
    /**
     * The fountain's ring wall at the clearing's edge: this wide and high, broken by this many gaps this wide; corals
     * and sea pickles on its top (test values).
     */
    private static final double RING_WIDTH = 2;
    private static final int RING_HEIGHT = 2;
    private static final int RING_GAPS = 3;
    private static final double RING_GAP_WIDTH = 3;
    private static final int RING_CORAL_PERCENT = 12;
    private static final int RING_PICKLE_PERCENT = 8;
    /**
     * The floor's tiles lie this far above the arena's depth; where it has broken open, one or two levels lower, above
     * these noise values (test values).
     */
    private static final int FLOOR_LEVELS = 2;
    private static final double BROKEN_FLOOR_SCALE = 7;
    private static final double BROKEN_ONE_FROM = 0.58;
    private static final double BROKEN_TWO_FROM = 0.72;
    /**
     * The ceiling has broken up into a pocket of air in this share of the bays, with this radius plus up to the span,
     * up to this high (test values).
     */
    private static final int POCKET_PERCENT = 20;
    private static final double POCKET_RADIUS = 2;
    private static final double POCKET_RADIUS_SPAN = 1.5;
    private static final int POCKET_HEIGHT = 4;
    /** This share of the pillars has fallen (test value). */
    private static final int FALLEN_PERCENT = 30;
    /**
     * A fallen pillar's stump is up to this high and its remnant hangs up to this far from the ceiling; its shaft lies
     * beside it, this long plus up to the span, with rubble around the stump up to this high (test values).
     */
    private static final int STUMP_MAX = 5;
    private static final int REMNANT_MAX = 3;
    private static final int SHAFT_LENGTH = 4;
    private static final int SHAFT_LENGTH_SPAN = 4;
    private static final double MOUND_RADIUS = 3;
    private static final double MOUND_HEIGHT = 2;
    /** Shares of the masonry's blocks that have fallen out, leaving water, or left bare rock (test values). */
    private static final int MISSING_STONE_PERCENT = 8;
    private static final int BARE_STONE_PERCENT = 6;
    /** Floor tiles: shares cracked and mossy (test values). */
    private static final int CRACKED_TILE_PERCENT = 18;
    private static final int MOSSY_TILE_PERCENT = 12;
    /**
     * Drifts of sand and gravel where their noise, raised towards the walls, exceeds the value; two blocks high above
     * the second value (test values).
     */
    private static final double DRIFT_FROM = 0.62;
    private static final double DRIFT_DEEP_FROM = 0.8;
    private static final double DRIFT_WALL_BONUS = 0.25;
    private static final double DRIFT_WALL_REACH = 6;
    /** One pillar in this many and every second pilaster holds sea lanterns, halfway up the water (test value). */
    private static final int LANTERN_PILLAR_EVERY = 3;
    /** Growth and loose pieces (test values). */
    private static final int SEAGRASS_PERCENT = 22;
    private static final int TALL_SEAGRASS_PERCENT = 5;
    private static final int CLEARING_SEAGRASS_PERCENT = 4;
    private static final int PIECE_PERCENT = 5;
    private static final double KELP_SCALE = 8;
    private static final double KELP_FROM = 0.72;
    private static final int KELP_PERCENT = 35;
    private static final int RUBBLE_CORAL_PERCENT = 6;
    private static final int RUBBLE_PICKLE_PERCENT = 8;
    private static final int RUBBLE_PIECE_PERCENT = 12;
    /** Nothing grows within this many blocks below the water's top block (test value). */
    private static final int GROWTH_BELOW_SURFACE = 2;
    /** Air vents: spacing, candidates per vent and gaps to the walls and the exit (test values). */
    private static final double VENT_SPACING = 8;
    private static final int VENT_CANDIDATES = 24;
    private static final int VENT_WALL_GAP = 3;
    /** Fallen pillars, broken floor, drifts and vents keep this far from the way out. */
    private static final double EXIT_GAP = 6;

    private record Pocket(int axial, int lateral, double radius) {
    }

    /** A pillar at a crossing of the grid's lines; a fallen one leaves a stump and a remnant under the ceiling. */
    private record Pillar(int axial, int lateral, boolean fallen, int stump, int remnant, boolean lanterns) {
    }

    private final int floor;
    /** The highest y of the hall's rock. */
    private final int roofTop;
    /** The hall spans these axial and lateral positions. */
    private final int axialEnd;
    private final int lateralMin;
    private final int lateralMax;
    /** The grid's lines, the walls' first rows included at both ends. */
    private final int[] axialLines;
    private final int[] lateralLines;
    /** The middle of the exit's bay: the middle one across the hall at the portal's end. */
    private final double exitAxial;
    private final double exitLateral;
    private final double clearing;
    private final double[] ringGaps = new double[RING_GAPS];
    private final List<Pocket> pockets = new ArrayList<>();
    private final List<Pillar> pillars = new ArrayList<>();

    private final PortalTempleBlocks temple = new PortalTempleBlocks(layout, TEMPLE);
    private final byte[][] kind;
    private final float[][] entranceDistance;
    /** For interior columns: the pillar standing on it plus one, or 0; and whether it is a pilaster on the wall. */
    private final short[][] pillar;
    private final boolean[][] pilaster;
    /** The lowest y of the ceiling over each interior column. */
    private final short[][] underside;
    /** The y of each interior column's floor, lower where it has broken open. */
    private final short[][] floorTop;
    /** The y of each interior column's top, the floor or what lies on it, and what that is. */
    private final short[][] top;
    private final byte[][] cover;
    private final byte[][] growth;
    private final short[][] kelpTip;
    private final boolean[][] vent;
    private int interiorArea;

    /**
     * @param area the interior's target area
     * @param depth blocks from the water surface down to the deepest point of the hall's floor
     * @param ventPercent the air vent density in percent of the highest sensible density
     * @param seed the arena seed
     * @throws IllegalStateException if the hall does not fit the basin's footprint
     */
    WaterHallTemplate(int area, int depth, int ventPercent, long seed) {
        // The raised portal temple's floor lies halfway down the water, so swimmers leave the water through its mouth.
        super(WaterArenaVariant.HALL, new LavaArenaLayout(WaterArenaVariant.HALL.skeleton(), area,
                new LavaTerrain(LavaArenaLimits.MIN_CRATER_LAKE_PERCENT, 0, false, false, false, 0),
                WaterArenaVariant.HALL.generationSeed(seed), WaterArenaVariant.HALL.features()), depth,
                LavaArenaEntrance.CAVE_FLOOR + depth / 2);
        long generationSeed = WaterArenaVariant.HALL.generationSeed(seed);
        SplittableRandom random = new SplittableRandom(generationSeed ^ 0x2b7e151628aed2a6L);
        ArenaShape shape = layout.shape();
        LavaArenaEntrance entrance = layout.entrance();
        int width = layout.width();
        floor = surface() - depth + FLOOR_LEVELS;
        roofTop = Math.max(depth + ArenaBoundary.CEILING, surface() + POCKET_HEIGHT) + ROOF_ABOVE_CEILING;
        // The near short side's wall is the portal temple's mouth, so its barrier lies one block into the wall; the
        // width makes up the area.
        axialEnd = entrance.mouth() - 1;
        int length = 2 * axialEnd + 1;
        int across = Math.max(3 * (int) Math.ceil(BAY), (int) Math.round(area / (double) length));
        lateralMin = 1 - across / 2;
        lateralMax = lateralMin + across - 1;
        int reach = shape.center() - 1 - WALL_THICKNESS;
        if (axialEnd > reach || lateralMax > reach || -lateralMin > reach) {
            throw new IllegalStateException("Sunken hall exceeds its footprint");
        }
        axialLines = gridLines(-axialEnd - 1, axialEnd + 1, false);
        // An odd number of bays across puts a bay's middle on the portal's axis.
        lateralLines = gridLines(lateralMin - 1, lateralMax + 1, true);
        int exitBay = (lateralLines.length - 1) / 2;
        exitAxial = (axialLines[axialLines.length - 2] + axialLines[axialLines.length - 1]) / 2.0;
        exitLateral = (lateralLines[exitBay] + lateralLines[exitBay + 1]) / 2.0;
        clearing = Math.max(MIN_CLEARING, Math.min(MAX_CLEARING, CLEARING_SHARE * Math.sqrt(area)));
        for (int i = 0; i < RING_GAPS; i++) {
            ringGaps[i] = (i + random.nextDouble() * 0.6) * 2 * Math.PI / RING_GAPS;
        }

        kind = new byte[width][width];
        boolean[][] interior = new boolean[width][width];
        boolean[][] way = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                byte hall = layout.entranceAt(x, z);
                int axial = shape.axial(x, z);
                int lateral = shape.lateral(x, z);
                if (axial == entrance.mouth() && lateral >= entrance.mouthLeft() - 3
                        && lateral <= entrance.mouthRight() + 3) {
                    kind[x][z] = PASSAGE;
                } else if (axial == entrance.mouth() && lateral >= lateralMin - WALL_THICKNESS
                        && lateral <= lateralMax + WALL_THICKNESS) {
                    // The end wall replaces the portal temple's rock in front of its barrier.
                    kind[x][z] = WALL;
                } else if (hall == LavaArenaEntrance.CAVE || hall == LavaArenaEntrance.CAVE_ROCK) {
                    kind[x][z] = HALL_ROCK;
                } else if (Math.abs(axial) <= axialEnd && lateral >= lateralMin && lateral <= lateralMax) {
                    kind[x][z] = INTERIOR;
                    interior[x][z] = true;
                    interiorArea++;
                }
                way[x][z] = kind[x][z] == HALL_ROCK || kind[x][z] == PASSAGE;
            }
        }
        entranceDistance = LavaArenaLayout.distanceToNearest(way, true);
        float[][] toInterior = LavaArenaLayout.distanceToNearest(interior, true);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (kind[x][z] == OUTSIDE && (toInterior[x][z] <= WALL_THICKNESS + 0.5
                        || entranceDistance[x][z] <= ENTRANCE_SHELL)) {
                    kind[x][z] = WALL;
                }
            }
        }

        pillar = new short[width][width];
        pilaster = new boolean[width][width];
        underside = new short[width][width];
        floorTop = new short[width][width];
        top = new short[width][width];
        cover = new byte[width][width];
        growth = new byte[width][width];
        kelpTip = new short[width][width];
        vent = new boolean[width][width];
        placePillars(random);
        breakFloor();
        planPockets(random);
        shapeCeiling();
        coverFloor(random);
        placeVents(ventPercent, new SplittableRandom(generationSeed ^ 0x7a1c5e3b9d24f681L));
        grow();
    }

    /**
     * Returns the grid's lines between two walls: the walls themselves and, between them, lines as evenly spaced as
     * whole columns allow, about a bay apart.
     *
     * @param odd whether the number of bays must be odd
     */
    private static int[] gridLines(int from, int to, boolean odd) {
        int bays = Math.max(odd ? 3 : 2, (int) Math.round((to - from) / BAY));
        if (odd && bays % 2 == 0) {
            bays += (to - from) / (double) bays > BAY ? 1 : -1;
        }
        int[] lines = new int[bays + 1];
        for (int i = 0; i <= bays; i++) {
            lines[i] = (int) Math.round(from + i * (to - from) / (double) bays);
        }
        return lines;
    }

    /** Returns the distance to the nearest of the lines, in columns. */
    private static int lineDistance(int[] lines, int position) {
        int nearest = Integer.MAX_VALUE;
        for (int line : lines) {
            nearest = Math.min(nearest, Math.abs(position - line));
        }
        return nearest;
    }

    /** Returns the index of the bay a position lies in, or of the bay after the line it lies on. */
    private static int bay(int[] lines, int position) {
        int index = 0;
        while (index < lines.length - 2 && position >= lines[index + 1]) {
            index++;
        }
        return index;
    }

    private double middleDistance(int axial, int lateral) {
        return StrictMath.hypot(axial, lateral - 0.5 * (lateralMin + lateralMax));
    }

    private double exitDistance(int axial, int lateral) {
        return StrictMath.hypot(axial - exitAxial, lateral - exitLateral);
    }

    private int axial(int x, int z) {
        return layout.shape().axial(x, z);
    }

    private int lateral(int x, int z) {
        return layout.shape().lateral(x, z);
    }

    private boolean isInteriorColumn(int axial, int lateral) {
        return Math.abs(axial) <= axialEnd && lateral >= lateralMin && lateral <= lateralMax;
    }

    /** The fountain's floor inside its ring wall, which stands at the clearing's edge. */
    @Override
    double homeRadius() {
        return clearing - RING_WIDTH;
    }

    /** Returns whether a column belongs to the fountain's ring wall: at the clearing's edge, outside its gaps. */
    private boolean isRing(int axial, int lateral) {
        double distance = middleDistance(axial, lateral);
        if (distance >= clearing || distance < clearing - RING_WIDTH) {
            return false;
        }
        double angle = StrictMath.atan2(lateral - 0.5 * (lateralMin + lateralMax), axial);
        double halfGap = RING_GAP_WIDTH / 2 / clearing;
        for (double gap : ringGaps) {
            double off = Math.abs(Math.IEEEremainder(angle - gap, 2 * Math.PI));
            if (off < halfGap) {
                return false;
            }
        }
        return true;
    }

    /**
     * Places a pillar on each inner crossing of the grid's lines outside the clearing, a share of them fallen but none
     * at the exit's bay, and pilasters where the lines meet the walls.
     */
    private void placePillars(SplittableRandom random) {
        for (int i = 1; i < axialLines.length - 1; i++) {
            for (int j = 1; j < lateralLines.length - 1; j++) {
                int axial = axialLines[i];
                int lateral = lateralLines[j];
                if (middleDistance(axial, lateral) < clearing + RIB_HALF + 1) {
                    continue;
                }
                boolean exitCorner = exitDistance(axial, lateral) < BAY;
                boolean fallen = random.nextInt(100) < FALLEN_PERCENT && !exitCorner;
                pillars.add(new Pillar(axial, lateral, fallen, 1 + random.nextInt(STUMP_MAX),
                        1 + random.nextInt(REMNANT_MAX),
                        exitCorner || Math.floorMod(layout.hash(axial, lateral, 401), LANTERN_PILLAR_EVERY) == 0));
                for (int da = -RIB_HALF; da <= RIB_HALF; da++) {
                    for (int dl = -RIB_HALF; dl <= RIB_HALF; dl++) {
                        int px = layout.shape().columnX(axial + da, lateral + dl);
                        int pz = layout.shape().columnZ(axial + da, lateral + dl);
                        pillar[px][pz] = (short) pillars.size();
                    }
                }
            }
        }
        int width = layout.width();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (kind[x][z] != INTERIOR || pillar[x][z] != 0) {
                    continue;
                }
                int axial = axial(x, z);
                int lateral = lateral(x, z);
                boolean endWall = Math.abs(axial) == axialEnd;
                boolean sideWall = lateral == lateralMin || lateral == lateralMax;
                pilaster[x][z] = endWall && lineDistance(lateralLines, lateral) <= RIB_HALF
                        || sideWall && lineDistance(axialLines, axial) <= RIB_HALF;
            }
        }
    }

    /**
     * Breaks the floor open one or two levels deep in broad patches, never under pillars and pilasters, nor in the
     * clearing or under the exit; the deepest level is reached at least once, so the hall is as deep as its depth.
     */
    private void breakFloor() {
        int width = layout.width();
        double deepest = -1;
        int deepestX = -1;
        int deepestZ = -1;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                floorTop[x][z] = (short) floor;
                if (kind[x][z] != INTERIOR || pillar[x][z] != 0 || pilaster[x][z]
                        || middleDistance(axial(x, z), lateral(x, z)) < clearing + 1
                        || exitDistance(axial(x, z), lateral(x, z)) < EXIT_GAP) {
                    continue;
                }
                double noise = layout.noise(420, x / BROKEN_FLOOR_SCALE, z / BROKEN_FLOOR_SCALE);
                floorTop[x][z] = (short) (floor - (noise > BROKEN_TWO_FROM ? 2 : noise > BROKEN_ONE_FROM ? 1 : 0));
                if (noise > deepest) {
                    deepest = noise;
                    deepestX = x;
                    deepestZ = z;
                }
            }
        }
        if (deepestX >= 0) {
            floorTop[deepestX][deepestZ] = (short) (floor - FLOOR_LEVELS);
        }
    }

    /**
     * Plans the pockets of air where the ceiling has broken up: in a share of all bays, drawn at random among those
     * away from the exit, so fewer where the exit leaves too few.
     */
    private void planPockets(SplittableRandom random) {
        int bays = (axialLines.length - 1) * (lateralLines.length - 1);
        List<int[]> candidates = new ArrayList<>();
        for (int i = 0; i < axialLines.length - 1; i++) {
            for (int j = 0; j < lateralLines.length - 1; j++) {
                int axial = (axialLines[i] + axialLines[i + 1]) / 2;
                int lateral = (lateralLines[j] + lateralLines[j + 1]) / 2;
                if (exitDistance(axial, lateral) >= 2 * BAY) {
                    candidates.add(new int[] { axial, lateral });
                }
            }
        }
        int wanted = Math.min(candidates.size(), Math.round(bays * POCKET_PERCENT / 100f));
        for (int n = 0; n < wanted; n++) {
            int[] bay = candidates.remove(random.nextInt(candidates.size()));
            pockets.add(new Pocket(bay[0], bay[1], POCKET_RADIUS + random.nextDouble() * POCKET_RADIUS_SPAN));
        }
    }

    /** Returns how high a pocket of air reaches above the water at a column, 0 outside the pockets. */
    private int pocketHeight(int x, int z) {
        int axial = axial(x, z);
        int lateral = lateral(x, z);
        for (Pocket pocket : pockets) {
            double ragged = pocket.radius * (0.8 + 0.4 * layout.noise(421, x / 2.0, z / 2.0));
            double share = 1 - StrictMath.hypot(axial - pocket.axial, lateral - pocket.lateral) / ragged;
            if (share > 0) {
                return Math.max(1, (int) Math.round(POCKET_HEIGHT * Math.sqrt(share)));
            }
        }
        return 0;
    }

    /** Sets the ceiling over every interior column right above the water, higher in the pockets of air. */
    private void shapeCeiling() {
        int width = layout.width();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (kind[x][z] != INTERIOR) {
                    continue;
                }
                underside[x][z] = (short) (surface() + 1 + pocketHeight(x, z));
            }
        }
    }

    /**
     * Raises the fountain's ring wall, lays the fallen pillars' shafts beside their stumps with rubble around them,
     * rubble under the pockets where the ceiling came down, and drifts of sand and gravel, more of them towards the
     * walls; the clearing and the exit stay free.
     */
    private void coverFloor(SplittableRandom random) {
        int width = layout.width();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                top[x][z] = floorTop[x][z];
                if (kind[x][z] != INTERIOR || pillar[x][z] != 0 || pilaster[x][z]) {
                    continue;
                }
                int axial = axial(x, z);
                int lateral = lateral(x, z);
                if (isRing(axial, lateral)) {
                    cover[x][z] = RING_WALL;
                    top[x][z] = (short) (floor + RING_HEIGHT);
                    continue;
                }
                if (middleDistance(axial, lateral) < clearing || exitDistance(axial, lateral) < EXIT_GAP) {
                    continue;
                }
                int mound = mound(x, z, axial, lateral);
                if (mound > 0) {
                    cover[x][z] = RUBBLE_MOUND;
                    top[x][z] = (short) (floorTop[x][z] + mound);
                    continue;
                }
                int toWall = Math.min(axialEnd - Math.abs(axial), Math.min(lateral - lateralMin, lateralMax - lateral));
                double drift = layout.noise(403, x / 9.0, z / 9.0)
                        + DRIFT_WALL_BONUS * Math.max(0, 1 - toWall / DRIFT_WALL_REACH);
                if (drift > DRIFT_FROM) {
                    cover[x][z] = layout.noise(404, x / 12.0, z / 12.0) > 0.6 ? GRAVEL : SAND;
                    top[x][z] = (short) (floorTop[x][z] + (drift > DRIFT_DEEP_FROM ? 2 : 1));
                }
            }
        }
        for (Pillar fallen : pillars) {
            if (fallen.fallen) {
                layShaft(fallen, random);
            }
        }
    }

    /** Returns the rubble's height around a fallen pillar's stump and under a pocket, highest in their middle. */
    private int mound(int x, int z, int axial, int lateral) {
        double share = 0;
        for (Pillar fallen : pillars) {
            if (fallen.fallen) {
                share = Math.max(share,
                        1 - (StrictMath.hypot(axial - fallen.axial, lateral - fallen.lateral) - RIB_HALF - 1)
                                / MOUND_RADIUS);
            }
        }
        for (Pocket pocket : pockets) {
            share = Math.max(share,
                    1 - StrictMath.hypot(axial - pocket.axial, lateral - pocket.lateral) / MOUND_RADIUS);
        }
        if (share <= 0) {
            return 0;
        }
        return (int) Math.round(MOUND_HEIGHT * Math.min(1, share) * (0.4 + 0.8 * layout.noise(405, x / 3.0, z / 3.0)));
    }

    /**
     * Lays a fallen pillar's shaft on the floor beside its stump in one of the four directions: three blocks wide,
     * rounded, outside the clearing, the other pillars and the exit.
     */
    private void layShaft(Pillar fallen, SplittableRandom random) {
        int direction = random.nextInt(4);
        int stepAxial = direction == 0 ? 1 : direction == 1 ? -1 : 0;
        int stepLateral = direction == 2 ? 1 : direction == 3 ? -1 : 0;
        int length = SHAFT_LENGTH + random.nextInt(SHAFT_LENGTH_SPAN + 1);
        for (int along = RIB_HALF + 2; along < RIB_HALF + 2 + length; along++) {
            for (int across = -RIB_HALF; across <= RIB_HALF; across++) {
                int axial = fallen.axial + stepAxial * along + stepLateral * across;
                int lateral = fallen.lateral + stepLateral * along + stepAxial * across;
                if (!isInteriorColumn(axial, lateral)) {
                    continue;
                }
                int x = layout.shape().columnX(axial, lateral);
                int z = layout.shape().columnZ(axial, lateral);
                if (pillar[x][z] != 0 || pilaster[x][z] || middleDistance(axial, lateral) < clearing
                        || exitDistance(axial, lateral) < EXIT_GAP) {
                    continue;
                }
                cover[x][z] = FALLEN_SHAFT;
                top[x][z] = (short) (floorTop[x][z] + (across == 0 ? 3 : 2));
            }
        }
    }

    /**
     * Places air vents under open floor by their density, spread evenly: each at the spot farthest from the others
     * among a few random candidates; where the floor offers no room, fewer.
     */
    private void placeVents(int percent, SplittableRandom random) {
        int width = layout.width();
        int wanted = Math.round(interiorArea * percent / 100f / WaterArenaAir.AREA_PER_VENT_AT_FULL_DENSITY);
        List<int[]> spots = new ArrayList<>();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (kind[x][z] != INTERIOR || pillar[x][z] != 0 || pilaster[x][z] || cover[x][z] != 0
                        && cover[x][z] != SAND && cover[x][z] != GRAVEL) {
                    continue;
                }
                int axial = axial(x, z);
                int lateral = lateral(x, z);
                int toWall = Math.min(axialEnd - Math.abs(axial), Math.min(lateral - lateralMin, lateralMax - lateral));
                if (toWall >= VENT_WALL_GAP && middleDistance(axial, lateral) >= clearing + 2
                        && exitDistance(axial, lateral) >= EXIT_GAP) {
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
     * Chooses what grows or lies on each interior column's top: corals and sea pickles on the fountain's ring, corals,
     * sea pickles and loose pieces on rubble and shafts, seagrass and loose pieces on the floor and the drifts, a few
     * groves of kelp, only sparse seagrass in the clearing and none on the exit's mosaic; never near the surface, nor
     * over a vent.
     */
    private void grow() {
        int width = layout.width();
        int ceiling = surface() - GROWTH_BELOW_SURFACE;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (kind[x][z] != INTERIOR || pillar[x][z] != 0 || pilaster[x][z] || vent[x][z]) {
                    continue;
                }
                int space = ceiling - top[x][z];
                int axial = axial(x, z);
                int lateral = lateral(x, z);
                if (space < 1 || exitDistance(axial, lateral) < MOSAIC_RADIUS + 1) {
                    continue;
                }
                int roll = Math.floorMod(layout.hash(x, z, 406), 100);
                if (cover[x][z] == RING_WALL) {
                    growth[x][z] = roll < RING_CORAL_PERCENT ? (roll % 2 == 0 ? CORAL : CORAL_FAN)
                            : roll < RING_CORAL_PERCENT + RING_PICKLE_PERCENT ? PICKLES : 0;
                } else if (cover[x][z] == RUBBLE_MOUND || cover[x][z] == FALLEN_SHAFT) {
                    growth[x][z] = roll < RUBBLE_CORAL_PERCENT ? (roll % 2 == 0 ? CORAL : CORAL_FAN)
                            : roll < RUBBLE_CORAL_PERCENT + RUBBLE_PICKLE_PERCENT ? PICKLES
                                    : roll < RUBBLE_CORAL_PERCENT + RUBBLE_PICKLE_PERCENT + RUBBLE_PIECE_PERCENT
                                            ? (roll % 2 == 0 ? SLAB : STAIR) : 0;
                } else if (middleDistance(axial, lateral) < clearing) {
                    growth[x][z] = roll < CLEARING_SEAGRASS_PERCENT ? SEAGRASS : 0;
                } else if (layout.noise(407, x / KELP_SCALE, z / KELP_SCALE) > KELP_FROM && roll < KELP_PERCENT
                        && space >= 3 && exitDistance(axial, lateral) >= BAY) {
                    growth[x][z] = KELP;
                    double share = 0.3 + 0.5 * layout.noise(408, x / 3.0, z / 3.0);
                    kelpTip[x][z] = (short) (top[x][z] + Math.max(2, Math.min(space, Math.round(space * share))));
                } else if (roll < SEAGRASS_PERCENT) {
                    growth[x][z] = roll < TALL_SEAGRASS_PERCENT && space >= 2 ? TALL_SEAGRASS : SEAGRASS;
                } else if (roll < SEAGRASS_PERCENT + PIECE_PERCENT) {
                    growth[x][z] = roll % 2 == 0 ? SLAB : STAIR;
                }
            }
        }
    }

    private Block patch(Block[] palette, int salt, int x, int y, int z) {
        double value = layout.noise(salt, (x + 0.5 * y) / 4.0, (z - 0.3 * y) / 4.0);
        return palette[(int) Math.min(palette.length - 1, value * palette.length)];
    }

    private int roll(int x, int y, int z, int salt) {
        return (int) Math.floorMod(layout.hash(x ^ (y << 20), z, salt), 100);
    }

    /** Returns the aged copper of a bay's ornaments, the same throughout the bay. */
    private Block bayCopper(Block[] palette, int axial, int lateral, int salt) {
        long roll = layout.hash(bay(axialLines, axial), bay(lateralLines, lateral), salt);
        return palette[(int) Math.floorMod(roll, palette.length)];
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

    /** The portal temple and the wall with the dry opening into it, the only way out. */
    @Override
    public boolean protectsEntrance(int x, int y, int z) {
        return containsColumn(x, z) && (kind[x][z] == HALL_ROCK || kind[x][z] == PASSAGE);
    }

    /** The basin's boundary, its ceiling raised where the pockets of air reach above it. */
    @Override
    public ArenaBoundary boundary(BlockPos origin) {
        ArenaBoundary lifted = super.boundary(origin);
        int ceiling = Math.max(lifted.ceiling(), origin.getY() + surface() + POCKET_HEIGHT + 1);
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
            // The temple's rock reaches at least up to the roof, so the hall stays closed around it, and fills what
            // the lifting would flood where the layout's ground lies below the water's top.
            boolean open = lifted.isAir() || lifted.equals(fluid());
            return open && y <= roofTop && !layout.entrance().isCaveAir(x, y - depth, z)
                    && layout.entrance().portalAt(x, y - depth, z) == LavaArenaEntrance.NO_PORTAL
                    ? mountainRock(x, y, z).defaultBlockState() : lifted;
        }
        if (y == 0) {
            return Blocks.BEDROCK.defaultBlockState();
        }
        if (columnKind == PASSAGE) {
            return passageBlock(x, y, z);
        }
        if (columnKind == WALL) {
            return wallBlock(x, y, z);
        }
        return interiorBlock(x, y, z);
    }

    /**
     * Returns a block of the end wall in the portal temple's mouth: air where the mouth leads through it, a
     * frame of copper with two sea lanterns around the opening on the hall's side, the wall elsewhere.
     */
    private BlockState passageBlock(int x, int y, int z) {
        int axial = axial(x, z);
        int lateral = lateral(x, z);
        if (isOpening(lateral, y)) {
            // Dry, so players step out of the water onto land before the barrier slows them (as in D145).
            return Blocks.AIR.defaultBlockState();
        }
        if (axial == axialEnd + 1 && y <= surface()) {
            boolean side = isOpening(lateral - 1, y) || isOpening(lateral + 1, y);
            if (side && y == mouthFloor() + 2) {
                return Blocks.SEA_LANTERN.defaultBlockState();
            }
            for (int dl = -1; dl <= 1; dl++) {
                for (int dy = -1; dy <= 1; dy++) {
                    if (isOpening(lateral + dl, y + dy)) {
                        return patch(AGED_COPPER, 430, x, y, z).defaultBlockState();
                    }
                }
            }
        }
        return wallBlock(x, y, z);
    }

    /**
     * Returns whether the portal temple's mouth has air at this lateral position and height; the opening continues it.
     */
    private boolean isOpening(int lateral, int y) {
        ArenaShape shape = layout.shape();
        int mouth = layout.entrance().mouth();
        return y > depth && layout.entrance().isCaveAir(shape.columnX(mouth, lateral), y - depth,
                shape.columnZ(mouth, lateral));
    }

    /** Returns the y of the portal temple's floor at its mouth. */
    private int mouthFloor() {
        return layout.entrance().caveFloor() + depth;
    }

    /**
     * Returns a block of the walls: on their inner face masonry with stones fallen out, a skirting of polished andesite
     * and a frieze of copper under the ceiling, the foundation's rock below the floor; masonry along the passage; rock
     * behind.
     */
    private BlockState wallBlock(int x, int y, int z) {
        if (y > roofTop) {
            return Blocks.AIR.defaultBlockState();
        }
        if (y < floor - FLOOR_LEVELS || !faces(x, z, INTERIOR)) {
            return mountainRock(x, y, z).defaultBlockState();
        }
        if (y <= floor) {
            return patch(BARE, 409, x, y, z).defaultBlockState();
        }
        if (y == surface()) {
            return patch(AGED_CUT_COPPER, 410, x, y, z).defaultBlockState();
        }
        if (y == floor + 1) {
            return Blocks.POLISHED_ANDESITE.defaultBlockState();
        }
        return weathered(x, y, z, 411);
    }

    /**
     * Returns weathered masonry: where a stone has fallen out under the water, water; where it left the rock bare,
     * rock; otherwise bricks in patches.
     */
    private BlockState weathered(int x, int y, int z, int salt) {
        int roll = roll(x, y, z, salt);
        if (roll < MISSING_STONE_PERCENT && y < surface()) {
            return fluid();
        }
        if (roll < MISSING_STONE_PERCENT + BARE_STONE_PERCENT) {
            return patch(BARE, salt + 1, x, y, z).defaultBlockState();
        }
        return patch(MASONRY, salt + 2, x, y, z).defaultBlockState();
    }

    private boolean faces(int x, int z, byte neighbourKind) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int nx = x + dx;
                int nz = z + dz;
                if (nx >= 0 && nz >= 0 && nx < layout.width() && nz < layout.width()
                        && kind[nx][nz] == neighbourKind) {
                    return true;
                }
            }
        }
        return false;
    }

    private BlockState interiorBlock(int x, int y, int z) {
        if (y == 1 && vent[x][z]) {
            // Buried on the bedrock, so nobody sees it; its bubbles rise from the floor above it.
            return ModBlocks.AIR_VENT.get().defaultBlockState();
        }
        int ground = floorTop[x][z];
        if (y < ground) {
            return mountainRock(x, y, z).defaultBlockState();
        }
        if (y == ground) {
            return (ground < floor ? patch(BROKEN_FLOOR, 412, x, y, z) : floorTile(x, y, z)).defaultBlockState();
        }
        if (y > roofTop) {
            return Blocks.AIR.defaultBlockState();
        }
        int ceiling = underside[x][z];
        if (y >= ceiling) {
            return ceilingBlock(x, y, z, ceiling).defaultBlockState();
        }
        BlockState column = columnBlock(x, y, z);
        if (column != null) {
            return column;
        }
        if (y <= top[x][z]) {
            return coverBlock(x, y, z).defaultBlockState();
        }
        if (y <= surface()) {
            BlockState grown = growthAt(x, y, z);
            return grown != null ? grown : fluid();
        }
        return Blocks.AIR.defaultBlockState();
    }

    /**
     * Returns a floor tile: calcite under the ribs, a copper mosaic in the exit's bay and in the fountain, a small
     * medallion of copper in the bays' middle, cracked and mossy stone bricks elsewhere, more cracked at the edges of
     * the broken floor.
     */
    private Block floorTile(int x, int y, int z) {
        int axial = axial(x, z);
        int lateral = lateral(x, z);
        double fromExit = exitDistance(axial, lateral);
        if (y == floor && fromExit < MOSAIC_RADIUS) {
            return mosaic(fromExit, axial, lateral);
        }
        double fromMiddle = middleDistance(axial, lateral);
        if (y == floor && fromMiddle < clearing - RING_WIDTH) {
            return mosaic(fromMiddle, axial, lateral);
        }
        if (lineDistance(axialLines, axial) == 0 || lineDistance(lateralLines, lateral) == 0) {
            return Blocks.CALCITE;
        }
        if (isBayMiddle(axial, lateral, 0)) {
            return bayCopper(AGED_CUT_COPPER, axial, lateral, 413);
        }
        int roll = roll(x, y, z, 414);
        int cracked = CRACKED_TILE_PERCENT * (besideBroken(x, z) ? 3 : 1);
        return roll < cracked ? Blocks.CRACKED_STONE_BRICKS
                : roll < cracked + MOSSY_TILE_PERCENT ? Blocks.MOSSY_STONE_BRICKS
                : roll < cracked + MOSSY_TILE_PERCENT + 10 ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS;
    }

    /** Returns a ring of a round mosaic by its distance from the middle: a copper heart, then calcite and copper. */
    private Block mosaic(double distance, int axial, int lateral) {
        int ring = (int) Math.floor(distance);
        if (ring == 0) {
            return bayCopper(AGED_COPPER, axial, lateral, 434);
        }
        return switch (ring % 4) {
            case 1 -> Blocks.CALCITE;
            case 2 -> bayCopper(AGED_CUT_COPPER, axial, lateral, 435);
            case 3 -> Blocks.POLISHED_ANDESITE;
            default -> Blocks.CALCITE;
        };
    }

    /** Returns whether a tile borders the broken floor. */
    private boolean besideBroken(int x, int z) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int nx = x + side.getStepX();
            int nz = z + side.getStepZ();
            if (nx >= 0 && nz >= 0 && nx < layout.width() && nz < layout.width() && kind[nx][nz] == INTERIOR
                    && floorTop[nx][nz] < floor) {
                return true;
            }
        }
        return false;
    }

    /** Returns whether a position lies within this many columns of its bay's middle, on both axes. */
    private boolean isBayMiddle(int axial, int lateral, int reach) {
        int i = bay(axialLines, axial);
        int j = bay(lateralLines, lateral);
        double middleAxial = (axialLines[i] + axialLines[i + 1]) / 2.0;
        double middleLateral = (lateralLines[j] + lateralLines[j + 1]) / 2.0;
        return Math.abs(axial - middleAxial) <= reach + 0.5 && Math.abs(lateral - middleLateral) <= reach + 0.5;
    }

    /**
     * Returns the ceiling's block: on its face calcite ribs over the grid's lines, chiseled where they cross, coffers
     * of masonry framed in copper with a copper medallion in the middle; broken rock in the pockets; rock above.
     */
    private Block ceilingBlock(int x, int y, int z, int ceiling) {
        if (y > ceiling) {
            return mountainRock(x, y, z);
        }
        if (ceiling > surface() + 1) {
            return patch(BARE, 415, x, y, z);
        }
        int axial = axial(x, z);
        int lateral = lateral(x, z);
        int toAxial = lineDistance(axialLines, axial);
        int toLateral = lineDistance(lateralLines, lateral);
        if (toAxial <= RIB_HALF && toLateral <= RIB_HALF) {
            return Blocks.CHISELED_STONE_BRICKS;
        }
        if (toAxial <= RIB_HALF || toLateral <= RIB_HALF) {
            return toAxial == 0 || toLateral == 0 ? Blocks.CALCITE : Blocks.POLISHED_DIORITE;
        }
        if (isBayMiddle(axial, lateral, 1)) {
            return bayCopper(AGED_COPPER, axial, lateral, 416);
        }
        if (Math.min(toAxial, toLateral) == RIB_HALF + 2) {
            return bayCopper(AGED_CUT_COPPER, axial, lateral, 417);
        }
        return patch(COFFER, 418, x, y, z);
    }

    /**
     * Returns a block of a pillar or pilaster: a chiseled base, a weathered shaft with sea lanterns in some, a capital
     * of copper under the ceiling; a fallen pillar leaves a stump and a remnant hanging from the ceiling. Null where
     * the column is not.
     */
    private BlockState columnBlock(int x, int y, int z) {
        int index = pillar[x][z];
        if (index == 0 && !pilaster[x][z]) {
            return null;
        }
        Pillar standing = index == 0 ? null : pillars.get(index - 1);
        boolean fallen = standing != null && standing.fallen;
        int axial = axial(x, z);
        int lateral = lateral(x, z);
        boolean core = standing != null && axial == standing.axial && lateral == standing.lateral;
        int stumpTop = fallen ? stumpTop(standing, x, z, axial, lateral) : 0;
        int remnantBottom = fallen ? remnantBottom(standing, x, z, axial, lateral) : 0;
        if (fallen && y > stumpTop && y < remnantBottom) {
            return null;
        }
        if (y == floor + 1) {
            return Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
        }
        if (y == surface()) {
            return bayCopper(AGED_CUT_COPPER, axial, lateral, 419).defaultBlockState();
        }
        if (y == surface() - 1) {
            return Blocks.POLISHED_ANDESITE.defaultBlockState();
        }
        if (fallen && (y == stumpTop || y == remnantBottom)) {
            return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        }
        if (y == floor + depth / 2 && hasLantern(standing, axial, lateral)) {
            return Blocks.SEA_LANTERN.defaultBlockState();
        }
        // The core stays whole, so no pillar is hollowed through.
        return core ? patch(MASONRY, 420, x, y, z).defaultBlockState() : weathered(x, y, z, 421);
    }

    /**
     * Returns how ragged a fallen pillar broke at one of its columns: up to two blocks lower or one higher than its
     * break, higher at the core and lower at the corners, so the break is never flat.
     */
    private int breakJag(Pillar fallen, int x, int z, int axial, int lateral, int salt) {
        int offAxial = Math.abs(axial - fallen.axial);
        int offLateral = Math.abs(lateral - fallen.lateral);
        int shape = offAxial + offLateral == 0 ? 1 : offAxial + offLateral == 2 ? -1 : 0;
        return (int) Math.floorMod(layout.hash(x, z, salt), 4) - 2 + shape;
    }

    /** Returns the top of a fallen pillar's stump at one of its columns, at least its base. */
    private int stumpTop(Pillar fallen, int x, int z, int axial, int lateral) {
        return Math.max(floor + 1, floor + fallen.stump + breakJag(fallen, x, z, axial, lateral, 427));
    }

    /** Returns the bottom of a fallen pillar's remnant under the ceiling at one of its columns, at most its capital. */
    private int remnantBottom(Pillar fallen, int x, int z, int axial, int lateral) {
        return Math.min(surface(), surface() - fallen.remnant + 1 - breakJag(fallen, x, z, axial, lateral, 428));
    }

    /**
     * Returns whether a pillar's or pilaster's column holds a sea lantern: in the middle of a lit pillar's faces, in
     * every second pilaster's middle and in the pilasters at the exit's bay.
     */
    private boolean hasLantern(Pillar standing, int axial, int lateral) {
        if (standing == null) {
            boolean onAxialLine = lineDistance(axialLines, axial) == 0;
            boolean onLateralLine = lineDistance(lateralLines, lateral) == 0;
            int line = onAxialLine ? axial : lateral;
            return (onAxialLine || onLateralLine)
                    && (Math.floorMod(line, 2) == 0 || exitDistance(axial, lateral) < BAY);
        }
        int offAxial = axial - standing.axial;
        int offLateral = lateral - standing.lateral;
        return !standing.fallen && standing.lanterns && Math.abs(offAxial) + Math.abs(offLateral) == 1;
    }

    /** Returns what lies on the floor: sand, gravel, a shaft's masonry, the fountain's ring wall or rubble. */
    private Block coverBlock(int x, int y, int z) {
        return switch (cover[x][z]) {
            case SAND -> Blocks.SAND;
            case GRAVEL -> Blocks.GRAVEL;
            case FALLEN_SHAFT -> patch(MASONRY, 422, x, y, z);
            case RING_WALL -> ringBlock(x, y, z);
            default -> patch(RUBBLE, 423, x, y, z);
        };
    }

    /** Returns a block of the fountain's ring wall: masonry, its top chiseled with an inner edge of copper. */
    private Block ringBlock(int x, int y, int z) {
        if (y < top[x][z]) {
            return patch(MASONRY, 437, x, y, z);
        }
        int axial = axial(x, z);
        int lateral = lateral(x, z);
        return middleDistance(axial, lateral) < clearing - RING_WIDTH + 1
                ? bayCopper(AGED_CUT_COPPER, axial, lateral, 438) : Blocks.CHISELED_STONE_BRICKS;
    }

    /** Returns what grows or lies at a block of water above a column's top, or null. */
    private BlockState growthAt(int x, int y, int z) {
        int above = y - top[x][z];
        int coral = (int) Math.min(CORAL_PLANTS.length - 1, layout.noise(424, x / 6.0, z / 6.0) * CORAL_PLANTS.length);
        long roll = layout.hash(x, z, 425);
        return switch (growth[x][z]) {
            case SEAGRASS -> above == 1 ? Blocks.SEAGRASS.defaultBlockState() : null;
            case TALL_SEAGRASS -> above > 2 ? null : Blocks.TALL_SEAGRASS.defaultBlockState()
                    .setValue(TallSeagrassBlock.HALF, above == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
            case KELP -> y < kelpTip[x][z] ? Blocks.KELP_PLANT.defaultBlockState()
                    // Fully grown, so it never grows up to the ceiling.
                    : y == kelpTip[x][z] ? Blocks.KELP.defaultBlockState().setValue(KelpBlock.AGE, KelpBlock.MAX_AGE)
                            : null;
            case CORAL -> above == 1 ? CORAL_PLANTS[coral].defaultBlockState() : null;
            case CORAL_FAN -> above == 1 ? CORAL_FANS[coral].defaultBlockState() : null;
            case PICKLES -> above == 1 ? Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES,
                    1 + (int) Math.floorMod(roll, SeaPickleBlock.MAX_PICKLES)) : null;
            case SLAB -> above == 1 ? pick(SLABS, roll).defaultBlockState()
                    .setValue(SlabBlock.WATERLOGGED, true) : null;
            case STAIR -> above == 1 ? pick(STAIRS, roll).defaultBlockState()
                    .setValue(StairBlock.FACING, Direction.from2DDataValue((int) Math.floorMod(roll >> 8, 4)))
                    .setValue(BlockStateProperties.WATERLOGGED, true) : null;
            default -> null;
        };
    }

    @Override
    protected Block portalFrame() {
        return Blocks.STONE_BRICKS;
    }

    @Override
    protected Block portalFrame(int x, int y, int z) {
        return isPortalCorner(x, y, z) ? Blocks.OXIDIZED_COPPER : portalFrame();
    }

    @Override
    protected Block stairs() {
        return Blocks.OXIDIZED_CUT_COPPER_STAIRS;
    }

    @Override
    protected Block railingWall() {
        return Blocks.STONE_BRICK_WALL;
    }

    @Override
    protected Block mountainRock(int x, int y, int z) {
        return patch(ROCK, 426, x, y, z);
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

    @Override
    PortalTempleBlocks temple() {
        return temple;
    }
}
