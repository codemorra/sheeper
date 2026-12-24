package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * The damage of a {@link PortalTemple}, different for every seed: a few holes in its walls and ceilings, floor blocks
 * and one flight of stairs worn down to slabs and stairs, rubble and candles that are gone or burnt out. Positions are
 * the plan's rows, lateral positions and heights.
 * <p>
 * The mouth with its barrier, the landing before the portal, the chest's place and a way between them stay whole:
 * the middle of both corridors, the half of the hall with the other flight, and that flight. Holes lie within the
 * temple's own rock, and no floor block is missing altogether, so nobody gets out through them or stuck in them.
 */
final class PortalTempleDecay {
    /** What lies in a block of the temple's air. */
    static final byte NOTHING = 0;
    /** Air in place of a candle. */
    static final byte GONE = 1;
    /** A candle without its flame. */
    static final byte BURNT_OUT = 2;
    static final byte SLAB = 3;
    static final byte BLOCK = 4;
    /** What is left of a ceiling block, its upper half. */
    static final byte CEILING_SLAB = 5;
    /** A fallen stair; its direction, 0 to 3, is added. */
    static final byte STAIR = 6;

    /** The rows that may be damaged. */
    static final int FIRST_ROW = 3;
    static final int LAST_ROW = 22;

    /** Lateral positions that the rest zone's box covers, so nobody in a hole counts as being in the fight. */
    private static final int LEFT = -5;
    private static final int RIGHT = 6;
    private static final int HEIGHTS = 8;

    /** Numbers of holes in the walls and worn places in the floor, and their sizes (test values). */
    private static final int MIN_HOLES = 2;
    private static final int MAX_HOLES = 4;
    /** At most so many wall blocks fall out altogether. */
    private static final int MAX_FALLEN = 8;
    private static final double MIN_HOLE_RADIUS = 0.6;
    private static final double MAX_HOLE_RADIUS = 1.2;
    private static final int MIN_CEILING_HOLES = 2;
    private static final int MAX_CEILING_HOLES = 4;
    private static final int MAX_CEILING_SIZE = 3;
    private static final int MIN_WORN_PLACES = 2;
    private static final int MAX_WORN_PLACES = 4;
    private static final int MAX_WORN_SIZE = 3;
    private static final int ATTEMPTS = 20;
    /** So many niches keep burning candles, unless more ledges have fallen out (test value). */
    private static final int MIN_BURNING = 12;
    /** Shares in percent (test values). */
    private static final int GONE_CANDLES = 14;
    private static final int BURNT_OUT_CANDLES = 18;
    private static final int WORN_STAIRS = 20;
    private static final int RUBBLE_BELOW_HOLE = 40;
    private static final int LOOSE_RUBBLE = 2;

    private final RockCheck rock;
    private final SplittableRandom random;
    /** Whether the damaged half of the hall lies at the negative lateral positions. */
    private final boolean leftRuined;
    private final boolean[][][] gap = new boolean[PortalTemple.PORTAL_ROW][RIGHT - LEFT + 1][HEIGHTS];
    private final byte[][][] rubble = new byte[PortalTemple.PORTAL_ROW][RIGHT - LEFT + 1][HEIGHTS];

    /** Tells whether a column outside the temple's rooms is its own rock. */
    @FunctionalInterface
    interface RockCheck {
        boolean isRock(int row, int lateral);
    }

    /**
     * @param seed the arena's generation seed
     * @param rock the temple's rock, which holes may not leave
     */
    PortalTempleDecay(long seed, RockCheck rock) {
        this.rock = rock;
        random = new SplittableRandom(seed ^ 0x2f8b7c1d64e3a951L);
        leftRuined = random.nextBoolean();
        breakWalls();
        breakCeiling();
        breakFloor();
        breakStairs();
        burnCandles();
        dropRubble();
    }

    /** Returns whether a block of the plan's walls or ceilings is missing or one of its floor is worn down. */
    boolean isGap(int row, int lateral, int height) {
        return isStored(row, lateral, height) && gap[row][lateral - LEFT][height];
    }

    /** Returns what lies in a block of the temple's air, or stands there in place of the plan's fixture. */
    byte rubble(int row, int lateral, int height) {
        return isStored(row, lateral, height) ? rubble[row][lateral - LEFT][height] : NOTHING;
    }

    /** Returns whether a column belongs to the floor that always stays whole and free. */
    boolean isWay(int row, int lateral) {
        if (row < FIRST_ROW || row > LAST_ROW || PortalTemple.isChestPlace(row, lateral)) {
            return true;
        }
        if (lateral == 0 || lateral == 1) {
            return true;
        }
        return PortalTemple.isHall(row) && lateral < 0 != leftRuined;
    }

