package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

class LavaArenaLayoutTest {
    private static final int[] AREAS = { ArenaSizeLimits.MIN_AREA, 6500, 10000, ArenaSizeLimits.MAX_AREA };
    private static final int[] SHARES = { LavaArenaLimits.MIN_CRATER_LAKE_PERCENT, 10, 20, LavaArenaLimits.MAX_CRATER_LAKE_PERCENT };
    private static final long[] SEEDS = { 0, 1, 7, 42, -1, 123456789L, Long.MIN_VALUE, Long.MAX_VALUE, "Vulkan".hashCode(),
            "Lava Fields".hashCode() };

    private interface Check {
        void run(LavaArenaLayout layout, String description);
    }

    private static void forEachLayout(Check check) {
        for (int area : AREAS) {
            for (int share : SHARES) {
                for (long seed : SEEDS) {
                    check.run(new LavaArenaLayout(area, LavaTerrain.craterOnly(share), seed),
                            "area " + area + ", lava " + share + " percent, seed " + seed);
                }
            }
        }
    }

    private static long signature(LavaArenaLayout layout) {
        long signature = layout.width();
        for (int x = 0; x < layout.width(); x++) {
            for (int z = 0; z < layout.width(); z++) {
                signature = 31 * signature + layout.groundAt(x, z);
                signature = 31 * signature + layout.lavaTopAt(x, z);
            }
        }
        return signature;
    }

    @Test
    void theSameInputsGiveTheSameLayoutAndOtherSeedsDiffer() {
        LavaArenaLayout first = new LavaArenaLayout(5000, LavaTerrain.craterOnly(20), 99);
        assertEquals(signature(first), signature(new LavaArenaLayout(5000, LavaTerrain.craterOnly(20), 99)));
        assertNotEquals(signature(first), signature(new LavaArenaLayout(5000, LavaTerrain.craterOnly(20), 100)));
        assertNotEquals(signature(first), signature(new LavaArenaLayout(5000, LavaTerrain.craterOnly(25), 99)));
    }

