package de.codemorra.sheeper.world.arena;

import java.util.HashMap;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.function.IntBinaryOperator;

/**
 * The entrance of a lava arena in the data stage: a portal cave in the bulge of the rim mountains, a terrace in front
 * of its narrow mouth and a stairway with a railing down to the basin floor. Positions are planned along the
 * shape's entrance axis and stored per column in coordinates relative to the arena's minimum corner.
 * <p>
 * The portal spans the lateral positions -1 to 2, so everything that leads straight out of the cave is centered
 * between the lateral positions 0 and 1.
 */
final class LavaArenaEntrance {
    /** Column kinds. */
    static final byte OPEN = 0;
    /** A stairway column: a stair block or, on landings and worn steps, a full block. */
    static final byte PATH = 1;
    /** A column with cave air above the cave floor and rock above the air. */
    static final byte CAVE = 2;
    /** Rock around the cave. */
    static final byte CAVE_ROCK = 3;
    static final byte TERRACE = 4;
    /** A railing post or wall on its base block. */
    static final byte RAIL = 5;
    /** A worn railing: only its base block. */
    static final byte RAIL_GAP = 6;
    /** A worn stairway column whose stair block is missing. */
    static final byte STAIR_GAP = 7;
    /** Level natural floor in front of the stairway's foot. */
    static final byte APRON = 8;

    /** Parts of the hanging lanterns in front of the portal. */
    static final int NO_FIXTURE = 0;
    static final int CHAIN = 1;
    static final int LANTERN = 2;
    /** The lanterns hang this high above the cave floor, so visitors walk beneath them. */
    private static final int LANTERN_HEIGHT = 4;

    /** Parts of the return portal. */
    static final int NO_PORTAL = 0;
    static final int PORTAL_FRAME = 1;
    static final int PORTAL_OPENING = 2;

    /** The top face of the cave floor and the terrace, raised above the basin floor. */
    static final int CAVE_FLOOR = LavaArenaLayout.FLOOR + 8;
    static final int CHAMBER_HEIGHT = 6;
    static final int TUNNEL_HEIGHT = 4;
    /** Distance of the mouth below the rim along the entrance axis, in the steep wall above the foot slope. */
    private static final int MOUTH_DEPTH = 12;
    private static final int CHAMBER_LENGTH = 12;
    private static final int ROCK = 2;
    private static final int MAX_TUNNEL_LENGTH = 6;
    /** Farthest reach of the cave's rock beyond the rim along the entrance axis, rounding of the mouth included. */
    static final int ROCK_REACH = MOUTH_DEPTH + 1 + MAX_TUNNEL_LENGTH + CHAMBER_LENGTH - 1 + ROCK;
    /** Farthest reach of the cave's rock to either side of the entrance axis. */
    static final int ROCK_HALF_WIDTH = 7 + ROCK;
    /** The rock above the cave reaches at least this height. */
    static final int ROOF_TOP = CAVE_FLOOR + CHAMBER_HEIGHT + 3;
    private static final int TERRACE_DEPTH = 3;
    /** The terrace spans the lateral positions from {@code -TERRACE_REACH} to {@code TERRACE_REACH + 1}. */
    private static final int TERRACE_REACH = 3;
    /** The stairway's lowest landing, at the level of the basin floor. */
    static final int STAIR_BOTTOM = LavaArenaLayout.FLOOR + 1;
    private static final int FINAL_LANDING = 2;
    /** Upper bound of the rows by which the final landing grows to reach the walkable floor. */
    private static final int MAX_EXTRA_LANDING = 24;
    /** Fewest rows of the level apron in front of the stairway's foot; each lane may reach a few rows further. */
    static final int APRON_ROWS = 5;
    private static final int APRON_EXTRA_ROWS = 3;
    /** Columns by which the apron reaches beyond the stairway's lanes on each side, varying per row. */
    static final int APRON_MIN_SPREAD = 1;
    private static final int APRON_MAX_SPREAD = 3;
    /** The air of a built cave's hall spans these lateral positions, twice the portal's width. */
    static final int BUILT_HALL_LEFT = -3;
    static final int BUILT_HALL_RIGHT = 4;
    /** Distance of the arrival from the portal at the back of the chamber. */
    private static final int ARRIVAL_SETBACK = 3;

    /** Frame steps as axial, lateral pairs: towards the center, away from it, and both sideways directions. */
    private static final int[][] STEPS = { { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 } };

