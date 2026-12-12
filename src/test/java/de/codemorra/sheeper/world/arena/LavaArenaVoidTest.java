package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import org.junit.jupiter.api.Test;

class LavaArenaVoidTest {
    private static final int[] AREAS = { ArenaSizeLimits.MIN_AREA, 10000, ArenaSizeLimits.MAX_AREA };
    private static final long[] SEEDS = { 0, 7, Long.MIN_VALUE };
    private static final LavaTerrain TERRAIN = new LavaTerrain(20, 30, true, true, true, 0);

    private record Sample(LavaArenaLayout layout, int area, String description) {
    }

    /** Built once: generating the layouts takes far longer than checking them. */
    private static final List<Sample> SAMPLES = buildSamples();

    private static List<Sample> buildSamples() {
        List<Sample> samples = new ArrayList<>();
        for (int area : AREAS) {
            for (long seed : SEEDS) {
                samples.add(new Sample(new LavaArenaLayout(LavaArenaVariant.VOID, area, TERRAIN, seed), area,
                        "area " + area + ", seed " + seed));
            }
        }
        return samples;
    }

    @Test
    void thePlateauMatchesTheTargetAreaAndFitsTheSlot() {
        for (Sample sample : SAMPLES) {
            ArenaShape shape = sample.layout().shape();
            assertTrue(Math.abs(shape.area() - sample.area()) <= sample.area() / 10,
                    "Interior area " + shape.area() + " off the target: " + sample.description());
            assertTrue(shape.center() <= ArenaShape.MAX_HALF_SPAN, "Footprint too wide: " + sample.description());
        }
    }

    @Test
    void aWalkableWayLeadsFromTheFloatingRockOverTheArchOntoThePlateau() {
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            int width = layout.width();
            assertTrue(layout.shape().distanceToRim(layout.arrivalX(), layout.arrivalZ()) < -ArenaShape.CRUMBLE_WIDTH,
                    "The arrival must lie in the rock beyond the plateau's edge: " + sample.description());
            boolean[][] visited = new boolean[width][width];
            ArrayDeque<int[]> queue = new ArrayDeque<>();
            queue.add(new int[] { layout.arrivalX(), layout.arrivalZ() });
            visited[layout.arrivalX()][layout.arrivalZ()] = true;
            boolean reached = false;
            while (!queue.isEmpty() && !reached) {
                int[] at = queue.removeFirst();
                for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                    int nx = at[0] + step[0];
                    int nz = at[1] + step[1];
                    if (!layout.isWalkableZone(nx, nz) || visited[nx][nz]
                            || Math.abs(layout.surfaceAt(nx, nz) - layout.surfaceAt(at[0], at[1])) > 1) {
                        continue;
                    }
                    visited[nx][nz] = true;
                    reached |= layout.entranceAt(nx, nz) == LavaArenaEntrance.OPEN && layout.isInterior(nx, nz);
                    queue.add(new int[] { nx, nz });
                }
            }
            assertTrue(reached, "A walkable way must lead from the arrival to the plateau: " + sample.description());
        }
    }

    @Test
    void mobsKeepToThePlateauAndTheVoidNeverReachesIntoIt() {
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            int voidColumns = 0;
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    String at = " at " + x + "," + z + ": " + sample.description();
                    if (layout.isVoidColumn(x, z)) {
                        voidColumns++;
                        assertFalse(layout.holdsMobs(x, z), "Mobs must not walk over the void" + at);
                        assertFalse(layout.isInterior(x, z), "The void must not reach into the plateau" + at);
                        assertFalse(layout.isWalkableZone(x, z), "The void is no walkable ground" + at);
                    }
                    byte kind = layout.entranceAt(x, z);
                    if (kind != LavaArenaEntrance.OPEN && kind != LavaArenaEntrance.APRON) {
                        assertFalse(layout.holdsMobs(x, z) && layout.shape().distanceToRim(x, z) < 0,
                                "Mobs must not enter the arch or the rock" + at);
                    }
                }
            }
            assertTrue(voidColumns > 0, "The plateau must border the void: " + sample.description());
        }
    }

    @Test
    void theRailingOverTheVoidHasNoGaps() {
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (layout.shape().distanceToRim(x, z) < 0) {
                        assertTrue(layout.entranceAt(x, z) != LavaArenaEntrance.RAIL_GAP,
                                "A gap in the railing over the void at " + x + "," + z + ": " + sample.description());
                    }
                }
            }
        }
    }

    @Test
    void thePlateauHangsInJaggedPointsAndKeepsItsGroundCovered() {
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            int lowest = Integer.MAX_VALUE;
            int highest = Integer.MIN_VALUE;
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (!layout.isInterior(x, z) || layout.isVoidColumn(x, z)) {
                        continue;
                    }
                    int bottom = layout.bottomAt(x, z);
                    lowest = Math.min(lowest, bottom);
                    highest = Math.max(highest, bottom);
                    assertTrue(bottom == 0 || layout.groundAt(x, z) - bottom >= LavaArenaLayout.UNDERSIDE_COVER,
                            "Too thin below the ground at " + x + "," + z + ": " + sample.description());
                }
            }
            assertEquals(0, lowest, "Points must hang down to the origin: " + sample.description());
            assertTrue(highest - lowest >= 5, "The underside must not be flat: " + sample.description());
        }
    }

    @Test
    void noBlockOfTheCrumblingEdgeStandsBehindAHole() {
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            ArenaShape shape = layout.shape();
            for (int x = 2; x < layout.width() - 2; x++) {
                for (int z = 2; z < layout.width() - 2; z++) {
                    float rim = shape.distanceToRim(x, z);
                    if (rim >= 0 || rim < -ArenaShape.CRUMBLE_WIDTH - 2 || shape.isInBulge(x, z)
                            || !shape.contains(x, z) || layout.isVoidColumn(x, z)) {
                        continue;
                    }
                    int[] in = layout.innermostNeighbor(x, z);
                    // The ledge under the rock arch's railing hangs beside the arch, not on the plateau.
                    if (layout.isVoidColumn(in[0], in[1]) && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN
                            && !besideRailing(layout, x, z)) {
                        fail("A block of the edge stands behind a hole at " + x + "," + z + ": "
                                + sample.description());
                    }
                }
            }
        }
    }

    private static boolean besideRailing(LavaArenaLayout layout, int x, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                byte kind = layout.entranceAt(x + dx, z + dz);
                if (kind == LavaArenaEntrance.RAIL || kind == LavaArenaEntrance.RAIL_GAP) {
                    return true;
                }
            }
        }
        return false;
    }

    @Test
    void theVoidBoundaryHasNoSideBoundAndAnOpenBottom() {
        LavaArenaLayout layout = SAMPLES.get(0).layout();
        BlockPos origin = new BlockPos(1000, 96, -2000);
        ArenaEdge edge = layout.shape().edge().moved(origin.getX(), origin.getZ());
        LavaArenaBoundary boundary = LavaArenaBoundary.of(origin, new Vec3i(layout.width(), 80, layout.width()),
                edge, true, false);
        assertFalse(boundary.hasSideBound());
        assertEquals(LavaArenaBoundary.OPEN_BOTTOM, boundary.bottom());
        assertEquals(origin.getY(), boundary.originY());
        assertTrue(boundary.withinSide(origin.getX() - 500, origin.getZ() - 500),
                "Without a side bound every column lies within the side");
    }
}
