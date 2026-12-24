package de.codemorra.sheeper.world.arena;

/**
 * The plan of a portal temple, the same in every layout that has one: a front corridor with candle niches between
 * pilasters, a wide hall whose floor climbs over two flights of stairs beside a solid pier, and a second corridor to
 * the portal in a raised alcove. Geometry only: {@link PortalTempleDecay} damages it, {@link PortalTempleBlocks} gives
 * it its blocks.
 * <p>
 * Rows count from the cave's mouth to the portal, lateral positions are those of {@link LavaArenaEntrance}, whose
 * portal spans -1 to 2, and heights are blocks above the floor at the mouth.
 */
final class PortalTemple {
    /** The portal's row, the last one. */
    static final int PORTAL_ROW = 27;
    /** The height of the portal frame's lowest blocks. */
    static final int PORTAL_BASE = 3;

    /** Fixtures in the temple's air. */
    static final int NO_FIXTURE = 0;
    static final int CANDLE = 1;
    /** A stair that ascends towards the portal. */
    static final int STAIR = 2;
    /** An upside-down stair at the edge of the portal alcove's raised ceiling. */
    static final int CEILING_STAIR = 3;

    private static final int FRONT_CORRIDOR = 2;
    private static final int HALL = 9;
    private static final int FIRST_STAIR = 12;
    private static final int SECOND_STAIR = 13;
    private static final int UPPER_HALL_END = 16;
    private static final int PORTAL_CORRIDOR = 17;
    private static final int ALCOVE_EDGE = 23;
    private static final int PORTAL_STEP = 26;
    /** Every this many rows of a corridor, from its first one, a pilaster narrows it on both sides. */
    private static final int BAY = 3;
    private static final int UPPER_FLOOR = 2;
    private static final int FRONT_TOP = 4;
    private static final int HALL_TOP = 6;
    private static final int ALCOVE_TOP = 7;
    /** Candles stand this high above the floor before them, in the hall above its upper floor. */
    private static final int NICHE_HEIGHT = 2;
    /** The row of air before the pier's face towards the portal, and the height of the inscription's lower half. */
    static final int INSCRIPTION_ROW = SECOND_STAIR + 1;
    static final int INSCRIPTION_HEIGHT = UPPER_FLOOR + 2;

    private PortalTemple() {
    }

    /** Returns the lowest lateral position of a row's air, without its niches. The highest one mirrors it. */
    static int left(int row) {
        if (row < FRONT_CORRIDOR || row >= PORTAL_ROW || isPilasterRow(row)) {
            return -1;
        }
        if (isHall(row)) {
            return row == HALL || row == UPPER_HALL_END ? -3 : -4;
        }
        return -2;
    }

    /** Returns the highest lateral position of a row's air, without its niches. */
    static int right(int row) {
        return 1 - left(row);
    }

    /** Returns whether a pair of pilasters stands in a row. */
    static boolean isPilasterRow(int row) {
        return row >= FRONT_CORRIDOR && row < HALL && (row - FRONT_CORRIDOR) % BAY == 0
                || row >= PORTAL_CORRIDOR && row < PORTAL_ROW && (row - PORTAL_CORRIDOR) % BAY == 0;
    }

    /** Returns whether a column holds a candle niche, one block of air in the wall. */
    static boolean isNiche(int row, int lateral) {
        if (row < FRONT_CORRIDOR || row >= PORTAL_ROW || lateral != left(row) - 1 && lateral != right(row) + 1) {
            return false;
        }
        if (isHall(row)) {
            return row >= FIRST_STAIR && row <= SECOND_STAIR + 1;
        }
        return !isPilasterRow(row);
    }

    /** Returns whether a column belongs to the solid pier between the hall's flights of stairs. */
    static boolean isPier(int row, int lateral) {
        return isStairs(row) && lateral >= -1 && lateral <= 2;
    }

    /** Returns whether a column holds air above its floor: the rooms, their niches and the portal's row. */
    static boolean isOpen(int row, int lateral) {
        return row >= 0 && row <= PORTAL_ROW && !isPier(row, lateral)
                && (lateral >= left(row) && lateral <= right(row) || isNiche(row, lateral));
    }

    /** Returns the height of an open column's floor block; the stairs stand on it. */
    static int floor(int row, int lateral) {
        if (isNiche(row, lateral)) {
            return (row < HALL ? 0 : UPPER_FLOOR) + NICHE_HEIGHT - 1;
        }
        return roomFloor(row);
    }

    /** Returns the height of a row's floor blocks outside its niches. */
    static int roomFloor(int row) {
        return row <= FIRST_STAIR ? 0 : row == SECOND_STAIR ? 1 : row < PORTAL_ROW ? UPPER_FLOOR : PORTAL_BASE;
    }

    /** Returns the height of an open column's highest air block. */
    static int airTop(int row, int lateral) {
        if (isNiche(row, lateral)) {
            return floor(row, lateral) + 1;
        }
        return roomTop(row);
    }

    /** Returns the height of a row's highest air block outside its niches. */
    static int roomTop(int row) {
        return row < HALL ? FRONT_TOP : row < ALCOVE_EDGE ? HALL_TOP : ALCOVE_TOP;
    }

    /** Returns whether a block belongs to the temple's air. */
    static boolean isAir(int row, int lateral, int height) {
        return isOpen(row, lateral) && height > floor(row, lateral) && height <= airTop(row, lateral);
    }

    /** Returns whether a row belongs to the hall. */
    static boolean isHall(int row) {
        return row >= HALL && row <= UPPER_HALL_END;
    }

    /** Returns whether a row holds the hall's flights of stairs. */
    static boolean isStairs(int row) {
        return row == FIRST_STAIR || row == SECOND_STAIR;
    }

    /** Returns whether a row holds the hall's flights of stairs or lies at their upper end. */
    static boolean isBesideStairs(int row) {
        return isStairs(row) || row == SECOND_STAIR + 1;
    }

    /** Returns the fixture in a block of the temple's air. */
    static int fixture(int row, int lateral, int height) {
        if (isNiche(row, lateral)) {
            return CANDLE;
        }
        if (row == ALCOVE_EDGE && height == ALCOVE_TOP) {
            return CEILING_STAIR;
        }
        boolean stairs = isStairs(row) || row == PORTAL_STEP;
        return stairs && height == floor(row, lateral) + 1 ? STAIR : NO_FIXTURE;
    }

    /** Returns whether a row may carry growth: not beside the barrier, on the landing or before the portal. */
    static boolean isOvergrown(int row) {
        return row > FRONT_CORRIDOR && row < ALCOVE_EDGE;
    }

    /** Returns whether a block of air holds the inscription: on the pier at eye level, straight ahead of the arrival. */
    static boolean isInscription(int row, int lateral, int height) {
        return row == INSCRIPTION_ROW && (lateral == 0 || lateral == 1)
                && (height == INSCRIPTION_HEIGHT || height == INSCRIPTION_HEIGHT + 1);
    }

    /** Returns whether a column is kept free for a chest: before the pier, out of sight from the portal. */
    static boolean isChestPlace(int row, int lateral) {
        return row == FIRST_STAIR - 1 && (lateral == 0 || lateral == 1);
    }
}
