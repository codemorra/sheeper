package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import de.codemorra.sheeper.block.ArenaBarrierBlock;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BaseCoralWallFanBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TallSeagrassBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;

/**
 * The water arena's reef layout: a lagoon inside a closed shell of rock on the outline of the shared basin, lifted by
 * the arena's depth. A vaulted roof curves in from the shell's wall and from two or three pillars standing in the
 * water, so the roof stays open only in three or four holes: one over the middle and the others between the pillars.
 * Nothing lies beyond the shell, which rises above the arena's ceiling everywhere, so nobody climbs or looks out. Under
 * the water the wall undulates in broad hollows and bulges, while the pillars stay smooth; wall and pillars sweep out
 * into the floor in a rising foot, so rock and floor meet as if cast in one piece. In the middle a sandy clearing,
 * enclosed by a low ring of reef rock with a few gaps, leaves the water clear for the boss. The rest of the floor lies
 * mostly near the arena's depth, undulating at several sizes, with broad banks and rock formations on aprons of gravel
 * and sand, in broad fields of sand and gravel with patches of clay; hollows too narrow to swim into are filled. Air
 * vents lie buried on the bedrock under open sediment, as many as their density asks for, spread evenly and out of the
 * kelp groves while there is room. Groves of kelp grow on the deeper floor, seagrass meadows and sparse seagrass on the
 * sediment; the ring is crowned with coral, corals, fans and sea pickles, while small clusters of coral blocks spread
 * over rock and sediment everywhere else, with corals on them, on the formations and on the ledges, and fans on the
 * faces of the wall and the pillars; nothing reaches the surface or fills the clearing. Above the water, inlets reach
 * from hollows of the wall up through the surface, and niches with moss and plants open in the wall out of reach from
 * the water; pointed dripstone and glow berry vines hang from the vault, vines cover faces of rock and leaves crown the
 * holes' rims, all ending high enough above the water that nobody climbs out. The portal room is the basin's built hall
 * raised in the rock; a straight, weathered tunnel with stairs leads from its mouth down to a landing at an opening in
 * the wall at the waterline, marked by a torch on either side, the only way between land and water; the barrier seals
 * the tunnel one row of the landing in from the water.
 */
final class WaterReefTemplate extends WaterArenaTemplate {
    /** The hall in the rock: stone bricks, partly mossy and cracked, with chiseled bands and andesite pillars. */
    static final PortalHallStyle HALL = new PortalHallStyle(
            new Block[] { Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS,
                    Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS },
            Blocks.CHISELED_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.STONE,
            Blocks.STONE_BRICKS, Blocks.POLISHED_ANDESITE.defaultBlockState(), Blocks.WALL_TORCH, Blocks.LANTERN,
            Blocks.MOSSY_COBBLESTONE_SLAB);
    /** The basin's outline with its portal hall raised in the rock; only the hall and the outline are used. */
    private static final BasinFeatures LAGOON = new BasinFeatures(false, false, true, false, true, false, false, true);

    private static final Block[] ROCK = { Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.ANDESITE, Blocks.ANDESITE,
            Blocks.TUFF };
    /** The shell, the pillars and the roof above the water: rock with moss. */
    private static final Block[] ROCK_ABOVE = { Blocks.STONE, Blocks.STONE, Blocks.ANDESITE, Blocks.ANDESITE,
            Blocks.MOSSY_COBBLESTONE, Blocks.TUFF };
    /** The rock of the formations, by zone. */
    private static final Block[][] REEF_ROCK = {
            { Blocks.STONE, Blocks.STONE, Blocks.ANDESITE, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE },
            { Blocks.DIORITE, Blocks.DIORITE, Blocks.CALCITE, Blocks.STONE, Blocks.ANDESITE },
            { Blocks.GRANITE, Blocks.GRANITE, Blocks.STONE, Blocks.ANDESITE, Blocks.COBBLESTONE },
            { Blocks.TUFF, Blocks.TUFF, Blocks.ANDESITE, Blocks.STONE, Blocks.MOSSY_COBBLESTONE } };
    /** The pale rock of the ring around the clearing. */
    private static final Block[] RING_ROCK = { Blocks.CALCITE, Blocks.CALCITE, Blocks.DIORITE, Blocks.DIORITE,
            Blocks.STONE };
    /** The tunnel's weathered masonry. */
    private static final Block[] TUNNEL_BRICKS = { Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS,
            Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS,
            Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE };

    private static final byte OUTSIDE = 0;
    /** The portal hall and its rock, placed by the layout as they are. */
    private static final byte HALL_ROCK = 1;
    /** The tunnel from the hall's mouth down to the water and its rock. */
    private static final byte TUNNEL = 2;
    private static final byte SHELL = 3;
    private static final byte PILLAR = 4;
    private static final byte LAGOON_FLOOR = 5;

    /** The shell is this many columns thick beyond the rim and around the hall and the tunnel (test values). */
    private static final int SHELL_WIDTH = 7;
    private static final int ENTRANCE_SHELL = 3;
    /** The roof's top lies this far above the arena's ceiling; at the holes' edges it is this thick. */
    private static final int ROOF_ABOVE_CEILING = 3;
    private static final int ROOF_LIP = 2;

    /** The tunnel's air spans these lateral positions, as wide as the hall's mouth, and is this high (test value). */
    private static final int TUNNEL_LEFT = -1;
    private static final int TUNNEL_RIGHT = 2;
    private static final int TUNNEL_HEADROOM = 5;
    /** Rock around the tunnel's air, beside it. */
    private static final int TUNNEL_ROCK = 2;
    /** A wall torch hangs in the tunnel every this many rows, this high above its floor; some have gone out. */
    private static final int TUNNEL_TORCH_STEP = 4;
    private static final int TUNNEL_TORCH_HEIGHT = 3;
    private static final int MISSING_TORCH_PERCENT = 35;
    /**
     * Shares of the tunnel's masonry that have fallen out, leaving a niche in its walls and ceiling or baring the rock
     * (test values).
     */
    private static final int NICHE_PERCENT = 8;
    private static final int BARE_ROCK_PERCENT = 12;
    /** Shares of the stairs in the tunnel's outer lanes that are missing or broken down to a slab (test values). */
    private static final int MISSING_STAIR_PERCENT = 12;
    private static final int BROKEN_STAIR_PERCENT = 15;

    /** The reef's floor lies this many blocks below the surface where it is shallowest (test value). */
    private static final int SHALLOW = 3;
    /**
     * Most of the floor lies near the depth; broad banks rise from it where their noise at two feature sizes exceeds the
     * value, by up to this share of the depth above the shallowest floor (test values).
     */
    private static final double BANK_SCALE = 30;
    private static final double DETAIL_SCALE = 14;
    private static final double BANK_FROM = 0.55;
    private static final double BANK_RAMP = 0.3;
    private static final double BANK_SHARE = 0.7;
    /** The floor undulates at three feature sizes by up to these many blocks, so no part of it lies flat (test values). */
    private static final double UNDULATION = 5;
    private static final double UNDULATION_SCALE = 16;
    private static final double SWELL = 2;
    private static final double SWELL_SCALE = 6;
    private static final double ROUGHNESS = 1.2;
    private static final double ROUGHNESS_SCALE = 3;
    /** Formations keep this far from the tunnel's opening, so the way into the lagoon stays open (test value). */
    private static final double FORMATION_ENTRANCE_GAP = 15;

    /** The clearing in the middle: its radius as a share of the lagoon's, within these bounds (test values). */
    private static final double CLEARING_SHARE = 0.17;
    private static final double MIN_CLEARING = 9;
    private static final double MAX_CLEARING = 12;
    /** The ring around the clearing: this wide, this high plus up to the span, with gaps this wide (test values). */
    private static final double RING_WIDTH = 4;
    private static final int RING_HEIGHT = 2;
    private static final int RING_HEIGHT_SPAN = 2;
    private static final int RING_GAPS = 3;
    private static final double RING_GAP_WIDTH = 6;
    /** The floor around the ring blends into the rest of the floor over this many columns (test value). */
    private static final double CLEARING_BLEND = 10;
    /** Pillars and formations keep this distance from the ring (test value). */
    private static final double CLEARING_MARGIN = 4;

    /** Rock formations: one per this much area, of a few lumps around their middle (test values). */
    private static final int AREA_PER_FORMATION = 900;
    private static final int LUMPS = 2;
    private static final int LUMPS_SPAN = 3;
    private static final double LUMP_SPREAD = 5;
    private static final int LUMP_RADIUS = 2;
    private static final int LUMP_RADIUS_SPAN = 3;
    private static final int LUMP_HEIGHT = 3;
    private static final int LUMP_HEIGHT_SPAN = 7;
    /** Formations keep this distance from the wall and the pillars, beyond their foot, so no narrow gap opens. */
    private static final double FORMATION_WALL_GAP = 8;
    /** Gravel lies this close around rock on the floor plus up to the wander, then sand (test values). */
    private static final double GRAVEL_APRON = 1.5;
    private static final double GRAVEL_APRON_WANDER = 2;
    private static final double SAND_APRON = 5;
    /**
     * Formations, the ring, the foot and bulges end this many blocks below the surface, so nobody stands on them with the head out
     * of the water.
     */
    private static final int ROCK_BELOW_SURFACE = 2;
    /** Hollows in the floor narrower than about twice this radius plus one are filled, so they hide nobody. */
    private static final int FILL_RADIUS = 2;
    /**
     * The wall and the pillars sweep out into the floor in a foot of their rock, this many columns wide and up to this
     * high plus the wander at the face, in a concave curve (test values).
     */
    private static final double FOOT_WIDTH = 6;
    private static final double FOOT_HEIGHT = 5;
    private static final double FOOT_WANDER = 2;
    /** The share of the floor's broad fields that are sand rather than gravel (test value). */
    private static final double SAND_FIELDS = 0.62;
    /** Sand ripples in the sand fields: a raised block every this many columns (test value). */
    private static final double RIPPLE_WAVELENGTH = 4.5;
    /**
     * Under the water the wall undulates by up to this many blocks into the rock and out into the lagoon, in broad
     * hollows and bulges of this feature size; not near a pillar. Within the clearance of the tunnel's opening the
     * relief starts below the landing's lining and grows to its full size over the ramp's depth and towards the
     * clearance's edge, so the landing does not jut out as a ledge; coral grows there only from this deep below the
     * surface on, so the opening itself stays clean (test values).
     */
    private static final double RELIEF = 3.5;
    private static final double RELIEF_SCALE = 7;
    private static final double RELIEF_CLEARANCE = 6;
    private static final double OPENING_RELIEF_RAMP = 4;
    private static final int OPENING_RELIEF_DEPTH = 4;

