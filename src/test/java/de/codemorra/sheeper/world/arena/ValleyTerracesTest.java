package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import de.codemorra.sheeper.world.arena.ValleySamples.Sample;

class ValleyTerracesTest {
    @Test
    void theStoneCircleAndItsMarginLieOnOneLevel() {
        for (Sample sample : ValleySamples.LAYOUTS) {
            LavaArenaLayout layout = sample.layout();
            int width = layout.width();
            int margin = ValleyTerraces.PLATEAU_MARGIN;
            Integer level = null;
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    if (sample.circle().heightAt(x, z) == 0) {
                        continue;
                    }
                    if (level == null) {
                        level = layout.groundAt(x, z);
                    }
                    for (int nx = Math.max(0, x - margin); nx <= Math.min(width - 1, x + margin); nx++) {
                        for (int nz = Math.max(0, z - margin); nz <= Math.min(width - 1, z + margin); nz++) {
                            // The valley floor only: the way, the water and the mountains' foot keep their heights.
                            if (layout.isInterior(nx, nz) && layout.entranceAt(nx, nz) == LavaArenaEntrance.OPEN
                                    && !layout.valleyWater().isWater(nx, nz) && layout.mountainDepth(nx, nz) <= 0
                                    && !layout.isCaveHill(nx, nz)) {
                                assertEquals(level, layout.groundAt(nx, nz), "Ground at " + nx + "," + nz
                                        + " within " + margin + " blocks of the stone circle: " + sample.description());
                            }
                        }
                    }
                }
            }
        }
    }
}
