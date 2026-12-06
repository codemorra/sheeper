package de.codemorra.sheeper.world.arena;

import java.util.ArrayDeque;
import java.util.List;

import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;

/** Checks generated layouts without building large variants into the shared test world. */
public final class ArenaTemplateGameTests {
    private ArenaTemplateGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("seeded_lava_arena_scales_and_repeats", ArenaTemplateGameTests::layouts));
    }

    private static void layouts(GameTestContext context) {
        int smallArea = ArenaSizeLimits.MIN_AREA;
        LavaArenaTemplate first = new LavaArenaTemplate(smallArea, 23);
        LavaArenaTemplate same = new LavaArenaTemplate(smallArea, 23);
        LavaArenaTemplate different = new LavaArenaTemplate(smallArea, 23 + (1L << 48));
        context.expect(first.id().equals(same.id()) && first.id().equals(different.id()),
                "The stable template ID must survive a seed change");
        long signature = terrainSignature(first);
        context.expect(signature == terrainSignature(same) && signature != terrainSignature(different),
                "The same seed must reproduce terrain and features, and a different seed must change them");

        int defaultArea = LavaSheeperConfig.LAVA_TARGET_AREA.get();
        int maxArea = ArenaSizeLimits.MAX_AREA;
        verifyLayout(context, first, smallArea);
        verifyLayout(context, different, smallArea);
        verifyLayout(context, new LavaArenaTemplate(defaultArea, Long.MIN_VALUE), defaultArea);
        verifyLayout(context, new LavaArenaTemplate(maxArea, Long.MAX_VALUE), maxArea);
        // A world saved during the larger preview range must still be able to reconstruct its arena.
        int savedPreviewArea = 40000;
        verifyLayout(context, new LavaArenaTemplate(savedPreviewArea, -73), savedPreviewArea);
        context.pass();
    }

    private static long terrainSignature(LavaArenaTemplate template) {
        long signature = 31 + template.size().getX();
        for (int x = 0; x < template.size().getX(); x++) {
            for (int z = 0; z < template.size().getZ(); z++) {
                for (int y = 0; y < template.size().getY(); y++) {
                    signature = 31 * signature + template.blockAt(x, y, z).hashCode();
                }
            }
        }
        return signature;
    }

    private static void verifyLayout(GameTestContext context, LavaArenaTemplate template, int target) {
        int width = template.size().getX();
        int roof = template.size().getY() - 1;
        context.expect(Math.abs(template.area() - target) <= target / 10,
                "The grid area inside the rim must be within ten percent of the target");
        context.expect(width <= 2 * ArenaShape.MAX_HALF_SPAN + 1,
                "The complete shell and ridge must fit the generator envelope");

        int[][] walkable = new int[width][width];
        int lavaColumns = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (!template.isInsideShell(x, z)) {
                    continue;
                }
                int y = roof - 1;
                while (template.blockAt(x, y, z).isAir()) {
                    y--;
                }
                var surface = template.blockAt(x, y, z);
                if (surface.is(Blocks.LAVA)) {
                    lavaColumns++;
                }
                if (!surface.is(Blocks.LAVA) && !surface.is(Blocks.MAGMA_BLOCK) && y + 2 < roof) {
                    walkable[x][z] = y;
                }
            }
        }
        context.expect(lavaColumns > 0, "Decoration must place real lava in the interior");
        BlockPos arrival = template.arrival();
        context.expect(walkable[arrival.getX()][arrival.getZ()] == arrival.getY() - 1
                && walkable[arrival.getX()][arrival.getZ() + 3] == arrival.getY() - 1,
                "The arrival and the exit area three blocks south of it must stand on the same safe platform");
        int reachable = reachableColumns(walkable, arrival);
        context.expect(reachable >= target * 0.65, "Only " + reachable
                + " walkable columns are reachable from the arrival platform for target area " + target);
    }

    private static int reachableColumns(int[][] walkable, BlockPos arrival) {
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(arrival.below());
        walkable[arrival.getX()][arrival.getZ()] = 0;
        int reached = 0;
        while (!queue.isEmpty()) {
            BlockPos pos = queue.removeFirst();
            reached++;
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                int x = pos.getX() + direction.getStepX();
                int z = pos.getZ() + direction.getStepZ();
                int elevation = walkable[x][z];
                if (elevation > 0 && Math.abs(elevation - pos.getY()) <= 1) {
                    walkable[x][z] = 0;
                    queue.add(new BlockPos(x, elevation, z));
                }
            }
        }
        return reached;
    }
}
