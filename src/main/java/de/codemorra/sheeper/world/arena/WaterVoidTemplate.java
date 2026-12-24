package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.TallSeagrassBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * The water arena's void layout (D177, D178): a round arena flooded from its floor to its ceiling, with no surface and
 * no air outside the portal temple. Small floating plateaus at different heights spread over its lower half, none in
 * the clearing in the middle, their undersides jagged dark rock with veins of obsidian tapering downwards. Around the
 * arena's circle a ring of water {@link ArenaBoundary#WATER_RING} blocks wide surrounds it on every side, above and
 * below too. At its sides a wall of {@link de.codemorra.sheeper.block.WaterBarrierBlock water barriers} stands right
 * behind its last block, and the water runs on through it for {@link #BEYOND} blocks more, so its end lies deep in the
 * ring's black fog; vanilla barriers enclose the water right behind that and right above and below it. The lava void's
 * floating rock stands at the circle on the entrance axis with a ruined {@link PortalTemple} of deepslate, its lower
 * floor about halfway down, its mouth dry before the barrier; behind the rock the temple reaches out through the
 * barriers, out of sight. The rock arch with its flooded stairway runs inwards from it and ends in the open water. Air
 * vents lie buried only under the plateaus' tops, at least one in each while the density is above zero, as the water
 * holds no other air (D179). The tops are seabed: sand, gravel and clay with corals, seagrass and kelp, lit by groups
 * of sea pickles and one or two sea lanterns buried flush, with single blocks of obsidian where the rock lies bare.
 */
final class WaterVoidTemplate extends WaterArenaTemplate {
    /** Blocks of water beyond the arena's circle, on every side: the warning ring, then the drowning ring. */
    static final int RING = ArenaBoundary.WATER_RING;
    /**
     * Blocks of water beyond the ring's wall at its sides: the water's end lies this deep in the closed black fog
     * instead of right at the wall, where it showed to a player swimming up to it. Above and below it never showed.
     */
    static final int BEYOND = 8;

    /** Dark rock of the plateaus and the floating rock: mostly deepslate, then cobbled deepslate and some tuff. */
    private static final Block[] ROCK = { Blocks.DEEPSLATE, Blocks.DEEPSLATE, Blocks.DEEPSLATE, Blocks.DEEPSLATE,
            Blocks.COBBLED_DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.TUFF };

    /** Columns that carry nothing of the portal's structure. */
    private static final byte OPEN = 0;
    /** The floating rock: the portal temple, its terrace and the rock around them, placed as the layout builds it. */
    private static final byte ROCK_PART = 1;
    /** The arch and the stairway beyond the plateau's rim, placed as the layout builds them. */
    private static final byte ARCH = 2;
    /** The stairway inside the plateau's rim, whose plateau gives way to water: only a thin arch below its steps. */
    private static final byte STEP = 3;

    /** Blocks of rock below a step inside the plateau's rim, so the stairway still hangs together (test value). */
    private static final int STEP_THICKNESS = 2;

    /**
     * Plateaus: one per this much area, between these counts, with radii from the minimum up to the minimum plus the
     * circle's radius divided by the divisor, at most the maximum (test values).
     */
    private static final int AREA_PER_PLATEAU = 1400;
    private static final int MIN_PLATEAUS = 5;
    private static final int MAX_PLATEAUS = 9;
    private static final double MIN_PLATEAU_RADIUS = 4;
    private static final double MAX_PLATEAU_RADIUS = 10;
    private static final double PLATEAU_RADIUS_DIVISOR = 8;
    /** A plateau's outline wanders by up to this share of its radius (test value). */
    private static final double OUTLINE_WANDER = 0.15;
    /**
     * Plateaus keep this much open water between each other, from the clearing, from the stairway and the floating
     * rock and inside the arena's circle (test values).
     */
    private static final double PLATEAU_GAP = 5;
    private static final double WAY_GAP = 4;
    private static final double EDGE_GAP = 1;
    /** Candidates drawn per plateau, of which the one furthest from the others is kept (test value). */
    private static final int CANDIDATES = 48;
    /** The clearing's radius by the area, within bounds, as in the other water layouts (D140). */
    private static final double CLEARING_SHARE = 0.1;
    private static final double MIN_CLEARING = 9;
    private static final double MAX_CLEARING = 12;
    /**
     * A plateau's underside hangs down at its middle by the base plus this share of its radius, tapering to its outline,
     * roughened by up to the relief (test values).
     */
    private static final double UNDERSIDE_BASE = 2;
    private static final double UNDERSIDE_SHARE = 0.8;
    private static final double UNDERSIDE_RELIEF = 3;
    /**
     * A plateau's top falls from its highest point by up to the rim drop towards its outline and by up to the relief in
     * mounds and hollows of the relief's scale, never by more than the deepest drop (test values).
     */
    private static final double TOP_RIM_DROP = 2;
    private static final double TOP_RELIEF = 2.2;
    private static final double TOP_RELIEF_SCALE = 4;
    private static final int MAX_TOP_DROP = 3;
    /** Vents lie within this share of a plateau's radius from its middle, over rock at least two blocks thick. */
    private static final double VENT_REACH = 0.6;

    /** A plateau top's seabed: sand, with patches of gravel and of clay where their noise exceeds these (test values). */
    private static final double GRAVEL_FROM = 0.68;
    private static final double CLAY_FROM = 0.76;
    /**
     * Beyond this share of its radius a plateau's top shows bare rock in patches where their noise exceeds the threshold,
     * so its rim is broken up by dark rock (test values).
     */
    private static final double RIM_SHARE = 0.8;
    private static final double RIM_ROCK_FROM = 0.55;
    /** Share of a plateau's bare top blocks that are obsidian or crying obsidian, in percent (test value). */
    private static final int BARE_OBSIDIAN_PERCENT = 15;
    /**
     * Decoration, each in patches drawn by noise and then rolled in percent per column (test values): coral blocks and
     * corals or fans in coral patches, groups of sea pickles, kelp groves, and seagrass anywhere else.
     */
    private static final double CORAL_PATCH_FROM = 0.7;
    private static final int CORAL_BLOCK_PERCENT = 25;
    private static final int CORAL_PERCENT = 70;
    private static final double PICKLE_PATCH_FROM = 0.76;
    private static final int PICKLE_PERCENT = 45;
    private static final double KELP_GROVE_FROM = 0.62;
    private static final int KELP_PERCENT = 40;
    private static final int SEAGRASS_PERCENT = 30;
    private static final int TALL_SEAGRASS_PERCENT = 8;
    /** Kelp grows this many blocks tall, keeping this much water above its tip below the arena's ceiling (test values). */
    private static final int MIN_KELP = 3;
    private static final int MAX_KELP = 9;
    private static final int KELP_HEADROOM = 3;
    /**
     * Sea lanterns buried flush in a plateau's top: one, two from this radius, within this share of the radius from its
     * middle and at least this share of the radius apart (test values).
     */
    private static final double SECOND_LANTERN_RADIUS = 7;
    private static final double LANTERN_REACH = 0.7;
    private static final double LANTERN_GAP_SHARE = 0.8;

    /** The five living coral kinds: plant, fan and block of each, chosen in broad patches, as in the reef. */
    private static final Block[] CORAL_PLANTS = { Blocks.TUBE_CORAL, Blocks.BRAIN_CORAL, Blocks.BUBBLE_CORAL,
            Blocks.FIRE_CORAL, Blocks.HORN_CORAL };
    private static final Block[] CORAL_FANS = { Blocks.TUBE_CORAL_FAN, Blocks.BRAIN_CORAL_FAN,
            Blocks.BUBBLE_CORAL_FAN, Blocks.FIRE_CORAL_FAN, Blocks.HORN_CORAL_FAN };
    private static final Block[] CORAL_BLOCKS = { Blocks.TUBE_CORAL_BLOCK, Blocks.BRAIN_CORAL_BLOCK,
            Blocks.BUBBLE_CORAL_BLOCK, Blocks.FIRE_CORAL_BLOCK, Blocks.HORN_CORAL_BLOCK };

    /** A plateau top's block: bare rock, a seabed material, a coral block or a sea lantern. */
    private static final byte BARE = 0;
    private static final byte SAND = 1;
    private static final byte GRAVEL = 2;
    private static final byte CLAY = 3;
    private static final byte CORAL_BLOCK = 4;
    private static final byte LANTERN = 5;
    /** The decoration standing on a plateau column's top. */
    private static final byte NO_DECOR = 0;
    private static final byte SEAGRASS = 1;
    private static final byte TALL_SEAGRASS = 2;
    private static final byte KELP = 3;
    private static final byte CORAL = 4;
    private static final byte CORAL_FAN = 5;
    private static final byte PICKLES = 6;

    private record Plateau(double x, double z, double radius, int top, double[] wander) {
        /** Returns the plateau's radius in the direction of a column, its outline wandering around the radius. */
        double radiusTowards(double dx, double dz) {
            double angle = StrictMath.atan2(dz, dx);
            double share = 1;
            for (int k = 0; k < wander.length / 2; k++) {
                share += wander[2 * k] * StrictMath.cos((k + 1) * angle)
                        + wander[2 * k + 1] * StrictMath.sin((k + 1) * angle);
            }
            return radius * share;
        }
    }

    private final int width;
    private final int center;
    private final double clearing;
    /** The arena's circle around the center column, at the floating rock's front. */
    private final double radius;
    /** The lowest and the highest y of the arena's water inside its rings. */
    private final int bottom;
    private final int top;
    private final byte[][] part;
    /** Plateau columns: the y of their top and of their lowest block; -1 elsewhere. */
    private final short[][] plateauTop;
    private final short[][] plateauBottom;
    /** The plateau of a column, by its index, or -1; and whether an air vent lies buried under its top. */
    private final byte[][] plateauIndex;
    private final PortalTempleBlocks temple = new PortalTempleBlocks(layout, PortalTempleStyle.VOID);
    private final boolean[][] vent;
    /** A plateau column's top block and decoration, and for kelp the y of its tip. */
    private final byte[][] seabed;
    private final byte[][] decor;
    private final short[][] kelpTip;
    /**
     * Columns of the ring's wall, outside its water but beside it, and of the vanilla barriers, outside the water beyond
     * the wall but beside it.
     */
    private final boolean[][] wall;
    private final boolean[][] rim;
    private final List<Plateau> plateaus = new ArrayList<>();
    private final int interiorArea;

    /**
     * @param area the interior's target area
     * @param depth blocks of water between the arena's floor and its ceiling inside the rings
     * @param ventPercent the air vent density in percent of the highest sensible density
     * @param seed the arena seed
     */
    WaterVoidTemplate(int area, int depth, int ventPercent, long seed) {
        // The portal temple's lower floor lies halfway down the water, as in the hall and the grotto.
        super(WaterArenaVariant.VOID, new LavaArenaLayout(ArenaSkeleton.VOID, layoutArea(area, seed),
                new LavaTerrain(LavaArenaLimits.MIN_CRATER_LAKE_PERCENT, 0, false, false, false, 0),
                WaterArenaVariant.VOID.generationSeed(seed), WaterArenaVariant.VOID.features()), depth,
                LavaArenaEntrance.CAVE_FLOOR + depth / 2);
        long generationSeed = WaterArenaVariant.VOID.generationSeed(seed);
        ArenaShape shape = layout.shape();
        width = layout.width();
        center = shape.center();
        radius = shape.bulgeFront();
        top = surface();
        bottom = top - depth + 1;
        if (center < Math.ceil(radius) + RING + BEYOND + 2) {
            throw new IllegalStateException("Water void exceeds its footprint");
        }

        part = new byte[width][width];
        boolean[][] way = new boolean[width][width];
        boolean[][] water = new boolean[width][width];
        boolean[][] beyond = new boolean[width][width];
        int inside = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                part[x][z] = partOf(x, z);
                way[x][z] = part[x][z] != OPEN;
                water[x][z] = distanceSquared(x, z) <= square(radius + RING);
                beyond[x][z] = distanceSquared(x, z) <= square(radius + RING + BEYOND);
                if (isInside(x, z)) {
                    inside++;
                }
            }
        }
        interiorArea = inside;
        wall = around(water);
        rim = around(beyond);

        plateauIndex = new byte[width][width];
        vent = new boolean[width][width];
        for (byte[] row : plateauIndex) {
            Arrays.fill(row, (byte) -1);
        }
        plateauTop = new short[width][width];
        plateauBottom = new short[width][width];
        for (short[] row : plateauTop) {
            Arrays.fill(row, (short) -1);
        }
        for (short[] row : plateauBottom) {
            Arrays.fill(row, (short) -1);
        }
        clearing = Math.max(MIN_CLEARING, Math.min(MAX_CLEARING, CLEARING_SHARE * Math.sqrt(area)));
        planPlateaus(new SplittableRandom(generationSeed ^ 0x2545f4914f6cdd1dL), area, clearing,
                LavaArenaLayout.distanceToNearest(way, true));
        shapePlateaus();
        placeVents(ventPercent);
        seabed = new byte[width][width];
        decor = new byte[width][width];
        kelpTip = new short[width][width];
        decoratePlateaus(new SplittableRandom(generationSeed ^ 0x7f4a7c15d1b54a32L));
    }

    /**
     * Returns the area of the lava void layout whose floating rock's front lies on the circle of the target area: the
     * rim on the entrance axis grows with the root of the layout's area, so one trial shape of the same seed gives the
     * scale; the rock's front lies a fixed distance beyond the rim.
     */
    private static int layoutArea(int area, long seed) {
        ArenaShape trial = new ArenaShape(ArenaSkeleton.VOID, area, WaterArenaVariant.VOID.generationSeed(seed));
        double beyondRim = trial.bulgeFront() - trial.entranceRim();
        double scale = trial.entranceRim() / Math.sqrt(area / Math.PI);
        double rim = Math.max(ArenaShape.MIN_ENTRANCE_RIM, Math.sqrt(area / Math.PI) - beyondRim);
        double fitted = rim / scale;
        return Math.max(1, (int) Math.round(Math.PI * fitted * fitted));
    }

    /** Returns which part of the portal's structure a column carries. */
    /** Returns the columns outside the given ones but beside one of them, diagonally too. */
    private boolean[][] around(boolean[][] inside) {
        boolean[][] around = new boolean[width][width];
        for (int x = 1; x < width - 1; x++) {
            for (int z = 1; z < width - 1; z++) {
                for (int dx = -1; dx <= 1 && !inside[x][z] && !around[x][z]; dx++) {
                    for (int dz = -1; dz <= 1 && !around[x][z]; dz++) {
                        around[x][z] = inside[x + dx][z + dz];
                    }
                }
            }
        }
        return around;
    }

    private byte partOf(int x, int z) {
        byte kind = layout.entranceAt(x, z);
        boolean beyondRim = layout.mountainDepth(x, z) > 0;
        if (kind == LavaArenaEntrance.CAVE || kind == LavaArenaEntrance.CAVE_ROCK
                || kind == LavaArenaEntrance.TERRACE) {
            return ROCK_PART;
        }
        if (kind != LavaArenaEntrance.OPEN && kind != LavaArenaEntrance.APRON) {
            return beyondRim ? ARCH : STEP;
        }
        if (beyondRim && layout.shape().isInBulge(x, z) && !layout.isVoidColumn(x, z)
                && (layout.debris() == null || !layout.debris().isColumn(x, z))) {
            return ROCK_PART;
        }
        return OPEN;
    }

    /**
     * Spreads the plateaus over the arena: each the best of its candidates, furthest from the plateaus before it, the
     * clearing, the stairway and the circle; a plateau that finds no room shrinks, and is left out at its smallest.
     * Their tops' highest points lie on heights spread evenly over the lower half of the water, in a shuffled order.
     */
    private void planPlateaus(SplittableRandom random, int area, double clearing, float[][] toWay) {
        int count = Math.max(MIN_PLATEAUS, Math.min(MAX_PLATEAUS, Math.round(area / (float) AREA_PER_PLATEAU)));
        double largest = Math.min(MAX_PLATEAU_RADIUS, MIN_PLATEAU_RADIUS + radius / PLATEAU_RADIUS_DIVISOR);
        int highest = halfTop();
        int[] tops = new int[count];
        for (int i = 0; i < count; i++) {
            double share = (i + random.nextDouble()) / count;
            // The lowest plateau's top may still fall by its deepest drop without leaving the arena.
            tops[i] = bottom + 1 + MAX_TOP_DROP + (int) Math.floor(share * (highest - bottom - MAX_TOP_DROP));
        }
        for (int i = count - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int swap = tops[i];
            tops[i] = tops[j];
            tops[j] = swap;
        }
        for (int i = 0; i < count; i++) {
            double size = MIN_PLATEAU_RADIUS + random.nextDouble() * (largest - MIN_PLATEAU_RADIUS);
            double[] wander = new double[6];
            for (int k = 0; k < wander.length; k++) {
                wander[k] = (random.nextDouble() * 2 - 1) * OUTLINE_WANDER / (k / 2 + 1) / 1.5;
            }
            Plateau best = null;
            while (best == null && size >= MIN_PLATEAU_RADIUS) {
                double bestScore = Double.NEGATIVE_INFINITY;
                double reach = size * (1 + OUTLINE_WANDER);
                double inner = clearing + reach + PLATEAU_GAP;
                double outer = radius - EDGE_GAP - reach;
                for (int c = 0; c < CANDIDATES && outer > inner; c++) {
                    double angle = random.nextDouble() * 2 * Math.PI;
                    // Uniform over the annulus's area.
                    double distance = Math.sqrt(inner * inner + random.nextDouble() * (outer * outer - inner * inner));
                    double px = center + distance * StrictMath.cos(angle);
                    double pz = center + distance * StrictMath.sin(angle);
                    double score = score(px, pz, reach, toWay);
                    if (score >= 0 && score > bestScore) {
                        bestScore = score;
                        best = new Plateau(px, pz, size, tops[i], wander);
                    }
                }
                size -= 1;
            }
            if (best != null) {
                plateaus.add(best);
            }
        }
    }

    /**
     * Returns how much room a candidate leaves to the other plateaus beyond the gap between them, or a negative value if
     * it comes too close to one of them or to the stairway and the floating rock.
     */
    private double score(double px, double pz, double reach, float[][] toWay) {
        int cx = (int) Math.round(px);
        int cz = (int) Math.round(pz);
        if (cx < 0 || cz < 0 || cx >= width || cz >= width || toWay[cx][cz] < reach + WAY_GAP) {
            return -1;
        }
        double room = Double.MAX_VALUE;
        for (Plateau other : plateaus) {
            double between = StrictMath.hypot(px - other.x(), pz - other.z())
                    - reach - other.radius() * (1 + OUTLINE_WANDER) - PLATEAU_GAP;
            room = Math.min(room, between);
        }
        return room;
    }

    /**
     * Lays out each plateau's columns: a top in mounds and hollows that falls off towards its outline, over an underside
     * that tapers from its middle to a rim two blocks thick, below the arena's floor into the ring's warning part where a low
     * plateau needs the room.
     */
    private void shapePlateaus() {
        for (int index = 0; index < plateaus.size(); index++) {
            Plateau plateau = plateaus.get(index);
            double reach = plateau.radius() * (1 + OUTLINE_WANDER);
            for (int x = (int) Math.floor(plateau.x() - reach); x <= Math.ceil(plateau.x() + reach); x++) {
                for (int z = (int) Math.floor(plateau.z() - reach); z <= Math.ceil(plateau.z() + reach); z++) {
                    double dx = x - plateau.x();
                    double dz = z - plateau.z();
                    double outline = plateau.radiusTowards(dx, dz);
                    double q = StrictMath.hypot(dx, dz) / outline;
                    if (q > 1 || !isInside(x, z)) {
                        continue;
                    }
                    double hang = UNDERSIDE_BASE + UNDERSIDE_SHARE * plateau.radius();
                    double relief = (layout.noise(300 + index, x / 3.0, z / 3.0) - 0.5) * UNDERSIDE_RELIEF;
                    int lowest = (int) Math.round(plateau.top() - 1 - hang * StrictMath.pow(1 - q, 1.3) + relief);
                    double fall = TOP_RIM_DROP * q * q
                            + TOP_RELIEF * layout.noise(310 + index, x / TOP_RELIEF_SCALE, z / TOP_RELIEF_SCALE);
                    int surface = plateau.top() - (int) Math.min(MAX_TOP_DROP, Math.round(fall));
                    plateauIndex[x][z] = (byte) index;
                    plateauTop[x][z] = (short) surface;
                    // A low plateau's underside may hang into the ring's warning part, never into its drowning part.
                    // At least two blocks thick, so the seabed on its top has rock to rest on up to its outline.
                    plateauBottom[x][z] = (short) Math.max(bottom - ArenaBoundary.WARNING_RING,
                            Math.min(surface - 1, lowest));
                }
            }
        }
    }

    /**
     * Buries the air vents under the plateaus' tops: as many as the density asks of the arena's area, but at least one
     * per plateau while it is above zero. Each plateau gets its first vent near its middle; the others go to the
     * plateau with the most room per vent, each as far from that plateau's vents as its rock allows.
     */
    private void placeVents(int percent) {
        if (percent <= 0 || plateaus.isEmpty()) {
            return;
        }
        int count = plateaus.size();
        int wanted = Math.max(count,
                Math.round(interiorArea * percent / 100f / WaterArenaAir.AREA_PER_VENT_AT_FULL_DENSITY));
        List<List<int[]>> spots = new ArrayList<>();
        List<List<int[]>> placed = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            spots.add(new ArrayList<>());
            placed.add(new ArrayList<>());
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                int index = plateauIndex[x][z];
                if (index < 0 || plateauBottom[x][z] > plateauTop[x][z] - 2) {
                    continue;
                }
                Plateau plateau = plateaus.get(index);
                double dx = x - plateau.x();
                double dz = z - plateau.z();
                if (StrictMath.hypot(dx, dz) <= VENT_REACH * plateau.radiusTowards(dx, dz)) {
                    spots.get(index).add(new int[] { x, z });
                }
            }
        }
        for (int i = 0; i < wanted; i++) {
            int index = i < count ? i : roomiest(spots, placed);
            if (index < 0 || spots.get(index).isEmpty()) {
                continue;
            }
            Plateau plateau = plateaus.get(index);
            int[] best = null;
            double bestRoom = Double.NEGATIVE_INFINITY;
            for (int[] spot : spots.get(index)) {
                double room = Double.MAX_VALUE;
                for (int[] other : placed.get(index)) {
                    room = Math.min(room, StrictMath.hypot(spot[0] - other[0], spot[1] - other[1]));
                }
                // The first vent lies nearest the middle.
                double score = placed.get(index).isEmpty()
                        ? -StrictMath.hypot(spot[0] - plateau.x(), spot[1] - plateau.z()) : room;
                if (score > bestRoom) {
                    bestRoom = score;
                    best = spot;
                }
            }
            spots.get(index).remove(best);
            placed.get(index).add(best);
            vent[best[0]][best[1]] = true;
        }
    }

    /**
     * Covers the plateaus' tops as a seabed and decorates them: sand with gravel and clay, coral patches, groups of sea
     * pickles, kelp groves and seagrass, then one or two sea lanterns per plateau. Patches of the rim stay bare rock;
     * nothing grows on a vent, and no kelp or lantern beside one.
     */
    private void decoratePlateaus(SplittableRandom random) {
        List<List<int[]>> lanternSpots = new ArrayList<>();
        for (int i = 0; i < plateaus.size(); i++) {
            lanternSpots.add(new ArrayList<>());
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                int index = plateauIndex[x][z];
                if (index < 0) {
                    continue;
                }
                Plateau plateau = plateaus.get(index);
                double dx = x - plateau.x();
                double dz = z - plateau.z();
                double q = StrictMath.hypot(dx, dz) / plateau.radiusTowards(dx, dz);
                if (q > RIM_SHARE && layout.noise(329, x / 3.0, z / 3.0) > RIM_ROCK_FROM) {
                    continue;
                }
                seabed[x][z] = layout.noise(320, x / 5.0, z / 5.0) > GRAVEL_FROM ? GRAVEL
                        : layout.noise(321, x / 4.0, z / 4.0) > CLAY_FROM ? CLAY : SAND;
                if (vent[x][z]) {
                    continue;
                }
                boolean besideVent = besideVent(x, z);
                if (q <= LANTERN_REACH && !besideVent) {
                    lanternSpots.get(index).add(new int[] { x, z });
                }
                int roll = (int) Math.floorMod(layout.hash(x, z, 322), 100L);
                if (layout.noise(323, x / 3.0, z / 3.0) > CORAL_PATCH_FROM) {
                    if (roll < CORAL_BLOCK_PERCENT) {
                        seabed[x][z] = CORAL_BLOCK;
                    } else if (roll < CORAL_PERCENT) {
                        decor[x][z] = roll % 2 == 0 ? CORAL : CORAL_FAN;
                    }
                } else if (layout.noise(325, x / 2.5, z / 2.5) > PICKLE_PATCH_FROM) {
                    decor[x][z] = roll < PICKLE_PERCENT ? PICKLES : NO_DECOR;
                } else if (layout.noise(326, x / 4.0, z / 4.0) > KELP_GROVE_FROM && roll < KELP_PERCENT
                        && !besideVent && top - plateauTop[x][z] - KELP_HEADROOM >= MIN_KELP) {
                    int tallest = Math.min(MAX_KELP, top - plateauTop[x][z] - KELP_HEADROOM);
                    decor[x][z] = KELP;
                    kelpTip[x][z] = (short) (plateauTop[x][z] + MIN_KELP
                            + Math.floorMod(layout.hash(x, z, 327), tallest - MIN_KELP + 1));
                } else if (roll < SEAGRASS_PERCENT) {
                    decor[x][z] = roll < TALL_SEAGRASS_PERCENT ? TALL_SEAGRASS : SEAGRASS;
                }
            }
        }
        for (int index = 0; index < plateaus.size(); index++) {
            Plateau plateau = plateaus.get(index);
            List<int[]> spots = lanternSpots.get(index);
            List<int[]> placed = new ArrayList<>();
            int count = plateau.radius() >= SECOND_LANTERN_RADIUS ? 2 : 1;
            while (placed.size() < count && !spots.isEmpty()) {
                int[] spot = spots.remove(random.nextInt(spots.size()));
                if (placed.stream().allMatch(other -> StrictMath.hypot(spot[0] - other[0], spot[1] - other[1])
                        >= LANTERN_GAP_SHARE * plateau.radius())) {
                    placed.add(spot);
                    seabed[spot[0]][spot[1]] = LANTERN;
                    decor[spot[0]][spot[1]] = NO_DECOR;
                }
            }
        }
    }

    /** Returns whether a vent lies in one of a column's eight neighbours. */
    private boolean besideVent(int x, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int nx = x + dx;
                int nz = z + dz;
                if ((dx != 0 || dz != 0) && nx >= 0 && nz >= 0 && nx < width && nz < width && vent[nx][nz]) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Returns a plateau's block: its top's seabed, sand of the same patch below it where the rock is thick enough to
     * hold it, and dark rock with veins of obsidian beneath.
     */
    private BlockState plateauBlock(int x, int y, int z) {
        int surface = plateauTop[x][z];
        byte kind = seabed[x][z];
        if (y == surface) {
            return switch (kind) {
                case SAND -> Blocks.SAND.defaultBlockState();
                case GRAVEL -> Blocks.GRAVEL.defaultBlockState();
                case CLAY -> Blocks.CLAY.defaultBlockState();
                case CORAL_BLOCK -> CORAL_BLOCKS[coralKind(x, z)].defaultBlockState();
                case LANTERN -> Blocks.SEA_LANTERN.defaultBlockState();
                default -> bareTop(x, y, z).defaultBlockState();
            };
        }
        if (y == surface - 1 && kind != BARE && plateauBottom[x][z] < y) {
            return (kind == GRAVEL ? Blocks.GRAVEL : kind == CLAY ? Blocks.CLAY : Blocks.SAND).defaultBlockState();
        }
        return floatingRock(x, y, z).defaultBlockState();
    }

    /** Returns a block of a plateau's bare top: dark rock with single blocks of obsidian and crying obsidian. */
    private Block bareTop(int x, int y, int z) {
        if (Math.floorMod(layout.hash(x, z, 330), 100) >= BARE_OBSIDIAN_PERCENT) {
            return mountainRock(x, y, z);
        }
        return Math.floorMod(layout.hash(x, z, 331), 100) < CRYING_OBSIDIAN_PERCENT ? Blocks.CRYING_OBSIDIAN
                : Blocks.OBSIDIAN;
    }

    /** Returns the decoration above a plateau column's top, or null where there is none at that height. */
    private BlockState decorationAt(int x, int y, int z) {
        int above = y - plateauTop[x][z];
        return switch (decor[x][z]) {
            case SEAGRASS -> above == 1 ? Blocks.SEAGRASS.defaultBlockState() : null;
            case TALL_SEAGRASS -> above > 2 ? null : Blocks.TALL_SEAGRASS.defaultBlockState()
                    .setValue(TallSeagrassBlock.HALF, above == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
            // Fully grown, so it never grows towards the ceiling.
            case KELP -> y < kelpTip[x][z] ? Blocks.KELP_PLANT.defaultBlockState()
                    : y == kelpTip[x][z] ? Blocks.KELP.defaultBlockState().setValue(KelpBlock.AGE, KelpBlock.MAX_AGE)
                    : null;
            case CORAL -> above == 1 ? CORAL_PLANTS[coralKind(x, z)].defaultBlockState() : null;
            case CORAL_FAN -> above == 1 ? CORAL_FANS[coralKind(x, z)].defaultBlockState() : null;
            case PICKLES -> above == 1 ? Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES,
                    1 + (int) Math.floorMod(layout.hash(x, z, 328), (long) SeaPickleBlock.MAX_PICKLES)) : null;
            default -> null;
        };
    }

    /** Returns the coral kind of a column, the same over broad patches. */
    private int coralKind(int x, int z) {
        return (int) Math.min(CORAL_BLOCKS.length - 1, layout.noise(324, x / 6.0, z / 6.0) * CORAL_BLOCKS.length);
    }

    /** Returns the plateau with the most free spots per vent, or -1 if none has a spot left. */
    private static int roomiest(List<List<int[]>> spots, List<List<int[]>> placed) {
        int best = -1;
        double bestRoom = 0;
        for (int i = 0; i < spots.size(); i++) {
            double room = spots.get(i).size() / (double) (placed.get(i).size() + 1);
            if (room > bestRoom) {
                bestRoom = room;
                best = i;
            }
        }
        return best;
    }

    /** Returns whether an air vent lies buried under a column's plateau top. */
    boolean hasVent(int x, int z) {
        return vent[x][z];
    }

    /** Returns the plateau of a column, by its index, or -1 without a plateau. */
    int plateauAt(int x, int z) {
        return plateauIndex[x][z];
    }

    /** Returns the highest y a plateau's top may reach: the top of the water's lower half. */
    private int halfTop() {
        return bottom + depth / 2 - 1;
    }

    private double distanceSquared(int x, int z) {
        double dx = x - center;
        double dz = z - center;
        return dx * dx + dz * dz;
    }

    private static double square(double value) {
        return value * value;
    }

    /** Returns whether a column lies inside the arena's circle. */
    boolean isInside(int x, int z) {
        return distanceSquared(x, z) <= radius * radius;
    }

    /** Returns the arena's circle's radius around the center column. */
    double radius() {
        return radius;
    }

    /** Returns the y of the lowest water inside the rings. */
    int bottom() {
        return bottom;
    }

    /** Returns the plateaus' count. */
    int plateauCount() {
        return plateaus.size();
    }

    /** Returns the y of a column's plateau top, or -1 without a plateau. */
    int plateauTopAt(int x, int z) {
        return plateauTop[x][z];
    }

    /** Returns the y of a column's lowest plateau block, or -1 without a plateau. */
    int plateauBottomAt(int x, int z) {
        return plateauBottom[x][z];
    }

    /** The open water in the middle, where no plateau lies. */
    @Override
    double homeRadius() {
        return clearing;
    }

    @Override
    public int area() {
        return interiorArea;
    }

    /** Every column of the footprint, as the water's rings and the barrier around them reach into its corners. */
    @Override
    public boolean containsColumn(int x, int z) {
        return x >= 0 && z >= 0 && x < width && z < width;
    }

    @Override
    public boolean isInsideShell(int x, int z) {
        return x > 0 && z > 0 && x < width - 1 && z < width - 1;
    }

    /** Mobs stop at the arena's circle and never swim into its rings (D178). */
    @Override
    public boolean holdsMobs(int x, int z) {
        return containsColumn(x, z) && isInside(x, z);
    }

    /**
     * The barriers' inside, from above the barrier floor up to below its ceiling, with the arena's circle as the edge of
     * its ring of water; the barriers bound the sides.
     */
    @Override
    public ArenaBoundary boundary(BlockPos origin) {
        double[] circle = new double[ArenaEdge.COEFFICIENTS];
        circle[0] = radius;
        ArenaEdge edge = new ArenaEdge(origin.getX() + center + 0.5, origin.getZ() + center + 0.5, circle);
        return new ArenaBoundary(origin.getX(), origin.getZ(), origin.getX() + width - 1, origin.getZ() + width - 1,
                origin.getY() + bottom - RING, origin.getY() + top + RING + 1, edge, false, false, true);
    }

    @Override
    public BlockState blockAt(int x, int y, int z) {
        if (!containsColumn(x, z)) {
            return Blocks.AIR.defaultBlockState();
        }
        BlockState structure = part[x][z] == OPEN ? null : structureBlock(x, y, z);
        if (structure != null) {
            return structure;
        }
        boolean inWater = y >= bottom - RING && y <= top + RING;
        if (inWater && distanceSquared(x, z) <= square(radius + RING)) {
            if (plateauTop[x][z] >= 0 && y >= plateauBottom[x][z] && y <= plateauTop[x][z]) {
                if (vent[x][z] && y == plateauTop[x][z] - 1) {
                    // Buried under the top, so its bubbles rise from the plateau above it.
                    return ModBlocks.AIR_VENT.get().defaultBlockState();
                }
                return plateauBlock(x, y, z);
            }
            if (plateauTop[x][z] >= 0 && y > plateauTop[x][z]) {
                BlockState decoration = decorationAt(x, y, z);
                if (decoration != null) {
                    return decoration;
                }
            }
            return fluid();
        }
        if (inWater && wall[x][z]) {
            return ModBlocks.WATER_BARRIER.get().defaultBlockState();
        }
        if (inWater && distanceSquared(x, z) <= square(radius + RING + BEYOND)) {
            return fluid();
        }
        boolean hull = y == bottom - RING - 1 || y == top + RING + 1;
        if (rim[x][z] && y >= bottom - RING - 1 && y <= top + RING + 1
                || hull && distanceSquared(x, z) <= square(radius + RING + BEYOND)) {
            return Blocks.BARRIER.defaultBlockState();
        }
        return Blocks.AIR.defaultBlockState();
    }

    /**
     * Returns the block of the portal's structure at a block, or null where its column holds water or nothing: the
     * floating rock and the arch as the layout builds them, lifted by the depth; steps inside the plateau's rim keep only
     * a thin arch below them. Torches outside the temple give way to water, and blocks that can hold water hold it.
     */
    private BlockState structureBlock(int x, int y, int z) {
        int layoutY = y - depth;
        if (layoutY <= 0) {
            return null;
        }
        if (part[x][z] == STEP && layoutY < layout.groundAt(x, z) - STEP_THICKNESS) {
            return null;
        }
        BlockState block = super.blockAt(x, layoutY, z);
        if (layout.entrance().isCaveAir(x, layoutY, z)) {
            // The temple stays dry, with its stairs, slabs and candles.
            return block;
        }
        if (block.isAir() || block.is(Blocks.SOUL_TORCH) || block.is(Blocks.SOUL_WALL_TORCH)
                || block.is(Blocks.TORCH) || block.is(Blocks.WALL_TORCH)) {
            return null;
        }
        return block.hasProperty(BlockStateProperties.WATERLOGGED)
                ? block.setValue(BlockStateProperties.WATERLOGGED, true) : block;
    }

    @Override
    protected Block portalFrame() {
        return Blocks.OBSIDIAN;
    }

    /** Obsidian, with crying obsidian in the corners, as in the other void layouts. */
    @Override
    protected Block portalFrame(int x, int y, int z) {
        return isPortalCorner(x, y, z) ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN;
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
    protected Block mountainRock(int x, int y, int z) {
        return pick(ROCK, layout.hash(x ^ (y << 20), z, 20));
    }

    @Override
    protected Block fallRoof(int x, int y, int z) {
        return mountainRock(x, y, z);
    }

    @Override
    protected Block solid(int x, int y, int z, int ground) {
        byte kind = layout.entranceAt(x, z);
        if (kind == LavaArenaEntrance.CAVE || kind == LavaArenaEntrance.CAVE_ROCK) {
            // The temple's masonry where it touches its air, else the floating rock's, without veins in the holes.
            Block masonry = temple.rock(x, y, z);
            return masonry != null ? masonry
                    : touchesCaveAir(x, y, z) ? mountainRock(x, y, z) : floatingRock(x, y, z);
        }
        if (kind != LavaArenaEntrance.OPEN && kind != LavaArenaEntrance.APRON) {
            // Terrace, landings, worn steps, the railing's base and the arch below them.
            return y == ground ? Blocks.POLISHED_DEEPSLATE : mountainRock(x, y, z);
        }
        return floatingRock(x, y, z);
    }

    /** The floating rock's and the plateaus' rock, with veins of obsidian, some of it crying, as in other voids. */
    private Block floatingRock(int x, int y, int z) {
        Block vein = obsidianVein(x, y, z);
        return vein != null ? vein : mountainRock(x, y, z);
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
