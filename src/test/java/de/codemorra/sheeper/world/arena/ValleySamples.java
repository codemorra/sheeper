package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.List;

/**
 * Forest valley layouts with their stone circle, forest and rock outcrops, built as {@link LightningArenaTemplate}
 * builds them, the lightning islands with their stone circle and trees, the rainbow valleys with all three, and the
 * deserts and voids with their stone circle. The template's soil check needs Minecraft's blocks, so the forest here may grow on every column its own
 * rules allow, which only adds trees and logs; the outcrops leave room to the clearing, not to the floor stones. Built once: generating the layouts takes far longer than checking them.
 */
final class ValleySamples {
    private static final int[] AREAS = { ArenaSizeLimits.MIN_AREA, 10000, ArenaSizeLimits.MAX_AREA };
    private static final int[] WATER_PERCENTS = { 15, LightningArenaSettings.MAX_WATER_PERCENT };
    private static final long[] SEEDS = { 0, 7, -1, -6238207826192923213L };
    /**
     * Fewer samples for the voids, at the largest water share only: with every sample held for the whole test run,
     * more would exhaust the test heap.
     */
    private static final long[] VOID_SEEDS = { 0, -6238207826192923213L };
    /** As few for the rainbow valleys, for the same reason. */
    private static final long[] RAINBOW_SEEDS = { 7, -6238207826192923213L };

    record Sample(LavaArenaLayout layout, ValleyStoneCircle circle, ValleyForest forest, ValleyOutcrops outcrops,
            int area, int waterPercent, String description) {
    }

    /** The forest valleys. */
    static final List<Sample> ALL = build();
    /** The islands, as {@link LightningIslandTemplate} builds them, without outcrops. */
    static final List<Sample> ISLANDS = buildIslands();
    /**
     * The rainbow valleys, as {@link LightningRainbowTemplate} builds them, with trees off the barrier's columns
     * also beside the floor's small stones, which the template keeps free.
     */
    static final List<Sample> RAINBOWS = buildRainbows();
    /** The forest valleys, the islands and the rainbow valleys. */
    static final List<Sample> EVERY = every();
    /** The deserts, as {@link LightningDesertTemplate} builds them, without forest and outcrops. */
    static final List<Sample> DESERTS = buildDeserts();
    /** The voids, as {@link LightningVoidTemplate} builds them, without forest and outcrops. */
    static final List<Sample> VOIDS = buildVoids();
    /** Every lightning layout: the forest valleys, the islands, the deserts and the voids. */
    static final List<Sample> LAYOUTS = layouts();

    private ValleySamples() {
    }

    private static List<Sample> build() {
        List<Sample> samples = new ArrayList<>();
        for (int area : AREAS) {
            for (int water : WATER_PERCENTS) {
                for (long seed : SEEDS) {
                    samples.add(sample(area, water, seed));
                }
            }
        }
        return samples;
    }

    private static List<Sample> buildIslands() {
        List<Sample> samples = new ArrayList<>();
        for (int area : AREAS) {
            for (int water : WATER_PERCENTS) {
                for (long seed : SEEDS) {
                    samples.add(island(area, water, seed));
                }
            }
        }
        return samples;
    }

    private static List<Sample> buildRainbows() {
        List<Sample> samples = new ArrayList<>();
        for (int area : AREAS) {
            for (int water : WATER_PERCENTS) {
                for (long seed : RAINBOW_SEEDS) {
                    samples.add(rainbow(area, water, seed));
                }
            }
        }
        return samples;
    }

    private static List<Sample> buildDeserts() {
        List<Sample> samples = new ArrayList<>();
        for (int area : AREAS) {
            for (int water : WATER_PERCENTS) {
                for (long seed : SEEDS) {
                    samples.add(desert(area, water, seed));
                }
            }
        }
        return samples;
    }

    private static List<Sample> buildVoids() {
        List<Sample> samples = new ArrayList<>();
        for (int area : AREAS) {
            for (long seed : VOID_SEEDS) {
                samples.add(voidPlateau(area, LightningArenaSettings.MAX_WATER_PERCENT, seed));
            }
        }
        return samples;
    }

    private static List<Sample> layouts() {
        List<Sample> samples = new ArrayList<>(EVERY);
        samples.addAll(DESERTS);
        samples.addAll(VOIDS);
        return samples;
    }