    private static boolean isStored(int row, int lateral, int height) {
        return row >= 0 && row < PortalTemple.PORTAL_ROW && lateral >= LEFT && lateral <= RIGHT && height >= 0
                && height < HEIGHTS;
    }

    private void breakWalls() {
        int holes = random.nextInt(MIN_HOLES, MAX_HOLES + 1);
        int fallen = 0;
        for (int i = 0; i < holes; i++) {
            int row = random.nextInt(FIRST_ROW, LAST_ROW + 1);
            boolean left = random.nextBoolean();
            int height = random.nextInt(PortalTemple.roomFloor(row) + 1, PortalTemple.roomTop(row) + 1);
            double radius = random.nextDouble(MIN_HOLE_RADIUS, MAX_HOLE_RADIUS);
            int reach = (int) Math.ceil(radius);
            // The face first, so the deeper blocks only fall out behind a hole in it.
            for (int depth = 0; depth <= 1; depth++) {
                for (int r = Math.max(FIRST_ROW, row - reach); r <= Math.min(LAST_ROW, row + reach); r++) {
                    int lateral = left ? PortalTemple.left(r) - 1 - depth : PortalTemple.right(r) + 1 + depth;
                    for (int h = height - reach; h <= height + reach; h++) {
                        double away = (r - row) * (r - row) + (h - height) * (h - height) + 1.5 * depth * depth;
                        if (away + random.nextDouble() * 0.8 <= radius * radius && fallen < MAX_FALLEN
                                && mayFall(r, lateral, h)
                                && (depth == 0 || isGap(r, left ? lateral + 1 : lateral - 1, h))) {
                            gap[r][lateral - LEFT][h] = true;
                            fallen++;
                        }
                    }
                }
            }
        }
    }

    /** Breaks small places out of the ceilings, one block deep; of some blocks the upper half stays. */
    private void breakCeiling() {
        int holes = random.nextInt(MIN_CEILING_HOLES, MAX_CEILING_HOLES + 1);
        for (int i = 0; i < holes; i++) {
            int row = random.nextInt(FIRST_ROW, LAST_ROW + 1);
            int lateral = random.nextInt(LEFT, RIGHT + 1);
            int size = random.nextInt(1, MAX_CEILING_SIZE + 1);
            for (int attempt = 0; attempt < ATTEMPTS && size > 0; attempt++) {
                if (mayBreakCeiling(row, lateral)) {
                    int height = PortalTemple.roomTop(row) + 1;
                    gap[row][lateral - LEFT][height] = true;
                    rubble[row][lateral - LEFT][height] = random.nextInt(3) == 0 ? CEILING_SLAB : NOTHING;
                    size--;
                }
                if (random.nextBoolean()) {
                    row += random.nextBoolean() ? 1 : -1;
                } else {
                    lateral += random.nextBoolean() ? 1 : -1;
                }
            }
        }
    }

    /** Returns whether a room's ceiling block may break: not at a step in the ceiling, where it would open sideways. */
    private boolean mayBreakCeiling(int row, int lateral) {
        if (row < FIRST_ROW || row > LAST_ROW || !PortalTemple.isOpen(row, lateral)
                || PortalTemple.isNiche(row, lateral)) {
            return false;
        }
        int top = PortalTemple.roomTop(row);
        return PortalTemple.roomTop(row - 1) == top && PortalTemple.roomTop(row + 1) == top
                && !isGap(row, lateral, top + 1);
    }

    /** Returns whether a wall block may fall out: beside a room between its floor and ceiling, with rock all around. */
    private boolean mayFall(int row, int lateral, int height) {
        return isStored(row, lateral, height) && height > PortalTemple.roomFloor(row)
                && height <= PortalTemple.roomTop(row) && !PortalTemple.isAir(row, lateral, height)
                && isOwn(row, lateral) && isOwn(row, lateral - 1) && isOwn(row, lateral + 1) && isOwn(row - 1, lateral)
                && isOwn(row + 1, lateral);
    }

    private boolean isOwn(int row, int lateral) {
        return PortalTemple.isOpen(row, lateral) || rock.isRock(row, lateral);
    }

