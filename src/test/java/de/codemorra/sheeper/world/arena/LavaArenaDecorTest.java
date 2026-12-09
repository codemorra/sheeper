package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import de.codemorra.sheeper.world.arena.LavaArenaSamples.Sample;

class LavaArenaDecorTest {
    private static final List<Sample> SAMPLES = LavaArenaSamples.ALL;
    private static final int[][] SIDES = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };

    @Test
    void stalagmitesStandOnOpenFloorAwayFromLavaBridgesAndTheEntrance() {
        int stalagmites = 0;
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            LavaArenaDecor decor = layout.decor();
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (decor.coverAt(x, z) != LavaArenaDecor.STALAGMITE) {
                        continue;
                    }
                    stalagmites++;
                    String where = " at " + x + "," + z + ": " + sample.description();
                    assertTrue(decor.isObstacle(x, z) && !layout.isWalkableZone(x, z),
                            "A stalagmite must count as an obstacle" + where);
                    assertTrue(layout.isInterior(x, z) && layout.isPlainFloor(x, z),
                            "A stalagmite must stand on open floor" + where);
                    int height = decor.stalagmiteHeight(x, z);
                    assertTrue(height >= 1 && height <= LavaArenaDecor.MAX_STALAGMITE,
                            "Stalagmite " + height + " high" + where);
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            int nx = x + dx;
                            int nz = z + dz;
                            assertFalse(layout.isLava(nx, nz) || layout.forms().isBridge(nx, nz)
                                    || layout.entranceAt(nx, nz) != LavaArenaEntrance.OPEN,
                                    "A stalagmite must not touch lava, a bridge or the entrance" + where);
                        }
                    }
                }
            }
        }
        assertTrue(stalagmites > 0, "No sample holds a stalagmite");
    }

    @Test
    void dipsAndBumpsKeepTheLavaExitsFlush() {
        int dips = 0;
        int bumps = 0;
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            LavaArenaDecor decor = layout.decor();
            for (int x = 1; x < layout.width() - 1; x++) {
                for (int z = 1; z < layout.width() - 1; z++) {
                    boolean dip = decor.floorAt(x, z) == LavaArenaDecor.DIP;
                    boolean bump = decor.coverAt(x, z) == LavaArenaDecor.BUMP;
                    if (!dip && !bump) {
                        continue;
                    }
                    dips += dip ? 1 : 0;
                    bumps += bump ? 1 : 0;
                    String where = " at " + x + "," + z + ": " + sample.description();
                    assertTrue(layout.isWalkableZone(x, z) && layout.isPlainFloor(x, z),
                            "Uneven ground must lie on open floor" + where);
                    for (int[] side : SIDES) {
                        assertFalse(layout.isLava(x + side[0], z + side[1]), "Uneven ground beside lava" + where);
                    }
                }
            }
        }
        assertTrue(dips > 0 && bumps > 0, "Dips " + dips + " and bumps " + bumps + " must both occur");
    }

    @Test
    void deadBushesGrowOnDirt() {
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            LavaArenaDecor decor = layout.decor();
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (decor.coverAt(x, z) == LavaArenaDecor.DEAD_BUSH) {
                        assertEquals(LavaArenaDecor.DIRT, decor.floorAt(x, z),
                                "Dead bush without dirt at " + x + "," + z + ": " + sample.description());
                    }
                }
            }
        }
    }

    @Test
    void glowCracksStayInUnwalkableWallsWithoutATopFace() {
        int glowing = 0;
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            LavaArenaDecor decor = layout.decor();
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (!layout.shape().contains(x, z) || layout.mountainDepth(x, z) == 0) {
                        continue;
                    }
                    for (int y = 0; y < LavaArenaLayout.HEIGHT; y++) {
                        if (!decor.isGlowCrack(x, y, z)) {
                            continue;
                        }
                        glowing++;
                        String where = " at " + x + "," + y + "," + z + ": " + sample.description();
                        assertFalse(layout.isWalkableZone(x, z), "Magma in a walkable column" + where);
                        assertTrue(layout.mountainDepth(x, z) > layout.footWidth(x, z) + 1,
                                "Magma on the foot slope" + where);
                        assertTrue(y < layout.groundAt(x, z), "Magma with an open top face" + where);
                        assertTrue(y >= LavaArenaLayout.FLOOR + 4, "Magma too close to the floor" + where);
                    }
                }
            }
        }
        assertTrue(glowing > 0, "No sample holds a glowing crack");
    }

    @Test
    void caveDecorationLeavesTheBarrierThePortalAndTheHeadroomFree() {
        int stalactites = 0;
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            LavaArenaDecor decor = layout.decor();
            LavaArenaEntrance cave = layout.entrance();
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (layout.entranceAt(x, z) != LavaArenaEntrance.CAVE) {
                        continue;
                    }
                    String where = " at " + x + "," + z + ": " + sample.description();
                    int top = cave.airTop(x, z);
                    for (int y = LavaArenaEntrance.CAVE_FLOOR + 1; y <= top; y++) {
                        boolean decorated = decor.isLichen(x, y, z) || decor.isHangingRoots(x, y, z);
                        if (cave.isNearBarrier(x, z) || cave.portalAt(x, y, z) != LavaArenaEntrance.NO_PORTAL) {
                            assertFalse(decorated, "Decoration in or beside the barrier or the portal at height " + y
                                    + where);
                        }
                    }
                    if (cave.isNearBarrier(x, z)) {
                        assertEquals(LavaArenaDecor.NONE, decor.coverAt(x, z), "A plant beside the barrier" + where);
                        assertEquals(0, decor.stalactiteLength(x, z), "A stalactite beside the barrier" + where);
                    }
                    int length = decor.stalactiteLength(x, z);
                    if (length == 0) {
                        continue;
                    }
                    stalactites++;
                    assertTrue(top - length >= LavaArenaEntrance.CAVE_FLOOR + 2,
                            "A stalactite leaves less than two blocks of headroom" + where);
                    // The lava that makes it drip lies two above its root and must stay hidden in rock.
                    int lava = top + 2;
                    for (int[] side : SIDES) {
                        int nx = x + side[0];
                        int nz = z + side[1];
                        assertFalse(cave.isCaveAir(nx, lava, nz), "Hidden lava beside cave air" + where);
                        assertTrue(layout.entranceAt(nx, nz) == LavaArenaEntrance.CAVE
                                || layout.entranceAt(nx, nz) == LavaArenaEntrance.CAVE_ROCK,
                                "Hidden lava beside the open mountain" + where);
                    }
                    assertTrue(lava < layout.groundAt(x, z), "Hidden lava below the mountain's surface" + where);
                }
            }
        }
        assertTrue(stalactites > 0, "No sample holds a stalactite");
    }
}