    static Sample voidPlateau(int area, int waterPercent, long arenaSeed) {
        long seed = LightningArenaVariant.VOID.generationSeed(arenaSeed);
        LavaArenaLayout layout = new LavaArenaLayout(LightningArenaVariant.VOID.skeleton(), area,
                new LavaTerrain(LightningBasinTemplate.CLEARING_PERCENT, waterPercent, true, true, false, 0), seed,
                LightningArenaVariant.VOID.features());
        ValleyStoneCircle circle = new ValleyStoneCircle(layout, (x, z) -> layout.isCraterLake(x, z)
                && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN && !layout.valleyWater().isDeck(x, z), seed);
        return new Sample(layout, circle, null, null, area, waterPercent,
                "void, area " + area + ", water " + waterPercent + " percent, seed " + arenaSeed);
    }

    static Sample desert(int area, int waterPercent, long arenaSeed) {
        long seed = LightningArenaVariant.DESERT.generationSeed(arenaSeed);
        LavaArenaLayout layout = new LavaArenaLayout(LightningArenaVariant.DESERT.skeleton(), area,
                new LavaTerrain(LightningBasinTemplate.CLEARING_PERCENT, waterPercent, true, true, false, 0), seed,
                LightningArenaVariant.DESERT.features());
        ValleyStoneCircle circle = new ValleyStoneCircle(layout, (x, z) -> layout.isCraterLake(x, z)
                && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN && !layout.valleyWater().isDeck(x, z), seed);
        return new Sample(layout, circle, null, null, area, waterPercent,
                "desert, area " + area + ", water " + waterPercent + " percent, seed " + arenaSeed);
    }

    private static List<Sample> every() {
        List<Sample> samples = new ArrayList<>(ALL);
        samples.addAll(ISLANDS);
        samples.addAll(RAINBOWS);
        return samples;
    }

    static Sample island(int area, int waterPercent, long arenaSeed) {
        long seed = LightningArenaVariant.ISLAND.generationSeed(arenaSeed);
        LavaArenaLayout layout = new LavaArenaLayout(LightningArenaVariant.ISLAND.skeleton(), area,
                new LavaTerrain(LightningBasinTemplate.CLEARING_PERCENT, waterPercent, true, true, false, 0), seed,
                LightningArenaVariant.ISLAND.features());
        ValleyStoneCircle circle = new ValleyStoneCircle(layout, (x, z) -> layout.isCraterLake(x, z)
                && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN && !layout.valleyWater().isDeck(x, z), seed);
        ValleyForest forest = new ValleyForest(layout, (x, z) -> true, circle::isClearing, seed,
                ValleyForest.Kind.BROADLEAF);
        return new Sample(layout, circle, forest, null, area, waterPercent,
                "island, area " + area + ", water " + waterPercent + " percent, seed " + arenaSeed);
    }

    static Sample rainbow(int area, int waterPercent, long arenaSeed) {
        long seed = LightningArenaVariant.RAINBOW.generationSeed(arenaSeed);
        LavaArenaLayout layout = new LavaArenaLayout(LightningArenaVariant.RAINBOW.skeleton(), area,
                new LavaTerrain(LightningBasinTemplate.CLEARING_PERCENT, waterPercent, true, true, false, 0), seed,
                LightningArenaVariant.RAINBOW.features());
        ValleyStoneCircle circle = new ValleyStoneCircle(layout, (x, z) -> layout.isCraterLake(x, z)
                && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN && !layout.valleyWater().isDeck(x, z), seed);
        ValleyForest forest = new ValleyForest(layout, (x, z) -> !layout.isRingBarrier(x, z), circle::isClearing,
                seed, ValleyForest.Kind.ROUND);
        ValleyOutcrops outcrops = new ValleyOutcrops(layout, forest, circle::isClearing, seed);
        return new Sample(layout, circle, forest, outcrops, area, waterPercent,
                "rainbow, area " + area + ", water " + waterPercent + " percent, seed " + arenaSeed);
    }

    static Sample sample(int area, int waterPercent, long arenaSeed) {
        long seed = LightningArenaVariant.FOREST.generationSeed(arenaSeed);
        LavaArenaLayout layout = new LavaArenaLayout(LightningArenaVariant.FOREST.skeleton(), area,
                new LavaTerrain(LightningArenaTemplate.CLEARING_PERCENT, waterPercent, true, true, false, 0), seed,
                LightningArenaVariant.FOREST.features());
        ValleyStoneCircle circle = new ValleyStoneCircle(layout, (x, z) -> layout.isCraterLake(x, z)
                && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN && !layout.valleyWater().isDeck(x, z), seed);
        ValleyForest forest = new ValleyForest(layout, (x, z) -> true, circle::isClearing, seed);
        ValleyOutcrops outcrops = new ValleyOutcrops(layout, forest, circle::isClearing, seed);
        return new Sample(layout, circle, forest, outcrops, area, waterPercent,
                "area " + area + ", water " + waterPercent + " percent, seed " + arenaSeed);
    }
}
