package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;

import org.junit.jupiter.api.Test;

import de.codemorra.sheeper.world.arena.LavaArenaSamples.Sample;

class LavaArenaFormsTest {
    private static final long[] SEEDS = { 0, 1, 7, 42, -1 };
    private static final int[][] STEPS = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
    private static final int[][] STEPS_WITH_DIAGONALS = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 }, { 1, 1 }, { 1, -1 },
            { -1, 1 }, { -1, -1 } };
    private static final List<Sample> SAMPLES = LavaArenaSamples.ALL;

    private static LavaArenaLayout ringLayout() {
        return LavaArenaSamples.ringLayout();
    }

    @Test
    void theFurtherLavaMeetsItsShareOrReportsTheShortfall() {
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            double share = 100.0 * layout.furtherLavaColumns() / (layout.shape().area() - layout.lavaColumns());
            boolean met = Math.abs(share - sample.lavaPercent()) <= LavaArenaLimits.LAVA_PERCENT_TOLERANCE;
            // The default share always fits; the maximum may exceed what small arenas can hold.
            if (sample.lavaPercent() == 15) {
                assertTrue(met, "Further lava share " + share + ": " + sample.description());
            } else {
                assertTrue(met || share < sample.lavaPercent() && layout.lavaShortfall() > 0,
                        "Further lava share " + share + " without a reported shortfall: " + sample.description());
            }
        }
    }

    @Test
    void aZeroShareOrNoEnabledFormLeavesOnlyTheCraterLake() {
        for (LavaTerrain terrain : List.of(new LavaTerrain(20, 0, true, true, true, 0),
                new LavaTerrain(20, 30, false, false, false, 0))) {
            LavaArenaLayout layout = new LavaArenaLayout(LavaArenaVariant.MOUNTAINS, 6500, terrain, 3);
            assertEquals(0, layout.furtherLavaColumns(), terrain.toString());
            forEachColumn(layout, (x, z) -> assertFalse(layout.forms().isLava(x, z) || layout.forms().isBridge(x, z)
                    || layout.forms().isNotch(x, z), terrain + " at " + x + "," + z));
        }
    }

    @Test
    void riversRunOnlyAlongAMountainWallAndOtherFormsTakeTheirShare() {
        LavaTerrain riversOnly = new LavaTerrain(20, 30, false, true, false, 0);
        LavaTerrain withLakes = new LavaTerrain(20, 15, true, true, false, 0);
        int caveRivers = 0;
        for (long seed : new long[] { 0, 7, 42 }) {
            for (LavaArenaVariant variant : new LavaArenaVariant[] { LavaArenaVariant.ISLAND, LavaArenaVariant.VOID }) {
                String description = variant + ", seed " + seed;
                LavaArenaLayout bare = new LavaArenaLayout(variant, 10000, riversOnly, seed);
                assertEquals(0, bare.furtherLavaColumns(), "Only the crater lake without a wall: " + description);
                assertTrue(bare.lavaShortfall() > 0, "The missing river share is reported: " + description);
                LavaArenaLayout lakes = new LavaArenaLayout(variant, 10000, withLakes, seed);
                forEachColumn(lakes, (x, z) -> assertFalse(lakes.forms().isBridge(x, z) || lakes.forms().isNotch(x, z),
                        "A river without a wall at " + x + "," + z + ": " + description));
                double share = 100.0 * lakes.furtherLavaColumns() / (lakes.shape().area() - lakes.lavaColumns());
                assertTrue(Math.abs(share - 15) <= LavaArenaLimits.LAVA_PERCENT_TOLERANCE,
                        "The lakes take the river share, got " + share + ": " + description);
            }
            LavaArenaLayout cave = new LavaArenaLayout(LavaArenaVariant.CAVE, 10000, riversOnly, seed);
            int[] notches = { 0 };
            forEachColumn(cave, (x, z) -> {
                if (cave.forms().isNotch(x, z)) {
                    notches[0]++;
                    // A river's end flows into the wall, never out into a bay's sea.
                    assertTrue(cave.shape().caveWallDepth(x, z) >= 0,
                            "A river ends in a bay at " + x + "," + z + ", seed " + seed);
                }
            });
            caveRivers += notches[0];
        }
        assertTrue(caveRivers > 0, "No cave sample holds a river ending in its wall");
    }

    @Test
    void noLavaSpillsOverItsShore() {
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            forEachColumn(layout, (x, z) -> {
                int level = layout.isLava(x, z) ? layout.lavaTopAt(x, z) : layout.notchLevel(x, z);
                if (level < 0 || !layout.shape().contains(x, z)) {
                    return;
                }
                if (layout.notchLevel(x, z) >= 0) {
                    assertTrue(layout.groundAt(x, z) > level, "Uncovered notch at " + x + "," + z + ": "
                            + sample.description());
                }
                for (int[] step : STEPS) {
                    int nx = x + step[0];
                    int nz = z + step[1];
                    if (!layout.shape().contains(nx, nz)) {
                        continue;
                    }
                    if (layout.isLava(nx, nz)) {
                        assertEquals(level, layout.lavaTopAt(nx, nz), "Lava of two levels meets at " + x + "," + z
                                + ": " + sample.description());
                    } else if (layout.falls().isFall(nx, nz)) {
                        // A lavafall's lava continues the lava: it never lies lower.
                        assertTrue(layout.falls().bottom(nx, nz) >= level, "Lavafall below the lava at " + nx + ","
                                + nz + ": " + sample.description());
                    } else if (layout.notchLevel(nx, nz) >= 0) {
                        assertEquals(level, layout.notchLevel(nx, nz), "Notch at another level at " + nx + "," + nz
                                + ": " + sample.description());
                    } else {
                        assertTrue(layout.groundAt(nx, nz) >= level, "Lava spills at " + nx + "," + nz + ": "
                                + sample.description());
                    }
                }
            });
        }
    }

    @Test
    void everyLavaSurfaceHasExitsFlushWithIt() {
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            for (List<int[]> surface : components(layout, (x, z) -> layout.isLava(x, z))) {
                int level = layout.lavaTopAt(surface.get(0)[0], surface.get(0)[1]);
                Set<Long> exits = new HashSet<>();
                for (int[] cell : surface) {
                    for (int[] step : STEPS) {
                        int nx = cell[0] + step[0];
                        int nz = cell[1] + step[1];
                        if (layout.isWalkableZone(nx, nz) && layout.groundAt(nx, nz) == level) {
                            exits.add((long) nx << 32 | nz);
                        }
                    }
                }
                // Lowered shores leave the lava only at exits: larger surfaces need more than one way out.
                int wanted = surface.size() >= 4 ? LavaArenaLayout.MIN_EXITS : 1;
                assertTrue(exits.size() >= wanted, exits.size() + " exits from the lava at " + surface.get(0)[0] + ","
                        + surface.get(0)[1] + ": " + sample.description());
            }
        }
    }

    @Test
    void theWalkableGroundStaysOneConnectedArea() {
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            int width = layout.width();
            boolean[][] visited = new boolean[width][width];
            ArrayDeque<int[]> queue = new ArrayDeque<>();
            queue.add(new int[] { layout.arrivalX(), layout.arrivalZ() });
            visited[layout.arrivalX()][layout.arrivalZ()] = true;
            int reached = 0;
            while (!queue.isEmpty()) {
                int[] at = queue.removeFirst();
                reached += layout.isInterior(at[0], at[1]) ? 1 : 0;
                for (int[] step : STEPS) {
                    int nx = at[0] + step[0];
                    int nz = at[1] + step[1];
                    if (layout.isWalkableZone(nx, nz) && !visited[nx][nz]
                            && Math.abs(layout.surfaceAt(nx, nz) - layout.surfaceAt(at[0], at[1])) <= 1) {
                        visited[nx][nz] = true;
                        queue.add(new int[] { nx, nz });
                    }
                }
            }
            int walkable = 0;
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    walkable += layout.isInterior(x, z) && layout.isWalkableZone(x, z) ? 1 : 0;
                }
            }
            assertEquals(walkable, reached, "Interior ground the arrival cannot reach: " + sample.description());
        }
    }

    @Test
    void theFloorNeverSinksBelowTheCraterLake() {
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            forEachColumn(layout, (x, z) -> {
                // A lavafall's groove lies below its lava, which is never lower than the crater lake.
                if (layout.isInterior(x, z) && !layout.isLava(x, z) && !layout.falls().isFall(x, z)) {
                    assertTrue(layout.groundAt(x, z) >= LavaArenaLayout.LAVA_LEVEL, "Floor at " + layout.groundAt(x, z)
                            + " at " + x + "," + z + ": " + sample.description());
                }
            });
        }
    }

    @Test
    void theFormsKeepThreeBlocksClearAroundTheEntrance() {
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            List<int[]> entrance = new ArrayList<>();
            forEachColumn(layout, (x, z) -> {
                if (layout.shape().contains(x, z) && layout.entranceAt(x, z) != LavaArenaEntrance.OPEN) {
                    entrance.add(new int[] { x, z });
                }
            });
            forEachColumn(layout, (x, z) -> {
                if (layout.forms().isLava(x, z) || layout.forms().isNotch(x, z)) {
                    for (int[] column : entrance) {
                        assertTrue(Math.hypot(column[0] - x, column[1] - z) > 3.5, "Lava at " + x + "," + z
                                + " too close to the entrance: " + sample.description());
                    }
                }
            });
        }
    }

    @Test
    void puddlesAreSmallNaturalAndFlushWithTheFloor() {
        int puddles = 0;
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            for (List<int[]> puddle : components(layout, (x, z) -> layout.forms().isPuddle(x, z))) {
                puddles++;
                int minX = Integer.MAX_VALUE;
                int maxX = Integer.MIN_VALUE;
                int minZ = Integer.MAX_VALUE;
                int maxZ = Integer.MIN_VALUE;
                int lowest = Integer.MAX_VALUE;
                int highest = Integer.MIN_VALUE;
                int level = layout.lavaTopAt(puddle.get(0)[0], puddle.get(0)[1]);
                for (int[] cell : puddle) {
                    minX = Math.min(minX, cell[0]);
                    maxX = Math.max(maxX, cell[0]);
                    minZ = Math.min(minZ, cell[1]);
                    maxZ = Math.max(maxZ, cell[1]);
                    for (int[] step : STEPS) {
                        int nx = cell[0] + step[0];
                        int nz = cell[1] + step[1];
                        if (!layout.forms().isPuddle(nx, nz)) {
                            lowest = Math.min(lowest, layout.groundAt(nx, nz));
                            highest = Math.max(highest, layout.groundAt(nx, nz));
                        }
                    }
                }
                String where = " at " + minX + "," + minZ + ": " + sample.description();
                int spanX = maxX - minX + 1;
                int spanZ = maxZ - minZ + 1;
                assertTrue(spanX <= 4 && spanZ <= 4, "Puddle larger than 4 x 4" + where);
                assertTrue(puddle.size() < spanX * spanZ, "Rectangular puddle" + where);
                assertEquals(level, lowest, "Puddle not flush with the floor beside it" + where);
                assertTrue(highest <= level + 1, "Puddle sunk into the floor" + where);
            }
        }
        assertTrue(puddles > 0, "No sample holds a puddle");
    }

    @Test
    void everyRiverHasBridgesAboveItsLava() {
        int rivers = 0;
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            for (List<int[]> river : rivers(layout)) {
                rivers++;
                for (int[] cell : river) {
                    if (layout.forms().isBridge(cell[0], cell[1])) {
                        assertFalse(layout.isLava(cell[0], cell[1]), "Lava on a bridge: " + sample.description());
                        assertTrue(layout.groundAt(cell[0], cell[1]) >= layout.forms().levelAt(cell[0], cell[1]),
                                "Bridge below its river at " + cell[0] + "," + cell[1] + ": " + sample.description());
                    }
                }
            }
        }
        assertTrue(rivers > 0, "No sample holds a river");
    }

    @Test
    void aRingRiverHasABridgeInFrontOfTheApron() {
        LavaArenaLayout layout = ringLayout();
        List<int[]> ring = null;
        for (List<int[]> river : rivers(layout)) {
            if (isRing(layout, river)) {
                ring = river;
            }
        }
        assertTrue(ring != null, "The sample must hold a ring river");
        List<int[]> apron = new ArrayList<>();
        forEachColumn(layout, (x, z) -> {
            if (layout.shape().contains(x, z) && layout.entranceAt(x, z) == LavaArenaEntrance.APRON) {
                apron.add(new int[] { x, z });
            }
        });
        double nearest = Double.MAX_VALUE;
        for (int[] cell : ring) {
            if (layout.forms().isBridge(cell[0], cell[1])) {
                for (int[] column : apron) {
                    nearest = Math.min(nearest, Math.hypot(cell[0] - column[0], cell[1] - column[1]));
                }
            }
        }
        assertTrue(nearest <= 10, "The ring's nearest bridge lies " + nearest + " blocks from the apron");
    }

    @Test
    void everyRiverHasALavafallAndLongRiversMayHaveSeveral() {
        boolean several = false;
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            for (List<int[]> river : rivers(layout)) {
                int falls = 0;
                for (LavaArenaFalls.Fall fall : layout.falls().falls()) {
                    int[] end = fall.columns().get(fall.columns().size() - 1);
                    boolean feeds = false;
                    for (int[] cell : river) {
                        feeds |= layout.isLava(cell[0], cell[1])
                                && Math.abs(cell[0] - end[0]) + Math.abs(cell[1] - end[1]) == 1;
                    }
                    falls += feeds ? 1 : 0;
                }
                assertTrue(falls > 0, "A river without a lavafall at " + river.get(0)[0] + "," + river.get(0)[1]
                        + ": " + sample.description());
                several |= falls > 1;
            }
        }
        assertTrue(several, "No river has several lavafalls");
    }

    @Test
    void openRiverEndsEitherFlowIntoTheMountainOrEndOnTheFloor() {
        boolean intoMountain = false;
        boolean onFloor = false;
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            for (List<int[]> river : rivers(layout)) {
                if (!isRing(layout, river)) {
                    boolean notched = touchesNotch(layout, river);
                    intoMountain |= notched;
                    onFloor |= !notched;
                }
            }
        }
        assertTrue(intoMountain, "No river end flows into the mountain");
        assertTrue(onFloor, "No open river ends on the floor at both ends");
    }

    @Test
    void onlyEnabledFormsAppear() {
        for (long seed : SEEDS) {
            LavaArenaLayout lakes = new LavaArenaLayout(LavaArenaVariant.MOUNTAINS, 10000, new LavaTerrain(20, 15, true, false, false, 0), seed);
            forEachColumn(lakes, (x, z) -> assertFalse(lakes.forms().isBridge(x, z) || lakes.forms().isNotch(x, z)
                    || lakes.forms().isPuddle(x, z), "Lakes only, seed " + seed));
            LavaArenaLayout rivers = new LavaArenaLayout(LavaArenaVariant.MOUNTAINS, 10000, new LavaTerrain(20, 15, false, true, false, 0), seed);
            int riverColumns = 0;
            for (List<int[]> river : rivers(rivers)) {
                riverColumns += river.size();
            }
            int formColumns = components(rivers, (x, z) -> rivers.forms().isLava(x, z) || rivers.forms().isBridge(x, z),
                    STEPS_WITH_DIAGONALS).stream().mapToInt(List::size).sum();
            assertEquals(formColumns, riverColumns, "Rivers only, seed " + seed);
            LavaArenaLayout puddles = new LavaArenaLayout(LavaArenaVariant.MOUNTAINS, 10000, new LavaTerrain(20, 15, false, false, true, 0), seed);
            forEachColumn(puddles, (x, z) -> assertEquals(puddles.forms().isLava(x, z), puddles.forms().isPuddle(x, z),
                    "Puddles only, seed " + seed));
        }
    }

    @Test
    void theFootSlopeVariesAlongTheRimAndKeepsItsFullWidthAtTheEntrance() {
        for (Sample sample : SAMPLES) {
            LavaArenaLayout layout = sample.layout();
            float[] range = { Float.MAX_VALUE, 0 };
            forEachColumn(layout, (x, z) -> {
                if (!layout.shape().contains(x, z)) {
                    return;
                }
                float width = layout.footWidth(x, z);
                assertTrue(width >= LavaArenaLayout.MIN_FOOT_WIDTH && width <= LavaArenaLayout.FOOT_WIDTH,
                        "Foot width " + width + ": " + sample.description());
                if (layout.entranceAt(x, z) != LavaArenaEntrance.OPEN) {
                    assertEquals(LavaArenaLayout.FOOT_WIDTH, width, 1.0E-6, "Narrowed foot at the entrance: "
                            + sample.description());
                }
                float rim = layout.shape().distanceToRim(x, z);
                if (rim < 0 && rim >= -1) {
                    range[0] = Math.min(range[0], width);
                    range[1] = Math.max(range[1], width);
                }
            });
            assertTrue(range[1] - range[0] >= 4, "The foot slope barely varies: " + sample.description());
        }
    }

    private interface ColumnCheck {
        void run(int x, int z);
    }

    private static void forEachColumn(LavaArenaLayout layout, ColumnCheck check) {
        for (int x = 0; x < layout.width(); x++) {
            for (int z = 0; z < layout.width(); z++) {
                check.run(x, z);
            }
        }
    }

    /** Returns the connected areas of the matching columns, lava of different levels kept apart. */
    private static List<List<int[]>> components(LavaArenaLayout layout, BiPredicate<Integer, Integer> member) {
        return components(layout, member, STEPS);
    }

    private static List<List<int[]>> components(LavaArenaLayout layout, BiPredicate<Integer, Integer> member,
            int[][] steps) {
        int width = layout.width();
        boolean[][] seen = new boolean[width][width];
        List<List<int[]>> components = new ArrayList<>();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (seen[x][z] || !member.test(x, z)) {
                    continue;
                }
                List<int[]> cells = new ArrayList<>();
                ArrayDeque<int[]> queue = new ArrayDeque<>();
                queue.add(new int[] { x, z });
                seen[x][z] = true;
                while (!queue.isEmpty()) {
                    int[] at = queue.removeFirst();
                    cells.add(at);
                    for (int[] step : steps) {
                        int nx = at[0] + step[0];
                        int nz = at[1] + step[1];
                        if (nx >= 0 && nz >= 0 && nx < width && nz < width && !seen[nx][nz] && member.test(nx, nz)
                                && (!layout.isLava(nx, nz) || !layout.isLava(at[0], at[1])
                                        || layout.lavaTopAt(nx, nz) == layout.lavaTopAt(at[0], at[1]))) {
                            seen[nx][nz] = true;
                            queue.add(new int[] { nx, nz });
                        }
                    }
                }
                components.add(cells);
            }
        }
        return components;
    }

    /**
     * Returns the rivers: the further lava with its bridges, as far as it holds a bridge. A river's ramp may leave
     * a column that touches the rest only diagonally.
     */
    private static List<List<int[]>> rivers(LavaArenaLayout layout) {
        List<List<int[]>> rivers = new ArrayList<>();
        for (List<int[]> component : components(layout, (x, z) -> layout.forms().isBridge(x, z)
                || layout.forms().isLava(x, z) && !layout.forms().isPuddle(x, z), STEPS_WITH_DIAGONALS)) {
            if (component.stream().anyMatch(cell -> layout.forms().isBridge(cell[0], cell[1]))) {
                rivers.add(component);
            }
        }
        return rivers;
    }

    /** Returns whether a river circles the arena's center: its columns lie in every direction around it. */
    private static boolean isRing(LavaArenaLayout layout, List<int[]> river) {
        boolean[] directions = new boolean[36];
        int center = layout.shape().center();
        for (int[] cell : river) {
            double angle = Math.atan2(cell[1] - center, cell[0] - center) + Math.PI;
            directions[Math.min(35, (int) (angle / (2 * Math.PI) * 36))] = true;
        }
        for (boolean direction : directions) {
            if (!direction) {
                return false;
            }
        }
        return true;
    }

    private static boolean touchesNotch(LavaArenaLayout layout, List<int[]> river) {
        for (int[] cell : river) {
            for (int[] step : STEPS) {
                int nx = cell[0] + step[0];
                int nz = cell[1] + step[1];
                if (nx >= 0 && nz >= 0 && nx < layout.width() && nz < layout.width() && layout.forms().isNotch(nx, nz)) {
                    return true;
                }
            }
        }
        return false;
    }
}