    /**
     * Distance of a floor-level cave's mouth below the rim: negative, so the mouth lies a little out in the valley, in
     * the rock that the layout raises around the cave, rather than at the end of a cut into the mountain.
     */
    private static final int LOW_MOUTH_DEPTH = -3;
    /** Distance of a floor-level cave's mouth beyond the rim on an island, at the island's end (test value). */
    private static final int ISLAND_MOUTH_DEPTH = 4;
    /**
     * Distance of a floor-level cave's mouth beyond the rim behind a ring of plateaus, in the wall behind them, at the
     * end of the cut through the ring (test value).
     */
    private static final int RING_MOUTH_DEPTH = 8;
    /** The torches beside a floor-level cave's mouth hang this high above the path. */
    private static final int TORCH_HEIGHT = 2;

    private final ArenaShape shape;
    private final long seed;
    private final boolean raised;
    /** Whether the cave is a built hall with straight walls and flat ceilings rather than natural rock. */
    private final boolean built;
    /** Whether the cave is a {@link PortalTemple}. */
    private final boolean temple;
    /** The temple's damage; null for another cave. */
    private PortalTempleDecay decay;
    private final int caveFloor;
    private final int mouth;
    private final int tunnelLength;
    private final int back;
    /** Per cave row from the mouth: the lowest and highest lateral position of its air. */
    private final int[] airLeft;
    private final int[] airRight;
    /** -1 or 1 when the stairway first leads sideways along the slope, 0 when it leads straight down. */
    private final int side;
    private final byte[][] kind;
    private final short[][] surface;
    /** Index into {@link #STEPS} of the direction in which a stair block ascends, plus one; 0 for a full block. */
    private final byte[][] ascent;
    /** The y of the floor level at a column, on which a raised cave's stairway ends; null to end at its bottom. */
    private final IntBinaryOperator stairFloor;
    private int minAxial = Integer.MAX_VALUE;

    LavaArenaEntrance(ArenaShape shape, long seed) {
        this(shape, seed, true, 0, false, null, false, false);
    }

    /**
     * @param raised whether the cave lies raised in the mountain wall with a terrace and a stairway, rather than at
     *        floor level, opening onto the valley floor
     * @param floorLift blocks by which a floor-level cave's floor lies above the lowest basin floor, flush with the
     *        level of the valley floor in front of its mouth; 0 for a raised cave
     * @param built whether the cave is built, as in a ruin: a straight corridor as wide as the portal and a
     *        rectangular hall, both with flat ceilings; otherwise natural rock with wandering walls
     * @param stairFloor for a raised cave above a floor on levels, the y of the level's floor at a column: the stairway
     *        then ends on the level where it reaches the floor rather than always at {@link #STAIR_BOTTOM}; null
     *        otherwise
     * @param behindRing whether a floor-level cave lies in the wall behind a ring of plateaus
     * @param temple whether the cave is a {@link PortalTemple} rather than a tunnel and a hall
     */
    LavaArenaEntrance(ArenaShape shape, long seed, boolean raised, int floorLift, boolean built,
            IntBinaryOperator stairFloor, boolean behindRing, boolean temple) {
        this.shape = shape;
        this.seed = seed;
        this.raised = raised;
        this.built = built;
        this.temple = temple;
        this.stairFloor = stairFloor;
        caveFloor = raised ? CAVE_FLOOR : LavaArenaLayout.FLOOR + floorLift;
        int width = shape.width();
        kind = new byte[width][width];
        surface = new short[width][width];
        ascent = new byte[width][width];
        SplittableRandom random = new SplittableRandom(seed ^ 0x51b6e3c1d2a4f987L);
        mouth = raised ? (int) Math.ceil(shape.entranceRim() + MOUTH_DEPTH) : lowMouth(shape, behindRing);
        tunnelLength = 3 + random.nextInt(MAX_TUNNEL_LENGTH - 2);
        // A temple has its own length; its rock starts as the tunnel's, whose length the stairway's draws follow.
        back = temple ? mouth + PortalTemple.PORTAL_ROW : mouth + tunnelLength + CHAMBER_LENGTH - 1;
        airLeft = new int[back - mouth + 1];
        airRight = new int[back - mouth + 1];
        shapeCave(random);
        int drawn = random.nextInt(3) - 1;
        // Straight across the void, so the rock arch stays short.
        side = shape.skeleton() == ArenaSkeleton.VOID ? 0 : drawn;
        if (temple) {
            markTemple();
        } else {
            markCave();
        }
        if (raised) {
            markTerrace();
            markStairway(random);
            markRailing();
        } else {
            markThreshold();
        }
    }

