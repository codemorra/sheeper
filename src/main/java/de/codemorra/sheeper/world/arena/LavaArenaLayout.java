package de.codemorra.sheeper.world.arena;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

/**
 * The data stage of the lava arena: a caldera floor with a central crater lake and the further {@link LavaArenaForms}
 * inside a mountain range, the {@link LavaArenaEntrance} with the portal cave and the stairway down to the floor, the
 * {@link LavaArenaFalls}, the {@link LavaArenaRocks}, the {@link LavaArenaDecor} and, in the cave, the
 * {@link LavaArenaCeiling}. It holds only heights and masks, in coordinates relative to the arena's minimum corner, so that its invariants can be tested without
 * Minecraft. {@link BasinArenaTemplate} turns it into blocks, with the materials of its element.
 */
final class LavaArenaLayout {
    /** Height of the basin floor; the stepped floor lies up to two blocks above it. */
    static final int FLOOR = 12;
    /** The lava surface block, two blocks below the floor, so the crater lake lies slightly sunken. */
    static final int LAVA_LEVEL = FLOOR - 2;
    static final int HEIGHT = 80;
    /** Widest climbable rubble slope at the mountain's foot; along the rim it narrows down to {@link #MIN_FOOT_WIDTH}. */
    static final int FOOT_WIDTH = 10;
    static final int MIN_FOOT_WIDTH = 2;
    /**
     * Width of the wall behind a steep foot: wider than the lava's, so the mountains rise in slopes rather than one
     * cliff.
     */
    private static final int STEEP_WALL_WIDTH = 14;
    /** A steep foot keeps this share of the width above the minimum. */
    private static final double STEEP_FOOT_SCALE = 0.45;
    /** Near the entrance the foot keeps its full width, which the stairway and its apron rely on. */
    private static final int FULL_FOOT_NEAR_ENTRANCE = 12;
    static final int WALL_WIDTH = 8;
    /**
     * Lowest crest height. A visitor limited to the lower part of the basin and the foot slope must not
     * be able to look over the crest into the empty dimension.
     */
    static final int CREST_MIN = FLOOR + 30;
    /** The crest rises up to this much above its lowest height, three blocks below the template's top. */
    static final int CREST_SPAN = HEIGHT - 3 - CREST_MIN;
    /**
     * Behind a ring of plateaus, the crest's lowest height and its span: lower than the mountains', since visitors
     * stay on the floor, but above the arena's ceiling (test values).
     */
    static final int RING_CREST_MIN = FLOOR + 26;
    private static final int RING_CREST_SPAN = 12;
    /**
     * The plateaus' top above the lowest floor level and how far it rises above that along the ring, and their width
     * beyond the rim and how far it grows along the ring (test values).
     */
    static final int PLATEAU_MIN_HEIGHT = 5;
    static final int PLATEAU_HEIGHT_SPAN = 5;
    private static final int PLATEAU_MIN_WIDTH = 6;
    private static final int PLATEAU_WIDTH_SPAN = 4;
    /** Lateral columns by which the cut through the plateaus reaches beyond the cave's mouth on either side. */
    private static final int CUT_MARGIN = 2;
    /** Floor between the entrance and the crater lake. */
    private static final int LAKE_CLEARANCE = 8;
    private static final double MAX_LAKE_RADIUS = 0.85;
    private static final int ANGLES = 720;
    /** Every side lake and river gets at least this many exits flush with its surface, if its shore allows. */
    static final int MIN_EXITS = 2;
    /** One more exit per this many lava columns along a shore. */
    private static final int EDGE_PER_EXIT = 24;
    private static final double EXIT_SPACING = 8;
    /** Blocks by which the island's waterline reaches out or back along the shore. */
    private static final double SHORE_JAG = 2.5;
    /**
     * A flat floor's terraces, how wide their areas are in blocks, and how far from the crater lake they begin, beyond
     * its broken rim.
     */
    private static final int FLAT_TERRACES = 3;
    private static final double FLAT_TERRACE_SIZE = 36;
    private static final int FLAT_FROM_CRATER = 16;
    /** The island's floor rises in hills up to this many blocks where its noise exceeds the threshold (test values). */
    private static final int ISLAND_HILL_HEIGHT = 3;
    private static final double ISLAND_HILL_FROM = 0.4;
    /** Depth of the island's lava sea below its surface. */
    static final int SEA_DEPTH = 3;
    /** Longest point hanging below the void plateau's underside, which lies this far above the origin between them. */
    private static final double UNDERSIDE_POINT_LENGTH = 6;
    /** Distance from the void plateau's edge over which its underside thins towards the crumbling ring. */
    private static final double UNDERSIDE_EDGE_BLOCKS = 24;
    /** Solid layers the void plateau's underside keeps below the ground and the bed of its lava. */
    static final int UNDERSIDE_COVER = 3;
    /** Noise value above which the void's crumbling ring breaks away from its outer edge. */
    private static final double RING_BITE_FROM = 0.6;
    /** Blocks by which the rock arch grows thicker per column inwards from its railing. */
    private static final double ARCH_ROUNDING = 2.2;
    /** Blocks the ledge beside the rock arch's railing hangs down at most below its top. */
    private static final int LEDGE_MAX_DEPTH = 4;
    /** Open sea between two groups of islands around the fog edge, along the edge: least and added random span. */
    private static final double SEA_GAP_MIN = 8;
    private static final double SEA_GAP_SPAN = 30;
    /** Largest radius of a sea island's irregular outline relative to its size: 1 plus its harmonics' amplitudes. */
    private static final double OUTLINE_REACH = 1.42;
    /** Distance from the portal cave's air within which its rock keeps its full height, as a solid shell. */
    private static final int CAVE_SHELL = 2;
    /** Columns beyond the shell over which the rock falls away into the mountain around it. */
    private static final int CAVE_SHOULDER = 10;
    /** Blocks by which the hill around a floor-level cave drops per row in front of its mouth. */
    private static final int CAVE_FRONT_FALL = 3;
    /**
     * An island without its range: the portal rock reaches this many columns beyond the cave's air, plus up to the
     * wander; towards the island it reaches out of the sea onto the land at most this many rows in front of the cave's
     * mouth (test values).
     */
    private static final int PORTAL_ROCK_REACH = CAVE_SHELL + 1;
    private static final double PORTAL_ROCK_WANDER = 3;
    /**
     * The portal rock's shape per arena: one to this many lobes on its sides and back, each this many columns in radius
     * plus up to the span; and up to this many small rocks beside it in the sea (test values).
     */
    private static final int MAX_ROCK_LOBES = 3;
    private static final int ROCK_LOBE_RADIUS = 3;
    private static final int ROCK_LOBE_RADIUS_SPAN = 3;
    private static final int MAX_ROCK_STACKS = 2;
    private static final int ROCK_ONTO_LAND = 3;
    /**
     * The desert's portal ruin: its roof lies this many blocks above the hall's ceiling; along its outer walls the
     * crown crumbles by up to this many blocks, but never to less than this many blocks above the cave floor
     * (test values).
     */
    private static final int RUIN_ROOF = 2;
    private static final int RUIN_CRUMBLE = 3;
    private static final int RUIN_LOWEST_WALL = 2;
    /**
     * The ruin's remnants: walls one block thick around a rectangle of this many columns along the coast plus up to
     * the span, rising one to this many blocks above the shore, broken where their noise lies below the value
     * (test values).
     */
    private static final int REMNANT_LENGTH = 4;
    private static final int REMNANT_LENGTH_SPAN = 5;
    private static final int REMNANT_HEIGHT = 6;
    private static final double REMNANT_BREAK = 0.25;
    /** Blocks by which the portal rock falls per column beyond the cave's shell, so it rises in steep walls. */
    private static final double PORTAL_ROCK_FALL = 2.5;
    /** Lateral columns on either side of the cave's axis beside which the island ends at the cave's mouth. */
    private static final int ROCK_COAST_HALF_WIDTH = LavaArenaEntrance.ROCK_HALF_WIDTH + 5;
    /** Least columns of land beyond the rim where the coast turns back beside the portal rock. */
    private static final int MIN_ROCK_SHORE = 2;
    /**
     * Columns in front of an island's cave mouth, counted from its air, that always stay land, so the first steps out of
     * the cave never lead over an edge into the sea (test value).
     */
    private static final double MOUTH_APRON = 4.5;
    /** Columns by which the coast beside the portal rock wanders in and out (test value). */
    private static final double ROCK_COAST_JAG = 2;
    /**
     * Further rocks like the portal rock on an island's coast without a cave: at most this many, each this many
     * columns in radius plus up to the span, at least this many blocks above the sea at its top plus up to the span,
     * and at least this many radians around the coast from the cave and from each other (test values).
     */
    private static final int MAX_SEA_ROCKS = 2;
    private static final int SEA_ROCK_RADIUS = 5;
    private static final int SEA_ROCK_RADIUS_SPAN = 4;
    private static final int SEA_ROCK_TOP = 8;
    private static final int SEA_ROCK_TOP_SPAN = 4;
    private static final double SEA_ROCK_GAP = Math.PI / 3;
    /**
     * Around an island without its range the sea stays one block deep, wadable, this many columns out from the shore,
     * then deepens to its full depth (test values).
     */
    private static final int SHALLOW_SEA_WIDTH = 3;
    private static final int OPEN_SEA_DEPTH = 6;
    /** Quicksand's deepest bed below its surface, from its third row from the shore on. */
    private static final int QUICKSAND_DEPTH = 3;
    /** The sea right at a beach stays one block deep this many columns out, so visitors climb out of it (test value). */
    private static final double BEACH_WADE = 1.5;
    /**
     * Rock formations rise from the sea's bed within this many columns of a cliff where their noise exceeds the value,
     * up to one block below the surface (test values).
     */
    private static final double REEF_REACH = 7;
    private static final double REEF_FROM = 0.55;
    /**
     * The bed of a valley's lake and rivers lies one block deep along the shore for this many columns plus up to the
     * wander, then two blocks deep for as many again, then three; the borders between the depths wander by up to the
     * jag (test values).
     */
    private static final double BED_SHELF = 1;
    private static final double BED_SHELF_WANDER = 4;
    private static final double BED_JAG = 2.4;
    /** Noise value above which an island's shore slopes down to its water instead of standing in a low wall (test value). */
    private static final double ISLAND_BANK_FROM = 0.68;
    /**
     * Columns around an island's water that keep the height of its surface before the ground steps down, unless lower
     * water lies as close, where the water flows down (test value).
     */
    private static final int ISLAND_BANK_WIDTH = 3;
    /** Blocks from the stairway's surface to its passage's roof: room for a jump. */
    private static final int PASSAGE_CLEARANCE = 5;
    /** Noise value above which the mountain overhangs a terrace column right in front of the cave's mouth. */
    private static final double MOUTH_LIP_THRESHOLD = 0.45;
    /** Lava surfaces lie at {@link #LAVA_LEVEL} and up to two blocks above it. */
    /** Lava or water levels above {@link #LAVA_LEVEL}, up to the valley's highest level. */
    private static final int LAVA_LEVELS = ValleyTerraces.highestLevelHeight() - LAVA_LEVEL + 1;

    /** Column kinds of the entrance. */
    static final byte OPEN = 0;
    static final byte PATH = 1;
    static final byte CAVE = 2;
    static final byte CAVE_ROCK = 3;

    /** Parts of the return portal. */
    static final int NO_PORTAL = 0;
    static final int PORTAL_FRAME = 1;
    static final int PORTAL_OPENING = 2;

    private final ArenaShape shape;
    private final int width;
    private final long seed;
    private final BasinFeatures features;
    /**
     * Behind a ring of plateaus, the columns whose barrier blocks keep visitors off them, the columns visitors reach
     * and the plateaus' level tops; null otherwise.
     */
    private boolean[][] ringBarrier;
    private boolean[][] ringReached;
    private boolean[][] ringPlateau;
    /** Columns that the rock around the portal cave raised. */
    private final boolean[][] caveHill;
    /** The rivers and lake of a valley; null where lava forms are laid. */
    private final ValleyWater valleyWater;
    /** The floor levels of a valley; null with the gentle relief of the lava basin. */
    private final ValleyTerraces terraces;
    private final LavaArenaEntrance entrance;
    /** All lava with an open surface: the crater lake, side lakes, rivers and puddles. */
    private final boolean[][] lake;
    private final boolean[][] crater;
    /** The island's lava sea around the interior; empty in other layouts. */
    private final boolean[][] sea;
    /**
     * The rocks on the coast of an island without its range, standing in the sea and reaching a little onto the land:
     * the portal rock around the cave's air and the further rocks; empty in other layouts.
     */
    private final boolean[][] seaRock;
    /** The height of each column of a rock on an island's coast; 0 elsewhere. */
    private final short[][] seaRockTop;
    /** The coast of an island without its range; null in other layouts. */
    private final IslandCoast coast;
    /** The columns of an island's sea whose bed rises in a rock formation before a cliff; empty in other layouts. */
    private final boolean[][] reef;
    private final LavaArenaForms forms;
    private final float[][] shore;
    /** Each column's distance to an island's sea without its range; null in other layouts. */
    private final float[][] seaDistance;
    /** Each column's distance to an island's sea or a rock on its coast without its range; null in other layouts. */
    private final float[][] coastDistance;
    private final float[][] craterShore;
    /**
     * Per lava level above {@link #LAVA_LEVEL}: the distance to the nearest lava of that level whose shore is flush
     * with it, the crater lake and the exits of the other lakes and rivers; null if unused.
     */
    private final float[][][] shoreAtLevel;
    /** Per lava level: the distance to the nearest side lake or river of that level, whose shore is a step; or null. */
    private final float[][][] stepAtLevel;
    /** The lowest ground beside lava, so that no lava spills out: its highest neighboring surface. */
    private final short[][] lowestGround;
    /** The lava level of each puddle column: the lowest floor around its puddle. */
    private final short[][] puddleLevel;
    private final float[][] footWidth;
    /** Columns of a layout above the void that hold no blocks; empty in other layouts. */
    private final boolean[][] voidColumn;
    /** The lowest solid block of each column: 0 for a column on the bedrock, higher for rock above the void. */
    private final short[][] bottom;
    /** The floating rock that holds the portal cave above the void; empty in other layouts. */
    private final boolean[][] floatingRock;
    private final short[][] ground;
    private final short[][] lavaTop;
    /**
     * Where the stairway runs through the mountain, the y of the lowest and highest block of the rock above it, so it
     * leads through a passage rather than a cut open to the sky; 0 elsewhere.
     */
    private final short[][] passageBottom;
    private final short[][] passageTop;
    /** Built last, so both are null while the ground takes shape. */
    private final LavaArenaFalls falls;
    private final LavaArenaRocks rocks;
    /** Built after everything else, so it is null while the terrain takes shape. */
    private final LavaArenaDecor decor;
    /** The cave's rock ceiling, built after the decor; null in other layouts. */
    private final LavaArenaCeiling ceiling;
    /** The void layout's floating debris; null in other layouts. */
    private final LavaArenaDebris debris;
    private int lavaColumns;
    private int furtherLavaColumns;

