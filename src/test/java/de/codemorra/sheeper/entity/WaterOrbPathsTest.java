package de.codemorra.sheeper.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class WaterOrbPathsTest {
    private static final int BEAMS = 16;
    private static final int TICKS = 400;
    private static final int SEEDS = 20;

    /** Server and clients only share seed and tick, and a client may see the orb first at any time. */
    @Test
    void directionsDependOnlyOnSeedAndTick() {
        WaterOrbPaths steady = new WaterOrbPaths(7, BEAMS, 35);
        List<Vec3> early = steady.directions(40);
        for (int tick = 41; tick < 170; tick++) {
            steady.directions(tick);
        }
        assertEquals(steady.directions(170), new WaterOrbPaths(7, BEAMS, 35).directions(170), "Asked first midway");
        assertEquals(early, steady.directions(40), "Asked again for an earlier tick");
    }

    @Test
    void beamsTurnAtTheirSpeedAndLevelOnesKeepTheirLimit() {
        for (double speed : new double[] {0, 35, 90}) {
            for (int seed = 0; seed < SEEDS; seed++) {
                WaterOrbPaths paths = new WaterOrbPaths(seed, BEAMS, speed);
                List<Vec3> previous = paths.directions(0);
                for (int tick = 1; tick <= TICKS; tick++) {
                    List<Vec3> current = paths.directions(tick);
                    for (int beam = 0; beam < BEAMS; beam++) {
                        String place = "Beam " + beam + ", seed " + seed + ", tick " + tick + ", speed " + speed;
                        assertEquals(speed / 20, degreesBetween(previous.get(beam), current.get(beam)), 1.0E-4, place);
                        double elevation = Math.asin(current.get(beam).y);
                        assertTrue(beam >= WaterOrbPaths.levelBeams(BEAMS)
                                || Math.abs(elevation) <= WaterOrbPaths.LEVEL_LIMIT,
                                () -> place + " must stay level, elevation " + Math.toDegrees(elevation));
                    }
                    previous = current;
                }
            }
        }
    }

    private static double degreesBetween(Vec3 first, Vec3 second) {
        return Math.toDegrees(2 * Math.asin(first.distanceTo(second) / 2));
    }
}