    /** Holes in the roof around the middle one: three from this area on, otherwise two (test value). */
    private static final int THREE_HOLES_FROM_AREA = 8000;
    /** The outer holes' radius as a share of the lagoon's, within these bounds (test values). */
    private static final double HOLE_SHARE = 0.12;
    private static final double MIN_HOLE = 5;
    private static final double MAX_HOLE = 9;
    /** Roof remains between the holes and between a hole and the wall at least this wide (test values). */
    private static final double HOLE_GAP = 5;
    private static final double HOLE_RIM_GAP = 6;
    /** The pillars' radius as a share of the lagoon's, within these bounds (test values). */
    private static final double PILLAR_SHARE = 0.09;
    private static final double MIN_PILLAR = 3.5;
    private static final double MAX_PILLAR = 7;
    /** Pillars keep these distances from the wall, the holes and the tunnel's opening (test values). */
    private static final double PILLAR_RIM_GAP = 6;
    private static final double PILLAR_HOLE_GAP = 3;
    private static final double PILLAR_ENTRANCE_GAP = 12;
    /** The directions of the holes and pillars around the middle wander by up to this angle (test value). */
    private static final double ANGLE_WANDER = Math.toRadians(15);
    /**
     * The vault starts this high above the water at the wall and the pillars, plus up to the wander, and rises steeply
     * at first and ever flatter towards the holes' edges, by this power of its share of the way (test values).
     */
    private static final int VAULT_START = 4;
    private static final double VAULT_START_WANDER = 4;
    private static final double VAULT_CURVE = 0.5;
    private static final double UNDERSIDE_JAG = 1.5;
    /** The vault stays above the tunnel's opening within this distance of it. */
    private static final double OPENING_CLEARANCE = 5;
    /**
     * Air vents keep this distance from each other and lie under open sediment at least this far from the wall and the
     * pillars, whose bulges would cover their columns, outside the clearing and its ring (test values).
     */
    private static final double VENT_SPACING = 8;
    private static final double VENT_WALL_GAP = RELIEF + 2;
    /**
     * Each vent takes the spot farthest from the others among this many random candidates, so the vents spread evenly;
     * they keep out of the kelp groves and this margin of their noise around them while there is room elsewhere (test
     * values).
     */
    private static final int VENT_CANDIDATES = 24;
    private static final double VENT_GROVE_MARGIN = 0.1;

    /** Decoration on a lagoon column's top. */
    private static final byte NO_DECOR = 0;
    private static final byte KELP = 1;
    private static final byte SEAGRASS = 2;
    private static final byte TALL_SEAGRASS = 3;
    private static final byte CORAL = 4;
    private static final byte CORAL_FAN = 5;
    private static final byte PICKLES = 6;
    /** The five living coral kinds: plant, fan and block of each, chosen in broad patches. */
    private static final Block[] CORAL_PLANTS = { Blocks.TUBE_CORAL, Blocks.BRAIN_CORAL, Blocks.BUBBLE_CORAL,
            Blocks.FIRE_CORAL, Blocks.HORN_CORAL };
    private static final Block[] CORAL_FANS = { Blocks.TUBE_CORAL_FAN, Blocks.BRAIN_CORAL_FAN,
            Blocks.BUBBLE_CORAL_FAN, Blocks.FIRE_CORAL_FAN, Blocks.HORN_CORAL_FAN };
    private static final Block[] CORAL_WALL_FANS = { Blocks.TUBE_CORAL_WALL_FAN, Blocks.BRAIN_CORAL_WALL_FAN,
            Blocks.BUBBLE_CORAL_WALL_FAN, Blocks.FIRE_CORAL_WALL_FAN, Blocks.HORN_CORAL_WALL_FAN };
    private static final Block[] CORAL_BLOCKS = { Blocks.TUBE_CORAL_BLOCK, Blocks.BRAIN_CORAL_BLOCK,
            Blocks.BUBBLE_CORAL_BLOCK, Blocks.FIRE_CORAL_BLOCK, Blocks.HORN_CORAL_BLOCK };
    /**
     * Kelp forests grow where their noise exceeds the value, on floor at least this deep, on this share of their
     * columns, as high as this share of the water above the floor plus up to the wander; their tips stay at least this
     * far below the surface, and the forests keep away from the clearing and the tunnel's opening (test values).
     */
    private static final double KELP_FOREST_SCALE = 9;
    private static final double KELP_FOREST_FROM = 0.6;
    private static final int KELP_MIN_DEPTH = 6;
    private static final int KELP_PERCENT = 44;
    private static final double KELP_HEIGHT_SHARE = 0.25;
    private static final double KELP_HEIGHT_WANDER = 0.7;
    private static final int KELP_BELOW_SURFACE = 2;
    private static final double KELP_CLEARING_GAP = 6;
    private static final double KELP_ENTRANCE_GAP = 10;
    /**
     * Seagrass meadows: where their noise exceeds the value, on this share of their columns, a few tall; between them
     * sparse seagrass on this share (test values).
     */
    private static final double SEAGRASS_FROM = 0.4;
    private static final int SEAGRASS_PERCENT = 45;
    private static final int TALL_SEAGRASS_PERCENT = 12;
    private static final int SPARSE_SEAGRASS_PERCENT = 8;
    /** In the clearing only sparse seagrass, so the boss's floor stays open (test value). */
    private static final int CLEARING_SEAGRASS_PERCENT = 6;
    /** The ring's top is coral on this share; corals and fans grow on the ring and on formations (test values). */
    private static final double RING_CORAL_FROM = 0.3;
    private static final int RING_GROWTH_PERCENT = 45;
    private static final int FORMATION_CORAL_PERCENT = 30;
    /**
     * Beyond the ring, coral blocks gather in small clusters on the faces of rock and sediment under the water where
     * their noise exceeds the value; corals grow on this share of a cluster's top, sea pickles on the next share (test
     * values).
     */
    private static final double CORAL_CLUSTER_SCALE = 3;
    private static final double CORAL_CLUSTER_FROM = 0.72;
    private static final int CLUSTER_GROWTH_PERCENT = 50;
    private static final int CLUSTER_PICKLE_PERCENT = 8;
    /**
     * The wall, the pillars and the bulges carry fans on this share of their faces, more on coral, and corals on this
     * share of their ledges (test values).
     */
    private static final int WALL_FAN_PERCENT = 5;
    private static final int CORAL_WALL_FAN_PERCENT = 30;
    private static final int LEDGE_CORAL_PERCENT = 20;
    /** Sea pickles: on the ring, on the sand around it and, rarely, elsewhere on the sand (test values). */
    private static final int RING_PICKLE_PERCENT = 10;
    private static final int RING_SAND_PICKLE_PERCENT = 6;
    private static final double RING_SAND_WIDTH = 3;
    private static final int SAND_PICKLE_PER_MILLE = 4;

    /**
     * Nothing hangs lower than this many blocks above the water's top block, so no vine is in reach from the water
     * (D144).
     */
    private static final int HANG_ABOVE_WATER = 5;
    /**
     * Inlets: where their noise exceeds the value over a hollow of the wall that is open just below the surface, the
     * hollow reaches up through the surface into the wall, this many blocks plus up to the span (test values).
     */
    private static final double INLET_SCALE = 6;
    private static final double INLET_FROM = 0.62;
    private static final int INLET_HEIGHT = 3;
    private static final int INLET_HEIGHT_SPAN = 3;
    /**
     * Niches in the wall above the water: where their noise exceeds the value, up to this deep, their floor at least
     * this high above the water's top block plus up to the wander, so nobody reaches it from the water (D144), this
     * high plus up to the span; only where the vault in front leaves an opening of at least this many blocks above the
     * floor, and away from the tunnel (test values).
     */
    private static final double NICHE_SCALE = 5;
    private static final double NICHE_FROM = 0.65;
    private static final double NICHE_DEPTH = 3;
    private static final int NICHE_ABOVE_WATER = 3;
    private static final int NICHE_FLOOR_WANDER = 2;
    private static final int NICHE_HEIGHT = 3;
    private static final int NICHE_HEIGHT_SPAN = 2;
    private static final int NICHE_OPENING = 2;
    private static final double NICHE_ENTRANCE_GAP = 10;
    /**
     * In a niche: plants on this share of its floor, glow berry vines on this share of its ceiling, a few spore
     * blossoms (test values).
     */
    private static final int NICHE_PLANT_PERCENT = 50;
    private static final int NICHE_STRAND_PERCENT = 30;
    private static final int NICHE_BLOSSOM_PERCENT = 6;
    /**
     * Under the vault: pointed dripstone in groups where its noise exceeds the value, on this share of their columns, up
     * to this long; glow berry vines where theirs does, more often around the holes, up to this long; this share of
     * their blocks bears berries (test values).
     */
    private static final double DRIPSTONE_SCALE = 7;
    private static final double DRIPSTONE_FROM = 0.62;
    private static final int DRIPSTONE_PERCENT = 35;
    private static final int DRIPSTONE_MAX = 4;
    private static final double STRAND_SCALE = 9;
    private static final double STRAND_FROM = 0.6;
    private static final int STRAND_PERCENT = 25;
    private static final int HOLE_STRAND_PERCENT = 40;
    private static final double HOLE_STRAND_REACH = 3;
    private static final int STRAND_MAX = 7;
    private static final int BERRY_PERCENT = 15;
    /**
     * Vines cover faces of rock above the water in patches where their noise exceeds the value, more of them around the
     * holes, down to at most the wander above the lowest hanging height (test values).
     */
    private static final double VINE_SCALE = 5;
    private static final double VINE_FROM = 0.6;
    private static final double HOLE_VINE_FROM = 0.4;
    private static final int VINE_BOTTOM_WANDER = 6;
    /**
     * The holes' rims are crowned with leaves on this share of the roof within this distance of a hole's edge, and
     * leaves hang over the edge into the hole, a share of them flowering (test values).
     */
    private static final double RIM_LEAF_WIDTH = 2.5;
    private static final int RIM_LEAF_PERCENT = 60;
    private static final double RIM_OVERHANG = 1.5;
    private static final int RIM_OVERHANG_PERCENT = 40;
    private static final int FLOWERING_PERCENT = 25;

    /** What hangs from the vault over a lagoon column; 0, the arrays' default, for nothing. */
    private static final byte DRIPSTONE = 1;
    private static final byte STRAND = 2;

    /**
     * Daylight falls through each hole in a shaft this share of the hole's radius, so its soft edge stays within the
     * hole's ragged rim (test value).
     */
    private static final double SHAFT_SHARE = 0.85;

    private record Circle(double x, double z, double radius) {
    }