    /**
     * Returns the axial position of a floor-level cave's mouth, known before the cave is built. On an island the mouth
     * lies out beyond the rim, where the island ends at the portal rock standing in the sea; behind a ring of plateaus
     * it lies in the wall behind them.
     *
     * @param behindRing whether a ring of plateaus surrounds the valley
     */
    static int lowMouth(ArenaShape shape, boolean behindRing) {
        int depth = shape.skeleton() == ArenaSkeleton.ISLAND ? ISLAND_MOUTH_DEPTH
                : behindRing ? RING_MOUTH_DEPTH : LOW_MOUTH_DEPTH;
        return (int) Math.ceil(shape.entranceRim() + depth);
    }

    /** Returns the y of the cave's floor block at its mouth, its lowest floor. */
    int caveFloor() {
        return caveFloor;
    }

    /** Returns the axial position of the cave's first row of air. */
    int mouth() {
        return mouth;
    }

    /** Returns the axial position of the cave's back row, where the portal stands. */
    int back() {
        return back;
    }

    /** Returns the lowest lateral position of the air in the mouth's row. */
    int mouthLeft() {
        return airLeft[0];
    }

    /** Returns the highest lateral position of the air in the mouth's row. */
    int mouthRight() {
        return airRight[0];
    }

    /** Returns the height that the rock above the cave reaches at least. */
    int roofTop() {
        return caveFloor + CHAMBER_HEIGHT + 3;
    }

    byte kind(int x, int z) {
        return kind[x][z];
    }

    /**
     * Returns the y of the top block of a terrace, stairway, apron or railing column, for a railing of its base, and of
     * the floor block of a cave column.
     */
    int surface(int x, int z) {
        return surface[x][z];
    }

    /** Returns whether a stairway column holds a stair block rather than a full block. */
    boolean isStair(int x, int z) {
        return kind[x][z] == PATH && ascent[x][z] != 0;
    }

    /** Returns the x step of the direction in which a stair block ascends. */
    int ascentX(int x, int z) {
        int[] step = STEPS[ascent[x][z] - 1];
        return shape.outX() * step[0] - shape.outZ() * step[1];
    }

    /** Returns the z step of the direction in which a stair block ascends. */
    int ascentZ(int x, int z) {
        int[] step = STEPS[ascent[x][z] - 1];
        return shape.outZ() * step[0] + shape.outX() * step[1];
    }

    /** Returns whether the stairway first leads sideways along the slope: -1 or 1, or straight down: 0. */
    int side() {
        return side;
    }

    /**
     * Returns whether a column lies beyond the terrace's end towards which a sideways stairway leads, where its flight
     * cuts through the mountain; never for a straight stairway.
     */
    boolean beyondTerraceSide(int x, int z) {
        int lateral = shape.lateral(x, z);
        return side > 0 ? lateral > TERRACE_REACH + 1 : side < 0 && lateral < -TERRACE_REACH;
    }

    /** Returns whether a column belongs to the terrace's row right in front of the cave's mouth. */
    boolean againstMouth(int x, int z) {
        return kind[x][z] == TERRACE && shape.axial(x, z) == mouth - 1;
    }

    /** Returns the smallest axial position of any entrance column, which the crater lake keeps away from. */
    int minAxial() {
        return minAxial;
    }

    /** Turns a planned railing column back into open terrain, where the mountain itself walls off the way. */
    void open(int x, int z) {
        kind[x][z] = OPEN;
    }

    int arrivalX() {
        return shape.columnX(back - ARRIVAL_SETBACK, 0);
    }

    int arrivalZ() {
        return shape.columnZ(back - ARRIVAL_SETBACK, 0);
    }

    int arrivalY() {
        return surface(arrivalX(), arrivalZ()) + 1;
    }

    /** Returns the x step of the direction that leads from the portal out of the cave. */
    int exitX() {
        return -shape.outX();
    }

    /** Returns the z step of the direction that leads from the portal out of the cave. */
    int exitZ() {
        return -shape.outZ();
    }

    /** Returns whether a column belongs to the tunnel, as opposed to the chamber. */
    boolean isTunnel(int x, int z) {
        return kind[x][z] == CAVE && shape.axial(x, z) < mouth + tunnelLength;
    }