    @Test
    void anInvalidLavaShareIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new LavaArenaLayout(5000, LavaTerrain.craterOnly(4), 1));
        assertThrows(IllegalArgumentException.class, () -> new LavaArenaLayout(5000, LavaTerrain.craterOnly(31), 1));
    }

    @Test
    void theInteriorMatchesTheTargetAreaAndFitsTheEnvelope() {
        forEachLayout((layout, description) -> {
            int target = Integer.parseInt(description.replaceAll("^area (\\d+).*", "$1"));
            assertTrue(Math.abs(layout.shape().area() - target) <= target / 10, "Interior area " + layout.shape().area()
                    + " off the target: " + description);
            assertTrue(layout.width() <= 2 * ArenaShape.MAX_HALF_SPAN + 1, "Footprint too wide: " + description);
        });
    }

    @Test
    void theCraterLakeCoversTheRequestedShareOfTheInterior() {
        forEachLayout((layout, description) -> {
            int wanted = Integer.parseInt(description.replaceAll(".*lava (\\d+) percent.*", "$1"));
            double share = 100.0 * layout.lavaColumns() / layout.shape().area();
            assertTrue(Math.abs(share - wanted) <= 1.0, "Lava share " + share + " instead of " + wanted + ": " + description);
            int counted = 0;
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (layout.isLava(x, z)) {
                        counted++;
                        assertTrue(layout.isInterior(x, z), "Lava outside the interior at " + x + "," + z + ": " + description);
                        assertEquals(LavaArenaLayout.LAVA_LEVEL, layout.lavaTopAt(x, z));
                    }
                }
            }
            assertEquals(layout.lavaColumns(), counted, description);
        });
    }

    @Test
    void theCraterLakeAlwaysFillsTheCenter() {
        forEachLayout((layout, description) -> {
            int center = layout.shape().center();
            assertTrue(layout.isLava(center, center), "The center must be lava: " + description);
        });
    }

    @Test
    void theLakeHasManyExitsFlushWithItsSurface() {
        forEachLayout((layout, description) -> {
            int exits = 0;
            for (int x = 1; x < layout.width() - 1; x++) {
                for (int z = 1; z < layout.width() - 1; z++) {
                    if (layout.isLava(x, z)) {
                        for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                            int nx = x + step[0];
                            int nz = z + step[1];
                            // Flush with the lava surface: the neighbor's top face is level with the lava.
                            if (!layout.isLava(nx, nz) && !layout.isMagma(nx, nz)
                                    && layout.groundAt(nx, nz) == LavaArenaLayout.LAVA_LEVEL) {
                                exits++;
                            }
                        }
                    }
                }
            }
            assertTrue(exits >= 8, "Only " + exits + " exits from the lava: " + description);
        });
    }

    @Test
    void theWalkableGroundIsOneConnectedAreaReachableFromTheArrival() {
        forEachLayout((layout, description) -> {
            int width = layout.width();
            boolean[][] visited = new boolean[width][width];
            ArrayDeque<int[]> queue = new ArrayDeque<>();
            queue.add(new int[] { layout.arrivalX(), layout.arrivalZ() });
            visited[layout.arrivalX()][layout.arrivalZ()] = true;
            int reached = 0;
            while (!queue.isEmpty()) {
                int[] at = queue.removeFirst();
                if (layout.isInterior(at[0], at[1])) {
                    reached++;
                }
                for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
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
            assertEquals(walkable, reached, "Interior ground the arrival cannot reach: " + description);
        });
    }

    @Test
    void theArrivalStandsInTheChamberInFrontOfThePortalFacingTheExit() {
        forEachLayout((layout, description) -> {
            LavaArenaEntrance entrance = layout.entrance();
            int x = layout.arrivalX();
            int y = layout.arrivalY();
            int z = layout.arrivalZ();
            assertEquals(LavaArenaEntrance.CAVE, layout.entranceAt(x, z), description);
            assertTrue(layout.surfaceAt(x, z) == y - 1 && entrance.isLanding(x, z), "The arrival must stand on the landing: "
                    + description);
            for (int up = 0; up < 3; up++) {
                assertTrue(entrance.isCaveAir(x, y + up, z) && entrance.portalAt(x, y + up, z) == LavaArenaEntrance.NO_PORTAL,
                        "The arrival needs free room outside the portal: " + description);
                assertTrue(entrance.isCaveAir(x + layout.exitX(), y + up, z + layout.exitZ()),
                        "The way towards the exit must be free: " + description);
            }
            int behind = 1;
            while (behind < 6 && entrance.portalAt(x - behind * layout.exitX(), y, z - behind * layout.exitZ())
                    != LavaArenaEntrance.PORTAL_OPENING) {
                behind++;
            }
            assertTrue(behind > 1 && behind < 6, "The portal must stand a few blocks behind the arrival: " + description);
        });
    }

    @Test
    void theCaveIsALongChamberBehindANarrowerLowerTunnelInsideTheMountains() {
        forEachLayout((layout, description) -> {
            LavaArenaEntrance entrance = layout.entrance();
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    byte kind = layout.entranceAt(x, z);
                    if (kind == LavaArenaEntrance.CAVE || kind == LavaArenaEntrance.CAVE_ROCK) {
                        assertTrue(layout.shape().contains(x, z) && !layout.isInterior(x, z),
                                "The cave must lie inside the mountains at " + x + "," + z + ": " + description);
                        assertTrue(layout.groundAt(x, z) >= LavaArenaEntrance.ROOF_TOP,
                                "The cave needs a rock roof at " + x + "," + z + ": " + description);
                    }
                    if (kind == LavaArenaEntrance.CAVE_ROCK) {
                        for (int y = 1; y <= layout.groundAt(x, z); y++) {
                            assertFalse(entrance.isCaveAir(x, y, z), "Cave walls must be solid: " + description);
                        }
                    }
                }
            }
            int x = layout.arrivalX();
            int z = layout.arrivalZ();
            int length = 0;
            while (layout.entranceAt(x + layout.exitX(), z + layout.exitZ()) == LavaArenaEntrance.CAVE) {
                x += layout.exitX();
                z += layout.exitZ();
                length++;
            }
            assertTrue(length >= 10, "The cave must be long: " + length + " blocks from the arrival: " + description);
            assertTrue(entrance.isTunnel(x, z) && !entrance.isTunnel(layout.arrivalX(), layout.arrivalZ()),
                    "The cave must open through its tunnel: " + description);
            int mouthWidth = caveWidth(layout, x, z);
            int chamberWidth = caveWidth(layout, layout.arrivalX(), layout.arrivalZ());
            assertTrue(mouthWidth < chamberWidth, "The mouth (" + mouthWidth + ") must be narrower than the chamber ("
                    + chamberWidth + "): " + description);
            assertTrue(entrance.airTop(x, z) < entrance.airTop(layout.arrivalX(), layout.arrivalZ()),
                    "The mouth must be lower than the chamber: " + description);
            assertEquals(LavaArenaEntrance.TERRACE, layout.entranceAt(x + layout.exitX(), z + layout.exitZ()),
                    "A terrace must lie in front of the mouth: " + description);
        });
    }

    @Test
    void aBarrierSealsOneWholeTunnelRowBehindTheMouth() {
        forEachLayout((layout, description) -> {
            LavaArenaEntrance entrance = layout.entrance();
            ArenaShape shape = layout.shape();
            int row = Integer.MIN_VALUE;
            int blocks = 0;
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    for (int y = 1; y <= LavaArenaEntrance.ROOF_TOP; y++) {
                        if (!entrance.isBarrier(x, y, z)) {
                            continue;
                        }
                        assertTrue(entrance.isTunnel(x, z), "The barrier must lie in the tunnel at " + x + "," + z
                                + ": " + description);
                        if (row == Integer.MIN_VALUE) {
                            row = shape.axial(x, z);
                        }
                        assertEquals(row, shape.axial(x, z), "The barrier must form a single row: " + description);
                        blocks++;
                    }
                }
            }
            // The tunnel is at least as wide as the portal frame and as high as the tunnel.
            assertTrue(blocks >= 4 * LavaArenaEntrance.TUNNEL_HEIGHT,
                    "The barrier must fill the tunnel's cross-section, found " + blocks + " blocks: " + description);
            int open = 0;
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (shape.axial(x, z) == row - 1 && entrance.isTunnel(x, z)) {
                        open++;
                        for (int y = 1; y <= LavaArenaEntrance.ROOF_TOP; y++) {
                            assertFalse(entrance.isBarrier(x, y, z), "The mouth must stay open: " + description);
                        }
                    }
                }
            }
            assertTrue(open > 0, "The barrier must lie behind the mouth row of the tunnel: " + description);
        });
    }

    /** Returns whether a column belongs to the terrace, the stairway or its railing. */
    static boolean isWayColumn(LavaArenaLayout layout, int x, int z) {
        byte kind = layout.entranceAt(x, z);
        return kind != LavaArenaEntrance.OPEN && kind != LavaArenaEntrance.CAVE && kind != LavaArenaEntrance.CAVE_ROCK;
    }

    /** Counts the cave columns in the row across the exit direction through a column. */
    private static int caveWidth(LavaArenaLayout layout, int x, int z) {
        int acrossX = -layout.exitZ();
        int acrossZ = layout.exitX();
        int width = 1;
        for (int sign : new int[] { -1, 1 }) {
            int step = 1;
            while (layout.entranceAt(x + sign * step * acrossX, z + sign * step * acrossZ) == LavaArenaEntrance.CAVE) {
                width++;
                step++;
            }
        }
        return width;
    }

    @Test
    void theEntranceLiesOnTheShortestAxisWithRoomForTheStairway() {
        forEachLayout((layout, description) -> {
            ArenaShape shape = layout.shape();
            double rim = shape.entranceRim();
            double shortestRoomy = Double.MAX_VALUE;
            double longest = 0;
            for (int axis = 0; axis < 4; axis++) {
                double radius = shape.rimRadius(axis * Math.PI / 2);
                longest = Math.max(longest, radius);
                if (radius >= ArenaShape.MIN_ENTRANCE_RIM) {
                    shortestRoomy = Math.min(shortestRoomy, radius);
                }
            }
            assertEquals(shortestRoomy == Double.MAX_VALUE ? longest : shortestRoomy, rim, 1.0E-9, description);
        });
    }

    @Test
    void aLavaFreeStairwayLeadsFromTheCaveDownToTheFloor() {
        forEachLayout((layout, description) -> {
            int width = layout.width();
            boolean[][] visited = new boolean[width][width];
            ArrayDeque<int[]> queue = new ArrayDeque<>();
            queue.add(new int[] { layout.arrivalX(), layout.arrivalZ() });
            visited[layout.arrivalX()][layout.arrivalZ()] = true;
            boolean floorReached = false;
            while (!queue.isEmpty()) {
                int[] at = queue.removeFirst();
                for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                    int nx = at[0] + step[0];
                    int nz = at[1] + step[1];
                    if (!layout.isWalkableZone(nx, nz) || visited[nx][nz]
                            || Math.abs(layout.surfaceAt(nx, nz) - layout.surfaceAt(at[0], at[1])) > 1) {
                        continue;
                    }
                    byte kind = layout.entranceAt(nx, nz);
                    if (kind == LavaArenaEntrance.OPEN) {
                        floorReached |= layout.entranceAt(at[0], at[1]) == LavaArenaEntrance.APRON;
                    } else if (kind != LavaArenaEntrance.RAIL_GAP) {
                        visited[nx][nz] = true;
                        queue.add(new int[] { nx, nz });
                    }
                }
            }
            assertTrue(floorReached, "The stairway must lead from the arrival to the floor: " + description);
            int stairs = 0;
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    byte kind = layout.entranceAt(x, z);
                    if (kind != LavaArenaEntrance.OPEN && kind != LavaArenaEntrance.CAVE
                            && kind != LavaArenaEntrance.CAVE_ROCK) {
                        assertTrue(layout.shoreDistance(x, z) >= 3, "The stairway must stay away from lava at " + x + ","
                                + z + ": " + description);
                    }
                    if (layout.entrance().isStair(x, z)) {
                        stairs++;
                    }
                }
            }
            assertTrue(stairs >= LavaArenaEntrance.CAVE_FLOOR - LavaArenaEntrance.STAIR_BOTTOM,
                    "Only " + stairs + " stair blocks: " + description);
        });
    }

    @Test
    void everyStairAscendsInItsFacingDirection() {
        forEachLayout((layout, description) -> {
            LavaArenaEntrance entrance = layout.entrance();
            for (int x = 1; x < layout.width() - 1; x++) {
                for (int z = 1; z < layout.width() - 1; z++) {
                    if (!entrance.isStair(x, z)) {
                        continue;
                    }
                    int height = layout.groundAt(x, z);
                    int up = plannedHeight(layout, x + entrance.ascentX(x, z), z + entrance.ascentZ(x, z));
                    int down = plannedHeight(layout, x - entrance.ascentX(x, z), z - entrance.ascentZ(x, z));
                    assertTrue(up == height || up == height + 1, "The stair at " + x + "," + z
                            + " must lead up to the next step or landing: " + description);
                    assertEquals(height - 1, down, "The stair at " + x + "," + z + " must lead down one block: "
                            + description);
                }
            }
        });
    }

    /** Returns the height a stairway column was planned at, including worn steps whose stair block is missing. */
    private static int plannedHeight(LavaArenaLayout layout, int x, int z) {
        byte kind = layout.entranceAt(x, z);
        assertTrue(kind == LavaArenaEntrance.PATH || kind == LavaArenaEntrance.TERRACE
                || kind == LavaArenaEntrance.STAIR_GAP, "Stairs must lie between stairway columns");
        return layout.groundAt(x, z) + (kind == LavaArenaEntrance.STAIR_GAP ? 1 : 0);
    }

    @Test
    void theStairwayIsRailedWornAndVariesBetweenSeeds() {
        Set<Integer> courses = new HashSet<>();
        int[] worn = new int[2];
        forEachLayout((layout, description) -> {
            courses.add(layout.entrance().side());
            int rails = 0;
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    byte kind = layout.entranceAt(x, z);
                    rails += kind == LavaArenaEntrance.RAIL ? 1 : 0;
                    worn[0] += kind == LavaArenaEntrance.STAIR_GAP ? 1 : 0;
                    worn[1] += kind == LavaArenaEntrance.RAIL_GAP ? 1 : 0;
                }
            }
            assertTrue(rails >= 10, "Only " + rails + " railing columns: " + description);
        });
        assertEquals(Set.of(-1, 0, 1), courses, "The stairway must lead straight down or sideways to either side");
        assertTrue(worn[0] > 0 && worn[1] > 0, "Some steps and railings must be worn");
    }

    @Test
    void theStairwayEndsOnALevelApronWithGentleSurroundings() {
        int smallest = LavaArenaEntrance.APRON_ROWS * (2 + 2 * LavaArenaEntrance.APRON_MIN_SPREAD);
        int[] uneven = new int[1];
        forEachLayout((layout, description) -> {
            int apron = 0;
            int minX = Integer.MAX_VALUE;
            int minZ = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE;
            int maxZ = Integer.MIN_VALUE;
            for (int x = 1; x < layout.width() - 1; x++) {
                for (int z = 1; z < layout.width() - 1; z++) {
                    if (layout.entranceAt(x, z) != LavaArenaEntrance.APRON) {
                        continue;
                    }
                    apron++;
                    minX = Math.min(minX, x);
                    minZ = Math.min(minZ, z);
                    maxX = Math.max(maxX, x);
                    maxZ = Math.max(maxZ, z);
                    assertTrue(layout.isWalkableZone(x, z), "The apron must be walkable: " + description);
                    assertEquals(LavaArenaEntrance.STAIR_BOTTOM, layout.surfaceAt(x, z),
                            "The apron must be level with the stairway's foot: " + description);
                    for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                        int nx = x + step[0];
                        int nz = z + step[1];
                        if (layout.entranceAt(nx, nz) == LavaArenaEntrance.OPEN) {
                            assertTrue(layout.isWalkableZone(nx, nz) && Math.abs(layout.surfaceAt(nx, nz)
                                    - LavaArenaEntrance.STAIR_BOTTOM) <= 1, "The ground next to the apron at " + nx
                                    + "," + nz + " must be walkable and at most one block higher or lower: "
                                    + description);
                        }
                    }
                }
            }
            assertTrue(apron >= smallest, "Only " + apron + " apron columns: " + description);
            uneven[0] += apron < (maxX - minX + 1) * (maxZ - minZ + 1) ? 1 : 0;
        });
        assertTrue(uneven[0] * 10 >= 9 * SEEDS.length * AREAS.length * SHARES.length,
                "The apron must mostly have an uneven outline, not a rectangle: " + uneven[0]);
    }

    @Test
    void aStraightStairwayLinesUpWithThePortal() {
        forEachLayout((layout, description) -> {
            if (layout.entrance().side() != 0) {
                return;
            }
            int min = Integer.MAX_VALUE;
            int max = Integer.MIN_VALUE;
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    byte kind = layout.entranceAt(x, z);
                    if (kind == LavaArenaEntrance.PATH || kind == LavaArenaEntrance.STAIR_GAP) {
                        min = Math.min(min, layout.shape().lateral(x, z));
                        max = Math.max(max, layout.shape().lateral(x, z));
                    }
                }
            }
            // The portal spans the lateral positions -1 to 2.
            assertTrue(min + max == 1 && (max - min == 1 || max - min == 3), "The stairway spans the lateral positions "
                    + min + " to " + max + " instead of the portal's middle: " + description);
        });
    }

    @Test
    void theChamberWallsDoNotMirrorEachOther() {
        forEachLayout((layout, description) -> {
            Map<Integer, int[]> rows = new HashMap<>();
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (layout.entranceAt(x, z) == LavaArenaEntrance.CAVE && !layout.entrance().isTunnel(x, z)) {
                        int lateral = layout.shape().lateral(x, z);
                        int[] row = rows.computeIfAbsent(layout.shape().axial(x, z),
                                axial -> new int[] { Integer.MAX_VALUE, Integer.MIN_VALUE });
                        row[0] = Math.min(row[0], lateral);
                        row[1] = Math.max(row[1], lateral);
                    }
                }
            }
            // Mirrored about the portal's middle, the lowest lateral position -l pairs with the highest l + 1.
            long uneven = rows.values().stream().filter(row -> -row[0] != row[1] - 1).count();
            assertTrue(uneven >= 2, "Only " + uneven + " chamber rows are uneven: " + description);
        });
    }

    @Test
    void theEntranceProtectsTheCaveAndTheStairway() {
        forEachLayout((layout, description) -> {
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (layout.entranceAt(x, z) != LavaArenaEntrance.OPEN) {
                        assertTrue(layout.isProtectedEntrance(x, z), "Unprotected entrance at " + x + "," + z + ": "
                                + description);
                    } else if (layout.isProtectedEntrance(x, z)) {
                        assertFalse(layout.isLava(x, z), "The protected entrance must not reach the lava: "
                                + description);
                    }
                }
            }
        });
    }

    @Test
    void theFloorKeepsItsReliefBeyondTheEntrance() {
        forEachLayout((layout, description) -> {
            int ground = 0;
            int atLavaLevel = 0;
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (layout.isInterior(x, z) && !layout.isLava(x, z)) {
                        ground++;
                        atLavaLevel += layout.groundAt(x, z) == LavaArenaLayout.LAVA_LEVEL ? 1 : 0;
                    }
                }
            }
            assertTrue(atLavaLevel * 4 < ground, atLavaLevel + " of " + ground
                    + " floor columns are flattened to the lava surface: " + description);
        });
    }

    @Test
    void theCrestRingIsHighEnoughEverywhere() {
        forEachLayout((layout, description) -> {
            int crestFrom = LavaArenaLayout.FOOT_WIDTH + LavaArenaLayout.WALL_WIDTH;
            int peak = 0;
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (layout.shape().contains(x, z)) {
                        peak = Math.max(peak, layout.groundAt(x, z));
                        // The stairway may cut a notch into the crest, which the crest beyond it still closes.
                        if (layout.mountainDepth(x, z) >= crestFrom && !isWayColumn(layout, x, z)) {
                            assertTrue(layout.groundAt(x, z) >= LavaArenaLayout.CREST_MIN,
                                    "Crest too low at " + x + "," + z + ": " + description);
                        }
                    }
                }
            }
            assertTrue(peak <= LavaArenaLayout.HEIGHT - 3, "Peaks reach the roof: " + description);
        });
    }

    @Test
    void thePeaksDifferInHeight() {
        LavaArenaLayout layout = new LavaArenaLayout(10000, LavaTerrain.craterOnly(20), 5);
        int[] heights = new int[LavaArenaLayout.HEIGHT];
        for (int x = 0; x < layout.width(); x++) {
            for (int z = 0; z < layout.width(); z++) {
                if (layout.shape().contains(x, z) && layout.mountainDepth(x, z) >= 20) {
                    heights[layout.groundAt(x, z)]++;
                }
            }
        }
        long distinct = Arrays.stream(heights).filter(count -> count > 0).count();
        assertTrue(distinct >= 8, "The crest has only " + distinct + " different heights");
    }

    @Test
    void theFootSlopeAndTheInteriorFormAnAscendingStaircase() {
        forEachLayout((layout, description) -> {
            for (int x = 0; x < layout.width() - 1; x++) {
                for (int z = 0; z < layout.width() - 1; z++) {
                    for (int[] step : List.of(new int[] { 1, 0 }, new int[] { 0, 1 })) {
                        int nx = x + step[0];
                        int nz = z + step[1];
                        if (layout.isWalkableZone(x, z) && layout.isWalkableZone(nx, nz)) {
                            assertTrue(Math.abs(layout.surfaceAt(x, z) - layout.surfaceAt(nx, nz)) <= 1,
                                    "Step higher than one block at " + x + "," + z + ": " + description);
                        }
                    }
                }
            }
        });
    }

    @Test
    void theWallsAboveTheFootAreSteep() {
        LavaArenaLayout layout = new LavaArenaLayout(10000, LavaTerrain.craterOnly(20), 3);
        long climbable = 0;
        long wallColumns = 0;
        for (int x = 0; x < layout.width() - 1; x++) {
            for (int z = 0; z < layout.width() - 1; z++) {
                float depth = layout.mountainDepth(x, z);
                // The wall begins where the foot slope ends, which varies along the rim.
                float foot = layout.footWidth(x, z);
                if (depth > foot + 2 && depth < foot + LavaArenaLayout.WALL_WIDTH - 2) {
                    wallColumns++;
                    if (Math.abs(layout.groundAt(x, z) - layout.groundAt(x + 1, z)) <= 1
                            && Math.abs(layout.groundAt(x, z) - layout.groundAt(x, z + 1)) <= 1) {
                        climbable++;
                    }
                }
            }
        }
        assertTrue(climbable * 10 < wallColumns, climbable + " of " + wallColumns + " wall columns are climbable");
    }

    @Test
    void magmaOnlySitsDirectlyAtTheShore() {
        forEachLayout((layout, description) -> {
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (layout.isMagma(x, z)) {
                        assertTrue(layout.shoreDistance(x, z) <= 1.5F, "Magma away from lava at " + x + "," + z
                                + ": " + description);
                    }
                }
            }
        });
    }
}
