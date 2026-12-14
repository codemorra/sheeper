package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;

import org.junit.jupiter.api.Test;

import de.codemorra.sheeper.world.arena.ValleySamples.Sample;

class IslandCoastTest {
    private static final int[][] STEPS = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
    /** Columns in front of the cave's mouth, counted from its air, that must be safe land. */
    private static final double CAVE_FRONT = 4;

    /** Whoever falls into the sea climbs out onto a beach flush with its surface and walks on to the arrival. */
    @Test
    void swimmersClimbOutOfTheSeaOntoABeachLinkedToTheArrival() {
        for (Sample sample : ValleySamples.ISLANDS) {
            LavaArenaLayout layout = sample.layout();
            boolean[][] reached = reachable(layout);
            int exits = 0;
            for (int x = 1; x < layout.width() - 1; x++) {
                for (int z = 1; z < layout.width() - 1; z++) {
                    if (reached[x][z] && layout.surfaceAt(x, z) == LavaArenaLayout.LAVA_LEVEL && besideSea(layout, x, z)) {
                        exits++;
                    }
                }
            }
            assertTrue(exits > 0, "No beach flush with the sea that leads to the arrival: " + sample.description());
        }
    }

    /** The first columns out of the portal cave are land the arrival reaches, never the sea. */
    @Test
    void theLandInFrontOfTheCaveMouthIsWalkable() {
        for (Sample sample : ValleySamples.ISLANDS) {
            LavaArenaLayout layout = sample.layout();
            LavaArenaEntrance entrance = layout.entrance();
            ArenaShape shape = layout.shape();
            boolean[][] reached = reachable(layout);
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    int axial = shape.axial(x, z);
                    int lateral = shape.lateral(x, z);
                    int side = Math.max(0, Math.max(entrance.mouthLeft() - lateral, lateral - entrance.mouthRight()));
                    if (axial >= entrance.mouth() || Math.hypot(entrance.mouth() - axial, side) > CAVE_FRONT
                            || layout.isCaveHill(x, z) || entrance.kind(x, z) == LavaArenaEntrance.CAVE_ROCK) {
                        continue;
                    }
                    String at = " at " + x + "," + z + " in front of the cave: " + sample.description();
                    assertFalse(layout.isSea(x, z), "Sea" + at);
                    assertTrue(reached[x][z], "Ground the arrival cannot reach without a drop" + at);
                }
            }
        }
    }

    private static boolean besideSea(LavaArenaLayout layout, int x, int z) {
        for (int[] step : STEPS) {
            if (layout.isSea(x + step[0], z + step[1])) {
                return true;
            }
        }
        return false;
    }

    /** Marks the columns a walk from the arrival reaches with steps of at most one block. */
    private static boolean[][] reachable(LavaArenaLayout layout) {
        int width = layout.width();
        boolean[][] reached = new boolean[width][width];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[] { layout.arrivalX(), layout.arrivalZ() });
        reached[layout.arrivalX()][layout.arrivalZ()] = true;
        while (!queue.isEmpty()) {
            int[] at = queue.removeFirst();
            for (int[] step : STEPS) {
                int nx = at[0] + step[0];
                int nz = at[1] + step[1];
                if (layout.isWalkableZone(nx, nz) && !reached[nx][nz]
                        && Math.abs(layout.surfaceAt(nx, nz) - layout.surfaceAt(at[0], at[1])) <= 1) {
                    reached[nx][nz] = true;
                    queue.add(new int[] { nx, nz });
                }
            }
        }
        return reached;
    }
}