    /**
     * Returns whether a column is rock that a temple's first niches need beside the narrow rock around the mouth, where
     * the tunnel's rock would leave the layout's own.
     */
    boolean isAddedFrontRock(int x, int z) {
        int lateral = shape.lateral(x, z);
        return temple && kind[x][z] != OPEN && isNarrowRow(shape.axial(x, z) - mouth)
                && (lateral < -1 - ROCK || lateral > 2 + ROCK);
    }

    /** Returns whether a row's rock is narrow, so the mouth sits in a solid face of its own. */
    private boolean isNarrowRow(int row) {
        return row >= 0 && row < tunnelLength - 1;
    }

    /** Returns whether the block lies in the cave's air, which includes the return portal and a temple's damage. */
    boolean isCaveAir(int x, int y, int z) {
        return kind[x][z] == CAVE && y > surface[x][z] && y <= airTop(x, z)
                || decay != null && (kind[x][z] == CAVE || kind[x][z] == CAVE_ROCK)
                        && decay.isGap(shape.axial(x, z) - mouth, shape.lateral(x, z), y - caveFloor);
    }

    /**
     * Returns whether the block belongs to the barrier that seals the cave: the whole air cross-section of the
     * tunnel's second row, behind the ragged mouth, so players can pass while mobs and projectiles stay outside.
     */
    boolean isBarrier(int x, int y, int z) {
        return isCaveAir(x, y, z) && shape.axial(x, z) == mouth + 1;
    }

    /** Returns whether a column belongs to the cave behind its barrier, seen from the basin. */
    boolean isBehindBarrier(int x, int z) {
        return kind[x][z] == CAVE && shape.axial(x, z) > mouth + 1;
    }

    /**
     * Returns the part of the two lanterns that hang on chains from the roof above the landing, in line with the
     * portal's frame posts: in a raised cave and in a built one.
     */
    int fixtureAt(int x, int y, int z) {
        int lateral = shape.lateral(x, z);
        if (temple || !raised && !built || kind[x][z] != CAVE || shape.axial(x, z) != back - ARRIVAL_SETBACK + 1 || lateral != -1 && lateral != 2) {
            return NO_FIXTURE;
        }
        int lantern = caveFloor + LANTERN_HEIGHT;
        int top = airTop(x, z);
        if (top < lantern || y < lantern || y > top) {
            return NO_FIXTURE;
        }
        return y == lantern ? LANTERN : CHAIN;
    }

    /**
     * Returns whether a floor-level cave has a torch at a block: one on each side of its mouth, on the rock face beside
     * the opening, facing the arena.
     */
    boolean isTorch(int x, int y, int z) {
        if (raised || y != caveFloor + TORCH_HEIGHT || shape.axial(x, z) != mouth - 1) {
            return false;
        }
        int lateral = shape.lateral(x, z);
        return lateral == airLeft[0] - 1 || lateral == airRight[0] + 1;
    }

    /** Returns whether a cave column lies in the barrier's row or in a row next to it, which stay undecorated. */
    boolean isNearBarrier(int x, int z) {
        return kind[x][z] == CAVE && Math.abs(shape.axial(x, z) - (mouth + 1)) <= 1;
    }

    /** Returns the highest air block of a cave column. */
    int airTop(int x, int z) {
        int row = shape.axial(x, z) - mouth;
        if (temple) {
            return caveFloor + PortalTemple.airTop(row, shape.lateral(x, z));
        }
        if (built) {
            return caveFloor + (row < tunnelLength ? TUNNEL_HEIGHT : CHAMBER_HEIGHT - 1);
        }
        int lateral = shape.lateral(x, z);
        // Distance to the nearer side wall of the row; the ceiling curves down towards the walls.
        int edge = Math.min(lateral - airLeft[row], airRight[row] - lateral);
        long roll = hash(x, z, 30);
        if (row < tunnelLength) {
            int top = caveFloor + TUNNEL_HEIGHT + (edge > 0 && roll % 3 == 0 ? 1 : 0);
            if (row == 0 && edge == 0) {
                // A broken edge of the mouth.
                top -= 1 + (int) (roll % 2);
            }
            return top;
        }
        int drop = edge == 0 ? 2 : edge == 1 ? 1 : 0;
        if (row == tunnelLength) {
            drop = Math.max(drop, 1);
        }
        return caveFloor + CHAMBER_HEIGHT - drop - (drop > 0 && roll % 3 == 0 ? 1 : 0);
    }

