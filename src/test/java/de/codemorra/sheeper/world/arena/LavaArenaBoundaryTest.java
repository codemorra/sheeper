package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

class LavaArenaBoundaryTest {
    private static final int[] AREAS = { ArenaSizeLimits.MIN_AREA, 10000, ArenaSizeLimits.MAX_AREA };
    private static final long[] SEEDS = { 0, 7, -1, Long.MIN_VALUE, "Vulkan".hashCode() };
    /** Standing eye height of a player below the top of the body. */
    private static final double EYE_BELOW_HEAD = 0.18;

    private interface Check {
        void run(LavaArenaLayout layout, String description);
    }

    private static void forEachArena(Check check) {
        for (int area : AREAS) {
            for (long seed : SEEDS) {
                check.run(new LavaArenaLayout(LavaArenaVariant.MOUNTAINS, area, LavaTerrain.craterOnly(10), seed), "area " + area + ", seed " + seed);
            }
        }
    }

    @Test
    void theCrestRingClosesTheArenaBelowTheCeilingAndHidesTheOutside() {
        forEachArena((layout, description) -> {
            int crestFrom = LavaArenaLayout.FOOT_WIDTH + LavaArenaLayout.WALL_WIDTH;
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    // The stairway may cut a notch into the crest, which the crest beyond it still closes.
                    if (layout.shape().contains(x, z) && layout.mountainDepth(x, z) >= crestFrom
                            && !LavaArenaLayoutTest.isWayColumn(layout, x, z)) {
                        // No body fits above the crest, and its top face rises two blocks above the highest eye.
                        assertTrue(layout.groundAt(x, z) + 1 >= LavaArenaBoundary.CEILING - EYE_BELOW_HEAD + 2,
                                "Crest too low for the ceiling at " + x + "," + z + ": " + description);
                    }
                }
            }
        });
    }

    @Test
    void aJumpFromTheWalkableGroundStaysBelowTheCeiling() {
        forEachArena((layout, description) -> {
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (layout.isWalkableZone(x, z)) {
                        // Feet on the top face, a 1.8 block body and a jump of about 1.25 blocks.
                        assertTrue(layout.surfaceAt(x, z) + 1 + 1.8 + 1.25 <= LavaArenaBoundary.CEILING,
                                "Walkable ground reaches the ceiling at " + x + "," + z + ": " + description);
                    }
                }
            }
        });
    }

    @Test
    void thePlanesCoverTheFootprintAndLeaveRoomOnlyBetweenThem() {
        BlockPos origin = new BlockPos(2048, 64, -3072);
        LavaArenaBoundary boundary = LavaArenaBoundary.of(origin, new Vec3i(201, LavaArenaTemplate.HEIGHT, 201), null, false, false);
        assertEquals(origin.getY() + 1, boundary.bottom());
        assertEquals(origin.getY() + LavaArenaLayout.FLOOR + 24, boundary.ceiling());
        assertTrue(boundary.covers(2048, -3072) && boundary.covers(2248.9, -2871.1));
        assertFalse(boundary.covers(2047.9, -3000) || boundary.covers(2249, -3000) || boundary.covers(2100, -2871));

        double ceiling = boundary.ceiling();
        assertTrue(boundary.containsHeight(body(ceiling - 1.8)), "A body touching the ceiling fits");
        assertFalse(boundary.containsHeight(body(ceiling - 1.7)), "A head above the ceiling does not fit");
        assertTrue(boundary.containsHeight(body(boundary.bottom())), "Feet on the bedrock fit");
        assertFalse(boundary.containsHeight(body(boundary.bottom() - 0.1)), "Feet in the bedrock do not fit");
    }

    private static AABB body(double feet) {
        return new AABB(2100.2, feet, -3000.8, 2100.8, feet + 1.8, -3000.2);
    }
}
