package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.util.ResourceLocations;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;

/**
 * The layouts of the water arena: each a complete flooded arena with its own interior, edge and portal room. Each
 * layout is its own template, so a reservation keeps the layout it was built with.
 */
public enum WaterArenaVariant {
    /**
     * A reef lagoon in a closed rock shell with a vaulted roof curving in from the wall and two or three pillars, open in a
     * few holes, around a clearing in a ring of reef rock; a stair tunnel leads down from the raised portal hall.
     */
    REEF("water_reef", ArenaBiomes.WATER,
            // The basin's outline with its portal hall raised in the rock; only the hall and the outline are used.
            new BasinFeatures(false, false, true, false, true, false, false, true)),
    /**
     * A flooded, ruined hall of stone bricks, calcite and aged copper: pillars on a grid of bays under a ceiling on the
     * water with a few broken pockets of air, a sunken fountain ring in the middle; the gallery behind one short side
     * lies halfway down the water, reached through a dry opening in the wall, one block of land before its barrier.
     */
    HALL("water_hall", ArenaBiomes.WATER_HALL,
            // The basin's outline with its portal hall raised in the rock; only the hall and the axis are used.
            new BasinFeatures(false, false, true, false, true, false, false, true)),
    /**
     * A flooded, closed cave of chambers under a rock ceiling hanging into the water, with pillars, dripstone, a few
     * domes of air and a ring of boulders and dripstone around the middle, lit only by glowing blocks; the gallery
     * behind it lies halfway down the water, reached through a dry opening in the cave wall before its barrier.
     */
    GROTTO("water_grotto", ArenaBiomes.WATER_GROTTO,
            // The basin's outline with its portal hall raised in the rock; only the hall and the axis are used.
            new BasinFeatures(false, false, true, false, true, false, false, true));

    // Keeps the water layouts apart from the lava and lightning layouts drawn from the same arena seed.
    private static final long ELEMENT_SALT = 0x51e0c7a93f2d68b4L;
    // Keeps the layout draw independent of the other random choices made from the same seed.
    private static final long LAYOUT_SALT = 0x6a94d3e17b0c25f8L;

    private final ResourceLocation templateId;
    private final ResourceKey<Biome> biome;
    private final BasinFeatures features;

    WaterArenaVariant(String path, ResourceKey<Biome> biome, BasinFeatures features) {
        templateId = ResourceLocations.create(SheeperMod.MODID, path);
        this.biome = biome;
        this.features = features;
    }

    /** Returns the skeleton every water layout builds on: the mountains' basin, lifted by the water depth. */
    ArenaSkeleton skeleton() {
        return ArenaSkeleton.MOUNTAINS;
    }

    /** Returns the parts of the basin this layout uses. */
    BasinFeatures features() {
        return features;
    }

    /**
     * Returns the seed from which this layout generates an arena, so the same arena seed gives a different arena in
     * each layout and in each element. The salt follows the declaration order, so new layouts go at the end.
     */
    long generationSeed(long seed) {
        return seed ^ ELEMENT_SALT ^ ordinal() * 0x9e3779b97f4a7c15L;
    }

    /** Returns the template ID that a reservation of this layout stores. */
    ResourceLocation templateId() {
        return templateId;
    }

    /** Returns the biome written into this layout's arenas, which gives it its atmosphere and water colours. */
    ResourceKey<Biome> biome() {
        return biome;
    }

    /** Finds the layout of a saved template ID; empty for an unknown or former ID. */
    static Optional<WaterArenaVariant> byTemplateId(ResourceLocation id) {
        return Arrays.stream(values()).filter(variant -> variant.templateId.equals(id)).findFirst();
    }

    /**
     * Chooses the layout of a new arena from its seed, so that the same arena code gives the same layout wherever the
     * same layouts are enabled.
     *
     * @param enabled the enabled layouts; none falls back to {@link #REEF}
     */
    public static WaterArenaVariant forSeed(long seed, List<WaterArenaVariant> enabled) {
        List<WaterArenaVariant> choices = Arrays.stream(values()).filter(enabled::contains).toList();
        if (choices.isEmpty()) {
            return REEF;
        }
        return choices.get(new SplittableRandom(seed ^ LAYOUT_SALT).nextInt(choices.size()));
    }
}