    /** Returns the part of the return portal at a block. */
    int portalAt(int x, int y, int z) {
        int lateral = shape.lateral(x, z);
        int up = y - caveFloor - (temple ? PortalTemple.PORTAL_BASE : 0);
        if (shape.axial(x, z) != back || lateral < -1 || lateral > 2 || up < 0 || up > 4) {
            return NO_PORTAL;
        }
        return lateral == -1 || lateral == 2 || up == 0 || up == 4 ? PORTAL_FRAME : PORTAL_OPENING;
    }

    /** Returns whether the portal spans along the x axis rather than the z axis. */
    boolean portalAlongX() {
        return shape.outX() == 0;
    }

    /** Returns whether the cave floor at this column belongs to the landing in front of the portal. */
    boolean isLanding(int x, int z) {
        int axial = shape.axial(x, z);
        int lateral = shape.lateral(x, z);
        return kind[x][z] == CAVE && axial >= back - ARRIVAL_SETBACK - 1 && axial < back && lateral >= -1
                && lateral <= 2;
    }

    /** Returns a stable pseudo-random value for a column and purpose. */
    long hash(int x, int z, int salt) {
        long value = seed ^ (salt * 0x632be59bd9b4e019L) ^ (x * 0x9e3779b97f4a7c15L) ^ (z * 0xc2b2ae3d27d4eb4fL);
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return (value ^ (value >>> 31)) >>> 1;
    }

    /**
     * Draws the outline of the cave's air row by row: a tunnel as wide as the portal whose walls step in and out,
     * with a ragged mouth, and a chamber whose two walls wander independently, so they never mirror each other.
     */
    private void shapeCave(SplittableRandom random) {
        if (temple) {
            for (int row = 0; row <= back - mouth; row++) {
                airLeft[row] = PortalTemple.left(row);
                airRight[row] = PortalTemple.right(row);
            }
            return;
        }
        if (built) {
            for (int row = 0; row <= back - mouth; row++) {
                airLeft[row] = row < tunnelLength ? -1 : BUILT_HALL_LEFT;
                airRight[row] = row < tunnelLength ? 2 : BUILT_HALL_RIGHT;
            }
            return;
        }
        for (int row = 0; row < tunnelLength; row++) {
            airLeft[row] = -1 - (random.nextInt(3) == 0 ? 1 : 0);
            airRight[row] = 2 + (random.nextInt(3) == 0 ? 1 : 0);
        }
        // The mouth breaks open wider on at least one side.
        if (random.nextBoolean()) {
            airLeft[0] = -2 - random.nextInt(2);
        } else {
            airRight[0] = 3 + random.nextInt(2);
        }
        int left = -3;
        int right = 4;
        for (int row = tunnelLength; row <= back - mouth; row++) {
            boolean end = row == tunnelLength || row == back - mouth;
            if (!end) {
                left = Math.max(-5, Math.min(-3, left + random.nextInt(3) - 1));
                right = Math.max(4, Math.min(6, right + random.nextInt(3) - 1));
            }
            airLeft[row] = end ? Math.max(-3, left) : left;
            airRight[row] = end ? Math.min(4, right) : right;
        }
    }

    private void set(int axial, int lateral, byte columnKind, int height) {
        int x = shape.columnX(axial, lateral);
        int z = shape.columnZ(axial, lateral);
        kind[x][z] = columnKind;
        surface[x][z] = (short) height;
        ascent[x][z] = 0;
        minAxial = Math.min(minAxial, axial);
    }

    private void markCave() {
        for (int axial = mouth; axial <= back + ROCK; axial++) {
            int row = axial - mouth;
            boolean behind = axial > back;
            int left = behind ? 0 : airLeft[row];
            int right = behind ? 1 : airRight[row];
            // The tunnel's rock reaches as far as the chamber's widest wall, so the mouth sits in a solid face.
            int reach = row < tunnelLength ? ROCK : 6 + ROCK;
            for (int lateral = -6 - ROCK; lateral <= 7 + ROCK; lateral++) {
                boolean air = !behind && lateral >= left && lateral <= right;
                boolean rock = row >= tunnelLength - 1 || lateral >= left - reach && lateral <= right + reach;
                if (air) {
                    set(axial, lateral, CAVE, caveFloor);
                } else if (rock) {
                    set(axial, lateral, CAVE_ROCK, caveFloor);
                }
            }
        }
    }

