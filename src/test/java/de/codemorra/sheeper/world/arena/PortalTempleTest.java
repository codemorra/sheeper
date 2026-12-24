package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Checks a portal temple's damage over many seeds: it may neither break the way nor open the temple's rock. */
class PortalTempleTest {
    private static final int SEEDS = 500;
    /** Lateral positions and heights beyond every room, so damage outside the plan shows as well. */
    private static final int LEFT = -8;
    private static final int RIGHT = 9;
    private static final int LOWEST = -1;
    private static final int HIGHEST = 9;
    /** The rows of the barrier's end, and from the landing on. */
    private static final int BARRIER_END = 2;
    private static final int LANDING = 23;
    private static final int[][] SIDES = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 },
            { 0, 0, -1 } };

    /** The rows beside the barrier, the landing, the aisle of both corridors, the chest's place and one flight. */
    @Test
    void theWayBetweenBarrierAndPortalStaysWhole() {
        for (long seed = 0; seed < SEEDS; seed++) {
            PortalTempleDecay decay = decay(seed);
            boolean leftFlight = true;
            boolean rightFlight = true;
            for (int row = 0; row < PortalTemple.PORTAL_ROW; row++) {
                for (int lateral = PortalTemple.left(row); lateral <= PortalTemple.right(row); lateral++) {
                    boolean whole = !PortalTemple.isOpen(row, lateral) || isWhole(decay, row, lateral);
                    if (PortalTemple.isHall(row)) {
                        leftFlight &= whole || lateral >= 0;
                        rightFlight &= whole || lateral < 0;
                    }
                    boolean kept = row <= BARRIER_END || row >= LANDING || lateral == 0 || lateral == 1;
                    assertTrue(whole || !kept, "Damage on the way in row " + row + " at " + lateral + ", seed " + seed);
                }
            }
            assertTrue(leftFlight || rightFlight, "Both halves of the hall are damaged, seed " + seed);
        }
    }

    /**
     * Otherwise players would fall into a pit, water would run in or show behind the temple, or the inscription on the
     * pier would lose its wall.
     */
    @Test
    void holesLieInTheTemplesOwnRockAndNoFloorBlockIsMissing() {
        for (long seed = 0; seed < SEEDS; seed++) {
            PortalTempleDecay decay = decay(seed);
            for (int row = 0; row <= PortalTemple.PORTAL_ROW; row++) {
                for (int lateral = LEFT; lateral <= RIGHT; lateral++) {
                    for (int height = LOWEST; height <= HIGHEST; height++) {
                        if (!decay.isGap(row, lateral, height)) {
                            continue;
                        }
                        String at = " in row " + row + " at " + lateral + ", height " + height + ", seed " + seed;
                        assertTrue(row > BARRIER_END && row < LANDING, "Damage beside the barrier or the portal" + at);
                        assertTrue(!PortalTemple.isPier(row, lateral), "A hole in the pier" + at);
                        if (isRoom(row, lateral) && height <= PortalTemple.roomFloor(row)) {
                            assertEquals(PortalTemple.roomFloor(row), height, "A hole below the floor" + at);
                            byte rest = decay.rubble(row, lateral, height);
                            assertTrue(rest == PortalTempleDecay.SLAB || rest >= PortalTempleDecay.STAIR,
                                    "A floor block is missing" + at);
                        }
                        for (int[] side : SIDES) {
                            int r = row + side[0];
                            int l = lateral + side[1];
                            assertTrue(PortalTemple.isOpen(r, l) || isRock(r, l), "A hole leaves the rock" + at);
                        }
                    }
                }
            }
        }
    }

    /** Returns whether a column has its whole floor and nothing in its air up to the ceiling. */
    private static boolean isWhole(PortalTempleDecay decay, int row, int lateral) {
        for (int height = LOWEST; height <= PortalTemple.roomTop(row); height++) {
            if (decay.isGap(row, lateral, height)
                    || decay.rubble(row, lateral, height) != PortalTempleDecay.NOTHING) {
                return false;
            }
        }
        return true;
    }

    private static boolean isRoom(int row, int lateral) {
        return PortalTemple.isOpen(row, lateral) && !PortalTemple.isNiche(row, lateral);
    }

    private static PortalTempleDecay decay(long seed) {
        return new PortalTempleDecay(seed, PortalTempleTest::isRock);
    }

    /** Rock only one block thick around the front corridor's niches and two around the hall, the least there is. */
    private static boolean isRock(int row, int lateral) {
        int reach = row < 9 ? 4 : 6;
        return !PortalTemple.isOpen(row, lateral) && row >= 0 && lateral >= -reach && lateral <= 1 + reach;
    }
}
