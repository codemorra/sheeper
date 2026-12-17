package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class ArenaBoundaryTest {
    private static final double RADIUS = 30;
    private static final double CENTER = 100.5;
    /** The arena's floor and ceiling lie the ring's width inside the bounds. */
    private static final int BOTTOM = 40;
    private static final int CEILING = 100;
    private static final int FLOOR = BOTTOM + ArenaBoundary.WATER_RING;
    private static final int TOP = CEILING - ArenaBoundary.WATER_RING;
    private static final ArenaCave HALL = new ArenaCave(140, 60, 95, 150, 70, 105);

    private static ArenaBoundary ring(boolean waterRing) {
        double[] circle = new double[ArenaEdge.COEFFICIENTS];
        circle[0] = RADIUS;
        return new ArenaBoundary(0, 0, 200, 200, BOTTOM, CEILING, new ArenaEdge(CENTER, CENTER, circle), false, false,
                waterRing);
    }

    @Test
    void theRingIsMeasuredBeyondTheCircleBelowTheFloorAndAboveTheCeiling() {
        ArenaBoundary boundary = ring(true);
        double middle = (FLOOR + TOP) / 2.0;
        assertEquals(0, boundary.ringDepth(new Vec3(CENTER, middle, CENTER), null), 1e-9,
                "The arena's inside lies in no ring");
        assertEquals(7, boundary.ringDepth(new Vec3(CENTER + RADIUS + 7, middle, CENTER), null), 1e-9,
                "Beyond the circle the ring's depth is the distance from it");
        assertEquals(12, boundary.ringDepth(new Vec3(CENTER, FLOOR - 12, CENTER), null), 1e-9,
                "Below the floor the ring's depth is the distance below it");
        assertEquals(3, boundary.ringDepth(new Vec3(CENTER, TOP + 3, CENTER), null), 1e-9,
                "Above the ceiling the ring's depth is the distance above it");
        assertEquals(11, boundary.ringDepth(new Vec3(CENTER - RADIUS - 11, FLOOR - 4, CENTER), null), 1e-9,
                "Beyond the circle and below the floor the deeper of both counts");
    }

    @Test
    void thePortalHallAndArenasWithoutARingLieInNoRing() {
        Vec3 inHall = new Vec3(145, 65, CENTER);
        assertEquals(0, ring(true).ringDepth(inHall, HALL), 1e-9, "The portal hall lies outside the ring");
        assertEquals(145 - CENTER - RADIUS, ring(true).ringDepth(inHall, null), 1e-9,
                "Without its shelter the hall's point lies in the ring");
        assertEquals(0, ring(false).ringDepth(new Vec3(CENTER, FLOOR - 12, CENTER), null), 1e-9,
                "An arena without a ring of water lies in no ring");
    }

    @Test
    void aRingOfWaterSetsNoSideBound() {
        assertEquals(false, ring(true).hasSideBound(), "The ring's barriers bound the sides, not an invisible wall");
        assertEquals(true, ring(false).hasSideBound(), "An edge without void or ring keeps its side bound");
    }
}