    private void breakFloor() {
        int places = random.nextInt(MIN_WORN_PLACES, MAX_WORN_PLACES + 1);
        for (int i = 0; i < places; i++) {
            for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
                int row = random.nextInt(FIRST_ROW, LAST_ROW + 1);
                int lateral = random.nextInt(LEFT, RIGHT + 1);
                if (mayBreak(row, lateral)) {
                    breakFloor(row, lateral, random.nextInt(1, MAX_WORN_SIZE + 1));
                    break;
                }
            }
        }
    }

    /** Wears a place of up to a number of floor blocks down to slabs and stairs. */
    private void breakFloor(int row, int lateral, int size) {
        List<int[]> broken = new ArrayList<>();
        wearFloor(row, lateral, broken);
        for (int attempt = 0; attempt < ATTEMPTS && broken.size() < size; attempt++) {
            int[] from = broken.get(random.nextInt(broken.size()));
            int turn = random.nextInt(4);
            int r = from[0] + (turn == 0 ? 1 : turn == 1 ? -1 : 0);
            int l = from[1] + (turn == 2 ? 1 : turn == 3 ? -1 : 0);
            if (mayBreak(r, l)) {
                wearFloor(r, l, broken);
            }
        }
    }

    private void wearFloor(int row, int lateral, List<int[]> broken) {
        int height = PortalTemple.roomFloor(row);
        gap[row][lateral - LEFT][height] = true;
        rubble[row][lateral - LEFT][height] = random.nextInt(3) == 0 ? fallenStair() : SLAB;
        broken.add(new int[] { row, lateral });
    }

    /** Returns whether a floor block may break: off the way and off the stairs with the row they lead up to. */
    private boolean mayBreak(int row, int lateral) {
        return !isWay(row, lateral) && PortalTemple.isOpen(row, lateral) && !PortalTemple.isNiche(row, lateral)
                && !PortalTemple.isBesideStairs(row) && !isGap(row, lateral, PortalTemple.roomFloor(row));
    }

    private void breakStairs() {
        for (int row = FIRST_ROW; row <= LAST_ROW; row++) {
            for (int lateral = LEFT; lateral <= RIGHT; lateral++) {
                int height = PortalTemple.roomFloor(row) + 1;
                if (!isWay(row, lateral) && PortalTemple.isOpen(row, lateral)
                        && PortalTemple.fixture(row, lateral, height) == PortalTemple.STAIR) {
                    rubble[row][lateral - LEFT][height] = random.nextInt(100) < WORN_STAIRS ? SLAB : NOTHING;
                }
            }
        }
    }

    /** Takes candles whose ledge fell out, then some of the others while enough of them still burn. */
    private void burnCandles() {
        List<int[]> burning = new ArrayList<>();
        for (int row = FIRST_ROW; row < PortalTemple.PORTAL_ROW; row++) {
            for (int lateral = LEFT; lateral <= RIGHT; lateral++) {
                if (!PortalTemple.isNiche(row, lateral)) {
                    continue;
                }
                int ledge = PortalTemple.floor(row, lateral);
                if (isGap(row, lateral, ledge)) {
                    rubble[row][lateral - LEFT][ledge + 1] = GONE;
                } else {
                    burning.add(new int[] { row, lateral, ledge + 1 });
                }
            }
        }
        for (int candles = burning.size(); candles > 0 && burning.size() > MIN_BURNING; candles--) {
            int[] at = burning.remove(random.nextInt(burning.size()));
            int roll = random.nextInt(100);
            if (roll >= GONE_CANDLES + BURNT_OUT_CANDLES) {
                burning.add(at);
                continue;
            }
            rubble[at[0]][at[1] - LEFT][at[2]] = roll < GONE_CANDLES ? GONE : BURNT_OUT;
        }
    }

    /** Drops rubble along the walls, mostly below their holes. */
    private void dropRubble() {
        for (int row = FIRST_ROW; row <= LAST_ROW; row++) {
            for (int side = -1; side <= 1; side += 2) {
                int lateral = side < 0 ? PortalTemple.left(row) : PortalTemple.right(row);
                int floor = PortalTemple.roomFloor(row);
                if (isWay(row, lateral) || PortalTemple.isStairs(row) || isGap(row, lateral, floor)) {
                    continue;
                }
                boolean belowHole = false;
                for (int height = floor + 1; height <= PortalTemple.roomTop(row); height++) {
                    belowHole |= isGap(row, lateral + side, height);
                }
                if (random.nextInt(100) < (belowHole ? RUBBLE_BELOW_HOLE : LOOSE_RUBBLE)) {
                    int roll = random.nextInt(4);
                    rubble[row][lateral - LEFT][floor + 1] = roll < 2 ? SLAB : roll == 2 ? fallenStair() : BLOCK;
                }
            }
        }
    }

    private byte fallenStair() {
        return (byte) (STAIR + random.nextInt(4));
    }
}
