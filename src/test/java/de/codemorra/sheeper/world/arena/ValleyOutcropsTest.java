package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import de.codemorra.sheeper.world.arena.ValleySamples.Sample;

class ValleyOutcropsTest {
    @Test
    void outcropsStayLowAndLeaveRoomToTheWayTheWaterBridgesTreesAndTheClearing() {
        int outcrops = 0;
        for (Sample sample : Stream.concat(ValleySamples.ALL.stream(), ValleySamples.RAINBOWS.stream()).toList()) {
            LavaArenaLayout layout = sample.layout();
            int width = layout.width();
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    int height = sample.outcrops().heightAt(x, z);
                    if (height == 0) {
                        continue;
                    }
                    outcrops++;
                    String at = " at " + x + "," + z + ": " + sample.description();
                    assertTrue(height <= ValleyOutcrops.MAX_HEIGHT, "An outcrop " + height + " blocks high" + at);
                    for (int nx = x - ValleyOutcrops.GAP; nx <= x + ValleyOutcrops.GAP; nx++) {
                        for (int nz = z - ValleyOutcrops.GAP; nz <= z + ValleyOutcrops.GAP; nz++) {
                            String near = " within " + ValleyOutcrops.GAP + " blocks of an outcrop" + at;
                            assertTrue(layout.entranceAt(nx, nz) == LavaArenaEntrance.OPEN, "The way" + near);
                            assertFalse(layout.valleyWater().isWater(nx, nz) || layout.valleyWater().isDeck(nx, nz),
                                    "Water or a bridge" + near);
                            assertFalse(sample.forest().isTrunk(nx, nz) || sample.forest().isLog(nx, nz),
                                    "A tree or log" + near);
                            assertFalse(sample.circle().isClearing(nx, nz), "The clearing" + near);
                        }
                    }
                }
            }
        }
        assertTrue(outcrops > 0, "No sample grew an outcrop");
    }
}
