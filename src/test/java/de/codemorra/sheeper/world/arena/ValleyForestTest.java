package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import de.codemorra.sheeper.world.arena.ValleySamples.Sample;

class ValleyForestTest {
    @Test
    void noTrunkOrLogBlocksTheWayTheWaterABridgeOrTheClearing() {
        for (Sample sample : ValleySamples.EVERY) {
            LavaArenaLayout layout = sample.layout();
            ValleyForest forest = sample.forest();
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (!forest.isTrunk(x, z) && !forest.isLog(x, z)) {
                        continue;
                    }
                    String at = " at " + x + "," + z + ": " + sample.description();
                    assertTrue(layout.entranceAt(x, z) == LavaArenaEntrance.OPEN, "A tree or log on the way" + at);
                    assertFalse(layout.valleyWater().isWater(x, z), "A tree or log in the water" + at);
                    assertFalse(layout.valleyWater().isDeck(x, z), "A tree or log on a bridge" + at);
                    assertFalse(layout.falls().isFall(x, z), "A tree or log on a waterfall" + at);
                    assertFalse(sample.circle().isClearing(x, z), "A tree or log on the clearing" + at);
                }
            }
        }
    }

    @Test
    void theLeavesLeaveHeadRoomAboveTheWalkableSurface() {
        for (Sample sample : ValleySamples.EVERY) {
            LavaArenaLayout layout = sample.layout();
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    int surface = layout.surfaceAt(x, z);
                    for (int y = surface + 1; y <= surface + ValleyForest.HEAD_ROOM; y++) {
                        assertFalse(sample.forest().isLeaves(x, y, z), "Leaves " + (y - surface)
                                + " blocks above the surface at " + x + "," + z + ": " + sample.description());
                    }
                }
            }
        }
    }
}
