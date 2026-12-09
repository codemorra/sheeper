package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import de.codemorra.sheeper.world.arena.LavaArenaSamples.Sample;

class LavaArenaFallsTest {
    private static final int[][] STEPS = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
    private static final List<Sample> SAMPLES = LavaArenaSamples.ALL;

    @Test
    void everyLavafallEndsInLavaAtItsLevel() {
        int falls = 0;
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            for (LavaArenaFalls.Fall fall : layout.falls().falls()) {
                falls++;
                int[] end = fall.columns().get(fall.columns().size() - 1);
                assertEquals(fall.level(), layout.falls().bottom(end[0], end[1]), "Lavafall above its lava at " + end[0]
                        + "," + end[1] + ": " + sample.description());
                boolean intoLava = false;
                for (int[] step : STEPS) {
                    int x = end[0] + step[0];
                    int z = end[1] + step[1];
                    intoLava |= layout.isLava(x, z) && layout.lavaTopAt(x, z) == fall.level();
                }
                assertTrue(intoLava, "Lavafall ending beside no lava at " + end[0] + "," + end[1] + ": "
                        + sample.description());
            }
        }
        assertTrue(falls > 0, "No sample holds a lavafall");
    }

    @Test
    void theLavaFlowsDownWithoutGaps() {
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            LavaArenaFalls falls = layout.falls();
            for (LavaArenaFalls.Fall fall : falls.falls()) {
                List<int[]> columns = fall.columns();
                int[] spring = columns.get(0);
                assertEquals(falls.bottom(spring[0], spring[1]), falls.top(spring[0], spring[1]),
                        "The spring is no single lava block: " + sample.description());
                for (int i = 0; i < columns.size(); i++) {
                    int[] column = columns.get(i);
                    int bottom = falls.bottom(column[0], column[1]);
                    assertEquals(bottom - 1, layout.groundAt(column[0], column[1]), "Lava not in its groove at "
                            + column[0] + "," + column[1] + ": " + sample.description());
                    if (i == 0) {
                        continue;
                    }
                    int[] above = columns.get(i - 1);
                    assertEquals(1, Math.abs(column[0] - above[0]) + Math.abs(column[1] - above[1]),
                            "Lavafall columns apart: " + sample.description());
                    assertTrue(bottom <= falls.bottom(above[0], above[1]), "Lava flows up at " + column[0] + ","
                            + column[1] + ": " + sample.description());
                    assertEquals(falls.bottom(above[0], above[1]), falls.top(column[0], column[1]),
                            "Gap in the lava at " + column[0] + "," + column[1] + ": " + sample.description());
                }
            }
        }
    }

    @Test
    void lavafallsSpringInTheMountainAndKeepClearOfTheEntranceAndTheFloor() {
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
            for (LavaArenaFalls.Fall fall : layout.falls().falls()) {
                int[] spring = fall.columns().get(0);
                assertTrue(layout.mountainDepth(spring[0], spring[1]) >= layout.footWidth(spring[0], spring[1]) + 2,
                        "Lavafall springing on the foot slope at " + spring[0] + "," + spring[1] + ": "
                                + sample.description());
                int interior = 0;
                for (int[] column : fall.columns()) {
                    interior += layout.isInterior(column[0], column[1]) ? 1 : 0;
                    for (int[] cell : entrance) {
                        assertTrue(Math.hypot(cell[0] - column[0], cell[1] - column[1]) > 3.5, "Lavafall at "
                                + column[0] + "," + column[1] + " too close to the entrance: " + sample.description());
                    }
                }
                assertTrue(interior <= 3, "Lavafall crossing the floor at " + spring[0] + "," + spring[1] + ": "
                        + sample.description());
            }
        }
    }

    @Test
    void springsInTheWallPourOutOfRockAndSpringsOnTheCrestLieOpen() {
        int inRock = 0;
        int open = 0;
        for (Sample sample : SAMPLES) {
            LavaArenaFalls falls = sample.layout().falls();
            for (LavaArenaFalls.Fall fall : falls.falls()) {
                int[] spring = fall.columns().get(0);
                if (falls.roofBottom(spring[0], spring[1]) == 0) {
                    open++;
                    continue;
                }
                inRock++;
                for (int[] column : fall.columns()) {
                    if (falls.roofBottom(column[0], column[1]) > 0) {
                        assertTrue(falls.roofBottom(column[0], column[1]) > falls.top(column[0], column[1])
                                && falls.roofTop(column[0], column[1]) >= falls.roofBottom(column[0], column[1]),
                                "Rock inside the lava at " + column[0] + "," + column[1] + ": " + sample.description());
                    }
                }
            }
        }
        assertTrue(inRock > 0, "No lavafall pours out of the rock");
        assertTrue(open > 0, "No lavafall springs on the crest");
    }

    @Test
    void rockBridgesAreWalkableAboveTheLava() {
        int bridges = 0;
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            LavaArenaFalls falls = layout.falls();
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (!falls.isCrossing(x, z)) {
                        continue;
                    }
                    bridges++;
                    assertTrue(falls.isFall(x, z) && layout.isWalkableZone(x, z), "Rock bridge off a lavafall at " + x
                            + "," + z + ": " + sample.description());
                    assertEquals(falls.roofBottom(x, z), falls.roofTop(x, z), "Thick rock bridge: "
                            + sample.description());
                    assertTrue(falls.roofBottom(x, z) > falls.top(x, z), "Rock bridge in the lava at " + x + "," + z
                            + ": " + sample.description());
                    assertEquals(falls.roofTop(x, z), layout.surfaceAt(x, z), "Rock bridge not walked on: "
                            + sample.description());
                }
            }
        }
        assertTrue(bridges > 0, "No sample holds a rock bridge");
    }
}