    private final byte[][] kind;
    /** The y of each lagoon column's highest solid block, in template coordinates. */
    private final short[][] top;
    /** The y of each lagoon column's sediment top; rock of a formation, the ring or the foot lies above it. */
    private final short[][] bed;
    /** The lowest y of the roof over each lagoon column, or {@link Short#MAX_VALUE} under a hole. */
    private final short[][] underside;
    /**
     * For wall columns near the water, the highest floor of the lagoon around them: their hollows lie above it, so wall
     * and floor always meet.
     */
    private final short[][] floorAround;
    /** Each column's distance to the nearest face of the wall or a pillar: negative inside the rock. */
    private final float[][] rockDistance;
    /** Each column's distance to the nearest pillar's face: negative inside a pillar. */
    private final float[][] pillarDistance;
    private final float[][] entranceDistance;
    /** Each lagoon column's distance to the nearest rock rising from the floor, the wall or a pillar. */
    private float[][] apronDistance;
    private final List<Circle> pillars = new ArrayList<>();
    private final List<Circle> holes = new ArrayList<>();
    private final double[] ringGaps = new double[RING_GAPS];
    private final double middle;
    private final double clearing;
    private final int tunnelExit;
    private final int roofTop;
    /** The lagoon columns with an air vent buried on the bedrock under their floor. */
    private final boolean[][] vent;
    /** The decoration on each lagoon column's top, and for kelp the y of its tip. */
    private final byte[][] decor;
    private final short[][] kelpTip;
    /** For wall columns with an inlet, the y of its top; 0 elsewhere. */
    private final short[][] inletTop;
    /** For wall columns with a niche, the y of its floor block and of its highest air; 0 elsewhere. */
    private final short[][] nicheFloor;
    private final short[][] nicheTop;
    /** For lagoon columns, what hangs from the vault and how long, and the distance to the nearest hole's edge. */
    private final byte[][] hang;
    private final byte[][] hangLength;
    private final float[][] holeEdge;

