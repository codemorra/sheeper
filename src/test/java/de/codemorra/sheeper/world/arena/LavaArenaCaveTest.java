package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Checks the cave layout's ceiling and wall, and that the portal cave lies within the wall in every walled layout. */
class LavaArenaCaveTest {
    private static final int[] AREAS = { ArenaSizeLimits.MIN_AREA, 10000, ArenaSizeLimits.MAX_AREA };
    private static final long[] SEEDS = { 0, 7 };
    private static final LavaTerrain TERRAIN = new LavaTerrain(20, 30, true, true, true, 0);
    /** Once left walkable floor beside the portal cave, whose rock stood out of it as a block. */
    private static final long OPEN_BESIDE_CAVE = 4812858241443609773L;

    private record Sample(LavaArenaLayout layout, String description) {
    }

    /** Built once: generating the layouts takes far longer than checking them. */
    private static final List<Sample> CAVES = buildCaves();

    private static List<Sample> buildCaves() {
        List<Sample> samples = new ArrayList<>();
        for (int area : AREAS) {
            for (long seed : SEEDS) {
                samples.add(new Sample(new LavaArenaLayout(LavaArenaVariant.CAVE, area, TERRAIN, seed),
                        "area " + area + ", seed " + seed));
            }
        }
        samples.add(new Sample(new LavaArenaLayout(LavaArenaVariant.CAVE, 10000, TERRAIN, OPEN_BESIDE_CAVE),
                "arena code " + OPEN_BESIDE_CAVE + "@10000"));
        return samples;
    }

