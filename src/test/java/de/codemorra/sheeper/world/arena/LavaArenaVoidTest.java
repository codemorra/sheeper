package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/** The void layouts' safety: the lava void and the lightning void, which shares its edge, rock and debris. */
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
        for (ValleySamples.Sample sample : ValleySamples.VOIDS) {
            samples.add(new Sample(sample.layout(), sample.area(), "lightning " + sample.description()));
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
    void floatingDebrisStaysOutOfReachAndCatchesNoFall() {
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            LavaArenaDebris debris = layout.debris();
            int width = layout.width();
            boolean[][] solid = new boolean[width][width];
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    solid[x][z] = layout.shape().contains(x, z) && !layout.isVoidColumn(x, z);
                }
            }
            float[][] plateau = LavaArenaLayout.distanceToNearest(solid, true);
            int columns = 0;
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    if (!debris.isColumn(x, z)) {
                        continue;
                    }
                    columns++;
                    String at = " at " + x + "," + z + ": " + sample.description();
                    // Above the plateau out of reach above the ceiling; beside it apart from the edge and never
                    // below its height, so nobody falling or knocked over the edge lands on a rock.
                    int lowestAllowed = solid[x][z] ? ArenaBoundary.CEILING + 1 : LavaArenaLayout.FLOOR + 2;
                    if (!solid[x][z]) {
                        assertTrue(plateau[x][z] >= LavaArenaDebris.EDGE_GAP, "Debris too close to the edge" + at);
                    }
                    for (int y = 0; y < lowestAllowed; y++) {
                        assertFalse(debris.isRock(x, y, z), "Debris too low at y " + y + at);
                    }
                }
            }
            assertTrue(columns > 0, "No floating debris: " + sample.description());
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
    void thePlateauKeepsSolidLayersBelowItsGroundAndLava() {
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (!layout.isInterior(x, z) || layout.isVoidColumn(x, z)) {
                        continue;
                    }
                    int bottom = layout.bottomAt(x, z);
                    assertTrue(bottom == 0 || layout.groundAt(x, z) - bottom >= LavaArenaLayout.UNDERSIDE_COVER,
                            "Too thin below the ground at " + x + "," + z + ": " + sample.description());
                }
            }
        }
    }
}
