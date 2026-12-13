package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Checks the cave layout's ceiling and wall, and the room to jump in the stairway's passage of every walled layout. */
class LavaArenaCaveTest {
    private static final int[] AREAS = { ArenaSizeLimits.MIN_AREA, 10000, ArenaSizeLimits.MAX_AREA };
    private static final long[] SEEDS = { 0, 7 };
    private static final LavaTerrain TERRAIN = new LavaTerrain(20, 30, true, true, true, 0);
    /** A seed whose mountains lead the stairway sideways through the rock under a passage roof. */
    private static final long SIDEWAYS_STAIRWAY = 4812858241443609773L;
    /** Once left a piece of the passage roof floating above the island's sideways stairway, where it had descended. */
    private static final long LOOSE_PASSAGE_ROOF = 6821679636155788814L;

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

    /** The caves and further walled layouts whose stairway runs sideways under a passage roof. */
    private static final List<Sample> WALLED = buildWalled();

    private static List<Sample> buildWalled() {
        List<Sample> walled = new ArrayList<>(CAVES);
        walled.add(new Sample(new LavaArenaLayout(LavaArenaVariant.MOUNTAINS, 10000, TERRAIN, SIDEWAYS_STAIRWAY),
                "mountains, arena code " + SIDEWAYS_STAIRWAY + "@10000"));
        walled.add(new Sample(new LavaArenaLayout(LavaArenaVariant.ISLAND, 10000,
                new LavaTerrain(5, 15, true, true, true, 250), LOOSE_PASSAGE_ROOF),
                "island, arena code " + LOOSE_PASSAGE_ROOF + "@10000"));
        return walled;
    }

    @Test
    void theStairwaysPassageRoofHangsFromTheMountain() {
        int[][] steps = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        for (Sample sample : WALLED) {
            LavaArenaLayout layout = sample.layout();
            int width = layout.width();
            boolean[][] seen = new boolean[width][width];
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    if (layout.passageBottom(x, z) == 0 || seen[x][z]) {
                        continue;
                    }
                    // Walks the piece of roof this column belongs to, looking for rock beside it up to its roof.
                    List<int[]> open = new ArrayList<>(List.of(new int[] { x, z }));
                    seen[x][z] = true;
                    boolean anchored = false;
                    while (!open.isEmpty()) {
                        int[] column = open.remove(open.size() - 1);
                        for (int[] step : steps) {
                            int nx = column[0] + step[0];
                            int nz = column[1] + step[1];
                            if (layout.passageBottom(nx, nz) != 0) {
                                if (!seen[nx][nz]) {
                                    seen[nx][nz] = true;
                                    open.add(new int[] { nx, nz });
                                }
                            } else if (layout.groundAt(nx, nz) >= layout.passageBottom(column[0], column[1])) {
                                anchored = true;
                            }
                        }
                    }
                    assertTrue(anchored, "A piece of the passage roof floats free of the mountain at " + x + "," + z
                            + ": " + sample.description());
                }
            }
        }
    }

    @Test
    void theStairwaysPassageKeepsRoomToJump() {
        int roofed = 0;
        for (Sample sample : WALLED) {
            LavaArenaLayout layout = sample.layout();
            for (int x = 1; x < layout.width() - 1; x++) {
                for (int z = 1; z < layout.width() - 1; z++) {
                    if (layout.passageBottom(x, z) != 0 && layout.isWalkableZone(x, z)) {
                        roofed++;
                        assertTrue(layout.passageBottom(x, z) >= layout.surfaceAt(x, z) + 1
                                + LavaArenaCeiling.HEADROOM, "No room to jump in the stairway's passage at " + x + ","
                                        + z + ": " + sample.description());
                    }
                }
            }
        }
        assertTrue(roofed > 0, "No sample leads its stairway under a passage roof");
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
}
