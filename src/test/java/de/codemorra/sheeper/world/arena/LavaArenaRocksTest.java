package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import de.codemorra.sheeper.world.arena.LavaArenaSamples.Sample;

class LavaArenaRocksTest {
    private static final List<Sample> SAMPLES = LavaArenaSamples.ALL;

    @Test
    void formationsStayOutOfTheCraterLakePuddlesBridgesLavafallsAndTheEntrance() {
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            List<int[]> entrance = new ArrayList<>();
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (layout.shape().contains(x, z) && layout.entranceAt(x, z) != LavaArenaEntrance.OPEN) {
                        entrance.add(new int[] { x, z });
                    }
                }
            }
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (!layout.rocks().isBase(x, z)) {
                        continue;
                    }
                    String where = " at " + x + "," + z + ": " + sample.description();
                    assertFalse(layout.isCraterLake(x, z), "Formation in the crater lake" + where);
                    assertFalse(layout.forms().isPuddle(x, z), "Formation in a puddle" + where);
                    assertFalse(layout.forms().isBridge(x, z) || layout.forms().isNotch(x, z)
                            || layout.falls().isFall(x, z), "Formation on a bridge, river end or lavafall" + where);
                    for (int[] cell : entrance) {
                        assertTrue(Math.hypot(cell[0] - x, cell[1] - z) > 3.5, "Formation near the entrance" + where);
                    }
                }
            }
        }
    }

    @Test
    void formationsStandOnTheFloorAndInLavaAsRockBelowTheCeiling() {
        int inLava = 0;
        int onFloor = 0;
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            LavaArenaRocks rocks = layout.rocks();
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (!rocks.isBase(x, z)) {
                        continue;
                    }
                    String where = " at " + x + "," + z + ": " + sample.description();
                    assertTrue(rocks.topAt(x, z) <= LavaArenaRocks.MAX_TOP, "Formation above the ceiling" + where);
                    assertTrue(rocks.topAt(x, z) > rocks.footingAt(x, z), "Formation without rock" + where);
                    assertEquals(rocks.topAt(x, z), layout.groundAt(x, z), "Formation not in the ground" + where);
                    assertFalse(layout.isLava(x, z) || layout.isWalkableZone(x, z), "Lava or path on a formation"
                            + where);
                    if (layout.forms().isLava(x, z)) {
                        inLava++;
                        if (rocks.baseAt(x, z) == LavaArenaRocks.FLOE) {
                            assertEquals(layout.forms().levelAt(x, z), rocks.topAt(x, z), "Floe not flush with its lava"
                                    + where);
                        } else {
                            assertTrue(rocks.topAt(x, z) > layout.forms().levelAt(x, z), "Formation below its lava"
                                    + where);
                        }
                    } else {
                        onFloor++;
                    }
                }
            }
        }
        assertTrue(inLava > 0, "No formation stands in lava");
        assertTrue(onFloor > 0, "No formation stands on the floor");
    }

    @Test
    void singleRockBlocksLieOneBlockHigh() {
        int blocks = 0;
        for (Sample sample : SAMPLES) {
            LavaArenaRocks rocks = sample.layout().rocks();
            for (int x = 0; x < sample.layout().width(); x++) {
                for (int z = 0; z < sample.layout().width(); z++) {
                    if (rocks.baseAt(x, z) == LavaArenaRocks.BLOCK) {
                        blocks++;
                        assertEquals(rocks.footingAt(x, z) + 1, rocks.topAt(x, z), "A single block of another height: "
                                + sample.description());
                    }
                }
            }
        }
        assertTrue(blocks > 0, "No sample holds single rock blocks");
    }
}