    /** Marks the temple's columns with their floors, in the same rock around the mouth as a built hall. */
    private void markTemple() {
        for (int axial = mouth; axial <= back + ROCK; axial++) {
            int row = axial - mouth;
            for (int lateral = 1 - ROCK_HALF_WIDTH; lateral <= ROCK_HALF_WIDTH; lateral++) {
                if (PortalTemple.isOpen(row, lateral)) {
                    set(axial, lateral, CAVE, caveFloor + PortalTemple.floor(row, lateral));
                } else if (!isNarrowRow(row) || lateral >= -1 - ROCK && lateral <= 2 + ROCK
                        || PortalTemple.isOpen(row, lateral - 1) || PortalTemple.isOpen(row, lateral + 1)) {
                    set(axial, lateral, CAVE_ROCK, caveFloor);
                }
            }
        }
        decay = new PortalTempleDecay(seed, (row, lateral) -> {
            int x = shape.columnX(mouth + row, lateral);
            int z = shape.columnZ(mouth + row, lateral);
            return kind[x][z] == CAVE_ROCK && (shape.contains(x, z) || isFloatingTemple(x, z));
        });
    }

    /**
     * Returns whether a column belongs to a temple above the void, which brings its own rock where it is longer than
     * the floating rock.
     */
    boolean isFloatingTemple(int x, int z) {
        return temple && shape.skeleton() == ArenaSkeleton.VOID && (kind[x][z] == CAVE || kind[x][z] == CAVE_ROCK);
    }

    /** Returns the damage of the cave's temple; null for another cave. */
    PortalTempleDecay decay() {
        return decay;
    }

    private void markTerrace() {
        for (int axial = mouth - TERRACE_DEPTH; axial < mouth; axial++) {
            for (int lateral = -TERRACE_REACH; lateral <= TERRACE_REACH + 1; lateral++) {
                set(axial, lateral, TERRACE, CAVE_FLOOR);
            }
        }
    }

    /**
     * Lays out the stairway from the terrace to the basin floor as straight flights of stairs between landings. It
     * either leads straight out of the cave, as wide as the portal or as its opening, or first leads sideways along
     * the slope three lanes wide and turns towards the center on a square landing.
     */
    private void markStairway(SplittableRandom random) {
        Cursor cursor;
        if (side == 0) {
            int lanes = random.nextBoolean() ? 2 : 4;
            cursor = new Cursor(0, mouth - TERRACE_DEPTH - 1, 1 - lanes / 2, lanes / 2, CAVE_FLOOR);
        } else {
            int start = side > 0 ? TERRACE_REACH + 2 : -TERRACE_REACH - 1;
            cursor = new Cursor(side > 0 ? 3 : 2, start, mouth - 3, mouth - 1, CAVE_FLOOR);
            flight(cursor, 2 + random.nextInt(3), random);
            // A square landing turns the stairway towards the center.
            int turn = cursor.along + STEPS[cursor.direction][1];
            for (int axial = mouth - 3; axial < mouth; axial++) {
                for (int lateral = turn - 1; lateral <= turn + 1; lateral++) {
                    set(axial, lateral, PATH, cursor.height);
                }
            }
            cursor = new Cursor(0, mouth - 4, turn - 1, turn + 1, cursor.height);
        }
        int bottom = stairBottom(cursor);
        while (cursor.height > bottom) {
            flight(cursor, Math.min(cursor.height - bottom, 2 + random.nextInt(3)), random);
            if (cursor.height > bottom) {
                landing(cursor, 1 + random.nextInt(2), PATH);
            }
        }
        landing(cursor, FINAL_LANDING, PATH);
        // Where the stairway still ends beside the mountain wall, its last landing continues until the apron and
        // the ground around it lie on the walkable floor, so the floor around it rises by one block at most.
        for (int extra = 0; extra < MAX_EXTRA_LANDING && !apronFits(cursor); extra++) {
            landing(cursor, 1, PATH);
        }
        apron(cursor, random);
    }