    @Test
    void lavafallsFromTheCeilingPourOnlyIntoLakesRiversAndPools() {
        for (Sample sample : CAVES) {
            LavaArenaLayout layout = sample.layout();
            LavaArenaCeiling ceiling = layout.ceiling();
            int falls = 0;
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    int bottom = fallBottom(ceiling, x, z);
                    if (bottom < 0) {
                        continue;
                    }
                    falls++;
                    String at = " at " + x + "," + z + ": " + sample.description();
                    int top = bottom;
                    while (ceiling.isFall(x, top + 1, z)) {
                        top++;
                    }
                    boolean intoLake = layout.isLava(x, z) && layout.isInterior(x, z) && !layout.isSea(x, z)
                            && !layout.forms().isPuddle(x, z) && layout.lavaTopAt(x, z) == bottom - 1;
                    assertTrue(intoLake || ceiling.isPool(x, bottom - 1, z),
                            "A lavafall from the ceiling must end in a lake, a river or a pool" + at);
                    for (int y = bottom; y <= top; y++) {
                        assertTrue(!ceiling.isRock(x, y, z), "A lavafall must pour through an opening" + at);
                    }
                    assertTrue(besidePool(ceiling, x, top, z), "A lavafall must spring from a pool" + at);
                }
            }
            assertTrue(falls > 0, "No lavafall from the ceiling: " + sample.description());
        }
    }

    @Test
    void walkableGroundKeepsRoomToJumpBelowTheCeiling() {
        for (Sample sample : CAVES) {
            LavaArenaLayout layout = sample.layout();
            for (int x = 1; x < layout.width() - 1; x++) {
                for (int z = 1; z < layout.width() - 1; z++) {
                    if (!layout.isWalkableZone(x, z)) {
                        continue;
                    }
                    int surface = layout.surfaceAt(x, z);
                    // A body at the column's edge reaches over its neighbors, except into rock formations.
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            int nx = x + dx;
                            int nz = z + dz;
                            if (layout.rocks().isBase(nx, nz)) {
                                continue;
                            }
                            for (int y = Math.max(surface, layout.groundAt(nx, nz)) + 1;
                                    y <= surface + LavaArenaCeiling.HEADROOM; y++) {
                                if (blocksJump(layout, nx, y, nz)) {
                                    fail("No room to jump at " + x + "," + z + ", blocked at " + nx + "," + y + ","
                                            + nz + ": " + sample.description());
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    void theCeilingClosesTheCaveAndReachesTheCeilingPlaneOutsideItsOpenings() {
        for (Sample sample : CAVES) {
            LavaArenaLayout layout = sample.layout();
            LavaArenaCeiling ceiling = layout.ceiling();
            int openings = 0;
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (!layout.shape().contains(x, z)) {
                        continue;
                    }
                    String at = " at " + x + "," + z + ": " + sample.description();
                    assertTrue(ceiling.isRock(x, LavaArenaLayout.HEIGHT - 1, z), "Open to the sky" + at);
                    if (ceiling.isOpening(x, z)) {
                        openings++;
                    } else if (layout.groundAt(x, z) < LavaArenaBoundary.CEILING) {
                        assertTrue(ceiling.isRock(x, LavaArenaBoundary.CEILING, z),
                                "The lowest layer must reach the ceiling plane outside its openings" + at);
                    }
                }
            }
            assertTrue(openings > 0, "No opening in the ceiling: " + sample.description());
        }
    }

    @Test
    void rockSpiresAndBasaltGroupsReachUpIntoTheCeiling() {
        for (Sample sample : CAVES) {
            LavaArenaLayout layout = sample.layout();
            LavaArenaRocks rocks = layout.rocks();
            boolean[][] seen = new boolean[layout.width()][layout.width()];
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    byte kind = rocks.baseAt(x, z);
                    if (seen[x][z] || kind != LavaArenaRocks.SPIRE && kind != LavaArenaRocks.BASALT) {
                        continue;
                    }
                    int[] peak = peak(layout, seen, x, z, kind);
                    LavaArenaCeiling ceiling = layout.ceiling();
                    assertTrue(ceiling.isMerged(peak[0], peak[1])
                            || ceiling.underside(peak[0], peak[1]) == rocks.topAt(peak[0], peak[1]) + 1,
                            "A formation's highest column must meet the ceiling at " + peak[0] + "," + peak[1] + ": "
                                    + sample.description());
                }
            }
        }
    }

    @Test
    void theWallLeavesNoRoomBehindItWithinTheSideBoundAndOpensIntoBays() {
        for (Sample sample : CAVES) {
            LavaArenaLayout layout = sample.layout();
            ArenaShape shape = layout.shape();
            int center = shape.center();
            int sea = 0;
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    sea += layout.isSea(x, z) ? 1 : 0;
                    if (!shape.edge().contains(x - center, z - center, ArenaEdge.BOUND_BEYOND_FOG)
                            || shape.isInBulge(x, z) || layout.entranceAt(x, z) != LavaArenaEntrance.OPEN
                            || shape.caveWallDepth(x, z) <= layout.footWidth(x, z) + LavaArenaLayout.WALL_WIDTH) {
                        continue;
                    }
                    // A body standing on the ground there would reach through the ceiling plane or the rock.
                    assertTrue(layout.ceiling().isMerged(x, z)
                            || Math.max(layout.groundAt(x, z), layout.lavaTopAt(x, z)) >= LavaArenaBoundary.CEILING - 1,
                            "Room to stand behind the wall at " + x + "," + z + ": " + sample.description());
                }
            }
            assertTrue(sea > 0, "The wall must open into bays of lava sea: " + sample.description());
        }
    }

    @Test
    void thePortalCaveLiesWithinTheWallAndItsPassageKeepsRoomToJump() {
        List<Sample> walled = new ArrayList<>(CAVES);
        for (LavaArenaVariant variant : new LavaArenaVariant[] { LavaArenaVariant.MOUNTAINS, LavaArenaVariant.ISLAND }) {
            walled.add(new Sample(new LavaArenaLayout(variant, 10000, TERRAIN, OPEN_BESIDE_CAVE),
                    variant + ", arena code " + OPEN_BESIDE_CAVE + "@10000"));
            walled.add(new Sample(new LavaArenaLayout(variant, ArenaSizeLimits.MIN_AREA, TERRAIN, 7),
                    variant + ", area " + ArenaSizeLimits.MIN_AREA + ", seed 7"));
        }
        int[][] steps = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        for (Sample sample : walled) {
            LavaArenaLayout layout = sample.layout();
            for (int x = 1; x < layout.width() - 1; x++) {
                for (int z = 1; z < layout.width() - 1; z++) {
                    String at = " at " + x + "," + z + ": " + sample.description();
                    byte kind = layout.entranceAt(x, z);
                    if (kind == LavaArenaEntrance.CAVE || kind == LavaArenaEntrance.CAVE_ROCK) {
                        for (int[] step : steps) {
                            int nx = x + step[0];
                            int nz = z + step[1];
                            assertTrue(layout.entranceAt(nx, nz) != LavaArenaEntrance.OPEN
                                    || !layout.isWalkableZone(nx, nz), "Walkable floor beside the portal cave" + at);
                        }
                    }
                    if (layout.passageBottom(x, z) != 0 && layout.isWalkableZone(x, z)) {
                        assertTrue(layout.passageBottom(x, z) >= layout.surfaceAt(x, z) + 1
                                + LavaArenaCeiling.HEADROOM, "No room to jump in the stairway's passage" + at);
                    }
                }
            }
        }
    }

    /** Returns the y of the lowest block of a ceiling lavafall at a column, or -1 for none. */
    private static int fallBottom(LavaArenaCeiling ceiling, int x, int z) {
        for (int y = 0; y < LavaArenaLayout.HEIGHT; y++) {
            if (ceiling.isFall(x, y, z)) {
                return y;
            }
        }
        return -1;
    }

    private static boolean besidePool(LavaArenaCeiling ceiling, int x, int y, int z) {
        return ceiling.isPool(x + 1, y, z) || ceiling.isPool(x - 1, y, z) || ceiling.isPool(x, y, z + 1)
                || ceiling.isPool(x, y, z - 1);
    }

    /**
     * Returns whether a block above a column's ground stops a jump: ceiling rock, a stalactite or a passage's roof. The
     * lava of a lavafall from the wall comes first, as the template places it.
     */
    private static boolean blocksJump(LavaArenaLayout layout, int x, int y, int z) {
        if (layout.falls().isFall(x, z) && y <= layout.falls().top(x, z)) {
            return false;
        }
        LavaArenaCeiling ceiling = layout.ceiling();
        int underside = ceiling.underside(x, z);
        return ceiling.isRock(x, y, z) || layout.isPassageRoof(x, y, z)
                || y < underside && y >= underside - ceiling.stalactiteLength(x, z);
    }

    /** Collects a formation like the ceiling does, columns up to two blocks apart, and returns its highest column. */
    private static int[] peak(LavaArenaLayout layout, boolean[][] seen, int x, int z, byte kind) {
        LavaArenaRocks rocks = layout.rocks();
        int[] peak = { x, z };
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[] { x, z });
        seen[x][z] = true;
        while (!queue.isEmpty()) {
            int[] at = queue.removeFirst();
            if (rocks.topAt(at[0], at[1]) > rocks.topAt(peak[0], peak[1])) {
                peak = at;
            }
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    int nx = at[0] + dx;
                    int nz = at[1] + dz;
                    if (nx >= 0 && nz >= 0 && nx < layout.width() && nz < layout.width() && !seen[nx][nz]
                            && rocks.baseAt(nx, nz) == kind) {
                        seen[nx][nz] = true;
                        queue.add(new int[] { nx, nz });
                    }
                }
            }
        }
        return peak;
    }
}