    /**
     * @param area the interior's target area
     * @param depth blocks from the water surface down to the deepest point of the reef's floor
     * @param ventPercent the air vent density in percent of the highest sensible density
     * @param seed the arena seed
     */
    WaterReefTemplate(int area, int depth, int ventPercent, long seed) {
        super(WaterArenaVariant.REEF, new LavaArenaLayout(LavaArenaVariant.MOUNTAINS, area,
                new LavaTerrain(LavaArenaLimits.MIN_CRATER_LAKE_PERCENT, 0, false, false, false, 0),
                WaterArenaVariant.REEF.generationSeed(seed), LAGOON), depth, LavaArenaLayout.FLOOR);
        long generationSeed = WaterArenaVariant.REEF.generationSeed(seed);
        int width = layout.width();
        double lagoonRadius = Math.sqrt(layout.shape().area() / Math.PI);
        middle = layout.shape().center() + 0.5;
        clearing = clamp(CLEARING_SHARE * lagoonRadius, MIN_CLEARING, MAX_CLEARING);
        tunnelExit = tunnelExit(layout.shape());
        roofTop = depth + ArenaBoundary.CEILING + ROOF_ABOVE_CEILING;
        kind = new byte[width][width];
        top = new short[width][width];
        bed = new short[width][width];
        underside = new short[width][width];
        floorAround = new short[width][width];
        rockDistance = new float[width][width];
        pillarDistance = new float[width][width];
        boolean[][] entrance = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                byte hall = layout.entranceAt(x, z);
                // The tunnel cuts through the rock that rounds off the hall's mouth.
                kind[x][z] = hall == LavaArenaEntrance.CAVE ? HALL_ROCK : isTunnelColumn(x, z) ? TUNNEL
                        : hall == LavaArenaEntrance.CAVE_ROCK ? HALL_ROCK : OUTSIDE;
                entrance[x][z] = kind[x][z] != OUTSIDE;
            }
        }
        entranceDistance = LavaArenaLayout.distanceToNearest(entrance, true);
        placeHolesAndPillars(new SplittableRandom(generationSeed ^ 0x6c8e9cf570932bd5L), lagoonRadius);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                pillarDistance[x][z] = (float) pillarDistance(x, z);
                rockDistance[x][z] = (float) Math.min(layout.shape().distanceToRim(x, z), pillarDistance[x][z]);
                if (kind[x][z] == OUTSIDE) {
                    kind[x][z] = classify(x, z);
                }
            }
        }
        shapeFloor(depth);
        raiseFoot();
        raiseRing();
        raiseFormations(new SplittableRandom(generationSeed ^ 0x3c6ef372fe94f82bL));
        fillHollows();
        rippleSand();
        markAprons();
        vent = new boolean[width][width];
        placeVents(ventPercent, new SplittableRandom(generationSeed ^ 0x7a1c5e3b9d24f681L));
        decor = new byte[width][width];
        kelpTip = new short[width][width];
        decorate();
        shapeRoof();
        markFloorAround();
        inletTop = new short[width][width];
        nicheFloor = new short[width][width];
        nicheTop = new short[width][width];
        carveInlets();
        carveNiches();
        hang = new byte[width][width];
        hangLength = new byte[width][width];
        holeEdge = new float[width][width];
        decorateVault();
    }

    /**
     * Returns the first row of the lagoon beyond the tunnel: past the rim on the entrance's axis and, where the rim bends
     * outwards beside the axis, on until every lane of the tunnel opens into the lagoon, so no rock blocks the opening.
     */
    private static int tunnelExit(ArenaShape shape) {
        int exit = (int) Math.floor(shape.entranceRim()) + 1;
        while (exit > 0 && !opensIntoLagoon(shape, exit - 1)) {
            exit--;
        }
        return exit;
    }

    private static boolean opensIntoLagoon(ArenaShape shape, int axial) {
        for (int lateral = TUNNEL_LEFT; lateral <= TUNNEL_RIGHT; lateral++) {
            if (shape.distanceToRim(shape.columnX(axial, lateral), shape.columnZ(axial, lateral)) < 0) {
                return false;
            }
        }
        return true;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private byte classify(int x, int z) {
        if (!layout.shape().contains(x, z)) {
            return OUTSIDE;
        }
        if (layout.isInterior(x, z)) {
            return pillarDistance[x][z] < 0 ? PILLAR : LAGOON_FLOOR;
        }
        return -layout.shape().distanceToRim(x, z) <= SHELL_WIDTH || entranceDistance[x][z] <= ENTRANCE_SHELL ? SHELL
                : OUTSIDE;
    }

    /** Returns whether a column belongs to the tunnel: its air and the rock beside it, from the hall's mouth to the rim. */
    private boolean isTunnelColumn(int x, int z) {
        int axial = layout.shape().axial(x, z);
        int lateral = layout.shape().lateral(x, z);
        return axial >= tunnelExit && axial < layout.entrance().mouth() && lateral >= TUNNEL_LEFT - TUNNEL_ROCK
                && lateral <= TUNNEL_RIGHT + TUNNEL_ROCK;
    }

    /**
     * Returns the y of the tunnel's floor block in a row, in template coordinates: from the hall's floor level one
     * block lower per row down to the water's level, then level.
     */
    private int tunnelFloor(int axial) {
        int row = layout.entrance().mouth() - 1 - axial;
        return Math.max(LavaArenaLayout.FLOOR, layout.entrance().caveFloor() - row) + depth;
    }

    @Override
    public List<ArenaLightShaft> lightShafts(BlockPos origin) {
        // From the roof's top down to below the deepest floor; the terrain hides what lies behind it.
        double top = origin.getY() + roofTop + 1;
        double surface = origin.getY() + surface() + 1;
        double bottom = origin.getY() + surface() - depth - 1;
        return holes.stream().map(hole -> new ArenaLightShaft(origin.getX() + hole.x(), origin.getZ() + hole.z(),
                hole.radius() * SHAFT_SHARE, top, surface, bottom)).toList();
    }

    /**
     * Places a hole over the middle and two or three holes around it, one in front of the tunnel's opening and the
     * others evenly spaced, and a pillar between each two neighboring outer holes. A hole or pillar that finds no room
     * between the clearing and the wall is left out.
     */
    private void placeHolesAndPillars(SplittableRandom random, double lagoonRadius) {
        ArenaShape shape = layout.shape();
        double towardsEntrance = Math.atan2(shape.outZ(), shape.outX());
        holes.add(new Circle(middle, middle, clearing - 1));
        int count = shape.area() >= THREE_HOLES_FROM_AREA ? 3 : 2;
        double holeRadius = clamp(HOLE_SHARE * lagoonRadius, MIN_HOLE, MAX_HOLE);
        double pillarRadius = clamp(PILLAR_SHARE * lagoonRadius, MIN_PILLAR, MAX_PILLAR);
        List<Circle> outer = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double angle = towardsEntrance + 2 * Math.PI * i / count + wander(random);
            Circle hole = fit(angle, holeRadius, clearing - 1 + holeRadius + HOLE_GAP, HOLE_RIM_GAP, 0, List.of());
            if (hole != null) {
                outer.add(hole);
            }
        }
        holes.addAll(outer);
        double ringOuter = clearing + RING_WIDTH;
        for (int i = 0; i < count; i++) {
            double angle = towardsEntrance + 2 * Math.PI * (i + 0.5) / count + wander(random);
            Circle pillar = fit(angle, pillarRadius, ringOuter + CLEARING_MARGIN + pillarRadius, PILLAR_RIM_GAP,
                    PILLAR_ENTRANCE_GAP, holes);
            if (pillar != null) {
                pillars.add(pillar);
            }
        }
        for (int i = 0; i < RING_GAPS; i++) {
            ringGaps[i] = 2 * Math.PI * (i + 0.3 * random.nextDouble()) / RING_GAPS + random.nextDouble();
        }
    }

    private static double wander(SplittableRandom random) {
        return (random.nextDouble() * 2 - 1) * ANGLE_WANDER;
    }

    /**
     * Returns a circle in a direction from the middle, halfway along the stretch where it keeps its distances from the
     * wall, the tunnel's opening and the given circles, starting no nearer the middle than the given distance; or
     * {@code null} where there is no such stretch.
     */
    private Circle fit(double angle, double radius, double nearest, double rimGap, double entranceGap,
            List<Circle> others) {
        double dx = Math.cos(angle);
        double dz = Math.sin(angle);
        double farthest = -1;
        for (double along = nearest; along < layout.width(); along++) {
            double x = middle + dx * along;
            double z = middle + dz * along;
            if (!fits(x, z, radius, rimGap, entranceGap, others)) {
                break;
            }
            farthest = along;
        }
        if (farthest < 0) {
            return null;
        }
        double along = (nearest + farthest) / 2;
        return new Circle(middle + dx * along, middle + dz * along, radius);
    }

    private boolean fits(double x, double z, double radius, double rimGap, double entranceGap, List<Circle> others) {
        int cx = (int) Math.floor(x);
        int cz = (int) Math.floor(z);
        if (cx < 0 || cz < 0 || cx >= layout.width() || cz >= layout.width() || !layout.isInterior(cx, cz)
                || layout.shape().distanceToRim(cx, cz) < radius + rimGap
                || entranceDistance[cx][cz] < radius + entranceGap) {
            return false;
        }
        for (Circle other : others) {
            if (Math.hypot(x - other.x, z - other.z) < radius + other.radius + PILLAR_HOLE_GAP) {
                return false;
            }
        }
        return true;
    }

    /** Returns a column's distance to the nearest pillar's ragged edge: negative inside a pillar. */
    private double pillarDistance(int x, int z) {
        double nearest = Double.POSITIVE_INFINITY;
        for (Circle pillar : pillars) {
            double ragged = pillar.radius * (0.9 + 0.2 * layout.noise(250, x / 7.0, z / 7.0));
            nearest = Math.min(nearest, Math.hypot(x + 0.5 - pillar.x, z + 0.5 - pillar.z) - ragged);
        }
        return nearest;
    }

    /** Returns a column's distance to the nearest hole's ragged edge: negative under a hole. */
    private double holeDistance(int x, int z) {
        double nearest = Double.POSITIVE_INFINITY;
        for (Circle hole : holes) {
            double ragged = hole.radius * (0.85 + 0.3 * layout.noise(260, x / 5.0, z / 5.0));
            nearest = Math.min(nearest, Math.hypot(x + 0.5 - hole.x, z + 0.5 - hole.z) - ragged);
        }
        return nearest;
    }

    private double middleDistance(int x, int z) {
        return Math.hypot(x + 0.5 - middle, z + 0.5 - middle);
    }

    /**
     * Sets the floor of every lagoon column: mostly near the depth, undulating at three feature sizes, with broad banks
     * rising from it and the floor rising towards the tunnel's opening; the clearing lies at the depth, its floor
     * blending into the rest around the ring.
     */
    private void shapeFloor(int depth) {
        int width = layout.width();
        int surface = surface();
        int deepest = 0;
        int deepestX = -1;
        int deepestZ = -1;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (kind[x][z] != LAGOON_FLOOR) {
                    continue;
                }
                double bank = 0.65 * layout.noise(201, x / BANK_SCALE, z / BANK_SCALE)
                        + 0.35 * layout.noise(202, x / DETAIL_SCALE, z / DETAIL_SCALE);
                double rise = BANK_SHARE * smooth((bank - BANK_FROM) / BANK_RAMP);
                double open = depth - (depth - SHALLOW) * rise
                        - UNDULATION * layout.noise(203, x / UNDULATION_SCALE, z / UNDULATION_SCALE)
                        - SWELL * layout.noise(204, x / SWELL_SCALE, z / SWELL_SCALE)
                        - ROUGHNESS * layout.noise(205, x / ROUGHNESS_SCALE, z / ROUGHNESS_SCALE);
                double sandy = depth - (layout.noise(206, x / 6.0, z / 6.0) > 0.65 ? 1 : 0);
                double blend = smooth((middleDistance(x, z) - clearing - RING_WIDTH) / CLEARING_BLEND);
                double blocks = sandy + (open - sandy) * blend;
                int below = (int) Math.round(clamp(blocks, SHALLOW, depth));
                if (below > deepest) {
                    deepest = below;
                    deepestX = x;
                    deepestZ = z;
                }
                int sediment = surface - below;
                bed[x][z] = (short) sediment;
                top[x][z] = (short) sediment;
            }
        }
        if (deepestX >= 0 && deepest < depth) {
            // The deepest point reaches the depth exactly, whatever the rounding makes of it.
            bed[deepestX][deepestZ] = (short) (surface - depth);
            top[deepestX][deepestZ] = bed[deepestX][deepestZ];
        }
    }

    /**
     * Raises the foot of the wall and the pillars: their rock sweeps out into the floor in a concave curve, highest at
     * the face, so that rock and floor meet without an edge.
     */
    private void raiseFoot() {
        int width = layout.width();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                double share = rockDistance[x][z] / FOOT_WIDTH;
                if (kind[x][z] != LAGOON_FLOOR || share >= 1) {
                    continue;
                }
                double height = FOOT_HEIGHT + FOOT_WANDER * layout.noise(282, x / 6.0, z / 6.0);
                raise(x, z, (int) Math.round(height * (1 - share) * (1 - share)));
            }
        }
    }

    /** Returns whether a column belongs to the foot of the wall or a pillar. */
    private boolean inFoot(int x, int z) {
        return rockDistance[x][z] < FOOT_WIDTH;
    }

    /** Returns whether a column lies in the clearing's sand, inside the ring. */
    private boolean inClearing(int x, int z) {
        return middleDistance(x, z) < clearing;
    }

    /** Raises the low ring of reef rock around the clearing, rounded across and broken by a few gaps. */
    private void raiseRing() {
        int width = layout.width();
        double gapHalfAngle = RING_GAP_WIDTH / 2 / (clearing + RING_WIDTH / 2);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (kind[x][z] != LAGOON_FLOOR) {
                    continue;
                }
                double ragged = middleDistance(x, z) + 1.5 * (layout.noise(270, x / 5.0, z / 5.0) - 0.5);
                double across = (ragged - clearing) / RING_WIDTH;
                if (across <= 0 || across >= 1 || inRingGap(x, z, gapHalfAngle)) {
                    continue;
                }
                double height = (RING_HEIGHT + RING_HEIGHT_SPAN * layout.noise(271, x / 3.0, z / 3.0))
                        * Math.sin(Math.PI * across);
                raise(x, z, (int) Math.round(height));
            }
        }
    }

    private boolean inRingGap(int x, int z, double halfAngle) {
        double angle = Math.atan2(z + 0.5 - middle, x + 0.5 - middle);
        for (double gap : ringGaps) {
            double apart = Math.abs(Math.IEEEremainder(angle - gap, 2 * Math.PI));
            if (apart < halfAngle) {
                return true;
            }
        }
        return false;
    }

    /** Raises a column's rock above its sediment by a height, ending below the surface. */
    private void raise(int x, int z, int height) {
        top[x][z] = (short) Math.max(top[x][z], Math.min(surface() - ROCK_BELOW_SURFACE, bed[x][z] + height));
    }

    /**
     * Raises rock formations of a few lumps each, rounded or steep, away from the wall, the pillars, the clearing and
     * the tunnel's opening.
     */
    private void raiseFormations(SplittableRandom random) {
        int width = layout.width();
        int wanted = layout.shape().area() / AREA_PER_FORMATION;
        int reach = (int) Math.ceil(LUMP_SPREAD) + LUMP_RADIUS + LUMP_RADIUS_SPAN + 1;
        for (int attempt = 0, count = 0; attempt < wanted * 20 && count < wanted; attempt++) {
            int x = random.nextInt(width);
            int z = random.nextInt(width);
            if (kind[x][z] != LAGOON_FLOOR || rockDistance[x][z] < FORMATION_WALL_GAP + LUMP_SPREAD
                    || entranceDistance[x][z] < FORMATION_ENTRANCE_GAP
                    || middleDistance(x, z) < clearing + RING_WIDTH + CLEARING_MARGIN + reach) {
                continue;
            }
            count++;
            int lumps = LUMPS + random.nextInt(LUMPS_SPAN + 1);
            for (int i = 0; i < lumps; i++) {
                double angle = random.nextDouble() * 2 * Math.PI;
                double spread = i == 0 ? 0 : LUMP_SPREAD * (0.4 + 0.6 * random.nextDouble());
                double lumpX = x + 0.5 + Math.cos(angle) * spread;
                double lumpZ = z + 0.5 + Math.sin(angle) * spread;
                double radius = LUMP_RADIUS + random.nextInt(LUMP_RADIUS_SPAN + 1);
                int height = LUMP_HEIGHT + random.nextInt(LUMP_HEIGHT_SPAN + 1);
                boolean steep = random.nextInt(3) == 0;
                raiseLump(lumpX, lumpZ, radius, height, steep);
            }
        }
    }

    private void raiseLump(double lumpX, double lumpZ, double radius, int height, boolean steep) {
        int width = layout.width();
        int reach = (int) Math.ceil(radius * 1.2) + 1;
        int cx = (int) Math.floor(lumpX);
        int cz = (int) Math.floor(lumpZ);
        for (int x = cx - reach; x <= cx + reach; x++) {
            for (int z = cz - reach; z <= cz + reach; z++) {
                if (x < 0 || z < 0 || x >= width || z >= width || kind[x][z] != LAGOON_FLOOR
                        || rockDistance[x][z] < FORMATION_WALL_GAP) {
                    continue;
                }
                double edge = radius * (0.8 + 0.4 * layout.noise(280, x / 2.5, z / 2.5));
                double share = Math.hypot(x + 0.5 - lumpX, z + 0.5 - lumpZ) / edge;
                if (share >= 1) {
                    continue;
                }
                double profile = steep ? Math.pow(1 - share, 0.6) : Math.sqrt(1 - share * share);
                double jag = layout.noise(281, x / 2.0, z / 2.0) - 0.5;
                raise(x, z, Math.max(1, (int) Math.round(height * profile + jag)));
            }
        }
    }

    /**
     * Fills every hollow of the floor narrower than the fill radius allows by a closing of the floor's height: each
     * column first takes the highest top around it, then the lowest of those. Broad hollows and the open floor keep
     * their height; the filled part of a gap between rocks becomes rock.
     */
    private void fillHollows() {
        int width = layout.width();
        short[][] raised = new short[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (kind[x][z] == LAGOON_FLOOR) {
                    raised[x][z] = extremeAround(top, x, z, true);
                }
            }
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (kind[x][z] == LAGOON_FLOOR) {
                    top[x][z] = (short) Math.max(top[x][z], extremeAround(raised, x, z, false));
                }
            }
        }
    }

    /**
     * Raises the crests of the sand ripples on the plain floor of the sand fields. It comes after the hollows are
     * filled, which would otherwise fill the troughs, narrower than the fill radius, up to the crests: the floor would
     * then lie a block above its depth and show no ripples.
     */
    private void rippleSand() {
        int width = layout.width();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (kind[x][z] == LAGOON_FLOOR && top[x][z] == bed[x][z] && isSandField(x, z) && ripple(x, z)) {
                    bed[x][z]++;
                    top[x][z]++;
                }
            }
        }
    }

    /** Returns the highest or lowest value of the lagoon columns within the fill radius of a column. */
    private short extremeAround(short[][] heights, int x, int z, boolean highest) {
        int width = layout.width();
        short extreme = heights[x][z];
        for (int dx = -FILL_RADIUS; dx <= FILL_RADIUS; dx++) {
            for (int dz = -FILL_RADIUS; dz <= FILL_RADIUS; dz++) {
                int nx = x + dx;
                int nz = z + dz;
                if (nx < 0 || nz < 0 || nx >= width || nz >= width || kind[nx][nz] != LAGOON_FLOOR) {
                    continue;
                }
                extreme = highest ? (short) Math.max(extreme, heights[nx][nz])
                        : (short) Math.min(extreme, heights[nx][nz]);
            }
        }
        return extreme;
    }

    private static double smooth(double t) {
        double clamped = clamp(t, 0, 1);
        return clamped * clamped * (3 - 2 * clamped);
    }

    /**
     * Places air vents under open sediment by their density: as many as the density asks for the lagoon's area, spread
     * evenly, each at the spot farthest from the others among a few random candidates, outside the kelp groves while
     * there is room elsewhere; where the floor offers no room, fewer.
     */
    private void placeVents(int percent, SplittableRandom random) {
        int width = layout.width();
        int wanted = Math.round(layout.shape().area() * percent / 100f / WaterArenaAir.AREA_PER_VENT_AT_FULL_DENSITY);
        List<int[]> open = new ArrayList<>();
        List<int[]> all = new ArrayList<>();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (kind[x][z] == LAGOON_FLOOR && top[x][z] == bed[x][z] && rockDistance[x][z] >= VENT_WALL_GAP
                        && middleDistance(x, z) >= clearing + RING_WIDTH + 2) {
                    all.add(new int[] { x, z });
                    if (kelpGroveNoise(x, z) <= KELP_FOREST_FROM - VENT_GROVE_MARGIN) {
                        open.add(new int[] { x, z });
                    }
                }
            }
        }
        List<int[]> placed = new ArrayList<>();
        while (placed.size() < wanted) {
            int[] spot = farthestCandidate(open, placed, random);
            if (spot == null) {
                spot = farthestCandidate(all, placed, random);
            }
            if (spot == null) {
                return;
            }
            placed.add(spot);
            vent[spot[0]][spot[1]] = true;
        }
    }

    /**
     * Returns the candidate farthest from the placed vents among a few random spots, or null if none keeps the vents'
     * spacing.
     */
    private static int[] farthestCandidate(List<int[]> spots, List<int[]> placed, SplittableRandom random) {
        int[] best = null;
        double bestDistance = VENT_SPACING;
        for (int i = 0; i < VENT_CANDIDATES && !spots.isEmpty(); i++) {
            int[] spot = spots.get(random.nextInt(spots.size()));
            double nearest = Double.MAX_VALUE;
            for (int[] other : placed) {
                nearest = Math.min(nearest, Math.hypot(other[0] - spot[0], other[1] - spot[1]));
            }
            if (nearest >= bestDistance) {
                best = spot;
                bestDistance = nearest;
            }
        }
        return best;
    }

    /** The noise of the kelp groves: they grow where it exceeds {@link #KELP_FOREST_FROM}. */
    private double kelpGroveNoise(int x, int z) {
        return layout.noise(300, x / KELP_FOREST_SCALE, z / KELP_FOREST_SCALE);
    }

    /**
     * Chooses each lagoon column's decoration: corals, fans and a few sea pickles on coral clusters; corals and fans
     * on the ring and on formations; sea pickles on and around the ring; groves of kelp on deeper floor away from the
     * clearing and the tunnel's opening; seagrass meadows and sparse seagrass on the open sediment, only sparse in the
     * clearing. Nothing reaches the surface, and the vents' columns stay free.
     */
    private void decorate() {
        int width = layout.width();
        int surface = surface();
        double ringOuter = clearing + RING_WIDTH + 1;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (kind[x][z] != LAGOON_FLOOR || vent[x][z]) {
                    continue;
                }
                int water = surface - top[x][z];
                int roll = Math.floorMod(layout.hash(x, z, 310), 100);
                double fromMiddle = middleDistance(x, z);
                if (inCoralCluster(x, top[x][z], z)) {
                    if (roll < CLUSTER_GROWTH_PERCENT) {
                        decor[x][z] = roll % 2 == 0 ? CORAL : CORAL_FAN;
                    } else if (roll < CLUSTER_GROWTH_PERCENT + CLUSTER_PICKLE_PERCENT) {
                        decor[x][z] = PICKLES;
                    }
                    continue;
                }
                boolean rock = top[x][z] > bed[x][z];
                if (rock) {
                    boolean ring = fromMiddle < ringOuter && !inFoot(x, z);
                    if (ring && roll < RING_GROWTH_PERCENT) {
                        decor[x][z] = roll % 2 == 0 ? CORAL : CORAL_FAN;
                    } else if (ring && roll < RING_GROWTH_PERCENT + RING_PICKLE_PERCENT) {
                        decor[x][z] = PICKLES;
                    } else if (!ring && roll < FORMATION_CORAL_PERCENT && water > 2) {
                        decor[x][z] = roll % 2 == 0 ? CORAL : CORAL_FAN;
                    }
                    continue;
                }
                if (inClearing(x, z)) {
                    decor[x][z] = roll < CLEARING_SEAGRASS_PERCENT ? SEAGRASS : NO_DECOR;
                    continue;
                }
                if (fromMiddle < ringOuter + RING_SAND_WIDTH && roll < RING_SAND_PICKLE_PERCENT) {
                    decor[x][z] = PICKLES;
                    continue;
                }
                if (water >= KELP_MIN_DEPTH && fromMiddle >= ringOuter + KELP_CLEARING_GAP
                        && entranceDistance[x][z] >= KELP_ENTRANCE_GAP
                        && kelpGroveNoise(x, z) > KELP_FOREST_FROM) {
                    if (roll < KELP_PERCENT) {
                        double share = KELP_HEIGHT_SHARE + KELP_HEIGHT_WANDER * layout.noise(301, x / 3.0, z / 3.0);
                        int height = (int) Math.min(water - KELP_BELOW_SURFACE, Math.max(2, Math.round(water * share)));
                        decor[x][z] = KELP;
                        kelpTip[x][z] = (short) (top[x][z] + height);
                    }
                    continue;
                }
                if (layout.noise(302, x / 8.0, z / 8.0) > SEAGRASS_FROM && roll < SEAGRASS_PERCENT) {
                    decor[x][z] = roll < TALL_SEAGRASS_PERCENT && water >= 3 ? TALL_SEAGRASS : SEAGRASS;
                } else if (roll < SPARSE_SEAGRASS_PERCENT) {
                    decor[x][z] = SEAGRASS;
                } else if (Math.floorMod(layout.hash(x, z, 311), 1000) < SAND_PICKLE_PER_MILLE) {
                    decor[x][z] = PICKLES;
                }
            }
        }
    }

    /** Returns the coral kind at a block, in broad patches. */
    private int coralKind(int x, int y, int z) {
        double value = layout.noise(303, (x + 0.5 * y) / 6.0, (z - 0.3 * y) / 6.0);
        return (int) Math.min(CORAL_PLANTS.length - 1, value * CORAL_PLANTS.length);
    }

    /**
     * Returns whether a block of rock or sediment lies in one of the small coral clusters: under the water, beyond the
     * ring and the sand around it, which keep their own coral, and away from the tunnel's opening.
     */
    private boolean inCoralCluster(int x, int y, int z) {
        return y < surface() - 1 && middleDistance(x, z) >= clearing + RING_WIDTH + 1 + RING_SAND_WIDTH
                && awayFromOpening(x, y, z) && layout.noise(305,
                        (x + 0.5 * y) / CORAL_CLUSTER_SCALE, (z - 0.3 * y) / CORAL_CLUSTER_SCALE) > CORAL_CLUSTER_FROM;
    }

    /** Returns whether a block of the wall or a pillar lies at most two blocks behind its face. */
    private boolean nearFace(int x, int y, int z) {
        double face = hasRelief(x, y, z) ? relief(x, y, z) : 0;
        return face - rockDistance[x][z] < 2;
    }

    /** Returns whether a block of a wall column lies in one of its hollows, above the floor around it. */
    private boolean isHollow(int x, int y, int z) {
        return (kind[x][z] == SHELL || kind[x][z] == TUNNEL) && y < surface() && y > floorAround[x][z]
                && hasRelief(x, y, z)
                && rockDistance[x][z] >= relief(x, y, z);
    }

    /** Returns whether a block above a lagoon column's floor lies in a bulge of the wall. */
    private boolean isBulge(int x, int y, int z) {
        return y <= surface() - ROCK_BELOW_SURFACE && hasRelief(x, y, z) && rockDistance[x][z] < relief(x, y, z);
    }

    /** Returns whether a block is rock of the wall, a pillar or a bulge, which corals grow on. */
    private boolean isWallRock(int x, int y, int z) {
        int width = layout.width();
        if (x < 0 || z < 0 || x >= width || z >= width || y <= 0) {
            return false;
        }
        byte columnKind = kind[x][z];
        if (columnKind == SHELL || columnKind == PILLAR || columnKind == TUNNEL && y < surface() - 1) {
            return y <= roofTop && !isHollow(x, y, z);
        }
        return columnKind == LAGOON_FLOOR && y > top[x][z] && isBulge(x, y, z);
    }

    /**
     * Returns the growth on the wall, the pillars and the bulges at a block of water: a coral or a fan on a ledge, or a
     * fan on a face, more often on coral; null elsewhere, near the surface, the tunnel's opening and the vents.
     */
    private BlockState wallGrowth(int x, int y, int z) {
        if (y >= surface() - 1 || !awayFromOpening(x, y, z) || rockDistance[x][z] >= VENT_WALL_GAP) {
            return null;
        }
        int coral = coralKind(x, y, z);
        int roll = Math.floorMod(layout.hash(x ^ (y << 20), z, 313), 100);
        if (isWallRock(x, y - 1, z) && roll < LEDGE_CORAL_PERCENT) {
            return (roll % 2 == 0 ? CORAL_PLANTS[coral] : CORAL_FANS[coral]).defaultBlockState();
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int nx = x + side.getStepX();
            int nz = z + side.getStepZ();
            if (!isWallRock(nx, y, nz)) {
                continue;
            }
            int sideRoll = Math.floorMod(layout.hash(x ^ (y << 20), z, 314 + side.get2DDataValue()), 100);
            if (sideRoll < (inCoralCluster(nx, y, nz) ? CORAL_WALL_FAN_PERCENT : WALL_FAN_PERCENT)) {
                // A wall fan faces away from the block it hangs on.
                return CORAL_WALL_FANS[coral].defaultBlockState().setValue(BaseCoralWallFanBlock.FACING,
                        side.getOpposite());
            }
        }
        return null;
    }

    /** Returns the decoration above a lagoon column's top, or null where there is none at that height. */
    private BlockState decorationAt(int x, int y, int z) {
        int above = y - top[x][z];
        switch (decor[x][z]) {
            case KELP -> {
                if (y < kelpTip[x][z]) {
                    return Blocks.KELP_PLANT.defaultBlockState();
                }
                // Fully grown, so it never grows up to the surface.
                return y == kelpTip[x][z] ? Blocks.KELP.defaultBlockState().setValue(KelpBlock.AGE, KelpBlock.MAX_AGE)
                        : null;
            }
            case SEAGRASS -> {
                return above == 1 ? Blocks.SEAGRASS.defaultBlockState() : null;
            }
            case TALL_SEAGRASS -> {
                return above > 2 ? null : Blocks.TALL_SEAGRASS.defaultBlockState().setValue(TallSeagrassBlock.HALF,
                        above == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
            }
            case CORAL -> {
                return above == 1 ? CORAL_PLANTS[coralKind(x, y, z)].defaultBlockState() : null;
            }
            case CORAL_FAN -> {
                return above == 1 ? CORAL_FANS[coralKind(x, y, z)].defaultBlockState() : null;
            }
            case PICKLES -> {
                return above == 1 ? Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES,
                        1 + Math.floorMod(layout.hash(x, z, 312), SeaPickleBlock.MAX_PICKLES)) : null;
            }
            default -> {
                return null;
            }
        }
    }

    /**
     * Lets hollows of the wall that are open just below the surface reach up through it into the rock where the inlets'
     * noise allows: water up to the surface, air above it, so their floor is water and nobody climbs out there.
     */
    private void carveInlets() {
        int width = layout.width();
        int surface = surface();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (kind[x][z] != SHELL || !hasRelief(x, surface, z)
                        || layout.noise(340, x / INLET_SCALE, z / INLET_SCALE) <= INLET_FROM) {
                    continue;
                }
                boolean open = true;
                for (int y = surface - ROCK_BELOW_SURFACE; y < surface && open; y++) {
                    open = isHollow(x, y, z);
                }
                if (open) {
                    inletTop[x][z] = (short) (surface + INLET_HEIGHT
                            + Math.round(INLET_HEIGHT_SPAN * layout.noise(341, x / 4.0, z / 4.0)));
                }
            }
        }
    }

    /**
     * Carves niches into the wall above the water where their noise allows, their floor out of reach from the water,
     * wherever the vault in front of them leaves them open.
     */
    private void carveNiches() {
        int width = layout.width();
        int surface = surface();
        int reach = (int) Math.ceil(NICHE_DEPTH) + 1;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (kind[x][z] != SHELL || inletTop[x][z] != 0 || rockDistance[x][z] >= 0
                        || rockDistance[x][z] < -NICHE_DEPTH || entranceDistance[x][z] < NICHE_ENTRANCE_GAP
                        || layout.noise(342, x / NICHE_SCALE, z / NICHE_SCALE) <= NICHE_FROM) {
                    continue;
                }
                int floor = surface + NICHE_ABOVE_WATER
                        + (int) Math.round(NICHE_FLOOR_WANDER * layout.noise(343, x / 8.0, z / 8.0));
                int ceiling = Math.min(roofTop - 1,
                        floor + NICHE_HEIGHT + (int) Math.round(NICHE_HEIGHT_SPAN * layout.noise(344, x / 4.0, z / 4.0)));
                int opening = Integer.MIN_VALUE;
                for (int dx = -reach; dx <= reach; dx++) {
                    for (int dz = -reach; dz <= reach; dz++) {
                        int nx = x + dx;
                        int nz = z + dz;
                        if (nx >= 0 && nz >= 0 && nx < width && nz < width && kind[nx][nz] == LAGOON_FLOOR) {
                            opening = Math.max(opening, Math.min(underside[nx][nz], roofTop + 1));
                        }
                    }
                }
                if (opening - 1 >= floor + NICHE_OPENING && ceiling > floor + 1) {
                    nicheFloor[x][z] = (short) floor;
                    nicheTop[x][z] = (short) ceiling;
                }
            }
        }
    }

    /**
     * Chooses what hangs from the vault over each lagoon column: pointed dripstone in groups, glow berry vines, more
     * of them around the holes; never lower than the lowest hanging height, nor near the tunnel's opening.
     */
    private void decorateVault() {
        int width = layout.width();
        int lowest = surface() + HANG_ABOVE_WATER;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (kind[x][z] != LAGOON_FLOOR) {
                    continue;
                }
                holeEdge[x][z] = (float) holeDistance(x, z);
                int room = underside[x][z] - lowest;
                if (underside[x][z] == Short.MAX_VALUE || room <= 0
                        || entranceDistance[x][z] < OPENING_CLEARANCE + 2) {
                    continue;
                }
                long roll = layout.hash(x, z, 350);
                int percent = (int) Math.floorMod(roll, 100);
                int length = 1 + (int) Math.floorMod(roll >> 8, 64);
                if (layout.noise(351, x / DRIPSTONE_SCALE, z / DRIPSTONE_SCALE) > DRIPSTONE_FROM
                        && percent < DRIPSTONE_PERCENT) {
                    hang[x][z] = DRIPSTONE;
                    hangLength[x][z] = (byte) Math.min(room, 1 + length % DRIPSTONE_MAX);
                } else if (holeEdge[x][z] < HOLE_STRAND_REACH ? percent < HOLE_STRAND_PERCENT
                        : layout.noise(352, x / STRAND_SCALE, z / STRAND_SCALE) > STRAND_FROM
                                && percent < STRAND_PERCENT) {
                    hang[x][z] = STRAND;
                    hangLength[x][z] = (byte) Math.min(room, 1 + length % STRAND_MAX);
                }
            }
        }
    }

    /** Returns whether a block above the water is rock that vines can hang on: of the wall, a pillar or the vault. */
    private boolean isRockAbove(int x, int y, int z) {
        int width = layout.width();
        if (x < 0 || z < 0 || x >= width || z >= width || y > roofTop) {
            return false;
        }
        return switch (kind[x][z]) {
            case SHELL -> !(y <= inletTop[x][z]) && !(y > nicheFloor[x][z] && y <= nicheTop[x][z]);
            case PILLAR -> true;
            case LAGOON_FLOOR -> y >= underside[x][z];
            default -> false;
        };
    }

    /** Returns an inlet's water or air, a niche's floor, plants or air in a wall column, or null for its rock. */
    private BlockState wallOpening(int x, int y, int z) {
        if (inletTop[x][z] != 0 && y >= surface() && y <= inletTop[x][z]) {
            return y == surface() ? fluid() : Blocks.AIR.defaultBlockState();
        }
        int floor = nicheFloor[x][z];
        if (floor == 0 || y < floor || y > nicheTop[x][z]) {
            return null;
        }
        if (y == floor) {
            return Blocks.MOSS_BLOCK.defaultBlockState();
        }
        BlockState growth = nicheGrowth(x, y, z, floor, nicheTop[x][z]);
        return growth != null ? growth : Blocks.AIR.defaultBlockState();
    }

    /** Returns a plant on a niche's floor or what hangs from its ceiling, or null. */
    private BlockState nicheGrowth(int x, int y, int z, int floor, int ceiling) {
        long roll = layout.hash(x, z, 360);
        if (y == floor + 1) {
            int plant = (int) Math.floorMod(roll, 100);
            if (plant >= NICHE_PLANT_PERCENT) {
                return null;
            }
            Block[] plants = { Blocks.MOSS_CARPET, Blocks.MOSS_CARPET, Blocks.FERN, Blocks.GRASS, Blocks.GRASS,
                    Blocks.AZALEA, Blocks.FLOWERING_AZALEA };
            return plants[plant % plants.length].defaultBlockState();
        }
        long hangRoll = layout.hash(x, z, 361);
        int longest = ceiling - floor - 2;
        if (longest > 0 && Math.floorMod(hangRoll, 100) < NICHE_STRAND_PERCENT) {
            int length = 1 + (int) Math.floorMod(hangRoll >> 8, longest);
            return y > ceiling - length ? glowBerries(x, y, z, y == ceiling - length + 1) : null;
        }
        return y == ceiling && Math.floorMod(hangRoll >> 16, 100) < NICHE_BLOSSOM_PERCENT
                ? Blocks.SPORE_BLOSSOM.defaultBlockState() : null;
    }

    /** A block of glow berry vines, fully grown so it never reaches lower, now and then bearing berries. */
    private BlockState glowBerries(int x, int y, int z, boolean end) {
        boolean berries = Math.floorMod(layout.hash(x ^ (y << 20), z, 362), 100) < BERRY_PERCENT;
        return end ? Blocks.CAVE_VINES.defaultBlockState().setValue(GrowingPlantHeadBlock.AGE,
                GrowingPlantHeadBlock.MAX_AGE).setValue(CaveVines.BERRIES, berries)
                : Blocks.CAVE_VINES_PLANT.defaultBlockState().setValue(CaveVines.BERRIES, berries);
    }

    /**
     * Returns the growth in the air of a lagoon column above the water: dripstone or glow berry vines hanging from the
     * vault, leaves on and over the holes' rims, vines on faces of rock; null for plain air.
     */
    private BlockState growthAbove(int x, int y, int z) {
        boolean hole = underside[x][z] == Short.MAX_VALUE;
        if (y > roofTop) {
            return hole ? null : rimLeaves(x, y, z);
        }
        int length = hangLength[x][z];
        if (!hole && length > 0 && y >= underside[x][z] - length) {
            int fromTop = underside[x][z] - 1 - y;
            return hang[x][z] == DRIPSTONE ? dripstone(fromTop, length)
                    : glowBerries(x, y, z, fromTop == length - 1);
        }
        if (hole && y >= roofTop - 1 && holeEdge[x][z] > -RIM_OVERHANG
                && Math.floorMod(layout.hash(x ^ (y << 20), z, 370), 100) < RIM_OVERHANG_PERCENT) {
            return leaves(x, y, z);
        }
        if (entranceDistance[x][z] < OPENING_CLEARANCE + 2) {
            return null;
        }
        int bottom = surface() + HANG_ABOVE_WATER
                + (int) Math.round(VINE_BOTTOM_WANDER * layout.noise(354, x / 3.0, z / 3.0));
        double from = hole || holeEdge[x][z] < HOLE_STRAND_REACH ? HOLE_VINE_FROM : VINE_FROM;
        if (y < bottom || layout.noise(353, x / VINE_SCALE, z / VINE_SCALE) <= from) {
            return null;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (isRockAbove(x + side.getStepX(), y, z + side.getStepZ())) {
                return Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(side), true);
            }
        }
        return null;
    }

    /** Returns a block of pointed dripstone, counted from its root under the vault, tapering to its tip. */
    private static BlockState dripstone(int fromTop, int length) {
        DripstoneThickness thickness = fromTop == length - 1 ? DripstoneThickness.TIP
                : fromTop == length - 2 ? DripstoneThickness.FRUSTUM
                : fromTop == 0 ? DripstoneThickness.BASE : DripstoneThickness.MIDDLE;
        return Blocks.POINTED_DRIPSTONE.defaultBlockState()
                .setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN)
                .setValue(PointedDripstoneBlock.THICKNESS, thickness);
    }

    /** Returns leaves crowning a hole's rim on the roof, a few heaped on others, or null. */
    private BlockState rimLeaves(int x, int y, int z) {
        if (holeEdge[x][z] >= RIM_LEAF_WIDTH || y > roofTop + 2) {
            return null;
        }
        boolean placed = Math.floorMod(layout.hash(x ^ (y << 20), z, 371), 100) < RIM_LEAF_PERCENT;
        if (y == roofTop + 1) {
            return placed ? leaves(x, y, z) : null;
        }
        return placed && holeEdge[x][z] < 1 && rimLeaves(x, y - 1, z) != null ? leaves(x, y, z) : null;
    }

    /** Persistent azalea leaves, a share of them flowering. */
    private BlockState leaves(int x, int y, int z) {
        Block leaves = Math.floorMod(layout.hash(x ^ (y << 20), z, 372), 100) < FLOWERING_PERCENT
                ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES;
        return leaves.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    /** Records each column's distance to rock rising from the floor, the wall or a pillar, for the aprons. */
    private void markAprons() {
        int width = layout.width();
        boolean[][] rock = new boolean[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                rock[x][z] = kind[x][z] != LAGOON_FLOOR || top[x][z] > bed[x][z];
            }
        }
        apronDistance = LavaArenaLayout.distanceToNearest(rock, true);
    }

    /**
     * Sets the roof's underside over every lagoon column: a vault starting a few blocks above the water at the wall and
     * at the pillars, rising steeply there and ever flatter by its share of the way to the nearest hole's edge, where it
     * thins out to the lip.
     */
    private void shapeRoof() {
        int width = layout.width();
        int highest = roofTop - ROOF_LIP;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                underside[x][z] = Short.MAX_VALUE;
                double toHole = holeDistance(x, z);
                if (kind[x][z] != LAGOON_FLOOR || toHole <= 0) {
                    continue;
                }
                double toRock = Math.max(0, rockDistance[x][z]);
                double start = surface() + VAULT_START + VAULT_START_WANDER * layout.noise(230, x / 9.0, z / 9.0);
                double share = Math.pow(toRock / (toRock + toHole), VAULT_CURVE);
                double jag = UNDERSIDE_JAG * (layout.noise(232, x / 3.0, z / 3.0) - 0.5);
                double lowest = surface() + VAULT_START;
                if (entranceDistance[x][z] < OPENING_CLEARANCE) {
                    lowest = surface() + TUNNEL_HEADROOM + 1;
                }
                underside[x][z] = (short) Math.max(lowest, Math.round(start + (highest - start) * share + jag));
            }
        }
    }

    /** Records, for wall columns near the water, the highest floor of the lagoon columns around them. */
    private void markFloorAround() {
        int width = layout.width();
        int reach = (int) Math.ceil(RELIEF) + 2;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                floorAround[x][z] = Short.MAX_VALUE;
                if (kind[x][z] != SHELL && kind[x][z] != TUNNEL || !reliefColumn(x, z)) {
                    continue;
                }
                short highest = Short.MIN_VALUE;
                for (int dx = -reach; dx <= reach; dx++) {
                    for (int dz = -reach; dz <= reach; dz++) {
                        int nx = x + dx;
                        int nz = z + dz;
                        if (nx >= 0 && nz >= 0 && nx < width && nz < width && kind[nx][nz] == LAGOON_FLOOR) {
                            highest = (short) Math.max(highest, top[nx][nz]);
                        }
                    }
                }
                if (highest != Short.MIN_VALUE) {
                    floorAround[x][z] = highest;
                }
            }
        }
    }

    private boolean isSandField(int x, int z) {
        return inClearing(x, z) || layout.noise(210, x / 40.0, z / 40.0) < SAND_FIELDS;
    }

    /** Returns whether a column lies on the crest of a sand ripple, running across the lagoon in a slow curve. */
    private boolean ripple(int x, int z) {
        double angle = Math.PI * layout.noise(211, x / 60.0, z / 60.0);
        double along = x * Math.cos(angle) + z * Math.sin(angle);
        return Math.sin(2 * Math.PI * along / RIPPLE_WAVELENGTH) > 0.55;
    }

    /**
     * Returns how far the face of the wall lies from its plain outline at a block under the water: negative
     * in a hollow reaching into the rock, positive in a bulge out into the lagoon. Two slanted layers of noise give it
     * broad, irregular shapes in all three directions.
     */
    private double relief(int x, int y, int z) {
        double first = layout.noise(240, (x + 0.6 * y) / RELIEF_SCALE, (z - 0.4 * y) / RELIEF_SCALE);
        double second = layout.noise(241, (x - 0.5 * y) / RELIEF_SCALE, (z + 0.7 * y) / RELIEF_SCALE);
        // The mean of two noises clusters around the middle; the stretch lets the full relief appear.
        return clamp(3.2 * ((first + second) / 2 - 0.5), -1, 1) * RELIEF * openingRamp(x, y, z);
    }

    /** Returns the share of the relief at a block: full away from the opening, growing below and around it. */
    private double openingRamp(int x, int y, int z) {
        double around = entranceDistance[x][z] / RELIEF_CLEARANCE;
        if (around >= 1) {
            return 1;
        }
        return Math.max(around, clamp((surface() - 1 - y) / OPENING_RELIEF_RAMP, 0, 1));
    }

    /** Returns whether a column lies near the face of the wall and away from the pillars, which stay smooth. */
    private boolean reliefColumn(int x, int z) {
        return Math.abs(rockDistance[x][z]) <= RELIEF + 1 && pillarDistance[x][z] > RELIEF + 1;
    }

    /** Returns whether the relief applies at a block: in a relief column, and near the opening only deep enough. */
    private boolean hasRelief(int x, int y, int z) {
        // Near the opening the relief starts below the landing's lining.
        return reliefColumn(x, z) && (entranceDistance[x][z] >= RELIEF_CLEARANCE || y < surface() - 1);
    }

    /**
     * Returns whether a block lies away from the tunnel's opening, where relief and coral would spoil it: far enough
     * from the tunnel, or deep enough below the surface.
     */
    private boolean awayFromOpening(int x, int y, int z) {
        return entranceDistance[x][z] >= RELIEF_CLEARANCE || y <= surface() - OPENING_RELIEF_DEPTH;
    }

    private BlockState rockAbove(int x, int y, int z) {
        return patch(ROCK_ABOVE, 224, x, y, z).defaultBlockState();
    }

    private BlockState rockAt(int x, int y, int z) {
        return y > surface() ? rockAbove(x, y, z) : mountainRock(x, y, z).defaultBlockState();
    }

    /** The hall stays open: the barrier seals the tunnel at the landing instead. */
    @Override
    protected boolean isBarrier(int x, int y, int z) {
        return false;
    }

    @Override
    public boolean protectsEntrance(int x, int y, int z) {
        return containsColumn(x, z) && (kind[x][z] == HALL_ROCK || kind[x][z] == TUNNEL);
    }

    @Override
    public BlockState blockAt(int x, int y, int z) {
        if (!containsColumn(x, z)) {
            return Blocks.AIR.defaultBlockState();
        }
        byte columnKind = kind[x][z];
        if (columnKind == OUTSIDE) {
            return Blocks.AIR.defaultBlockState();
        }
        if (columnKind == HALL_ROCK) {
            BlockState lifted = liftedBlock(x, y, z);
            // The hall's rock reaches at least up to the roof, so the shell stays closed around it.
            return lifted.isAir() && y <= roofTop && !layout.entrance().isCaveAir(x, y - depth, z)
                    && layout.entrance().portalAt(x, y - depth, z) == LavaArenaEntrance.NO_PORTAL
                    ? rockAbove(x, y, z) : lifted;
        }
        if (y == 0) {
            return Blocks.BEDROCK.defaultBlockState();
        }
        if (y == 1 && columnKind == LAGOON_FLOOR && vent[x][z]) {
            // Buried on the bedrock, so nobody sees it; its bubbles rise from the floor above it.
            return ModBlocks.AIR_VENT.get().defaultBlockState();
        }
        if (columnKind == TUNNEL) {
            // Below the landing the tunnel's rock is wall like any other, with hollows and coral.
            if (isHollow(x, y, z)) {
                BlockState growth = wallGrowth(x, y, z);
                return growth != null ? growth : fluid();
            }
            if (y <= surface() - OPENING_RELIEF_DEPTH && nearFace(x, y, z) && inCoralCluster(x, y, z)) {
                return CORAL_BLOCKS[coralKind(x, y, z)].defaultBlockState();
            }
            return tunnelBlock(x, y, z);
        }
        if (columnKind == SHELL || columnKind == PILLAR) {
            if (isHollow(x, y, z)) {
                BlockState growth = wallGrowth(x, y, z);
                return growth != null ? growth : fluid();
            }
            BlockState opening = columnKind == SHELL ? wallOpening(x, y, z) : null;
            if (opening != null) {
                return opening;
            }
            if (y > roofTop) {
                return Blocks.AIR.defaultBlockState();
            }
            return nearFace(x, y, z) && inCoralCluster(x, y, z) ? CORAL_BLOCKS[coralKind(x, y, z)].defaultBlockState()
                    : rockAt(x, y, z);
        }
        if (y <= top[x][z]) {
            return floor(x, y, z).defaultBlockState();
        }
        if (y <= surface()) {
            // Bulges end below the surface like the formations, so nobody stands on them with the head out of the water.
            if (isBulge(x, y, z)) {
                return (inCoralCluster(x, y, z) ? CORAL_BLOCKS[coralKind(x, y, z)] : mountainRock(x, y, z))
                        .defaultBlockState();
            }
            BlockState decoration = y < surface() ? decorationAt(x, y, z) : null;
            if (decoration == null) {
                decoration = wallGrowth(x, y, z);
            }
            return decoration != null ? decoration : fluid();
        }
        if (isOpeningTorch(x, y, z)) {
            return openingTorch();
        }
        if (y >= underside[x][z] && y <= roofTop) {
            // Dripstone grows from a patch of dripstone block in the vault now and then.
            return y == underside[x][z] && hang[x][z] == DRIPSTONE && Math.floorMod(layout.hash(x, z, 355), 2) == 0
                    ? Blocks.DRIPSTONE_BLOCK.defaultBlockState() : rockAbove(x, y, z);
        }
        BlockState growth = growthAbove(x, y, z);
        return growth != null ? growth : Blocks.AIR.defaultBlockState();
    }

    /**
     * Returns whether a block holds one of the torches marking the tunnel's opening: on the wall on either side of it,
     * as high above the landing as the torches inside.
     */
    private boolean isOpeningTorch(int x, int y, int z) {
        ArenaShape shape = layout.shape();
        int lateral = shape.lateral(x, z);
        return y == surface() + TUNNEL_TORCH_HEIGHT && shape.axial(x, z) == tunnelExit - 1
                && (lateral == TUNNEL_LEFT - 1 || lateral == TUNNEL_RIGHT + 1);
    }

    /** A torch on the wall around the opening, facing away from it into the lagoon. */
    private BlockState openingTorch() {
        ArenaShape shape = layout.shape();
        return Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING,
                Direction.fromNormal(-shape.outX(), 0, -shape.outZ()));
    }

    /**
     * Returns a block of the tunnel: weathered masonry around air as wide as the hall's mouth, over a straight stairway
     * descending from the hall's floor level to the water's level and a landing from there to the opening in the wall;
     * some bricks, stairs and torches are missing or broken.
     */
    private BlockState tunnelBlock(int x, int y, int z) {
        if (y > roofTop) {
            return Blocks.AIR.defaultBlockState();
        }
        ArenaShape shape = layout.shape();
        int axial = shape.axial(x, z);
        int lateral = shape.lateral(x, z);
        int floor = tunnelFloor(axial);
        boolean inside = lateral >= TUNNEL_LEFT && lateral <= TUNNEL_RIGHT;
        boolean beside = lateral == TUNNEL_LEFT - 1 || lateral == TUNNEL_RIGHT + 1;
        if (inside && y > floor && y <= floor + TUNNEL_HEADROOM) {
            if (axial == tunnelExit + 1) {
                // Down at the water, one row of the landing in front of it: nobody on land is in the fight anyway.
                return ModBlocks.ARENA_BARRIER.get().defaultBlockState().setValue(ArenaBarrierBlock.ELEMENT,
                        barrierElement());
            }
            return tunnelAir(x, y, z, floor, lateral, shape);
        }
        boolean landing = floor == surface();
        if (inside && y == floor) {
            return landing ? tunnelBrick(x, y, z) : tunnelStep(x, y, z, axial, lateral, shape);
        }
        boolean ceiling = inside && y == floor + TUNNEL_HEADROOM + 1;
        boolean wall = beside && y > floor && y <= floor + TUNNEL_HEADROOM + 1;
        if (ceiling || wall) {
            // Niches open in the walls and the ceiling, never behind a torch's place.
            boolean holdsTorch = wall && y == floor + TUNNEL_TORCH_HEIGHT;
            return holdsTorch ? tunnelBrick(x, y, z) : tunnelLining(x, y, z);
        }
        boolean lining = inside && y == floor - 1 || beside && (y == floor || y == floor - 1);
        return lining ? tunnelBrick(x, y, z) : rockAt(x, y, z);
    }

    /** Returns the masonry of the tunnel's walls and ceiling, now and then fallen out into a niche. */
    private BlockState tunnelLining(int x, int y, int z) {
        long roll = layout.hash(x ^ (y << 20), z, 293);
        return Math.floorMod(roll, 100) < NICHE_PERCENT ? Blocks.AIR.defaultBlockState() : tunnelBrick(x, y, z);
    }

    private BlockState tunnelAir(int x, int y, int z, int floor, int lateral, ArenaShape shape) {
        int row = layout.entrance().mouth() - 1 - shape.axial(x, z);
        if (Math.floorMod(row, TUNNEL_TORCH_STEP) == 1 && y == floor + TUNNEL_TORCH_HEIGHT
                && (lateral == TUNNEL_LEFT || lateral == TUNNEL_RIGHT)
                && Math.floorMod(layout.hash(row, lateral, 290), 100) >= MISSING_TORCH_PERCENT) {
            // Facing away from the side wall it hangs on, into the tunnel.
            int sign = lateral == TUNNEL_LEFT ? 1 : -1;
            Direction facing = Direction.fromNormal(-shape.outZ() * sign, 0, shape.outX() * sign);
            return Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, facing);
        }
        return Blocks.AIR.defaultBlockState();
    }

    /**
     * Returns a step of the stairway, ascending towards the hall: in the two middle lanes always a whole stair, in the
     * outer lanes now and then a slab or nothing, so the way up never needs a jump.
     */
    private BlockState tunnelStep(int x, int y, int z, int axial, int lateral, ArenaShape shape) {
        long roll = Math.floorMod(layout.hash(x ^ (y << 20), z, 291), 100);
        boolean outer = lateral == TUNNEL_LEFT || lateral == TUNNEL_RIGHT;
        if (outer && roll < MISSING_STAIR_PERCENT) {
            return Blocks.AIR.defaultBlockState();
        }
        if (outer && roll < MISSING_STAIR_PERCENT + BROKEN_STAIR_PERCENT) {
            return (roll % 2 == 0 ? Blocks.STONE_BRICK_SLAB : Blocks.MOSSY_STONE_BRICK_SLAB).defaultBlockState();
        }
        Block stairs = roll % 3 == 0 ? Blocks.MOSSY_STONE_BRICK_STAIRS : Blocks.STONE_BRICK_STAIRS;
        return stairs.defaultBlockState().setValue(StairBlock.FACING,
                Direction.fromNormal(shape.outX(), 0, shape.outZ()));
    }

    /** Returns the tunnel's weathered masonry, with the rock behind it where a brick has fallen out. */
    private BlockState tunnelBrick(int x, int y, int z) {
        long roll = layout.hash(x ^ (y << 20), z, 292);
        return Math.floorMod(roll, 100) < BARE_ROCK_PERCENT ? rockAt(x, y, z)
                : pick(TUNNEL_BRICKS, roll >> 8).defaultBlockState();
    }

    /**
     * Returns a block from a palette by a slanted noise, so that each kind of block forms patches of several blocks
     * instead of single scattered blocks.
     */
    private Block patch(Block[] palette, int salt, int x, int y, int z) {
        double value = layout.noise(salt, (x + 0.5 * y) / 4.0, (z - 0.3 * y) / 4.0);
        return palette[(int) Math.min(palette.length - 1, value * palette.length)];
    }

    /**
     * Returns a lagoon column's block at or below its top: rock above the sediment (the foot in the wall's rock), then
     * sediment, then rock.
     */
    private Block floor(int x, int y, int z) {
        if (y >= top[x][z] - 1 && inCoralCluster(x, y, z)) {
            return CORAL_BLOCKS[coralKind(x, y, z)];
        }
        int sediment = bed[x][z];
        if (y > sediment) {
            if (inFoot(x, z)) {
                return mountainRock(x, y, z);
            }
            if (middleDistance(x, z) < clearing + RING_WIDTH + 1) {
                // The ring's top is living coral in broad patches.
                return y == top[x][z] && layout.noise(304, x / 4.0, z / 4.0) > RING_CORAL_FROM
                        ? CORAL_BLOCKS[coralKind(x, y, z)] : patch(RING_ROCK, 221, x, y, z);
            }
            Block[] rock = REEF_ROCK[(int) Math.min(REEF_ROCK.length - 1,
                    layout.noise(220, x / 25.0, z / 25.0) * REEF_ROCK.length)];
            return patch(rock, 222, x, y, z);
        }
        if (y < sediment - 2) {
            return mountainRock(x, y, z);
        }
        Block surfaceBlock = sedimentTop(x, z);
        if (y < sediment) {
            return surfaceBlock == Blocks.CLAY ? Blocks.CLAY : surfaceBlock == Blocks.GRAVEL ? Blocks.GRAVEL
                    : Blocks.SAND;
        }
        return surfaceBlock;
    }

    /**
     * Returns the top block of a column's sediment, like the sea floor elsewhere: broad fields of sand and gravel with
     * patches of gravel and clay, a band of gravel close around rock with a wandering edge and sand beyond it.
     */
    private Block sedimentTop(int x, int z) {
        if (inClearing(x, z)) {
            return Blocks.SAND;
        }
        double apron = apronDistance[x][z];
        if (apron <= GRAVEL_APRON + GRAVEL_APRON_WANDER * layout.noise(213, x / 6.0, z / 6.0)) {
            return Blocks.GRAVEL;
        }
        if (apron <= SAND_APRON) {
            return Blocks.SAND;
        }
        if (layout.noise(215, x / 9.0, z / 9.0) > 0.8) {
            return Blocks.CLAY;
        }
        if (layout.noise(214, x / 12.0, z / 12.0) > 0.78) {
            return Blocks.GRAVEL;
        }
        return isSandField(x, z) ? Blocks.SAND : Blocks.GRAVEL;
    }

    @Override
    protected Block portalFrame() {
        return Blocks.MOSSY_STONE_BRICKS;
    }

    @Override
    protected Block portalFrame(int x, int y, int z) {
        return isPortalCorner(x, y, z) ? Blocks.CHISELED_STONE_BRICKS : portalFrame();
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
    protected Block mountainRock(int x, int y, int z) {
        return patch(ROCK, 223, x, y, z);
    }

    @Override
    protected Block fallRoof(int x, int y, int z) {
        return mountainRock(x, y, z);
    }

    /** The hall's rock, in the layout's coordinates: its masonry where it touches the hall's air, rock elsewhere. */
    @Override
    protected Block solid(int x, int y, int z, int ground) {
        Block hall = hallRock(HALL, x, y, z);
        if (hall != null) {
            return hall;
        }
        return y > LavaArenaLayout.FLOOR ? patch(ROCK_ABOVE, 224, x, y, z) : mountainRock(x, y, z);
    }

    @Override
    protected BlockState caveAir(int x, int y, int z) {
        return hallAir(HALL, x, y, z);
    }

    @Override
    protected BlockState decoration(int x, int y, int z, int ground) {
        return null;
    }
}