    /**
     * Returns the height at which the stairway ends: {@link #STAIR_BOTTOM}, or above a floor on levels the floor of the
     * level that most of its lanes meet over the first rows where they reach the floor, so the stairway does not run
     * down to the lowest level only for the floor to climb again right after it.
     */
    private int stairBottom(Cursor cursor) {
        if (stairFloor == null) {
            return STAIR_BOTTOM;
        }
        int step = cursor.sideways() ? STEPS[cursor.direction][1] : STEPS[cursor.direction][0];
        int center = Math.floorDiv(cursor.laneMin + cursor.laneMax, 2);
        int first = -1;
        for (int row = 0; row < shape.width() && first < 0; row++) {
            int along = cursor.along + row * step;
            int x = shape.columnX(cursor.sideways() ? center : along, cursor.sideways() ? along : center);
            int z = shape.columnZ(cursor.sideways() ? center : along, cursor.sideways() ? along : center);
            if (onFloor(x, z)) {
                first = row;
            }
        }
        if (first < 0) {
            return STAIR_BOTTOM;
        }
        Map<Integer, Integer> counts = new HashMap<>();
        for (int row = first; row < first + APRON_ROWS; row++) {
            int along = cursor.along + row * step;
            for (int lane = cursor.laneMin; lane <= cursor.laneMax; lane++) {
                int x = shape.columnX(cursor.sideways() ? lane : along, cursor.sideways() ? along : lane);
                int z = shape.columnZ(cursor.sideways() ? lane : along, cursor.sideways() ? along : lane);
                if (onFloor(x, z)) {
                    counts.merge(stairFloor.applyAsInt(x, z), 1, Integer::sum);
                }
            }
        }
        // The most common floor; of equally common ones the lower, so the stairway rather ends a step lower.
        int bottom = STAIR_BOTTOM;
        int most = 0;
        for (Map.Entry<Integer, Integer> entry : counts.entrySet()) {
            if (entry.getValue() > most || entry.getValue() == most && entry.getKey() < bottom) {
                bottom = entry.getKey();
                most = entry.getValue();
            }
        }
        return bottom;
    }

    /** Returns whether a column lies on the floor inside the rim, where the crumbling edge no longer lies. */
    private boolean onFloor(int x, int z) {
        return x >= 0 && z >= 0 && x < shape.width() && z < shape.width() && shape.contains(x, z)
                && shape.distanceToRim(x, z) >= 1;
    }