    /**
     * A lava layout: its skeleton with the parts of the basin it declares.
     *
     * @param arenaSeed the arena's seed, from which each layout draws its own arena
     */
    LavaArenaLayout(LavaArenaVariant variant, int area, LavaTerrain terrain, long arenaSeed) {
        this(variant.skeleton(), area, terrain, variant.generationSeed(arenaSeed), variant.features());
    }

    /**
     * @param seed the layout's generation seed: the arena's seed salted with the layout's own salt
     * @param features the parts of the basin to build; without the crater lake its columns stay level floor and the
     *        terrain's crater share sets their size
     */
    LavaArenaLayout(ArenaSkeleton skeleton, int area, LavaTerrain terrain, long seed, BasinFeatures features) {
        this.seed = seed;
        this.features = features;
        shape = new ArenaShape(skeleton, area, seed);
        width = shape.width();
        lake = new boolean[width][width];
        ground = new short[width][width];
        lavaTop = new short[width][width];
        passageBottom = new short[width][width];
        passageTop = new short[width][width];
        voidColumn = new boolean[width][width];
        bottom = new short[width][width];
        floatingRock = new boolean[width][width];
        caveHill = new boolean[width][width];

        SplittableRandom random = new SplittableRandom(seed ^ 0x3845adec1cfabe31L);
        double[] outline = lakeOutline(random);
        // The island's levels rise from its beaches, so its coast comes first.
        coast = isOpenIsland() ? new IslandCoast(this, seed, features.quicksand()) : null;
        // A valley's cave opens on the level of the floor in front of it.
        terraces = features.valleyWater() ? new ValleyTerraces(this) : null;
        // Above the void the raised cave's stairway ends on the level that its foot meets.
        entrance = new LavaArenaEntrance(shape, seed, features.raisedCave(),
                terraces != null && !features.raisedCave() ? terraces.caveLift(shape) : 0, features.builtCave(),
                terraces != null && features.raisedCave() ? terraces::levelFloor : null, features.plateauRing(),
                features.portalTemple());
        double heading = StrictMath.atan2(shape.outZ(), shape.outX());
        double rim = shape.entranceRim();
        boolean[][] entranceColumns = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                entranceColumns[x][z] = entrance.kind(x, z) != LavaArenaEntrance.OPEN;
            }
        }
        float[][] clearance = distanceToNearest(entranceColumns, true);
        footWidth = new float[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                // Varies along the rim, so the steps up to the mountain do not form one even rounded band.
                // Value noise clusters around its middle; the stretch makes narrow and full feet about as common.
                double spread = Math.min(1, Math.max(0, (noise(6, x / 18.0, z / 18.0) - 0.25) / 0.5));
                double varied = MIN_FOOT_WIDTH + (FOOT_WIDTH - MIN_FOOT_WIDTH) * spread;
                // A raised cave's stairway needs the full foot around it; a floor-level cave's path does not.
                double away = !features.raisedCave() ? 1
                        : Math.min(1, Math.max(0, (clearance[x][z] - FULL_FOOT_NEAR_ENTRANCE) / 10.0));
                footWidth[x][z] = (float) lerp(FOOT_WIDTH, varied, away);
                if (features.steepFoot()) {
                    footWidth[x][z] = (float) (MIN_FOOT_WIDTH + (footWidth[x][z] - MIN_FOOT_WIDTH) * STEEP_FOOT_SCALE);
                }
                if (isVoid()) {
                    // Above the void the walkable ground ends with the crumbling ring.
                    footWidth[x][z] = ArenaShape.CRUMBLE_WIDTH;
                }
                if (isIsland()) {
                    // A ragged waterline: the shore reaches out in tongues or lets the sea in, away from the stairway
                    // and the mountains, whose foot keeps its usual width.
                    double ragged = (noise(9, x / 5.0, z / 5.0) - 0.5) * 2 * SHORE_JAG;
                    double open = features.islandRange() ? 1 - shape.rangeWeight(x, z) : 1;
                    footWidth[x][z] = (float) Math.max(1, footWidth[x][z] + ragged * away * open);
                }
                if (isOpenIsland() && shape.axial(x, z) > shape.entranceRim() - ROCK_COAST_HALF_WIDTH
                        && Math.abs(shape.lateral(x, z) - 0.5) <= ROCK_COAST_HALF_WIDTH) {
                    // In front of the portal rock the island reaches out to the cave's mouth.
                    footWidth[x][z] = (float) (entrance.mouth() - shape.entranceRim() - 0.5);
                }
                if (features.plateauRing()) {
                    // No foot: the plateaus rise at the rim, except where the cut leads through them to the mouth.
                    footWidth[x][z] = isCut(x, z) ? (float) (entrance.mouth() - shape.entranceRim() + 2) : 0;
                }
            }
        }
        shapeLake(outline, heading, rim, terrain.craterLakePercent(), clearance);
        crater = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                crater[x][z] = lake[x][z];
            }
        }
        // A valley's water replaces the lava forms; it takes the terrain's further share.
        forms = new LavaArenaForms(shape, crater, clearance, footWidth, entrance,
                features.valleyWater() ? LavaTerrain.craterOnly(terrain.craterLakePercent()) : terrain, seed,
                shape.area() - lavaColumns);
        if (!features.craterLake()) {
            // The other forms keep their distance from the crater's columns, which stay dry, level floor.
            for (boolean[] column : lake) {
                Arrays.fill(column, false);
            }
        }
        seaRock = new boolean[width][width];
        seaRockTop = new short[width][width];
        reef = new boolean[width][width];
        // An island's sea is known before its water, which may flow into it.
        boolean[][] openSea = null;
        if (isOpenIsland()) {
            if (features.quicksand()) {
                markPortalRuin(new SplittableRandom(seed ^ 0x1f83d9abfb41bd6bL));
            } else {
                markPortalRock();
            }
            markSeaRocks(new SplittableRandom(seed ^ 0x2545f4914f6cdd1dL));
            openSea = new boolean[width][width];
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    openSea[x][z] = shape.contains(x, z) && entrance.kind(x, z) == LavaArenaEntrance.OPEN
                            && (mountainDepth(x, z) >= footWidth[x][z] || beyondPortalRock(x, z)) && !seaRock[x][z]
                            && !beforeMouth(x, z);
                }
            }
        }
        if (isOpenIsland()) {
            boolean[][] coastEdge = new boolean[width][width];
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    coastEdge[x][z] = openSea[x][z] || seaRock[x][z];
                }
            }
            coastDistance = distanceToNearest(coastEdge, true);
        } else {
            coastDistance = null;
        }
        if (terraces != null) {
            terraces.shape(this, crater, clearance, coastDistance);
            valleyWater = new ValleyWater(this, terraces, crater, clearance, footWidth, terrain.lavaPercent(), seed,
                    openSea, isOpenIsland() ? seaRock : null);
        } else {
            valleyWater = null;
        }
        if (valleyWater != null) {
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    lake[x][z] |= valleyWater.isWater(x, z);
                }
            }
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (forms.isLava(x, z)) {
                    lake[x][z] = true;
                }
                if (isInterior(x, z) && forms.isLava(x, z)) {
                    furtherLavaColumns++;
                }
            }
        }
        // Forms may cut off ground that only touches the rest diagonally. A valley's water floods the ground it cuts off
        // itself, each piece on its level; ground cut off only diagonally stays, within reach by swimming.
        if (valleyWater == null) {
            furtherLavaColumns += sealPockets();
        }
        sea = new boolean[width][width];
        if (isIsland() || isCave()) {
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    // Beyond the shore and outside the mountains or the cave's wall, away from the stairway's land
                    // strip; around an island without its range, everywhere but at its rocks.
                    boolean beyond = !shape.isInBulge(x, z) && mountainDepth(x, z) >= footWidth[x][z]
                            && (isIsland() ? shape.rangeDepth(x, z) : shape.caveWallDepth(x, z)) < 0;
                    if (openSea != null ? openSea[x][z]
                            : shape.contains(x, z) && entrance.kind(x, z) == LavaArenaEntrance.OPEN && beyond) {
                        sea[x][z] = true;
                        lake[x][z] = true;
                    }
                }
            }
        }
        if (isVoid()) {
            shapeVoid();
        }
        // Puddles lie flush in the floor: they neither lower the floor around them nor break the crater rim.
        boolean[][] banked = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                banked[x][z] = lake[x][z] && !forms.isPuddle(x, z);
            }
        }
        shore = distanceToNearest(banked, true);
        seaDistance = isOpenIsland() ? distanceToNearest(sea, true) : null;
        craterShore = distanceToNearest(crater, true);
        boolean[][] exits = lakeExits(banked);
        shoreAtLevel = new float[LAVA_LEVELS][][];
        stepAtLevel = new float[LAVA_LEVELS][][];
        for (int offset = 0; offset < LAVA_LEVELS; offset++) {
            boolean[][] flushAtLevel = new boolean[width][width];
            boolean[][] sunkAtLevel = new boolean[width][width];
            boolean flush = false;
            boolean sunk = false;
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    // An island's beach takes its own gentler rise from the sea, see bankedFloor.
                    boolean atLevel = banked[x][z] && lavaLevel(x, z) == LAVA_LEVEL + offset
                            && !(seaDistance != null && sea[x][z]);
                    flushAtLevel[x][z] = atLevel && (isFlushAllAround(x, z) || exits[x][z]);
                    sunkAtLevel[x][z] = atLevel && !isFlushAllAround(x, z);
                    flush |= flushAtLevel[x][z];
                    sunk |= sunkAtLevel[x][z];
                }
            }
            shoreAtLevel[offset] = flush ? distanceToNearest(flushAtLevel, true) : null;
            stepAtLevel[offset] = sunk ? distanceToNearest(sunkAtLevel, true) : null;
        }
        puddleLevel = new short[width][width];
        levelPuddles();
        lowestGround = new short[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                    int nx = x + step[0];
                    int nz = z + step[1];
                    if (nx >= 0 && nz >= 0 && nx < width && nz < width && (lake[nx][nz] || forms.isNotch(nx, nz))) {
                        lowestGround[x][z] = (short) Math.max(lowestGround[x][z], lavaLevel(nx, nz));
                        if (valleyWater != null && valleyWater.isWater(nx, nz)) {
                            // Beside a cascade the bank rises to the level its water falls from.
                            lowestGround[x][z] = (short) Math.max(lowestGround[x][z], valleyWater.cascadeTop(nx, nz));
                        }
                    }
                }
            }
        }
        if (isOpenIsland()) {
            keepBanksBeforeSteps();
        }
        shapeGround();
        if (isIsland() && features.islandRange()) {
            raiseSeaIslands();
        }
        if (isVoid()) {
            finishVoid();
        }
        // Lavafalls pour from a mountain wall, which the island and the void lack, and the cave's bays.
        List<double[]> anchors = isIsland() || isVoid() ? List.of()
                : valleyWater != null ? valleyWater.fallAnchors()
                : forms.fallAnchors().stream().filter(this::besideWall).toList();
        falls = new LavaArenaFalls(this, anchors, clearance, footWidth, seed);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (falls.isFall(x, z)) {
                    // The lava fills a groove in the ground.
                    ground[x][z] = (short) (falls.bottom(x, z) - 1);
                }
            }
        }
        // Rock in lava may lower the further lava share only down to the tolerance.
        int leastFurther = (int) Math.ceil(
                (terrain.lavaPercent() - LavaArenaLimits.LAVA_PERCENT_TOLERANCE) / 100.0 * (shape.area() - lavaColumns));
        rocks = new LavaArenaRocks(this, clearance, Math.max(0, furtherLavaColumns - leastFurther), seed,
                features.rockFormations());
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (rocks.isBase(x, z)) {
                    ground[x][z] = (short) rocks.topAt(x, z);
                    if (lake[x][z]) {
                        // Rock standing in a lake or river.
                        lake[x][z] = false;
                        lavaTop[x][z] = 0;
                        furtherLavaColumns -= isInterior(x, z) ? 1 : 0;
                    }
                }
            }
        }
        decor = new LavaArenaDecor(this, seed, terrain.areaPerGeyser());
        ceiling = isCave() ? new LavaArenaCeiling(this, seed) : null;
        debris = isVoid() ? new LavaArenaDebris(this, seed) : null;
        if (features.plateauRing()) {
            markRingBarrier();
        }
    }

    /**
     * Returns whether a column lies in the cut that leads through the ring of plateaus to the cave's mouth, the
     * threshold in front of the mouth included.
     */
    private boolean isCut(int x, int z) {
        int lateral = shape.lateral(x, z);
        int axial = shape.axial(x, z);
        byte kind = entrance.kind(x, z);
        return kind != LavaArenaEntrance.CAVE && kind != LavaArenaEntrance.CAVE_ROCK && axial > 0
                && axial < entrance.mouth()
                && lateral >= entrance.mouthLeft() - CUT_MARGIN && lateral <= entrance.mouthRight() + CUT_MARGIN;
    }

    /**
     * Marks the columns that carry the barrier behind a ring of plateaus: every column outside the ground visitors
     * reach that touches it, also diagonally, so the barrier closes without a gap along the plateaus, the cut's sides
     * and the rock around the mouth. The cave's air has its own rock above it and carries none.
     */
    private void markRingBarrier() {
        ringBarrier = new boolean[width][width];
        ringReached = new boolean[width][width];
        ringPlateau = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                ringReached[x][z] = isReached(x, z);
                ringPlateau[x][z] = shape.contains(x, z) && !ringReached[x][z] && !caveHill[x][z]
                        && entrance.kind(x, z) == LavaArenaEntrance.OPEN && mountainDepth(x, z) < plateauWidth(x, z)
                        && ground[x][z] == plateauTop(x, z);
            }
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (!shape.contains(x, z) || isReached(x, z) || entrance.kind(x, z) == LavaArenaEntrance.CAVE) {
                    continue;
                }
                for (int dx = -1; dx <= 1 && !ringBarrier[x][z]; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (isReached(x + dx, z + dz)) {
                            ringBarrier[x][z] = true;
                            break;
                        }
                    }
                }
            }
        }
    }

    /**
     * Returns whether visitors reach a column behind a ring of plateaus: the interior, the cut and the threshold in
     * front of the mouth, but not the cave, which they leave through its mouth.
     */
    private boolean isReached(int x, int z) {
        if (x < 0 || z < 0 || x >= width || z >= width || !shape.contains(x, z)) {
            return false;
        }
        byte kind = entrance.kind(x, z);
        if (kind == LavaArenaEntrance.CAVE || kind == LavaArenaEntrance.CAVE_ROCK) {
            return false;
        }
        return kind != LavaArenaEntrance.OPEN || isInterior(x, z) || mountainDepth(x, z) < footWidth[x][z];
    }

    /**
     * Returns whether a column carries barrier blocks from above its ground up to the arena's ceiling, so visitors
     * never get onto the ring of plateaus or the rock behind it; false without a ring.
     */
    boolean isRingBarrier(int x, int z) {
        return ringBarrier != null && x >= 0 && z >= 0 && x < width && z < width && ringBarrier[x][z];
    }

    /** Returns whether visitors reach a column behind a ring of plateaus; false without a ring. */
    boolean isRingReached(int x, int z) {
        return ringReached != null && x >= 0 && z >= 0 && x < width && z < width && ringReached[x][z];
    }

    /** Returns whether a column belongs to the level top of a ring's plateau; false without a ring. */
    boolean isRingPlateau(int x, int z) {
        return ringPlateau != null && x >= 0 && z >= 0 && x < width && z < width && ringPlateau[x][z];
    }

    /** Returns the parts of the basin this layout builds. */
    BasinFeatures features() {
        return features;
    }

    /**
     * Returns whether a lavafall anchor faces a wall that follows the rim, as in the mountains: in the cave a bay may
     * leave no wall to pour from. The fall runs up to the crest and may step sideways, so a margin is kept around it.
     *
     * @param anchor the anchor as x, z and the direction of its way into the mountain
     */
    private boolean besideWall(double[] anchor) {
        if (!isCave()) {
            return true;
        }
        double cos = StrictMath.cos(anchor[2]);
        double sin = StrictMath.sin(anchor[2]);
        int reach = FOOT_WIDTH + WALL_WIDTH + 2;
        for (int along = 0; along <= reach; along++) {
            for (int across = -4; across <= 4; across++) {
                int x = (int) Math.round(anchor[0] + along * cos - across * sin);
                int z = (int) Math.round(anchor[1] + along * sin + across * cos);
                if (x < 0 || z < 0 || x >= width || z >= width
                        || shape.caveWallDepth(x, z) < -shape.distanceToRim(x, z)) {
                    return false;
                }
            }
        }
        return true;
    }

    ArenaShape shape() {
        return shape;
    }

    /** Returns the floor levels of a valley, or null with the gentle relief of the lava basin. */
    ValleyTerraces terraces() {
        return terraces;
    }

    /**
     * Returns the y up to which fluid stands in or falls into a column: above a valley's water where it cascades from a
     * higher level, otherwise the column's own surface.
     */
    int cascadeTopAt(int x, int z) {
        return valleyWater != null && valleyWater.isWater(x, z) ? valleyWater.cascadeTop(x, z) : lavaTop[x][z];
    }

    /** Returns whether the rock around the portal cave raised a column above its natural ground. */
    boolean isCaveHill(int x, int z) {
        return caveHill[x][z];
    }

    /** Returns whether a column belongs to a valley's bridge. */
    private boolean isDeck(int x, int z) {
        return valleyWater != null && valleyWater.isDeck(x, z);
    }

    /** Returns the rivers and lake of a valley, or null where lava forms are laid. */
    ValleyWater valleyWater() {
        return valleyWater;
    }

    private boolean isIsland() {
        return shape.skeleton() == ArenaSkeleton.ISLAND;
    }

    /** Returns a column's distance to the sea around an island without its range; only valid in that layout. */
    float seaDistance(int x, int z) {
        return seaDistance[x][z];
    }

    /** Returns a column's distance to an island's sea or a rock on its coast; only for an island without its range. */
    float coastDistance(int x, int z) {
        return coastDistance[x][z];
    }

    /** Returns the coast of an island without its range, or null in other layouts. */
    IslandCoast coast() {
        return coast;
    }

    /** Returns whether the layout is an island alone in the open sea, without its range and the sea's islands. */
    private boolean isOpenIsland() {
        return isIsland() && !features.islandRange();
    }

    /**
     * Marks the portal rock of an island without its range and sets its heights: the columns within a ragged reach of
     * the cave's air, which stand in the sea beyond the island's end at the cave's mouth, and the cave's own columns.
     * Towards the island the rock reaches onto the land beside the mouth by one to {@link #ROCK_ONTO_LAND} rows; right
     * in front of the mouth and its torches the way stays open. The rock keeps the full height of the cave's roof over
     * its air, rounds off towards its ends and drops in steep walls beyond the shell.
     */
    private void markPortalRock() {
        boolean[][] air = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                air[x][z] = entrance.kind(x, z) == LavaArenaEntrance.CAVE;
            }
        }
        float[][] distance = distanceToNearest(air, true);
        int mouth = entrance.mouth();
        double middle = (mouth + entrance.back()) / 2.0;
        double halfLength = (entrance.back() - mouth) / 2.0 + PORTAL_ROCK_REACH + PORTAL_ROCK_WANDER;
        double halfWidth = LavaArenaEntrance.ROCK_HALF_WIDTH + PORTAL_ROCK_WANDER;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (!shape.contains(x, z)) {
                    continue;
                }
                byte kind = entrance.kind(x, z);
                int axial = shape.axial(x, z);
                int lateral = shape.lateral(x, z);
                boolean cave = kind == LavaArenaEntrance.CAVE || kind == LavaArenaEntrance.CAVE_ROCK;
                double reach = PORTAL_ROCK_REACH + PORTAL_ROCK_WANDER * noise(87, x / 7.0, z / 7.0);
                int ontoLand = 1 + (int) Math.min(ROCK_ONTO_LAND - 1, Math.floor(ROCK_ONTO_LAND * noise(88, x / 4.0, z / 4.0)));
                boolean front = axial < mouth && lateral >= entrance.mouthLeft() - 1 && lateral <= entrance.mouthRight() + 1;
                boolean body = kind == LavaArenaEntrance.OPEN && distance[x][z] <= reach && axial >= mouth - ontoLand
                        && !front;
                if (!cave && !body) {
                    continue;
                }
                double round = StrictMath.pow((axial - middle) / halfLength, 2)
                        + StrictMath.pow((lateral - 0.5) / halfWidth, 2);
                int top = entrance.roofTop() + (int) Math.round(2 * noise(85, x / 5.0, z / 5.0) - 3 * round);
                if (distance[x][z] <= CAVE_SHELL) {
                    // At least two blocks of rock over the cave's air.
                    top = Math.max(top, entrance.roofTop() - 1);
                }
                top -= (int) Math.round(PORTAL_ROCK_FALL * Math.max(0, distance[x][z] - CAVE_SHELL));
                seaRock[x][z] = body;
                seaRockTop[x][z] = (short) Math.max(LAVA_LEVEL + 2, top);
            }
        }
        // Lobes give the rock its own outline in each arena; small rocks may stand beside it.
        SplittableRandom random = new SplittableRandom(seed ^ 0x1f83d9abfb41bd6bL);
        int lobes = 1 + random.nextInt(MAX_ROCK_LOBES);
        for (int i = 0; i < lobes; i++) {
            int side = random.nextBoolean() ? 1 : -1;
            double axial = mouth + 2 + random.nextInt(entrance.back() - mouth + 3);
            double lateral = 0.5 + side * (4 + random.nextInt(7));
            int radius = ROCK_LOBE_RADIUS + random.nextInt(ROCK_LOBE_RADIUS_SPAN + 1);
            raiseRockDome(axial, lateral, radius, entrance.roofTop() - 1 - random.nextInt(5));
        }
        int stacks = random.nextInt(MAX_ROCK_STACKS + 1);
        for (int i = 0; i < stacks; i++) {
            int side = random.nextBoolean() ? 1 : -1;
            double axial = mouth + 3 + random.nextInt(entrance.back() - mouth);
            double lateral = 0.5 + side * (LavaArenaEntrance.ROCK_HALF_WIDTH + PORTAL_ROCK_WANDER + 5 + random.nextInt(5));
            raiseRockDome(axial, lateral, 1.5 + 1.5 * random.nextDouble(), LAVA_LEVEL + 2 + random.nextInt(4));
        }
    }

    /**
     * Raises a round dome of rock beside the portal cave, by its center along the entrance axis, only beyond the land in
     * front of the cave's mouth: a round top that drops ever more steeply towards its foot in the sea.
     */
    private void raiseRockDome(double centerAxial, double centerLateral, double radius, int peak) {
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                int axial = shape.axial(x, z);
                if (!shape.contains(x, z) || entrance.kind(x, z) != LavaArenaEntrance.OPEN || axial < entrance.mouth()
                        || Math.abs(axial - centerAxial) > radius * 1.2 + 1) {
                    continue;
                }
                double ragged = radius * (0.85 + 0.3 * noise(97, x / 3.0, z / 3.0));
                double t = StrictMath.hypot(axial - centerAxial, shape.lateral(x, z) - centerLateral) / ragged;
                if (t > 1) {
                    continue;
                }
                int top = (int) Math.round(peak - (peak - LAVA_LEVEL - 2) * t * t * t + noise(98, x / 3.0, z / 3.0));
                seaRock[x][z] = true;
                seaRockTop[x][z] = (short) Math.max(seaRockTop[x][z], top);
            }
        }
    }

    /**
     * Marks the desert's portal ruin around its built cave and sets its heights: a rectangular building over the
     * cave's columns and its rock, from the mouth's row to the back, whose wings beside the mouth reach one to
     * {@link #ROCK_ONTO_LAND} rows onto the land; right in front of the mouth and its torches the way stays open. Its
     * flat roof lies {@link #RUIN_ROOF} blocks above the hall's ceiling, and along its outer walls the crown
     * crumbles, but never over the cave's air, which keeps a roof of two blocks.
     */
    private void markPortalRuin(SplittableRandom random) {
        int mouth = entrance.mouth();
        int ontoLand = 1 + random.nextInt(ROCK_ONTO_LAND);
        // As wide as the rock around the hall, so the building is a rectangle.
        int left = 1 - LavaArenaEntrance.ROCK_HALF_WIDTH;
        int right = LavaArenaEntrance.ROCK_HALF_WIDTH;
        int roof = entrance.caveFloor() + LavaArenaEntrance.CHAMBER_HEIGHT - 1 + RUIN_ROOF;
        boolean[][] footprint = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                byte kind = entrance.kind(x, z);
                int axial = shape.axial(x, z);
                int lateral = shape.lateral(x, z);
                boolean front = axial < mouth && lateral >= entrance.mouthLeft() - 1
                        && lateral <= entrance.mouthRight() + 1;
                footprint[x][z] = shape.contains(x, z) && (kind == LavaArenaEntrance.CAVE
                        || kind == LavaArenaEntrance.CAVE_ROCK || kind == LavaArenaEntrance.OPEN && !front
                        && axial >= mouth - ontoLand && axial <= entrance.back() + 2 && lateral >= left
                        && lateral <= right);
            }
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (!footprint[x][z]) {
                    continue;
                }
                int top = roof;
                if (!enclosed(footprint, x, z)) {
                    top -= (int) Math.floor((RUIN_CRUMBLE + 1) * noise(85, x / 3.0, z / 3.0));
                    top = Math.max(top, entrance.caveFloor() + RUIN_LOWEST_WALL);
                }
                if (entrance.kind(x, z) == LavaArenaEntrance.CAVE) {
                    top = Math.max(top, entrance.airTop(x, z) + 2);
                }
                seaRock[x][z] = entrance.kind(x, z) == LavaArenaEntrance.OPEN;
                seaRockTop[x][z] = (short) Math.max(LAVA_LEVEL + 2, top);
            }
        }
    }

    /** Returns whether all four neighbors of a column lie in a mask, so it is no outer column. */
    private boolean enclosed(boolean[][] mask, int x, int z) {
        return x > 0 && z > 0 && x < width - 1 && z < width - 1 && mask[x - 1][z] && mask[x + 1][z] && mask[x][z - 1]
                && mask[x][z + 1];
    }

    /**
     * Raises the walls of a ruin's remnant on the desert's edge: one block thick around a rectangle along the coast
     * that reaches from some rows on the land out into the quicksand, open towards the land, jagged on top and broken
     * in places.
     *
     * @param angle the remnant's direction from the center
     * @param coast the distance of the coast from the center in that direction
     * @param onto the rows by which the remnant reaches onto the land
     */
    private void raiseRemnant(SplittableRandom random, double angle, double coast, int onto) {
        double half = (REMNANT_LENGTH + random.nextInt(REMNANT_LENGTH_SPAN + 1)) / 2.0;
        double inner = coast - onto;
        double outer = coast + 2;
        double cos = StrictMath.cos(angle);
        double sin = StrictMath.sin(angle);
        double centerX = shape.center() + cos * coast;
        double centerZ = shape.center() + sin * coast;
        // The remnant's center lies on the line from the arena's center, so its position along the coast is 0.
        int reach = (int) Math.ceil(half + onto + 3);
        for (int x = (int) centerX - reach; x <= centerX + reach; x++) {
            for (int z = (int) centerZ - reach; z <= centerZ + reach; z++) {
                if (!shape.contains(x, z) || entrance.kind(x, z) != LavaArenaEntrance.OPEN) {
                    continue;
                }
                double dx = x + 0.5 - shape.center();
                double dz = z + 0.5 - shape.center();
                double out = dx * cos + dz * sin;
                double along = -dx * sin + dz * cos;
                if (Math.abs(along) > half || out < inner || out > outer) {
                    continue;
                }
                boolean wall = Math.abs(along) > half - 1 || out > outer - 1;
                double height = noise(98, x / 3.0, z / 3.0);
                if (!wall || height < REMNANT_BREAK) {
                    continue;
                }
                int top = LAVA_LEVEL + 1 + (int) Math.ceil(REMNANT_HEIGHT * (height - REMNANT_BREAK)
                        / (1 - REMNANT_BREAK));
                seaRock[x][z] = true;
                seaRockTop[x][z] = (short) Math.max(seaRockTop[x][z], Math.max(LAVA_LEVEL + 2, top));
            }
        }
    }

    /**
     * Raises up to {@link #MAX_SEA_ROCKS} further rocks without a cave on an island's coast, away from the portal rock
     * and from each other: round, steep-sided domes standing in the sea that reach one to {@link #ROCK_ONTO_LAND}
     * columns onto the land.
     */
    private void markSeaRocks(SplittableRandom random) {
        int count = random.nextInt(MAX_SEA_ROCKS + 1);
        double cave = StrictMath.atan2(shape.outZ(), shape.outX());
        List<Double> taken = new ArrayList<>(List.of(cave));
        for (int attempt = 0; attempt < 24 && taken.size() <= count; attempt++) {
            double angle = random.nextDouble() * 2 * Math.PI;
            double radius = SEA_ROCK_RADIUS + random.nextInt(SEA_ROCK_RADIUS_SPAN + 1);
            int onto = 1 + random.nextInt(ROCK_ONTO_LAND);
            int peak = LAVA_LEVEL + SEA_ROCK_TOP + random.nextInt(SEA_ROCK_TOP_SPAN + 1);
            if (taken.stream().anyMatch(other -> angleBetween(angle, other) < SEA_ROCK_GAP)) {
                continue;
            }
            // The rock's center lies beyond the coast, so it reaches the chosen rows onto the land.
            double rim = shape.rimRadius(angle);
            int rimX = (int) Math.floor(shape.center() + StrictMath.cos(angle) * rim);
            int rimZ = (int) Math.floor(shape.center() + StrictMath.sin(angle) * rim);
            if (rimX < 0 || rimZ < 0 || rimX >= width || rimZ >= width) {
                continue;
            }
            double out = rim + footWidth[rimX][rimZ] + radius - onto;
            double centerX = shape.center() + StrictMath.cos(angle) * out;
            double centerZ = shape.center() + StrictMath.sin(angle) * out;
            taken.add(angle);
            if (features.quicksand()) {
                raiseRemnant(random, angle, rim + footWidth[rimX][rimZ], onto);
                continue;
            }
            for (int x = (int) (centerX - 2 * radius); x <= centerX + 2 * radius; x++) {
                for (int z = (int) (centerZ - 2 * radius); z <= centerZ + 2 * radius; z++) {
                    if (!shape.contains(x, z) || entrance.kind(x, z) != LavaArenaEntrance.OPEN) {
                        continue;
                    }
                    double ragged = radius * (0.85 + 0.3 * noise(97, x / 4.0, z / 4.0));
                    double t = StrictMath.hypot(x + 0.5 - centerX, z + 0.5 - centerZ) / ragged;
                    if (t > 1) {
                        continue;
                    }
                    // A round top that drops ever more steeply towards the rock's foot in the sea.
                    int top = (int) Math.round(peak - (peak - LAVA_LEVEL - 2) * t * t * t + noise(98, x / 3.0, z / 3.0));
                    seaRock[x][z] = true;
                    seaRockTop[x][z] = (short) Math.max(seaRockTop[x][z], top);
                }
            }
        }
    }

    /**
     * Returns whether a column lies beyond the island's end at the portal rock: beyond the row of the cave's mouth
     * beside the rock, and to the sides beyond a raggedly curving coast that turns back like the round of the island,
     * so the rock stands in the sea off the coast. The coast keeps at least {@link #MIN_ROCK_SHORE} columns beyond the
     * rim, so the interior stays land.
     */
    private boolean beyondPortalRock(int x, int z) {
        if (mountainDepth(x, z) < MIN_ROCK_SHORE) {
            return false;
        }
        double side = Math.max(0, Math.abs(shape.lateral(x, z) - 0.5) - ROCK_COAST_HALF_WIDTH);
        double ragged = side > 0 ? 2 * ROCK_COAST_JAG * (noise(99, x / 4.0, z / 4.0) - 0.5) : 0;
        return shape.axial(x, z) >= entrance.mouth() - side * side / (2 * shape.entranceRim()) + ragged;
    }

    /** Returns whether a column lies on the land just in front of an island's cave mouth, which never becomes sea. */
    private boolean beforeMouth(int x, int z) {
        int axial = shape.axial(x, z);
        if (axial >= entrance.mouth()) {
            return false;
        }
        int lateral = shape.lateral(x, z);
        int side = Math.max(0, Math.max(entrance.mouthLeft() - lateral, lateral - entrance.mouthRight()));
        return StrictMath.hypot(entrance.mouth() - axial, side) <= MOUTH_APRON;
    }

    /**
     * Keeps the ground around an island's lakes and rivers at the height of their surface for {@link #ISLAND_BANK_WIDTH}
     * columns before it steps down to a lower level or the beach's lower sand, so the water never stands at the edge of
     * a step; not where lower lakes or rivers lie as close, where the water flows down to them, nor near the desert's
     * quicksand, whose shore stays flush with it so visitors climb out of it.
     */
    private void keepBanksBeforeSteps() {
        for (int level = 0; level < ValleyTerraces.LEVELS; level++) {
            int surface = terraces.levelHeight(level);
            boolean[][] atLevel = new boolean[width][width];
            boolean[][] below = new boolean[width][width];
            boolean any = false;
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    boolean water = valleyWater.isWater(x, z);
                    atLevel[x][z] = water && valleyWater.surface(x, z) == surface;
                    below[x][z] = water && valleyWater.surface(x, z) < surface || features.quicksand() && sea[x][z];
                    any |= atLevel[x][z];
                }
            }
            if (!any) {
                continue;
            }
            float[][] toWater = distanceToNearest(atLevel, true);
            float[][] toLower = distanceToNearest(below, true);
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    if (!lake[x][z] && toWater[x][z] <= ISLAND_BANK_WIDTH && toLower[x][z] > ISLAND_BANK_WIDTH) {
                        lowestGround[x][z] = (short) Math.max(lowestGround[x][z], surface);
                    }
                }
            }
        }
    }

    /** Returns the angle between two directions, from 0 to pi. */
    private static double angleBetween(double a, double b) {
        double difference = Math.abs(a - b) % (2 * Math.PI);
        return Math.min(difference, 2 * Math.PI - difference);
    }

    boolean isVoid() {
        return shape.skeleton() == ArenaSkeleton.VOID;
    }

    private boolean isCave() {
        return shape.skeleton() == ArenaSkeleton.CAVE;
    }

    /**
     * Plans the columns beyond the rim above the void: a crumbling ring of up to {@link ArenaShape#CRUMBLE_WIDTH}
     * blocks with gaps and broken undersides, the floating rock with the portal cave, and the rock arch that carries
     * the stairway to it. Everything else there stays empty.
     */
    private void shapeVoid() {
        double rockFront = shape.bulgeFront();
        double rim = shape.entranceRim();
        // The arch thins towards its sides, so its railing does not stand on a straight drop below.
        boolean[][] open = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                byte kind = entrance.kind(x, z);
                open[x][z] = !contains(x, z) || shape.distanceToRim(x, z) < 0
                        && (kind == LavaArenaEntrance.OPEN || kind == LavaArenaEntrance.APRON) && !isRockColumn(x, z);
            }
        }
        float[][] archSide = distanceToNearest(open, true);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (!contains(x, z) || shape.distanceToRim(x, z) >= 0) {
                    continue;
                }
                byte kind = entrance.kind(x, z);
                double depth = mountainDepth(x, z);
                if (isRockColumn(x, z)) {
                    // Plainly jagged, tapering to a point below.
                    floatingRock[x][z] = true;
                    double q = Math.min(1, shape.bulgeReach(x, z));
                    double underside = LavaArenaEntrance.CAVE_FLOOR - 3 - 17 * StrictMath.pow(1 - q, 1.3)
                            + (noise(16, x / 3.0, z / 3.0) - 0.5) * 4;
                    bottom[x][z] = (short) Math.max(1, Math.min(LavaArenaEntrance.CAVE_FLOOR - 3,
                            Math.round(underside)));
                } else if (kind != LavaArenaEntrance.OPEN && kind != LavaArenaEntrance.APRON) {
                    // The arch is thick where it leaves the plateau and the rock, and thin over the middle of the void;
                    // across, its underside rounds up towards the railings.
                    double along = Math.min(1, Math.max(0, (shape.axial(x, z) - rim) / (rockFront - rim)));
                    double thickness = 2 + 7 * (1 - StrictMath.sin(Math.PI * along))
                            + (noise(18, x / 3.0, z / 3.0) - 0.5) * 2;
                    double across = 1 + ARCH_ROUNDING * (archSide[x][z] - 1) + 1.5 * noise(25, x / 2.0, z / 2.0);
                    thickness = Math.min(thickness, across);
                    bottom[x][z] = (short) Math.max(1, entrance.surface(x, z) - Math.round(thickness));
                } else if (depth <= ringReach(x, z)) {
                    bottom[x][z] = (short) Math.max(1, FLOOR - 3 - (int) (noise(14, x / 4.0, z / 4.0) * 8));
                } else {
                    voidColumn[x][z] = true;
                }
            }
        }
        dropLooseRing();
    }

    /**
     * Returns how far the crumbling ring reaches beyond the rim at a column. It wanders between one and three blocks,
     * and breaks away in bites from its outer edge, some down to the rim; it keeps its full width next to lava and
     * keeps whole at the entrance, so neither spills nor breaks.
     */
    private double ringReach(int x, int z) {
        double reach = 1 + 2 * noise(20, x / 6.0, z / 6.0);
        if (nearLava(x, z, 2)) {
            return ArenaShape.CRUMBLE_WIDTH;
        }
        if (isProtectedEntrance(x, z)) {
            return reach;
        }
        double bite = Math.max(0, (noise(19, x / 2.5, z / 2.5) - RING_BITE_FROM) / (1 - RING_BITE_FROM));
        return reach - bite * (reach + 1);
    }

    /**
     * Turns ring columns into void whose neighbor furthest in is void, from the rim outwards, so no block of the ring
     * stands behind a hole.
     */
    private void dropLooseRing() {
        List<int[]> ring = new ArrayList<>();
        for (int x = 1; x < width - 1; x++) {
            for (int z = 1; z < width - 1; z++) {
                if (shape.contains(x, z) && shape.distanceToRim(x, z) < 0 && !voidColumn[x][z]
                        && !floatingRock[x][z] && entrance.kind(x, z) == LavaArenaEntrance.OPEN) {
                    ring.add(new int[] { x, z });
                }
            }
        }
        ring.sort((a, b) -> Float.compare(shape.distanceToRim(b[0], b[1]), shape.distanceToRim(a[0], a[1])));
        for (int[] column : ring) {
            int x = column[0];
            int z = column[1];
            // The neighbor furthest in, so a hole always opens up to the void beyond it.
            int[] in = innermostNeighbor(x, z);
            if (voidColumn[in[0]][in[1]] || !shape.contains(in[0], in[1])) {
                voidColumn[x][z] = true;
            }
        }
    }

    /** Returns the side neighbor of a column that lies furthest inside the rim. */
    private int[] innermostNeighbor(int x, int z) {
        int[] best = { x + 1, z };
        for (int[] step : new int[][] { { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
            if (shape.distanceToRim(x + step[0], z + step[1]) > shape.distanceToRim(best[0], best[1])) {
                best = new int[] { x + step[0], z + step[1] };
            }
        }
        return best;
    }

    /** Returns whether a column belongs to the floating rock: the cave, its terrace, or the rock's ragged outline. */
    private boolean isRockColumn(int x, int z) {
        byte kind = entrance.kind(x, z);
        return kind == LavaArenaEntrance.CAVE || kind == LavaArenaEntrance.CAVE_ROCK
                || kind == LavaArenaEntrance.TERRACE || kind == LavaArenaEntrance.OPEN && shape.isInBulge(x, z)
                && shape.bulgeReach(x, z) <= 1 - 0.2 * noise(15, x / 5.0, z / 5.0);
    }

    /** Returns whether lava or a river's notch lies within a distance, so the ground there must stay whole. */
    private boolean nearLava(int x, int z, int reach) {
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int nx = x + dx;
                int nz = z + dz;
                if (nx >= 0 && nz >= 0 && nx < width && nz < width && (lake[nx][nz] || forms.isNotch(nx, nz))) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Empties the void columns once the ground is shaped and gives the rock arch a ledge below its railing on both
     * sides, so it reads as rock rather than a laid path.
     */
    private void finishVoid() {
        for (int x = 1; x < width - 1; x++) {
            for (int z = 1; z < width - 1; z++) {
                if (!voidColumn[x][z]) {
                    continue;
                }
                int ledge = Integer.MAX_VALUE;
                int under = 0;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        byte kind = entrance.kind(x + dx, z + dz);
                        if ((kind == LavaArenaEntrance.RAIL || kind == LavaArenaEntrance.RAIL_GAP)
                                && !floatingRock[x + dx][z + dz] && shape.distanceToRim(x + dx, z + dz) < 0) {
                            ledge = Math.min(ledge, entrance.surface(x + dx, z + dz) - 1);
                            under = Math.max(under, bottom[x + dx][z + dz] + 1);
                        }
                    }
                }
                if (ledge == Integer.MAX_VALUE) {
                    continue;
                }
                // A short ragged ledge rather than a slab down to the arch's underside: its top sometimes drops by a
                // block, and it hangs down one to four blocks.
                int top = ledge - (noise(24, x / 2.0, z / 2.0) > 0.65 ? 1 : 0);
                int low = Math.max(under, top - (int) (noise(23, x / 2.5, z / 2.5) * LEDGE_MAX_DEPTH));
                if (top >= low) {
                    voidColumn[x][z] = false;
                    ground[x][z] = (short) top;
                    bottom[x][z] = (short) low;
                }
            }
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (voidColumn[x][z]) {
                    ground[x][z] = 0;
                    lavaTop[x][z] = 0;
                    lake[x][z] = false;
                } else if (shape.contains(x, z) && shape.distanceToRim(x, z) >= 0) {
                    bottom[x][z] = (short) plateauUnderside(x, z);
                }
            }
        }
    }

    /**
     * Returns the y of a plateau column's lowest block. The underside hangs in jagged points, thinning towards the
     * edge where it meets the crumbling ring, and always leaves a few layers below the ground and its lava.
     */
    private int plateauUnderside(int x, int z) {
        double towardsEdge = 1 - Math.min(1, shape.distanceToRim(x, z) / UNDERSIDE_EDGE_BLOCKS);
        double raise = UNDERSIDE_POINT_LENGTH + 3 * towardsEdge;
        double points = UNDERSIDE_POINT_LENGTH * StrictMath.pow(noise(21, x / 4.0, z / 4.0), 1.5)
                + (noise(22, x / 1.5, z / 1.5) - 0.5) * 3;
        // Below a lava pool the points hang from its lower cover, so the underside stays jagged there too.
        int cap = Math.max(0, ground[x][z] - UNDERSIDE_COVER);
        return (int) Math.max(0, Math.min(cap, Math.round(Math.min(raise, cap) - points)));
    }

    /** Returns whether a column belongs to the arena: to its outline or to a temple that reaches beyond it. */
    boolean contains(int x, int z) {
        return shape.contains(x, z) || x >= 0 && z >= 0 && x < width && z < width && entrance.isFloatingTemple(x, z);
    }

    /** Returns whether a column above the void holds no blocks. */
    boolean isVoidColumn(int x, int z) {
        return voidColumn[x][z];
    }

    /** Returns the y of a column's lowest solid block: 0 on the bedrock, higher for rock above the void. */
    int bottomAt(int x, int z) {
        return bottom[x][z];
    }

    /** Returns whether Sheeper mobs may stand on a column: anywhere but beyond the cliff edge above the void. */
    boolean holdsMobs(int x, int z) {
        if (!isVoid()) {
            return true;
        }
        return x >= 0 && z >= 0 && x < width && z < width && shape.distanceToRim(x, z) >= 0;
    }

    /** Returns whether the sea around an open island is quicksand, into which no river flows. */
    boolean hasQuicksand() {
        return features.quicksand();
    }

    /** Returns whether a column belongs to the island's lava sea. */
    boolean isSea(int x, int z) {
        return sea[x][z];
    }

    /** Returns whether the bed of an island's sea rises in a rock formation before a cliff at a column. */
    boolean isReef(int x, int z) {
        return reef[x][z];
    }

    /** The crater lake and the sea lie flush with their shore all around; other lava only at its exits. */
    private boolean isFlushAllAround(int x, int z) {
        return crater[x][z] || sea[x][z] || valleyWater != null && lake[x][z];
    }

    /**
     * Raises islands from the sea around the fog edge, so the island's surroundings fade into the fog rather than
     * ending in an empty lava plain. Going round the edge, stretches of open sea alternate with groups: a single hill
     * or mountain of varied size, a large island, a cluster of small rocks side by side, a field of small pointed rocks
     * or a long rock front. Each island has an irregular outline and a shore that starts at or just above the lava, with
     * a height and steepness that vary. All stand behind the side bound, out of reach.
     */
    private void raiseSeaIslands() {
        ArenaEdge edge = shape.edge();
        SplittableRandom random = new SplittableRandom(seed ^ 0x1b873593cc9e2d51L);
        double start = random.nextDouble() * 2 * Math.PI;
        // Arc length in blocks along the fog edge, from the first group's start.
        double along = 0;
        double perimeter = 2 * Math.PI * (edge.minRadius() + edge.maxRadius()) / 2;
        while (true) {
            int kind = random.nextInt(12);
            double length;
            if (kind < 3) {
                length = raiseSeaCluster(edge, start, along, perimeter, random);
            } else if (kind < 5) {
                length = raiseSeaFront(edge, start, along, perimeter, random);
            } else if (kind < 7) {
                length = raiseSeaField(edge, start, along, perimeter, random);
            } else {
                // A large island now and then, otherwise a hill or mountain of varied size.
                double size = kind == 7 ? 10 + random.nextDouble() * 6 : 3 + random.nextDouble() * 7;
                boolean mountain = random.nextInt(2) == 0;
                int cliff = random.nextInt(4);
                int peak = mountain ? ArenaBoundary.CEILING - 6 + random.nextInt(20)
                        : LAVA_LEVEL + cliff + 4 + random.nextInt(8 + (int) size);
                raiseSeaIsland(edge, angleAt(start, along + size, perimeter), size, random.nextDouble() * 6, cliff, peak,
                        mountain, random);
                length = 2 * size;
            }
            along += length + SEA_GAP_MIN + random.nextDouble() * SEA_GAP_SPAN;
            if (along > perimeter - SEA_GAP_MIN - 20) {
                return;
            }
        }
    }

    private static double angleAt(double start, double along, double perimeter) {
        return start + along / perimeter * 2 * Math.PI;
    }

    /** Raises two to four small rocks side by side, some of them tiny; returns the arc length they take. */
    private double raiseSeaCluster(ArenaEdge edge, double start, double along, double perimeter,
            SplittableRandom random) {
        int count = 2 + random.nextInt(3);
        double used = 0;
        for (int i = 0; i < count; i++) {
            double size = 1 + random.nextDouble() * 4.5;
            int cliff = random.nextInt(3);
            int peak = LAVA_LEVEL + cliff + 2 + random.nextInt(7);
            raiseSeaIsland(edge, angleAt(start, along + used + size, perimeter), size, random.nextDouble() * 9, cliff,
                    peak, false, random);
            used += 2 * size + random.nextDouble() * 3;
        }
        return used;
    }

    /** Raises a field of five to twelve small pointed rocks scattered in the sea; returns the arc length it takes. */
    private double raiseSeaField(ArenaEdge edge, double start, double along, double perimeter,
            SplittableRandom random) {
        double length = 12 + random.nextDouble() * 12;
        int count = 5 + random.nextInt(8);
        for (int i = 0; i < count; i++) {
            double size = 1 + random.nextDouble() * 1.5;
            int cliff = random.nextInt(2);
            int peak = LAVA_LEVEL + 3 + random.nextInt(10);
            raiseSeaIsland(edge, angleAt(start, along + random.nextDouble() * length, perimeter), size,
                    random.nextDouble() * 10, cliff, peak, true, random);
        }
        return length;
    }

    /** Raises a long rock front of overlapping crags with a broken crest; returns the arc length it takes. */
    private double raiseSeaFront(ArenaEdge edge, double start, double along, double perimeter,
            SplittableRandom random) {
        double length = 24 + random.nextDouble() * 22;
        double offset = 1 + random.nextDouble() * 4;
        int cliff = 1 + random.nextInt(4);
        for (double at = 0; at < length; at += 3 + random.nextDouble() * 3) {
            // The front swings gently in and out and is highest in its middle.
            offset = Math.max(0, Math.min(8, offset + (random.nextDouble() - 0.5) * 3));
            double middle = StrictMath.sin(Math.PI * at / length);
            double size = 4 + random.nextDouble() * 3;
            int peak = (int) (LAVA_LEVEL + cliff + 8 + middle * 22 + random.nextInt(8));
            raiseSeaIsland(edge, angleAt(start, along + at, perimeter), size, offset, cliff, peak, true, random);
        }
        return length;
    }

    /**
     * Raises one island from the sea, with an irregular outline. Its shore starts at the lava or above it by up to its
     * cliff height, varying along the outline, and the island rises from there more or less steeply.
     *
     * @param angle   the direction of its center from the arena center
     * @param size    its mean radius in blocks
     * @param offset  how much further than just behind the side bound its near shore lies, in blocks
     * @param cliff   the highest its shore rises above the lava, in blocks
     * @param peak    the height of its top
     * @param pointed whether it rises to a peak like a mountain rather than as a rounded hill
     */
    private void raiseSeaIsland(ArenaEdge edge, double angle, double size, double offset, int cliff, int peak,
            boolean pointed, SplittableRandom random) {
        // The outline reaches at most OUTLINE_REACH times the size out; the near shore stays a block behind the bound.
        double distance = edge.radiusAt(angle) + size * OUTLINE_REACH + ArenaEdge.BOUND_BEYOND_FOG + 1 + offset;
        double centerX = shape.center() + distance * StrictMath.cos(angle);
        double centerZ = shape.center() + distance * StrictMath.sin(angle);
        double[] phases = { random.nextDouble() * 2 * Math.PI, random.nextDouble() * 2 * Math.PI,
                random.nextDouble() * 2 * Math.PI };
        // From gentle slopes out of the lava to steep sides.
        double steepness = 1.5 + random.nextDouble() * 3;
        int reach = (int) Math.ceil(size * OUTLINE_REACH);
        for (int x = (int) centerX - reach; x <= (int) centerX + reach; x++) {
            for (int z = (int) centerZ - reach; z <= (int) centerZ + reach; z++) {
                // Where the edge bends, a column could still fall short of the bound: it stays sea.
                if (x < 0 || z < 0 || x >= width || z >= width || !sea[x][z]
                        || edge.contains(x - shape.center(), z - shape.center(), ArenaEdge.BOUND_BEYOND_FOG + 1)) {
                    continue;
                }
                double dx = x - centerX;
                double dz = z - centerZ;
                double turn = StrictMath.atan2(dz, dx);
                double outline = size * (1 + 0.22 * StrictMath.cos(2 * turn + phases[0])
                        + 0.12 * StrictMath.cos(3 * turn + phases[1]) + 0.08 * StrictMath.cos(5 * turn + phases[2]));
                double q = StrictMath.hypot(dx, dz) / outline;
                if (q > 1) {
                    continue;
                }
                double rise = pointed ? StrictMath.pow(1 - q, 1.6) : 1 - StrictMath.pow(q, steepness);
                double relief = 1.5 * (noise(8, x / 6.0, z / 6.0) * 2 - 1);
                // The shore's height wanders along the outline, from flush with the lava up to the cliff height.
                int shore = LAVA_LEVEL + (int) Math.round(cliff * noise(26, x / 4.0, z / 4.0));
                int top = (int) Math.round(Math.max(shore, lerp(shore, peak, rise) + relief));
                lake[x][z] = false;
                lavaTop[x][z] = 0;
                // Overlapping islands keep the higher ground.
                ground[x][z] = (short) Math.max(ground[x][z] > LAVA_LEVEL ? ground[x][z] : 0, top);
            }
        }
    }

    int width() {
        return width;
    }

    LavaArenaEntrance entrance() {
        return entrance;
    }

    int arrivalX() {
        return entrance.arrivalX();
    }

    int arrivalZ() {
        return entrance.arrivalZ();
    }

    /** Returns the y of the arriving player's feet, on the cave floor. */
    int arrivalY() {
        return entrance.arrivalY();
    }

    /** Returns the x step of the direction that leads from the portal out of the cave. */
    int exitX() {
        return entrance.exitX();
    }

    /** Returns the z step of the direction that leads from the portal out of the cave. */
    int exitZ() {
        return entrance.exitZ();
    }

    /** Returns the columns of the crater lake. */
    int lavaColumns() {
        return lavaColumns;
    }

    /** Returns the interior columns of side lakes, rivers and puddles. */
    int furtherLavaColumns() {
        return furtherLavaColumns;
    }

    /** Returns how many requested further lava columns the enabled forms could not hold; 0 if the share was met. */
    int lavaShortfall() {
        return forms.shortfall();
    }

    boolean isCraterLake(int x, int z) {
        return crater[x][z];
    }

    LavaArenaForms forms() {
        return forms;
    }

    LavaArenaFalls falls() {
        return falls;
    }

    LavaArenaDecor decor() {
        return decor;
    }

    /** Returns the cave's rock ceiling, or null for a layout under the open sky. */
    /** Returns the void layout's floating debris, or null in other layouts. */
    LavaArenaDebris debris() {
        return debris;
    }

    LavaArenaCeiling ceiling() {
        return ceiling;
    }

    LavaArenaRocks rocks() {
        return rocks;
    }

    /**
     * Returns the y of the highest solid block of the ground: for lava columns and lavafalls, of the bed; for the
     * cave, of its roof; for formations, of their top. Only the rock above a lavafall's opening lies higher.
     */
    int groundAt(int x, int z) {
        return ground[x][z];
    }

    /**
     * Returns the y of the block that visitors walk on: the cave floor in the cave, the rock of a bridge across a
     * lavafall, otherwise the ground.
     */
    int surfaceAt(int x, int z) {
        if (falls != null && falls.isCrossing(x, z)) {
            return falls.roofTop(x, z);
        }
        if (isDeck(x, z)) {
            return Math.max(valleyWater.deck(x, z), ground[x][z]);
        }
        return entrance.kind(x, z) == LavaArenaEntrance.CAVE ? entrance.surface(x, z) : ground[x][z];
    }

    /** Returns the entrance kind of a column, one of the kinds of {@link LavaArenaEntrance}. */
    byte entranceAt(int x, int z) {
        return entrance.kind(x, z);
    }

    /** Returns whether the entrance protects this column: the cave, terrace and stairway with a margin. */
    boolean isProtectedEntrance(int x, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int nx = x + dx;
                int nz = z + dz;
                if (nx >= 0 && nz >= 0 && nx < width && nz < width && entrance.kind(nx, nz) != LavaArenaEntrance.OPEN) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Returns the y of the top lava block, or 0 for a column without lava. */
    int lavaTopAt(int x, int z) {
        return lavaTop[x][z];
    }

    /** Returns whether a column holds lava with an open surface: a lake, a river or a puddle. */
    boolean isLava(int x, int z) {
        return lake[x][z];
    }

    /** Returns the y of the lava surface of a lava or notch column: the crater lake's or that of its form. */
    private int lavaLevel(int x, int z) {
        if (valleyWater != null) {
            // A valley's water lies flush with the floor of its level; an island's sea around it lies lower. The sea
            // is still null while the valley's water is laid.
            return sea != null && sea[x][z] ? LAVA_LEVEL : valleyWater.surface(x, z);
        }
        if (forms.isPuddle(x, z)) {
            return puddleLevel[x][z];
        }
        return forms.isLava(x, z) || forms.isNotch(x, z) ? forms.levelAt(x, z) : LAVA_LEVEL;
    }

    /**
     * Sets each puddle to the lowest floor beside it, so the puddle lies in the floor rather than in a hollow and at
     * least one neighbor is flush with its lava.
     */
    private void levelPuddles() {
        boolean[][] reached = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (!forms.isPuddle(x, z) || reached[x][z]) {
                    continue;
                }
                List<int[]> cells = new ArrayList<>();
                ArrayDeque<int[]> queue = new ArrayDeque<>();
                queue.add(new int[] { x, z });
                reached[x][z] = true;
                int surface = Integer.MAX_VALUE;
                while (!queue.isEmpty()) {
                    int[] at = queue.removeFirst();
                    cells.add(at);
                    for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                        int nx = at[0] + step[0];
                        int nz = at[1] + step[1];
                        if (forms.isPuddle(nx, nz)) {
                            if (!reached[nx][nz]) {
                                reached[nx][nz] = true;
                                queue.add(new int[] { nx, nz });
                            }
                        } else {
                            surface = Math.min(surface, columnHeight(nx, nz, bankedFloor(nx, nz)));
                        }
                    }
                }
                for (int[] cell : cells) {
                    puddleLevel[cell[0]][cell[1]] = (short) surface;
                }
            }
        }
    }

    private boolean besidePuddle(int x, int z) {
        for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
            int nx = x + step[0];
            int nz = z + step[1];
            if (nx >= 0 && nz >= 0 && nx < width && nz < width && forms.isPuddle(nx, nz)) {
                return true;
            }
        }
        return false;
    }

    /** Returns the y of the lava block where a river flows into the mountain below rock, or -1 elsewhere. */
    int notchLevel(int x, int z) {
        return forms.isNotch(x, z) ? forms.levelAt(x, z) : -1;
    }

    /** Returns the distance to the nearest lava column flush with the lava level; 0 for that lava itself. */
    float shoreDistance(int x, int z) {
        return shore[x][z];
    }

    boolean isInterior(int x, int z) {
        return shape.distanceToRim(x, z) >= 0;
    }

    /** Returns how far a column lies outside the interior, in blocks; 0 inside it. */
    float mountainDepth(int x, int z) {
        return Math.max(0, -shape.distanceToRim(x, z));
    }

    /** Returns how far the climbable foot slope reaches into the mountain at a column, in blocks. */
    float footWidth(int x, int z) {
        return footWidth[x][z];
    }

    /** Magma only directly at the lake shore, where the arena's later lava rain will start. */
    boolean isMagma(int x, int z) {
        return isPlainFloor(x, z) && shore[x][z] <= 1.5F
                && hash(x, z, 11) % 7 == 0;
    }

    boolean isObsidian(int x, int z) {
        return isPlainFloor(x, z) && shore[x][z] <= 2.5F && !isMagma(x, z)
                && hash(x, z, 12) % 9 == 0;
    }

    /** Returns whether a column is open floor without lava, entrance, bridge, lavafall or formation. */
    boolean isPlainFloor(int x, int z) {
        return !lake[x][z] && entranceAt(x, z) == LavaArenaEntrance.OPEN && !forms.isBridge(x, z)
                && !falls.isFall(x, z) && !rocks.isBase(x, z);
    }

    /** Returns a stable pseudo-random value for a column and purpose. */
    long hash(int x, int z, int salt) {
        return mix(mix(seed ^ (salt * 0x632be59bd9b4e019L)) + x * 0x9e3779b97f4a7c15L + z * 0xc2b2ae3d27d4eb4fL) >>> 1;
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }

    /** Smooth value noise in [0, 1) with a feature size of one lattice cell. */
    double noise(int salt, double x, double z) {
        int x0 = (int) Math.floor(x);
        int z0 = (int) Math.floor(z);
        double fx = smooth(x - x0);
        double fz = smooth(z - z0);
        double top = lerp(corner(salt, x0, z0), corner(salt, x0 + 1, z0), fx);
        double bottom = lerp(corner(salt, x0, z0 + 1), corner(salt, x0 + 1, z0 + 1), fx);
        return lerp(top, bottom, fz);
    }

    private double corner(int salt, int x, int z) {
        return (hash(x, z, 100 + salt) >>> 10) * 0x1.0p-53;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    /** Builds the angular radius profile of the lake: broad lobes plus sharp random spikes for jagged edges. */
    static double[] lakeOutline(SplittableRandom random) {
        double[] phases = new double[4];
        for (int i = 0; i < phases.length; i++) {
            phases[i] = random.nextDouble() * 2 * Math.PI;
        }
        int spikes = 36;
        double[] spike = new double[spikes];
        for (int i = 0; i < spikes; i++) {
            spike[i] = random.nextDouble() * 2 - 1;
        }
        double[] outline = new double[ANGLES];
        for (int i = 0; i < ANGLES; i++) {
            double angle = i * 2 * Math.PI / ANGLES;
            double position = angle / (2 * Math.PI) * spikes;
            int lower = (int) Math.floor(position) % spikes;
            double along = position - Math.floor(position);
            double jagged = lerp(spike[lower], spike[(lower + 1) % spikes], along);
            outline[i] = 1 + 0.16 * StrictMath.cos(2 * angle + phases[0]) + 0.12 * StrictMath.cos(3 * angle + phases[1])
                    + 0.09 * StrictMath.cos(5 * angle + phases[2]) + 0.06 * StrictMath.cos(7 * angle + phases[3])
                    + 0.25 * jagged;
        }
        return outline;
    }

    static double outlineAt(double[] outline, double angle) {
        double position = (angle < 0 ? angle + 2 * Math.PI : angle) / (2 * Math.PI) * ANGLES;
        int lower = (int) Math.floor(position) % ANGLES;
        return lerp(outline[lower], outline[(lower + 1) % ANGLES], position - Math.floor(position));
    }

    /** Scales the crater lake until its columns match the requested share of the interior. */
    private void shapeLake(double[] outline, double heading, double rim, int craterLakePercent, float[][] clearance) {
        float[][] radial = new float[width][width];
        float[][] profile = new float[width][width];
        float[][] limit = new float[width][width];
        // Keeps the lake away from the stairway and the floor in front of it, with a smooth outline.
        double narrow = Math.max(0.12, (entrance.minAxial() - LAKE_CLEARANCE) / rim);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                float distance = shape.distanceToRim(x, z);
                if (distance < 0 || clearance[x][z] < LAKE_CLEARANCE) {
                    continue;
                }
                int dx = x - shape.center();
                int dz = z - shape.center();
                double radius = StrictMath.hypot(dx, dz);
                double angle = StrictMath.atan2(dz, dx);
                radial[x][z] = (float) (radius / (distance + radius));
                profile[x][z] = (float) outlineAt(outline, angle);
                double away = Math.abs(
                        StrictMath.atan2(StrictMath.sin(angle - heading), StrictMath.cos(angle - heading)));
                double t = Math.min(1, Math.max(0, (away - 0.3) / 0.7));
                limit[x][z] = (float) lerp(narrow, MAX_LAKE_RADIUS, smooth(t));
            }
        }

        long wanted = Math.round(craterLakePercent / 100.0 * shape.area());
        double low = 0.02;
        double high = 4;
        double best = low;
        long bestMiss = Long.MAX_VALUE;
        for (int i = 0; i < 24; i++) {
            double scale = (low + high) / 2;
            long count = countLake(radial, profile, limit, scale);
            if (Math.abs(count - wanted) < bestMiss) {
                bestMiss = Math.abs(count - wanted);
                best = scale;
            }
            if (count < wanted) {
                low = scale;
            } else {
                high = scale;
            }
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (shape.distanceToRim(x, z) >= 0 && inLake(radial, profile, limit, best, x, z)) {
                    lake[x][z] = true;
                    lavaColumns++;
                }
            }
        }
        lavaColumns += sealPockets();
    }

    /**
     * Turns interior ground that only touches the rest of the interior and the foot slope diagonally into lava, so no
     * pocket stays unreachable.
     *
     * @return the columns turned into lava
     */
    private int sealPockets() {
        boolean[][] reached = new boolean[width][width];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        // The stairway and its apron on the floor and the foot slope, which lava keeps away from.
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (entrance.kind(x, z) != LavaArenaEntrance.OPEN && shape.contains(x, z)
                        && shape.distanceToRim(x, z) >= -footWidth[x][z] && (!lake[x][z] || isDeck(x, z))) {
                    queue.add(new int[] { x, z });
                    reached[x][z] = true;
                }
            }
        }
        while (!queue.isEmpty()) {
            int[] at = queue.removeFirst();
            for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                int nx = at[0] + step[0];
                int nz = at[1] + step[1];
                // The walkable foot slope connects ground, too, for example around the end of a river.
                if (nx >= 0 && nz >= 0 && nx < width && nz < width && !reached[nx][nz]
                        && (!lake[nx][nz] || isDeck(nx, nz))
                        && shape.contains(nx, nz) && shape.distanceToRim(nx, nz) >= -footWidth[nx][nz]) {
                    reached[nx][nz] = true;
                    queue.add(new int[] { nx, nz });
                }
            }
        }
        int sealed = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (shape.distanceToRim(x, z) >= 0 && !lake[x][z] && !reached[x][z]) {
                    lake[x][z] = true;
                    sealed++;
                }
            }
        }
        return sealed;
    }

    private long countLake(float[][] radial, float[][] profile, float[][] limit, double scale) {
        long count = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (shape.distanceToRim(x, z) >= 0 && inLake(radial, profile, limit, scale, x, z)) {
                    count++;
                }
            }
        }
        return count;
    }

    private static boolean inLake(float[][] radial, float[][] profile, float[][] limit, double scale, int x, int z) {
        return radial[x][z] < Math.min(scale * profile[x][z], limit[x][z]);
    }

    /**
     * Computes the distance to the nearest column whose mask equals {@code source} with a two-pass
     * chamfer transform. Neighboring columns differ by at most one block, so slopes derived from it
     * never become steeper than the distance itself.
     */
    static float[][] distanceToNearest(boolean[][] mask, boolean source) {
        int width = mask.length;
        float[][] distance = new float[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                distance[x][z] = mask[x][z] == source ? 0 : Float.MAX_VALUE / 4;
            }
        }
        float diagonal = (float) Math.sqrt(2);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                float value = distance[x][z];
                if (x > 0) {
                    value = Math.min(value, distance[x - 1][z] + 1);
                    if (z > 0) {
                        value = Math.min(value, distance[x - 1][z - 1] + diagonal);
                    }
                    if (z < width - 1) {
                        value = Math.min(value, distance[x - 1][z + 1] + diagonal);
                    }
                }
                if (z > 0) {
                    value = Math.min(value, distance[x][z - 1] + 1);
                }
                distance[x][z] = value;
            }
        }
        for (int x = width - 1; x >= 0; x--) {
            for (int z = width - 1; z >= 0; z--) {
                float value = distance[x][z];
                if (x < width - 1) {
                    value = Math.min(value, distance[x + 1][z] + 1);
                    if (z > 0) {
                        value = Math.min(value, distance[x + 1][z - 1] + diagonal);
                    }
                    if (z < width - 1) {
                        value = Math.min(value, distance[x + 1][z + 1] + diagonal);
                    }
                }
                if (z < width - 1) {
                    value = Math.min(value, distance[x][z + 1] + 1);
                }
                distance[x][z] = value;
            }
        }
        return distance;
    }

    private void shapeGround() {
        float[][] inner = distanceToNearest(lake, false);
        float[][] toBeach = isOpenIsland() ? distanceToBeach() : null;
        float[][] toCliff = isOpenIsland() ? distanceToCliff() : null;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (!shape.contains(x, z)) {
                    continue;
                }
                byte kind = entrance.kind(x, z);
                if (lake[x][z]) {
                    int level = lavaLevel(x, z);
                    int depth = toBeach != null && sea[x][z] && features.quicksand() ? quicksandDepth(toBeach[x][z])
                            : toBeach != null && sea[x][z] ? openSeaDepth(x, z, toBeach[x][z], toCliff[x][z])
                            : sea[x][z] ? SEA_DEPTH
                            : valleyWater != null ? bedDepth(x, z, inner[x][z])
                            : Math.min(4, 1 + (int) (inner[x][z] / 3));
                    ground[x][z] = (short) (level - depth);
                    lavaTop[x][z] = (short) level;
                } else if (forms.isNotch(x, z)) {
                    // Rock covers the lava where the river flows into the mountain.
                    ground[x][z] = (short) Math.max(columnHeight(x, z, bankedFloor(x, z)), lavaLevel(x, z) + 1);
                } else if (kind == LavaArenaEntrance.OPEN || kind == LavaArenaEntrance.CAVE
                        || kind == LavaArenaEntrance.CAVE_ROCK) {
                    int natural = columnHeight(x, z, bankedFloor(x, z));
                    // A puddle lies at its lowest shore; a shore one step above it sinks to it, so the puddle stays
                    // flush with the floor around it instead of only where the floor dips.
                    if (natural == lowestGround[x][z] + 1 && kind == LavaArenaEntrance.OPEN && besidePuddle(x, z)) {
                        natural--;
                    }
                    ground[x][z] = (short) Math.max(natural, lowestGround[x][z]);
                } else {
                    int natural = columnHeight(x, z, bankedFloor(x, z));
                    passageTop[x][z] = (short) natural;
                    boolean railing = kind == LavaArenaEntrance.RAIL || kind == LavaArenaEntrance.RAIL_GAP;
                    if (railing && !isVoid() && shape.distanceToRim(x, z) < -FOOT_WIDTH
                            && natural >= entrance.surface(x, z) + 2) {
                        // The mountain wall rises beside the way and needs no railing.
                        entrance.open(x, z);
                        ground[x][z] = (short) natural;
                    } else {
                        ground[x][z] = (short) entrance.surface(x, z);
                    }
                }
            }
        }
        limitSlopes();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                byte kind = entrance.kind(x, z);
                if (isVoid() && (kind == LavaArenaEntrance.CAVE || kind == LavaArenaEntrance.CAVE_ROCK)) {
                    ground[x][z] = (short) Math.max(ground[x][z], entrance.roofTop());
                }
            }
        }
        if (!isVoid()) {
            // Above the void the cave lies in a floating rock and the stairway leads over the arch in the open.
            roofPassage(shapeCaveRock());
        } else {
            for (short[] column : passageTop) {
                Arrays.fill(column, (short) 0);
            }
        }
    }

    /**
     * Returns each column's distance to the nearest land of a beach: the island's shore that visitors walk on, in front
     * of which the sea lies shallow. Before the rocks and the cliffs it lies deep.
     */
    private float[][] distanceToBeach() {
        boolean[][] land = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                land[x][z] = shape.contains(x, z) && !sea[x][z] && !seaRock[x][z]
                        && entrance.kind(x, z) == LavaArenaEntrance.OPEN && !coast.isCliff(x, z);
            }
        }
        return distanceToNearest(land, true);
    }

    /** Returns each column's distance to the nearest land of a cliff. */
    private float[][] distanceToCliff() {
        boolean[][] land = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                land[x][z] = shape.contains(x, z) && !sea[x][z] && !seaRock[x][z]
                        && entrance.kind(x, z) == LavaArenaEntrance.OPEN && coast.isCliff(x, z);
            }
        }
        return distanceToNearest(land, true);
    }

    /**
     * Returns the depth of quicksand at a column by its row from the shore: one block in the first row, two in the
     * second and three from the third on, so whoever sinks in climbs out row by row.
     */
    private static int quicksandDepth(float toShore) {
        return Math.max(1, Math.min(QUICKSAND_DEPTH, (int) Math.ceil(toShore - 1.0E-4)));
    }

    /**
     * Returns the depth of an open island's sea at a column: wadable close to a beach, then deepening; around the rocks
     * and in front of the cliffs, far from any beach, it is deep at once. Its bed undulates by a block or two, and
     * before a cliff it rises in rock formations up to a block below the surface, which {@link #isReef} marks.
     */
    private int openSeaDepth(int x, int z, float toBeach, float toCliff) {
        if (toBeach <= BEACH_WADE) {
            return 1;
        }
        int depth = toBeach <= SHALLOW_SEA_WIDTH ? 1
                : Math.min(OPEN_SEA_DEPTH, 1 + (int) Math.ceil((toBeach - SHALLOW_SEA_WIDTH) / 1.5));
        double swell = noise(30, x / 7.0, z / 7.0) + 0.4 * (noise(31, x / 3.0, z / 3.0) - 0.5);
        depth = Math.max(1, depth + Math.max(-1, Math.min(2, (int) Math.round((swell - 0.5) * 4))));
        double strength = (noise(32, x / 4.0, z / 4.0) - REEF_FROM) / (1 - REEF_FROM);
        if (strength > 0 && toCliff < REEF_REACH) {
            double rise = 1.8 * strength * (1 - toCliff / REEF_REACH);
            int raised = Math.max(1, depth - (int) Math.ceil(rise * depth));
            reef[x][z] = raised < depth;
            depth = raised;
        }
        return depth;
    }

    /**
     * Returns the depth of the bed of a valley's lake or river at a column, by its distance to the shore: one block
     * deep along the shore on a shelf of varying width, then two and three blocks deep, each across several columns,
     * with wandering borders between them, as natural water deepens.
     */
    private int bedDepth(int x, int z, float inner) {
        if (inner <= 1) {
            return 1;
        }
        double out = inner - 1 + BED_JAG * (noise(33, x / 3.0, z / 3.0) - 0.5);
        double shelf = BED_SHELF + BED_SHELF_WANDER * noise(34, x / 10.0, z / 10.0);
        if (out < shelf) {
            return 1;
        }
        double slope = BED_SHELF + BED_SHELF_WANDER * noise(35, x / 10.0, z / 10.0);
        return out < shelf + slope || noise(36, x / 4.0, z / 4.0) > 0.72 ? 2 : 3;
    }

    /**
     * Shapes the rock around the portal cave as part of the mountain: it keeps its full height only as far as the
     * cave's air needs a solid shell, and beyond that it falls away unevenly with the distance to the air, so the
     * mountain around it rises to it in a rounded shoulder instead of the planned rock standing out as a block. Only
     * the mountain behind the walkable foot slope rises.
     */
    private float[][] shapeCaveRock() {
        boolean[][] air = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                air[x][z] = entrance.kind(x, z) == LavaArenaEntrance.CAVE;
            }
        }
        float[][] distance = distanceToNearest(air, true);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                byte kind = entrance.kind(x, z);
                if (isOpenIsland()) {
                    // An island's cave lies in its portal rock; no hill rises around it on the land.
                    if (seaRockTop[x][z] > ground[x][z]) {
                        ground[x][z] = seaRockTop[x][z];
                        caveHill[x][z] = true;
                    }
                    continue;
                }
                // Around a floor-level cave the rock rises from the valley floor as a hill, too.
                // Behind a ring of plateaus the hill rises only beyond the rim, beside the cut.
                boolean mountain = kind == LavaArenaEntrance.OPEN && shape.contains(x, z) && !lake[x][z]
                        && !forms.isNotch(x, z)
                        && (features.plateauRing() ? mountainDepth(x, z) > footWidth[x][z]
                                : !features.raisedCave() || mountainDepth(x, z) >= footWidth[x][z]);
                if (kind != LavaArenaEntrance.CAVE && kind != LavaArenaEntrance.CAVE_ROCK && !mountain
                        || distance[x][z] > CAVE_SHELL + CAVE_SHOULDER) {
                    continue;
                }
                int height = caveRockHeight(x, z, distance[x][z]);
                if (!features.raisedCave()) {
                    // In front of the mouth the hill drops away steeply, so the mouth opens in a rock face.
                    int ahead = entrance.mouth() - shape.axial(x, z);
                    height -= CAVE_FRONT_FALL * Math.max(0, ahead);
                    // Right in front of the mouth and its torches the hill opens in a widening notch, so the way out
                    // leads straight onto the valley floor.
                    int lateral = shape.lateral(x, z);
                    if (ahead > 1 && lateral >= entrance.mouthLeft() - ahead && lateral <= entrance.mouthRight() + ahead) {
                        continue;
                    }
                }
                if (height > ground[x][z]) {
                    ground[x][z] = (short) height;
                    caveHill[x][z] = true;
                }
            }
        }
        return distance;
    }

    /**
     * Returns the height of the rock around the portal cave at a column, by its distance from the cave's air.
     */
    private int caveRockHeight(int x, int z, float distance) {
        double fall = 1 + 0.8 * noise(86, x / 4.0, z / 4.0);
        return (int) Math.round(entrance.roofTop() + 2 * noise(85, x / 5.0, z / 5.0)
                - Math.max(0, distance - CAVE_SHELL) * fall);
    }

    /**
     * Roofs a sideways stairway where it runs through the mountain beside the terrace: the rock that the way cut
     * through stays above it as a natural passage, at least {@link #PASSAGE_CLEARANCE} blocks above the way and the
     * walkable ground beside it and two blocks thick. In front of the terrace and on its other side the way stays
     * open to the sky; only along the cave's mouth the rock may overhang the terrace in places. A lone roofed column,
     * which would hang as a loose block, stays open.
     *
     * @implNote expects {@link #passageTop} to hold the natural mountain height of every entrance column
     * @param caveAirDistance each column's distance to the portal cave's air
     */
    private void roofPassage(float[][] caveAirDistance) {
        boolean[][] roofed = new boolean[width][width];
        for (int x = 1; x < width - 1; x++) {
            for (int z = 1; z < width - 1; z++) {
                byte kind = entrance.kind(x, z);
                // Right in front of the mouth, rock of the mountain may overhang the terrace in places, so the cave
                // sits in the slope; elsewhere only a sideways flight runs through the mountain.
                boolean lip = entrance.againstMouth(x, z) && noise(88, x / 2.0, z / 2.0) > MOUTH_LIP_THRESHOLD;
                boolean stairway = kind == LavaArenaEntrance.PATH || kind == LavaArenaEntrance.RAIL
                        || kind == LavaArenaEntrance.RAIL_GAP || kind == LavaArenaEntrance.STAIR_GAP;
                if (!lip && !(stairway && entrance.beyondTerraceSide(x, z))) {
                    continue;
                }
                int way = 0;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        byte near = entrance.kind(x + dx, z + dz);
                        if (!isMountainRock(near)) {
                            way = Math.max(way, entrance.surface(x + dx, z + dz)
                                    + (near == LavaArenaEntrance.STAIR_GAP ? 1 : 0));
                        } else if (isWalkableZone(x + dx, z + dz)) {
                            // Ground beside the way, such as the foot slope next to its railing.
                            way = Math.max(way, surfaceAt(x + dx, z + dz));
                        }
                    }
                }
                int bottom = way + PASSAGE_CLEARANCE + (noise(87, x / 3.0, z / 3.0) > 0.6 ? 1 : 0);
                if (caveAirDistance[x][z] <= CAVE_SHELL + CAVE_SHOULDER) {
                    // The way beside the cave runs through its rock as well.
                    passageTop[x][z] = (short) Math.max(passageTop[x][z], caveRockHeight(x, z, caveAirDistance[x][z]));
                }
                if (passageTop[x][z] > bottom) {
                    passageBottom[x][z] = (short) bottom;
                    roofed[x][z] = true;
                }
            }
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                int neighbors = 0;
                for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                    int nx = x + step[0];
                    int nz = z + step[1];
                    boolean rock = nx >= 0 && nz >= 0 && nx < width && nz < width
                            && (roofed[nx][nz] || isMountainRock(entrance.kind(nx, nz))
                                    && ground[nx][nz] >= passageBottom[x][z]);
                    neighbors += rock ? 1 : 0;
                }
                if (!roofed[x][z] || neighbors < 2) {
                    passageBottom[x][z] = 0;
                    passageTop[x][z] = 0;
                }
            }
        }
        dropLooseRoofs();
    }

    /**
     * Drops every piece of the passage's roof that does not touch the mountain: a group of roofed columns stays only if
     * one of them borders rock of the mountain or the cave that reaches up to its roof's lowest block. Otherwise the
     * piece would float above the way, for instance where the stairway has already descended below its neighbors.
     */
    private void dropLooseRoofs() {
        boolean[][] seen = new boolean[width][width];
        int[][] steps = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (passageBottom[x][z] == 0 || seen[x][z]) {
                    continue;
                }
                List<int[]> piece = new ArrayList<>();
                ArrayDeque<int[]> open = new ArrayDeque<>();
                open.add(new int[] { x, z });
                seen[x][z] = true;
                boolean anchored = false;
                while (!open.isEmpty()) {
                    int[] column = open.poll();
                    piece.add(column);
                    for (int[] step : steps) {
                        int nx = column[0] + step[0];
                        int nz = column[1] + step[1];
                        if (nx < 0 || nz < 0 || nx >= width || nz >= width) {
                            continue;
                        }
                        if (passageBottom[nx][nz] != 0) {
                            if (!seen[nx][nz]) {
                                seen[nx][nz] = true;
                                open.add(new int[] { nx, nz });
                            }
                        } else if (isMountainRock(entrance.kind(nx, nz))
                                && ground[nx][nz] >= passageBottom[column[0]][column[1]]) {
                            anchored = true;
                        }
                    }
                }
                if (!anchored) {
                    for (int[] column : piece) {
                        passageBottom[column[0]][column[1]] = 0;
                        passageTop[column[0]][column[1]] = 0;
                    }
                }
            }
        }
    }

    /** Returns whether a column of this entrance kind is rock of the mountain or the cave up to its ground. */
    private static boolean isMountainRock(byte kind) {
        return kind == LavaArenaEntrance.OPEN || kind == LavaArenaEntrance.CAVE
                || kind == LavaArenaEntrance.CAVE_ROCK;
    }

    /** Returns whether a block above a column's ground belongs to the rock above the stairway's passage. */
    boolean isPassageRoof(int x, int y, int z) {
        return passageBottom[x][z] != 0 && y >= passageBottom[x][z] && y <= passageTop[x][z];
    }

    /** Returns the y of the lowest block of the rock above the stairway's passage at a column, or 0 for none. */
    int passageBottom(int x, int z) {
        return passageBottom[x][z];
    }

    /** Returns the y of the highest block of the rock above the stairway's passage at a column, or 0 for none. */
    int passageTop(int x, int z) {
        return passageTop[x][z];
    }

    /**
     * Chooses the exits of each side lake and river: spots along its edge beside open interior floor, at least
     * {@link #MIN_EXITS} per lava body and more along long shores, spread apart. Each exit marks the lava within
     * reach of its spot, whose shore stays flush with the surface.
     *
     * @param banked lava whose shore banks up to it, which excludes puddles
     * @return the lava columns at the exits
     */
    private boolean[][] lakeExits(boolean[][] banked) {
        boolean[][] exits = new boolean[width][width];
        boolean[][] seen = new boolean[width][width];
        SplittableRandom random = new SplittableRandom(seed ^ 0x6a09e667f3bcc909L);
        int[][] steps = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (!banked[x][z] || isFlushAllAround(x, z) || seen[x][z]) {
                    continue;
                }
                List<int[]> edge = new ArrayList<>();
                ArrayDeque<int[]> queue = new ArrayDeque<>();
                queue.add(new int[] { x, z });
                seen[x][z] = true;
                while (!queue.isEmpty()) {
                    int[] at = queue.removeFirst();
                    boolean beside = false;
                    for (int[] step : steps) {
                        int nx = at[0] + step[0];
                        int nz = at[1] + step[1];
                        if (nx < 0 || nz < 0 || nx >= width || nz >= width) {
                            continue;
                        }
                        if (banked[nx][nz] && !isFlushAllAround(nx, nz)) {
                            if (!seen[nx][nz]) {
                                seen[nx][nz] = true;
                                queue.add(new int[] { nx, nz });
                            }
                        } else if (!lake[nx][nz] && shape.contains(nx, nz) && isInterior(nx, nz)
                                && entrance.kind(nx, nz) == LavaArenaEntrance.OPEN && !forms.isBridge(nx, nz)
                                && !forms.isNotch(nx, nz)) {
                            beside = true;
                        }
                    }
                    if (beside) {
                        edge.add(at);
                    }
                }
                for (int[] spot : spreadExits(edge, random)) {
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            int nx = spot[0] + dx;
                            int nz = spot[1] + dz;
                            if (nx >= 0 && nz >= 0 && nx < width && nz < width && banked[nx][nz]
                                    && !isFlushAllAround(nx, nz)) {
                                exits[nx][nz] = true;
                            }
                        }
                    }
                }
            }
        }
        return exits;
    }

    /** Picks exit spots from a lava body's edge, at least {@link #EXIT_SPACING} apart where its shore allows. */
    private static List<int[]> spreadExits(List<int[]> edge, SplittableRandom random) {
        for (int i = edge.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int[] swap = edge.get(i);
            edge.set(i, edge.get(j));
            edge.set(j, swap);
        }
        int wanted = Math.max(MIN_EXITS, edge.size() / EDGE_PER_EXIT);
        List<int[]> chosen = new ArrayList<>();
        for (int[] cell : edge) {
            if (chosen.size() < wanted && chosen.stream()
                    .allMatch(other -> StrictMath.hypot(other[0] - cell[0], other[1] - cell[1]) >= EXIT_SPACING)) {
                chosen.add(cell);
            }
        }
        // A short shore still gets a second exit: the edge cell farthest from the first.
        if (chosen.size() == 1 && edge.size() > 1) {
            int[] first = chosen.get(0);
            chosen.add(edge.stream().max((a, b) -> Double.compare(StrictMath.hypot(a[0] - first[0], a[1] - first[1]),
                    StrictMath.hypot(b[0] - first[0], b[1] - first[1]))).orElseThrow());
        }
        return chosen;
    }

    /** The basin floor with its gentle relief, sloping down to the lava and rising to a broken crater rim. */
    private int bankedFloor(int x, int z) {
        if (terraces != null && terraces.isPlateau(x, z)) {
            // The water keeps far enough away that no bank reaches into the plateau.
            return terraces.height(x, z);
        }
        int floor = terraces != null ? terraces.height(x, z)
                : features.flatFloor() && craterShore[x][z] >= FLAT_FROM_CRATER ? flatTerrace(x, z)
                : FLOOR + (int) Math.floor(2 * noise(0, x / 32.0, z / 32.0));
        if (isIsland() && terraces == null) {
            // Low hills rise from the island's floor; the banks below keep them off the lava's edges. An island on a
            // valley's levels keeps its levels.
            double hill = Math.max(0, (noise(27, x / 22.0, z / 22.0) - ISLAND_HILL_FROM) / (1 - ISLAND_HILL_FROM));
            floor = Math.min(FLOOR + ISLAND_HILL_HEIGHT, floor + (int) Math.round(ISLAND_HILL_HEIGHT * hill));
        }
        double distance = shore[x][z];
        // The crater lake's shore is flush with its surface all around. Side lakes and rivers lie sunken one step below
        // their shore and are flush with it only at their exits, so visitors climb out at several places.
        int bank = Integer.MAX_VALUE;
        // An island's water lies against its higher ground in low walls; its shore slopes down to it only in patches.
        boolean sloped = !isOpenIsland() || noise(79, x / 9.0, z / 9.0) > ISLAND_BANK_FROM;
        for (int offset = 0; offset < LAVA_LEVELS && sloped; offset++) {
            if (shoreAtLevel[offset] != null) {
                bank = Math.min(bank, LAVA_LEVEL + offset + (int) Math.floor(shoreAtLevel[offset][x][z] * 0.5));
            }
            if (stepAtLevel[offset] != null) {
                bank = Math.min(bank, LAVA_LEVEL + offset + 1 + (int) Math.floor(stepAtLevel[offset][x][z] * 0.5));
            }
        }
        if (coastDistance != null && coast.isBeach(x, z, coastDistance[x][z])) {
            // An island's beach lies just above its sea and one step higher further in; a cliff keeps its height up to
            // the sea.
            bank = Math.min(bank, coast.beachHeight(x, z, coastDistance[x][z]));
        }
        // Only the crater lake has a broken rim wall; other lava blends into the floor.
        int rim = !features.craterLake() || distance < craterShore[x][z] ? 0
                : (int) Math.floor(Math.max(0, Math.min(2.4, 2.9 - Math.abs(distance - 7) * 0.5)));
        boolean broken = noise(1, x / 14.0, z / 14.0) > 0.62;
        return Math.min(floor, bank) + (broken ? 0 : rim);
    }

    /**
     * Returns the height of the terrace a column of a flat floor lies on: one of three, one block apart, in broad
     * areas.
     */
    private int flatTerrace(int x, int z) {
        // Value noise clusters around its middle; the stretch makes the three terraces about as common.
        double spread = Math.min(0.999, Math.max(0, (noise(307, x / FLAT_TERRACE_SIZE, z / FLAT_TERRACE_SIZE) - 0.25)
                / 0.5));
        return FLOOR + (int) Math.floor(FLAT_TERRACES * spread);
    }

    private int columnHeight(int x, int z, int floor) {
        double depth = mountainDepth(x, z);
        if (isVoid()) {
            if (depth <= 0) {
                return floor;
            }
            if (floatingRock[x][z]) {
                // Above the ceiling plane everywhere, so nobody stands on the rock.
                return ArenaBoundary.CEILING + 1 + (int) (noise(17, x / 6.0, z / 6.0) * 8);
            }
            if (valleyWater != null && nearLava(x, z, 2)) {
                // Beside a river running to the edge the ring keeps the banks' height, so the water stays held.
                return floor;
            }
            // The crumbling ring sinks by up to two blocks towards the void.
            return floor - (int) (noise(13, x / 3.0, z / 3.0) * 2.6 * Math.min(1, depth / ArenaShape.CRUMBLE_WIDTH));
        }
        if (isOpenIsland() || (isIsland() || isCave()) && !shape.isInBulge(x, z)) {
            // An island without its range has no mountains at all; its rocks rise with the cave's rock.
            double range = isOpenIsland() ? Double.NEGATIVE_INFINITY
                    : isIsland() ? shape.rangeDepth(x, z) : shape.caveWallDepth(x, z);
            if (range >= 0) {
                // The island's mountains on the portal side, also where they reach into the sea as an arm, or the
                // cave's wall, also where it turns along a bay.
                return sinkIntoFog(x, z, mountainHeight(x, z, floor, range));
            }
            if (coast != null) {
                // An island's land keeps its levels and its beach out to the sea; a cliff drops straight to it.
                return floor;
            }
            // The shore sinks evenly from the floor to the sea, flush with its surface. Small bumps keep it from lying
            // flat; they grow towards the sea, so the basin floor keeps its own gentle relief. The ground beside the
            // sea never sinks below its surface.
            double t = Math.min(1, depth / footWidth[x][z]);
            double bumps = (noise(10, x / 5.0, z / 5.0) - 0.5) * 2.6 * t;
            return (int) Math.round(lerp(floor, LAVA_LEVEL, t) + bumps);
        }
        return sinkIntoFog(x, z, mountainHeight(x, z, floor, depth));
    }

    /**
     * Lets the island's mountains sink into the sea within the fog: beyond the side bound their height above the lava
     * falls off smoothly, down to just above it where the terrain ends, so no cut-off peak shows through the thinner
     * fog up high. The portal cave and its rock keep their height.
     */
    private int sinkIntoFog(int x, int z, int height) {
        if (!isIsland() || entrance.kind(x, z) != LavaArenaEntrance.OPEN) {
            return height;
        }
        ArenaEdge edge = shape.edge();
        double dx = x - shape.center();
        double dz = z - shape.center();
        double start = ArenaEdge.BOUND_BEYOND_FOG + 1;
        double beyond = StrictMath.hypot(dx, dz) - edge.radiusAt(StrictMath.atan2(dz, dx)) - start;
        if (beyond <= 0) {
            return height;
        }
        double t = Math.min(1, beyond / (ArenaEdge.SEA_BEYOND_FOG - start));
        double keep = 1 - t * t * (3 - 2 * t);
        return (int) Math.round(Math.max(LAVA_LEVEL + 1, LAVA_LEVEL + (height - LAVA_LEVEL) * keep));
    }

    /**
     * The mountain over the rim: its climbable foot slope, then a wall up to an uneven crest. Behind a ring of plateaus
     * a cliff at the rim rises to the plateau, from whose outer edge the wall rises; the cut keeps the floor's height.
     */
    private int mountainHeight(int x, int z, int floor, double depth) {
        // Rubble only lies on the mountain's foot: on the floor it would lift whole shores above their lava.
        double rubble = depth > 0 ? 1.6 * noise(2, x / 9.0, z / 9.0) : 0;
        double foot = footWidth[x][z];
        double rise = features.steepFoot() ? 1.0 : 0.6;
        double start;
        int crestMin = CREST_MIN;
        int crestSpan = CREST_SPAN;
        if (features.plateauRing()) {
            if (depth <= 0 || depth < foot) {
                return floor;
            }
            foot = plateauWidth(x, z);
            start = plateauTop(x, z);
            if (depth < foot) {
                return (int) start;
            }
            crestMin = RING_CREST_MIN;
            crestSpan = RING_CREST_SPAN;
        } else {
            if (depth < foot) {
                return floor + (int) Math.floor(rise * depth + rubble);
            }
            start = floor + Math.floor(rise * foot + rubble);
        }
        // Massifs and saddles around the whole ring, with smaller summits on them. Value noise clusters around its
        // middle; the stretch uses the whole span, so low saddles and high massifs are about as common.
        double massif = Math.min(1, Math.max(0, (noise(3, x / 28.0, z / 28.0) - 0.25) / 0.5));
        double summits = noise(7, x / 10.0, z / 10.0);
        double crest = crestMin + Math.floor(crestSpan * Math.min(0.999, 0.7 * massif + 0.3 * summits));
        double t = Math.min(1, (depth - foot) / (features.steepFoot() ? STEEP_WALL_WIDTH : WALL_WIDTH));
        double height = lerp(start, crest, t);
        if (t < 1) {
            double envelope = StrictMath.sin(Math.PI * t);
            height += 2.5 * envelope * (noise(4, x / 7.0, z / 7.0) * 2 - 1);
            double crack = noise(5, x / 5.0, z / 5.0);
            if (crack > 0.8) {
                height -= 7 * envelope * (crack - 0.8) / 0.2;
            }
        }
        return (int) Math.round(height);
    }

    /**
     * Returns the y of a plateau's top in a ring of plateaus: varying smoothly along the ring, so the cliff at the rim
     * stands at least a few blocks above the highest floor level.
     */
    private int plateauTop(int x, int z) {
        // Value noise clusters around its middle; the stretch uses the whole span.
        double spread = Math.min(0.999, Math.max(0, (noise(310, x / 20.0, z / 20.0) - 0.25) / 0.5));
        return FLOOR + PLATEAU_MIN_HEIGHT + (int) Math.floor((PLATEAU_HEIGHT_SPAN + 1) * spread);
    }

    /** Returns how far a ring's plateau reaches beyond the rim at a column, varying smoothly along the ring. */
    private double plateauWidth(int x, int z) {
        return PLATEAU_MIN_WIDTH + PLATEAU_WIDTH_SPAN * noise(311, x / 16.0, z / 16.0);
    }

    /**
     * Evens out the walkable ground so that neighboring columns never differ by more than one block. The entrance
     * keeps its heights: first the ground around it is lowered where it rises too steeply, then raised where it
     * falls away too steeply.
     */
    private void limitSlopes() {
        for (int sign : new int[] { -1, 1 }) {
            boolean changed;
            int passes = 0;
            do {
                changed = false;
                for (int x = 0; x < width; x++) {
                    for (int z = 0; z < width; z++) {
                        changed |= limitSlope(x, z, sign);
                    }
                }
                for (int x = width - 1; x >= 0; x--) {
                    for (int z = width - 1; z >= 0; z--) {
                        changed |= limitSlope(x, z, sign);
                    }
                }
            } while (changed && ++passes < 60);
        }
    }

    /**
     * Moves one column towards its neighbors.
     *
     * @param sign -1 to lower the column to one block above its lowest neighbor, 1 to raise it to one block below
     *        its highest neighbor
     * @return whether the column changed
     */
    private boolean limitSlope(int x, int z, int sign) {
        // The water below a bridge keeps its bed.
        // The plateau around the stone circle stays level; the ground around it follows.
        if (!isWalkableZone(x, z) || entrance.kind(x, z) != LavaArenaEntrance.OPEN || forms.isNotch(x, z)
                || lake[x][z] || terraces != null && terraces.isPlateau(x, z)) {
            return false;
        }
        int limit = ground[x][z];
        for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
            int nx = x + step[0];
            int nz = z + step[1];
            // Ground beside a railing sinks towards its base, so the way runs in a cut rather than below a cliff. It
            // is not raised to it, which could contradict the railing of a lower part of the stairway nearby.
            boolean railing = sign < 0 && shape.contains(nx, nz) && (entrance.kind(nx, nz) == LavaArenaEntrance.RAIL
                    || entrance.kind(nx, nz) == LavaArenaEntrance.RAIL_GAP);
            if (isWalkableZone(nx, nz) || railing) {
                int bound = surfaceAt(nx, nz) - sign;
                limit = sign < 0 ? Math.min(limit, bound) : Math.max(limit, bound);
            }
        }
        // Ground beside lava never sinks below its surface, or the lava would spill.
        limit = Math.max(limit, lowestGround[x][z]);
        if (limit != ground[x][z]) {
            ground[x][z] = (short) limit;
            return true;
        }
        return false;
    }

    /**
     * The interior and the foot slope without lava, lavafalls, formations, stalagmites and tree trunks but with rock bridges across lavafalls, plus the cave floor, the terrace, the
     * stairway and its apron: the ground that visitors are meant to walk on, at {@link #surfaceAt}. The railing, its
     * gaps and worn gaps in the stairs are left out.
     */
    boolean isWalkableZone(int x, int z) {
        if (x < 0 || z < 0 || x >= width || z >= width || !shape.contains(x, z) || isLava(x, z) && !isDeck(x, z)
                || voidColumn[x][z]
                || falls != null && falls.isFall(x, z) && !falls.isCrossing(x, z) || rocks != null && rocks.isBase(x, z)
                || decor != null && decor.isObstacle(x, z)) {
            return false;
        }
        return switch (entrance.kind(x, z)) {
            case LavaArenaEntrance.PATH, LavaArenaEntrance.TERRACE, LavaArenaEntrance.CAVE, LavaArenaEntrance.APRON -> true;
            // On an island the land in front of the cave's mouth may reach beyond the foot.
            case LavaArenaEntrance.OPEN -> shape.distanceToRim(x, z) >= -footWidth[x][z]
                    || isOpenIsland() && beforeMouth(x, z);
            default -> false;
        };
    }
}
