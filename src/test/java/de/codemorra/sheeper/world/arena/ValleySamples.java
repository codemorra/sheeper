package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.List;

/**
 * Forest valley layouts with their stone circle, forest and rock outcrops, built as {@link LightningArenaTemplate}
 * builds them, and the lightning islands with their stone circle and trees. The template's soil check needs Minecraft's blocks, so the forest here may grow on every column its own
 * rules allow, which only adds trees and logs; the outcrops leave room to the clearing, not to the floor stones. Built once: generating the layouts takes far longer than checking them.
 */
final class ValleySamples {
    private static final int[] AREAS = { ArenaSizeLimits.MIN_AREA, 10000, ArenaSizeLimits.MAX_AREA };
    private static final int[] WATER_PERCENTS = { 15, LightningArenaSettings.MAX_WATER_PERCENT };
    private static final long[] SEEDS = { 0, 7, -1, -6238207826192923213L };

    record Sample(LavaArenaLayout layout, ValleyStoneCircle circle, ValleyForest forest, ValleyOutcrops outcrops,
            int waterPercent,
            String description) {
    }

    /** The forest valleys. */
    static final List<Sample> ALL = build();
    /** The islands, as {@link LightningIslandTemplate} builds them, without outcrops. */
    static final List<Sample> ISLANDS = buildIslands();
    /** The forest valleys and the islands. */
    static final List<Sample> EVERY = every();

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

    private static List<Sample> every() {
        List<Sample> samples = new ArrayList<>(ALL);
        samples.addAll(ISLANDS);
        return samples;
    }

    static Sample island(int area, int waterPercent, long arenaSeed) {
        long seed = LightningArenaVariant.ISLAND.generationSeed(arenaSeed);
        LavaArenaLayout layout = new LavaArenaLayout(LavaArenaVariant.ISLAND, area,
                new LavaTerrain(LightningBasinTemplate.CLEARING_PERCENT, waterPercent, true, true, false, 0), seed,
                BasinFeatures.OPEN_ISLAND);
        ValleyStoneCircle circle = new ValleyStoneCircle(layout, (x, z) -> layout.isCraterLake(x, z)
                && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN && !layout.valleyWater().isDeck(x, z), seed);
        ValleyForest forest = new ValleyForest(layout, (x, z) -> true, circle::isClearing, seed,
                ValleyForest.Kind.BROADLEAF);
        return new Sample(layout, circle, forest, null, waterPercent,
                "island, area " + area + ", water " + waterPercent + " percent, seed " + arenaSeed);
    }

    static Sample sample(int area, int waterPercent, long arenaSeed) {
        long seed = LightningArenaVariant.FOREST.generationSeed(arenaSeed);
        LavaArenaLayout layout = new LavaArenaLayout(LavaArenaVariant.MOUNTAINS, area,
                new LavaTerrain(LightningArenaTemplate.CLEARING_PERCENT, waterPercent, true, true, false, 0), seed,
                BasinFeatures.VALLEY);
        ValleyStoneCircle circle = new ValleyStoneCircle(layout, (x, z) -> layout.isCraterLake(x, z)
                && layout.entranceAt(x, z) == LavaArenaEntrance.OPEN && !layout.valleyWater().isDeck(x, z), seed);
        ValleyForest forest = new ValleyForest(layout, (x, z) -> true, circle::isClearing, seed);
        ValleyOutcrops outcrops = new ValleyOutcrops(layout, forest, circle::isClearing, seed);
        return new Sample(layout, circle, forest, outcrops, waterPercent,
                "area " + area + ", water " + waterPercent + " percent, seed " + arenaSeed);
    }
}
