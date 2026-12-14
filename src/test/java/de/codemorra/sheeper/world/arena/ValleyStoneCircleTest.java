package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;

import org.junit.jupiter.api.Test;

import de.codemorra.sheeper.world.arena.ValleySamples.Sample;

class ValleyStoneCircleTest {
    @Test
    void stonesLeaveGapsToWalkThroughAndStayOffTheWayAndTheWater() {
        for (Sample sample : ValleySamples.LAYOUTS) {
            LavaArenaLayout layout = sample.layout();
            ValleyStoneCircle circle = sample.circle();
            int width = layout.width();
            // Each stone is one group of touching stone columns, standing or fallen.
            int[][] stone = new int[width][width];
            int stones = 0;
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    if (circle.heightAt(x, z) > 0 && stone[x][z] == 0) {
                        mark(circle, stone, x, z, ++stones);
                    }
                }
            }
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    if (stone[x][z] == 0) {
                        continue;
                    }
                    String at = " at " + x + "," + z + ": " + sample.description();
                    assertTrue(layout.entranceAt(x, z) == LavaArenaEntrance.OPEN, "A stone on the way" + at);
                    assertFalse(layout.valleyWater().isWater(x, z) || layout.valleyWater().isDeck(x, z),
                            "A stone in the water or on a bridge" + at);
                    for (int dx = -ValleyStoneCircle.MIN_GAP; dx <= ValleyStoneCircle.MIN_GAP; dx++) {
                        for (int dz = -ValleyStoneCircle.MIN_GAP; dz <= ValleyStoneCircle.MIN_GAP; dz++) {
                            int nx = x + dx;
                            int nz = z + dz;
                            assertFalse(nx >= 0 && nz >= 0 && nx < width && nz < width && stone[nx][nz] != 0
                                    && stone[nx][nz] != stone[x][z], "Two stones closer than "
                                            + ValleyStoneCircle.MIN_GAP + " free blocks" + at);
                        }
                    }
                }
            }
        }
    }

    private static void mark(ValleyStoneCircle circle, int[][] stone, int x, int z, int id) {
        int width = stone.length;
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[] { x, z });
        stone[x][z] = id;
        while (!queue.isEmpty()) {
            int[] at = queue.removeFirst();
            for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                int nx = at[0] + step[0];
                int nz = at[1] + step[1];
                if (nx >= 0 && nz >= 0 && nx < width && nz < width && stone[nx][nz] == 0 && circle.heightAt(nx, nz) > 0) {
                    stone[nx][nz] = id;
                    queue.add(new int[] { nx, nz });
                }
            }
        }
    }
}