    /** Returns whether the apron and a margin of one column around it would lie on the floor. */
    private boolean apronFits(Cursor cursor) {
        int step = cursor.sideways() ? STEPS[cursor.direction][1] : STEPS[cursor.direction][0];
        for (int row = 0; row <= APRON_ROWS + APRON_EXTRA_ROWS; row++) {
            int along = cursor.along + row * step;
            for (int lane = cursor.laneMin - APRON_MAX_SPREAD - 1; lane <= cursor.laneMax + APRON_MAX_SPREAD + 1;
                    lane++) {
                int x = shape.columnX(cursor.sideways() ? lane : along, cursor.sideways() ? along : lane);
                int z = shape.columnZ(cursor.sideways() ? lane : along, cursor.sideways() ? along : lane);
                // On the floor itself: above the void the crumbling edge could not hold it.
                if (!shape.contains(x, z) || shape.distanceToRim(x, z) < 1) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Levels the floor in front of the stairway's foot, so it does not end at a step. The level patch is at least as
     * wide as the stairway and {@link #APRON_ROWS} long; its sides and its far edge wander, so it merges with the
     * floor around it like a natural flat.
     */
    private void apron(Cursor cursor, SplittableRandom random) {
        int first = cursor.laneMin - APRON_MAX_SPREAD;
        int last = cursor.laneMax + APRON_MAX_SPREAD;
        int[] length = new int[last - first + 1];
        int extra = random.nextInt(APRON_EXTRA_ROWS + 1);
        for (int lane = first; lane <= last; lane++) {
            extra = Math.max(0, Math.min(APRON_EXTRA_ROWS, extra + random.nextInt(3) - 1));
            length[lane - first] = APRON_ROWS + extra;
        }
        int left = APRON_MIN_SPREAD + random.nextInt(APRON_MAX_SPREAD - APRON_MIN_SPREAD + 1);
        int right = APRON_MIN_SPREAD + random.nextInt(APRON_MAX_SPREAD - APRON_MIN_SPREAD + 1);
        int step = cursor.sideways() ? STEPS[cursor.direction][1] : STEPS[cursor.direction][0];
        for (int row = 0; row < APRON_ROWS + APRON_EXTRA_ROWS; row++) {
            int along = cursor.along + row * step;
            for (int lane = cursor.laneMin - left; lane <= cursor.laneMax + right; lane++) {
                if (row < length[lane - first]) {
                    int axial = cursor.sideways() ? lane : along;
                    int lateral = cursor.sideways() ? along : lane;
                    set(axial, lateral, APRON, cursor.height);
                }
            }
            left = Math.max(APRON_MIN_SPREAD, Math.min(APRON_MAX_SPREAD, left + random.nextInt(3) - 1));
            right = Math.max(APRON_MIN_SPREAD, Math.min(APRON_MAX_SPREAD, right + random.nextInt(3) - 1));
        }
    }

    /** Places a flight of stairs that descends one block per row. */
    private void flight(Cursor cursor, int steps, SplittableRandom random) {
        // One lane always stays complete; the others may be worn.
        int intact = Math.floorDiv(cursor.laneMin + cursor.laneMax, 2);
        for (int step = 0; step < steps; step++) {
            for (int lane = cursor.laneMin; lane <= cursor.laneMax; lane++) {
                int axial = cursor.axial(lane);
                int lateral = cursor.lateral(lane);
                set(axial, lateral, PATH, cursor.height);
                int x = shape.columnX(axial, lateral);
                int z = shape.columnZ(axial, lateral);
                int roll = lane == intact ? 99 : random.nextInt(20);
                if (roll < 2) {
                    kind[x][z] = STAIR_GAP;
                    surface[x][z] = (short) (cursor.height - 1);
                } else if (roll >= 4) {
                    ascent[x][z] = (byte) ((cursor.direction ^ 1) + 1);
                }
            }
            cursor.advance();
            cursor.height--;
        }
    }

    private void landing(Cursor cursor, int rows, byte columnKind) {
        for (int row = 0; row < rows; row++) {
            for (int lane = cursor.laneMin; lane <= cursor.laneMax; lane++) {
                set(cursor.axial(lane), cursor.lateral(lane), columnKind, cursor.height);
            }
            cursor.advance();
        }
    }

    /**
     * Levels the single row in front of a floor-level cave's mouth, flush with the cave floor, as wide as the mouth
     * and its torches: the torches keep their footing, and beyond it the valley floor meets the cave as it lies.
     */
    private void markThreshold() {
        for (int lateral = airLeft[0] - 1; lateral <= airRight[0] + 1; lateral++) {
            set(mouth - 1, lateral, APRON, caveFloor);
        }
    }

    /** Walls off the terrace and the stairway with a railing, except towards the cave and the apron. */
    private void markRailing() {
        int width = shape.width();
        byte[][] planned = new byte[width][width];
        short[][] base = new short[width][width];
        for (int x = 1; x < width - 1; x++) {
            for (int z = 1; z < width - 1; z++) {
                if (kind[x][z] != OPEN || !shape.contains(x, z)) {
                    continue;
                }
                int straight = highestWalkNeighbor(x, z, false);
                int height = straight != Integer.MIN_VALUE ? straight : highestWalkNeighbor(x, z, true);
                if (height != Integer.MIN_VALUE) {
                    // Over the void the railing is the only protection, so it stays whole there.
                    boolean overVoid = shape.skeleton() == ArenaSkeleton.VOID && shape.distanceToRim(x, z) < 0;
                    planned[x][z] = !overVoid && hash(x, z, 31) % 7 == 0 ? RAIL_GAP : RAIL;
                    base[x][z] = (short) height;
                }
            }
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (planned[x][z] != OPEN) {
                    kind[x][z] = planned[x][z];
                    surface[x][z] = base[x][z];
                    minAxial = Math.min(minAxial, shape.axial(x, z));
                }
            }
        }
    }

    private int highestWalkNeighbor(int x, int z, boolean diagonal) {
        int highest = Integer.MIN_VALUE;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if ((dx != 0 || dz != 0) && (dx != 0 && dz != 0) == diagonal) {
                    byte neighbor = kind[x + dx][z + dz];
                    if (neighbor == PATH || neighbor == TERRACE || neighbor == STAIR_GAP) {
                        highest = Math.max(highest, surface[x + dx][z + dz] + (neighbor == STAIR_GAP ? 1 : 0));
                    }
                }
            }
        }
        return highest;
    }

    /**
     * The stairway's next row: the direction it descends in, its position along that direction, its lanes across
     * it and the height of its current level. Lanes are lateral positions when it runs along the axis and axial
     * positions when it runs sideways.
     */
    private static final class Cursor {
        private final int direction;
        private int along;
        private final int laneMin;
        private final int laneMax;
        private int height;

        private Cursor(int direction, int along, int laneMin, int laneMax, int height) {
            this.direction = direction;
            this.along = along;
            this.laneMin = laneMin;
            this.laneMax = laneMax;
            this.height = height;
        }

        private boolean sideways() {
            return direction >= 2;
        }

        private int axial(int lane) {
            return sideways() ? lane : along;
        }

        private int lateral(int lane) {
            return sideways() ? along : lane;
        }

        private void advance() {
            along += sideways() ? STEPS[direction][1] : STEPS[direction][0];
        }
    }
}
