package de.codemorra.sheeper.world.arena;

import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import de.codemorra.sheeper.registry.ModBlocks;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;

/** Checks the generated water layouts without building them into the shared test world. */
public final class WaterArenaTemplateGameTests {
    private static final int SPECIAL = ArenaLayoutDraw.DEFAULT_SPECIAL_PERCENT;
    private WaterArenaTemplateGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        // The layouts are named here, because their enum needs the registries, which listing the tests lacks.
        tests.add(new SheeperGameTests.Scenario("seeded_water_reef_scales_and_repeats",
                context -> layouts(context, WaterArenaVariant.REEF)));
        tests.add(new SheeperGameTests.Scenario("seeded_water_hall_scales_and_repeats",
                context -> layouts(context, WaterArenaVariant.HALL)));
        tests.add(new SheeperGameTests.Scenario("seeded_water_grotto_scales_and_repeats",
                context -> layouts(context, WaterArenaVariant.GROTTO)));
        tests.add(new SheeperGameTests.Scenario("seeded_water_rainbow_scales_and_repeats",
                context -> layouts(context, WaterArenaVariant.RAINBOW)));
        tests.add(new SheeperGameTests.Scenario("water_layout_draw_keeps_to_the_enabled_layouts",
                WaterArenaTemplateGameTests::layoutDraw));
    }

    /**
     * The seed draws the same layout every time and each of them among all; it draws only enabled layouts, none
     * enabled gives the reef, and every saved template ID finds its layout. The layouts' biomes need the registries,
     * so this runs here rather than in JUnit.
     */
    private static void layoutDraw(GameTestContext context) {
        List<WaterArenaVariant> all = List.of(WaterArenaVariant.values());
        List<WaterArenaVariant> hallOrGrotto = List.of(WaterArenaVariant.HALL, WaterArenaVariant.GROTTO);
        Set<WaterArenaVariant> chosen = EnumSet.noneOf(WaterArenaVariant.class);
        for (long seed = -32; seed < 32; seed++) {
            WaterArenaVariant variant = WaterArenaVariant.forSeed(seed, all, SPECIAL);
            context.expect(variant == WaterArenaVariant.forSeed(seed, all, SPECIAL),
                    "Seed " + seed + " must repeat its layout");
            chosen.add(variant);
            for (WaterArenaVariant only : all) {
                WaterArenaVariant drawn = WaterArenaVariant.forSeed(seed, List.of(only), SPECIAL);
                context.expect(drawn == only, "Seed " + seed + " with only " + only + " enabled drew " + drawn);
            }
            WaterArenaVariant drawn = WaterArenaVariant.forSeed(seed, hallOrGrotto, SPECIAL);
            context.expect(hallOrGrotto.contains(drawn), "Seed " + seed + " without the reef drew " + drawn);
            drawn = WaterArenaVariant.forSeed(seed, List.of(), SPECIAL);
            context.expect(drawn == WaterArenaVariant.REEF, "Seed " + seed + " without layouts drew " + drawn);
        }
        // Arena codes carry these tokens, so renaming a layout must not change them.
        context.expect(WaterArenaVariant.tokens().equals(List.of("reef", "hall", "grotto", "void", "rainbow"))
                && all.stream().allMatch(variant -> WaterArenaVariant.byToken(variant.token()).orElse(null) == variant),
                "The water layout tokens must stay fixed and find their layout: " + WaterArenaVariant.tokens());
        context.expect(chosen.equals(EnumSet.allOf(WaterArenaVariant.class)),
                "Sixty-four seeds must draw every layout, drew " + chosen);
        for (WaterArenaVariant variant : all) {
            context.expect(WaterArenaVariant.byTemplateId(variant.templateId()).orElse(null) == variant,
                    "The saved template ID of " + variant + " must find its layout");
        }
        context.expect(WaterArenaVariant.byTemplateId(ResourceLocations.create("sheeper", "water_basin")).isEmpty(),
                "An unknown template ID must find no layout");
        context.pass();
    }

    /**
     * A water layout: the same seed rebuilds it block for block, and from the smallest to the largest area and depth it
     * meets its area, reaches its depth exactly, keeps its portal room dry with a way into the water, and buries air
     * vents only as its density asks.
     */
    private static void layouts(GameTestContext context, WaterArenaVariant variant) {
        int smallArea = ArenaSizeLimits.MIN_AREA;
        var settings = new WaterArenaSettings(variant, WaterDepthSettings.MIN_DEPTH, 100);
        WaterArenaTemplate first = settings.template(smallArea, 23);
        WaterArenaTemplate same = settings.template(smallArea, 23);
        WaterArenaTemplate different = settings.template(smallArea, 23 + (1L << 48));
        long signature = ArenaTemplateGameTests.terrainSignature(first);
        context.expect(signature == ArenaTemplateGameTests.terrainSignature(same)
                && signature != ArenaTemplateGameTests.terrainSignature(different),
                "The same seed must reproduce the " + variant + " layout, and a different seed must change it");
        verify(context, variant, first, smallArea, WaterDepthSettings.MIN_DEPTH, 100);
        verify(context, variant, different, smallArea, WaterDepthSettings.MIN_DEPTH, 100);
        int defaultArea = 10000;
        verify(context, variant, new WaterArenaSettings(variant, 26, 50).template(defaultArea, Long.MIN_VALUE),
                defaultArea, 26, 50);
        verify(context, variant, new WaterArenaSettings(variant, WaterDepthSettings.MAX_DEPTH, 0)
                .template(ArenaSizeLimits.MAX_AREA, Long.MAX_VALUE), ArenaSizeLimits.MAX_AREA,
                WaterDepthSettings.MAX_DEPTH, 0);
        context.pass();
    }

    private static void verify(GameTestContext context, WaterArenaVariant variant, WaterArenaTemplate template,
            int target, int depth, int ventPercent) {
        String name = variant + " at area " + target + ", depth " + depth + ", vents " + ventPercent + " percent";
        context.expect(Math.abs(template.area() - target) <= target / 10,
                "The " + name + " must be within ten percent of its target area, measured " + template.area());
        context.expect(template.size().getX() <= 2 * ArenaShape.MAX_HALF_SPAN + 1,
                "The " + name + " must fit the generator envelope, width " + template.size().getX());
        verifyDepth(context, name, template, depth);
        verifyVents(context, name, template, ventPercent);
        verifyWayIntoTheWater(context, name, template);
    }

    /** No water lies deeper than the depth below the surface, and somewhere the floor lies exactly that deep. */
    private static void verifyDepth(GameTestContext context, String name, WaterArenaTemplate template, int depth) {
        int width = template.size().getX();
        int surface = template.surface();
        int deepest = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                if (!template.isInsideShell(x, z)) {
                    continue;
                }
                for (int y = 0; y <= surface; y++) {
                    if (isWater(template, x, y, z)) {
                        deepest = Math.max(deepest, surface + 1 - y);
                        break;
                    }
                }
            }
        }
        context.expect(deepest == depth, "The " + name + " must hold water exactly as deep as its depth, was "
                + deepest);
    }

    /** No vents without density; with the full density at least one, and no more than one per 300 blocks². */
    private static void verifyVents(GameTestContext context, String name, WaterArenaTemplate template,
            int ventPercent) {
        int vents = 0;
        for (int x = 0; x < template.size().getX(); x++) {
            for (int z = 0; z < template.size().getZ(); z++) {
                for (int y = 0; y < template.size().getY(); y++) {
                    if (template.blockAt(x, y, z).is(ModBlocks.AIR_VENT.get())) {
                        vents++;
                    }
                }
            }
        }
        // The layouts count the floor they flood, which stays within the area's tolerance.
        int most = Math.round(template.area() * 1.1F * ventPercent / 100F / WaterArenaAir.AREA_PER_VENT_AT_FULL_DENSITY);
        context.expect(ventPercent == 0 ? vents == 0 : vents >= 1 && vents <= most,
                "The " + name + " must bury between " + (ventPercent == 0 ? 0 : 1) + " and " + most
                        + " air vents, buried " + vents);
    }

    /**
     * The arrival stands dry, and a walk from it over dry ground, through the barrier, reaches a block beside the
     * water at the height of the feet or one below.
     */
    static void verifyWayIntoTheWater(GameTestContext context, String name, WaterArenaTemplate template) {
        boolean[][][] standing = ArenaTemplateGameTests.standing(template);
        BlockPos arrival = template.arrival();
        context.expect(standing[arrival.getX()][arrival.getZ()][arrival.getY()]
                && !isWater(template, arrival.getX(), arrival.getY(), arrival.getZ()),
                "The arrival in the " + name + " must offer dry standing room");
        int width = standing.length;
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(arrival);
        standing[arrival.getX()][arrival.getZ()][arrival.getY()] = false;
        while (!queue.isEmpty()) {
            BlockPos pos = queue.removeFirst();
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                int x = pos.getX() + direction.getStepX();
                int z = pos.getZ() + direction.getStepZ();
                if (x < 0 || z < 0 || x >= width || z >= width) {
                    continue;
                }
                if (isWater(template, x, pos.getY(), z) || isWater(template, x, pos.getY() - 1, z)) {
                    return;
                }
                for (int y = pos.getY() - 1; y <= pos.getY() + 1; y++) {
                    if (y > 0 && y < standing[x][z].length && standing[x][z][y]) {
                        standing[x][z][y] = false;
                        queue.add(new BlockPos(x, y, z));
                    }
                }
            }
        }
        context.expect(false, "A dry way must lead from the arrival in the " + name + " to the water");
    }

    private static boolean isWater(WaterArenaTemplate template, int x, int y, int z) {
        return y >= 0 && y < template.size().getY() && template.blockAt(x, y, z).getFluidState().is(FluidTags.WATER);
    }
}
