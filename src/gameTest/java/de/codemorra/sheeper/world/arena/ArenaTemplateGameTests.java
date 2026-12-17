package de.codemorra.sheeper.world.arena;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.GameTestGroup;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Checks generated layouts without building large variants into the shared test world. */
public final class ArenaTemplateGameTests {
    /**
     * Generation settings of the samples, written out so that a changed config default does not change them; that the
     * same seed gives the same arena is checked against stored fingerprints in {@link ArenaFingerprintGameTests}.
     */
    private static final LavaTerrain TERRAIN = new LavaTerrain(15, 10, true, true, true, 400);
    private static final int WATER_PERCENT = 15;
    private ArenaTemplateGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("seeded_lava_arena_scales_and_changes_with_the_seed", ArenaTemplateGameTests::layouts)
                .in(GameTestGroup.LAVA));
        tests.add(new SheeperGameTests.Scenario("seeded_lightning_arena_scales_and_changes_with_the_seed",
                context -> lightningLayouts(context, LightningArenaVariant.FOREST)).in(GameTestGroup.LIGHTNING));
        tests.add(new SheeperGameTests.Scenario("seeded_lightning_island_scales_and_changes_with_the_seed",
                context -> lightningLayouts(context, LightningArenaVariant.ISLAND)).in(GameTestGroup.LIGHTNING));
        tests.add(new SheeperGameTests.Scenario("seeded_lightning_desert_scales_and_changes_with_the_seed",
                context -> lightningLayouts(context, LightningArenaVariant.DESERT)).in(GameTestGroup.LIGHTNING));
        tests.add(new SheeperGameTests.Scenario("seeded_lightning_void_scales_and_changes_with_the_seed",
                context -> lightningLayouts(context, LightningArenaVariant.VOID)).in(GameTestGroup.LIGHTNING));
        tests.add(new SheeperGameTests.Scenario("seeded_lightning_rainbow_scales_and_changes_with_the_seed",
                context -> lightningLayouts(context, LightningArenaVariant.RAINBOW)).in(GameTestGroup.LIGHTNING));
        tests.add(new SheeperGameTests.Scenario("built_portal_halls_lead_from_the_arrival_out_of_the_cave",
                ArenaTemplateGameTests::portalHalls).in(GameTestGroup.LAVA, GameTestGroup.LIGHTNING));
    }

    private static void layouts(GameTestContext context) {
        int smallArea = ArenaSizeLimits.MIN_AREA;
        // Every further lava form and geysers, set here rather than taken from the config.
        LavaTerrain terrain = TERRAIN;
        LavaArenaTemplate first = new LavaArenaTemplate(LavaArenaVariant.MOUNTAINS, smallArea, terrain, 23);
        LavaArenaTemplate different = new LavaArenaTemplate(LavaArenaVariant.MOUNTAINS, smallArea, terrain, 23 + (1L << 48));
        context.expect(first.id().equals(different.id()), "The stable template ID must survive a seed change");
        context.expect(terrainSignature(first) != terrainSignature(different),
                "A different seed must change terrain and features");

        int defaultArea = 10000;
        int maxArea = ArenaSizeLimits.MAX_AREA;
        verifyLayout(context, first, smallArea, Blocks.LAVA);
        verifyLayout(context, different, smallArea, Blocks.LAVA);
        verifyLayout(context, new LavaArenaTemplate(LavaArenaVariant.MOUNTAINS, defaultArea, terrain, Long.MIN_VALUE),
                defaultArea, Blocks.LAVA);
        verifyLayout(context, new LavaArenaTemplate(LavaArenaVariant.MOUNTAINS, maxArea,
                LavaTerrain.craterOnly(LavaArenaLimits.MAX_CRATER_LAKE_PERCENT), Long.MAX_VALUE), maxArea, Blocks.LAVA);

        // The rainbow layout, which builds on the mountains, through its own template.
        LavaArenaSettings rainbow = new LavaArenaSettings(LavaArenaVariant.RAINBOW, terrain);
        LavaArenaTemplate rainbowFirst = rainbow.template(smallArea, 23);
        context.expect(terrainSignature(rainbowFirst) != terrainSignature(rainbow.template(smallArea, 23 + (1L << 48))),
                "A different seed must change the rainbow layout");
        verifyLayout(context, rainbowFirst, smallArea, Blocks.LAVA);
        verifyLayout(context, rainbow.template(defaultArea, Long.MIN_VALUE), defaultArea, Blocks.LAVA);
        verifyLayout(context, new LavaArenaSettings(LavaArenaVariant.RAINBOW,
                LavaTerrain.craterOnly(LavaArenaLimits.MAX_CRATER_LAKE_PERCENT)).template(maxArea, Long.MAX_VALUE),
                maxArea, Blocks.LAVA);
        context.pass();
    }

    /**
     * A lightning layout, the forest valley, the island, the desert or the void: a different seed changes it, and trees,
     * stones, logs and water still leave the floor walkable from the arrival, from the smallest to the largest area
     * and up to the largest water share.
     */
    private static void lightningLayouts(GameTestContext context, LightningArenaVariant variant) {
        int smallArea = ArenaSizeLimits.MIN_AREA;
        int water = WATER_PERCENT;
        var first = new LightningArenaSettings(variant, water).template(smallArea, 23);
        var different = new LightningArenaSettings(variant, water).template(smallArea, 23 + (1L << 48));
        context.expect(terrainSignature(first) != terrainSignature(different),
                "A different seed must change the " + variant + " layout");
        verifyLayout(context, first, smallArea, Blocks.WATER);
        verifyLayout(context, different, smallArea, Blocks.WATER);
        int defaultArea = 10000;
        verifyLayout(context, new LightningArenaSettings(variant, water)
                .template(defaultArea, Long.MIN_VALUE), defaultArea, Blocks.WATER);
        verifyLayout(context, new LightningArenaSettings(variant,
                LightningArenaSettings.MAX_WATER_PERCENT).template(ArenaSizeLimits.MAX_AREA, Long.MAX_VALUE),
                ArenaSizeLimits.MAX_AREA, Blocks.WATER);
        context.pass();
    }

    /**
     * Every layout's built portal hall, lava and lightning, leaves standing room at the arrival and a walkable way from
     * it out of the cave: its pillars, lanterns, rubble and plants never block the corridor.
     */
    private static void portalHalls(GameTestContext context) {
        List<BasinArenaTemplate> templates = new ArrayList<>();
        for (long seed : new long[] { 23, 42 }) {
            for (LightningArenaVariant variant : LightningArenaVariant.values()) {
                templates.add(new LightningArenaSettings(variant, 15).template(ArenaSizeLimits.MIN_AREA, seed));
            }
            for (LavaArenaVariant variant : LavaArenaVariant.values()) {
                templates.add(new LavaArenaSettings(variant, LavaTerrain.craterOnly(20)).template(ArenaSizeLimits.MIN_AREA,
                        seed));
            }
        }
        for (BasinArenaTemplate template : templates) {
            String name = template.id().getPath();
            boolean[][][] standing = standing(template);
            BlockPos arrival = template.arrival();
            context.expect(standing[arrival.getX()][arrival.getZ()][arrival.getY()],
                    "The arrival in the " + name + " hall must offer safe standing room");
            boolean[][] reached = reach(standing, arrival);
            boolean out = false;
            for (int x = 0; x < reached.length && !out; x++) {
                for (int z = 0; z < reached.length && !out; z++) {
                    out = reached[x][z] && template.layout.entranceAt(x, z) != LavaArenaEntrance.CAVE;
                }
            }
            context.expect(out, "A walkable way must lead from the arrival out of the " + name + " hall");
        }
        context.pass();
    }

    static long terrainSignature(BasinArenaTemplate template) {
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

    /**
     * @param fluid the element's fluid, which the interior must hold
     */
    private static void verifyLayout(GameTestContext context, BasinArenaTemplate template, int target, Block fluid) {
        int width = template.size().getX();
        int top = template.size().getY() - 1;
        context.expect(Math.abs(template.area() - target) <= target / 10,
                "The grid area inside the rim must be within ten percent of the target");
        context.expect(width <= 2 * ArenaShape.MAX_HALF_SPAN + 1,
                "The complete mountain range must fit the generator envelope");

        boolean[][][] standing = standing(template);
        int fluidColumns = 0;
        int interiorFluid = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (!template.isInsideShell(x, z)) {
                    continue;
                }
                int y = top - 1;
                // A void column holds nothing but air.
                while (y > 0 && template.blockAt(x, y, z).isAir()) {
                    y--;
                }
                if (template.blockAt(x, y, z).is(fluid)) {
                    fluidColumns++;
                    interiorFluid += template.layout.isInterior(x, z) ? 1 : 0;
                }
            }
        }
        context.expect(fluidColumns > 0, "Decoration must place real " + fluid + " in the interior");
        BlockPos arrival = template.arrival();
        BlockPos exit = arrival.relative(template.arrivalFacing(), 3);
        context.expect(standing[arrival.getX()][arrival.getZ()][arrival.getY()]
                && standing[exit.getX()][exit.getZ()][exit.getY()],
                "The arrival and the way three blocks towards the exit must offer safe standing room");
        int reachable = 0;
        for (boolean[] row : reach(standing, arrival)) {
            for (boolean reached : row) {
                reachable += reached ? 1 : 0;
            }
        }
        // A ring of plateaus leaves no walkable mountain foot to make up for the water inside the rim, so there the
        // share counts the dry interior only.
        int walkable = template.layout.features().plateauRing() ? target - interiorFluid : target;
        context.expect(reachable >= walkable * 0.65, "Only " + reachable
                + " walkable columns are reachable from the arrival for target area " + target + " ("
                + interiorFluid + " columns of fluid inside the rim)");
    }

    /**
     * Returns the standing positions per column: feet in two free blocks above a safe solid block. The cave lies below
     * the mountain's surface, so every column can hold several.
     */
    static boolean[][][] standing(BasinArenaTemplate template) {
        int width = template.size().getX();
        int top = template.size().getY() - 1;
        boolean[][][] standing = new boolean[width][width][top + 1];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (!template.isInsideShell(x, z)) {
                    continue;
                }
                BlockState[] column = new BlockState[top + 1];
                for (int y = 0; y <= top; y++) {
                    column[y] = template.blockAt(x, y, z);
                }
                for (int y = 1; y + 1 < top; y++) {
                    BlockState floor = column[y - 1];
                    standing[x][z][y] = !passable(floor) && floor.getFluidState().isEmpty()
                            && !floor.is(Blocks.MAGMA_BLOCK) && passable(column[y]) && passable(column[y + 1]);
                }
            }
        }
        return standing;
    }

    /**
     * Players walk through air, through the barrier that seals the cave and through plants and other blocks without
     * collision, but not through fluids.
     */
    private static boolean passable(BlockState state) {
        return state.isAir() || state.is(ModBlocks.ARENA_BARRIER.get())
                || state.getFluidState().isEmpty() && state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
    }

    /**
     * Returns the columns that a walk from the arrival reaches with steps of at most one block; uses up the standing
     * positions it walks.
     */
    private static boolean[][] reach(boolean[][][] standing, BlockPos arrival) {
        int width = standing.length;
        boolean[][] reachedColumn = new boolean[width][width];
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(arrival);
        standing[arrival.getX()][arrival.getZ()][arrival.getY()] = false;
        while (!queue.isEmpty()) {
            BlockPos pos = queue.removeFirst();
            reachedColumn[pos.getX()][pos.getZ()] = true;
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                int x = pos.getX() + direction.getStepX();
                int z = pos.getZ() + direction.getStepZ();
                for (int y = pos.getY() - 1; y <= pos.getY() + 1; y++) {
                    if (x >= 0 && z >= 0 && x < width && z < width && y > 0 && y < standing[x][z].length
                            && standing[x][z][y]) {
                        standing[x][z][y] = false;
                        queue.add(new BlockPos(x, y, z));
                    }
                }
            }
        }
        return reachedColumn;
    }
}
