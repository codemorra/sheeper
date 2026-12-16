package de.codemorra.sheeper.world.arena;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.resources.ResourceLocation;

/**
 * The layouts of the lightning arena: each a complete arena with its own interior, edge and portal room. Each layout is
 * its own template, so a reservation keeps the layout it was built with.
 */
public enum LightningArenaVariant {
    /** An alpine valley enclosed by mountains, with a spruce forest around a clearing with a stone circle. */
    FOREST("lightning_forest", ArenaSkeleton.MOUNTAINS,
            // A calm valley with a built portal hall.
            new BasinFeatures(false, false, false, true, true, true, false, true)),
    /** An island alone in the open sea that fades into fog, with the portal cave in a rock standing in the sea at its edge. */
    ISLAND("lightning_island", ArenaSkeleton.ISLAND,
            // Alone in the open sea, its floor on the valley's levels, with a built portal hall.
            new BasinFeatures(false, false, false, true, false, false, false, true)),
    /** A sand desert surrounded by quicksand up to the fog, with water only in its oases. */
    DESERT("lightning_desert", ArenaSkeleton.ISLAND,
            // Land surrounded by quicksand up to the fog, its floor on the valley's levels.
            new BasinFeatures(false, false, false, true, false, false, true, true)),
    /**
     * A devastated plateau above the void with obsidian pillars and dark trees, with the portal cave in a floating rock
     * in front of it.
     */
    VOID("lightning_void", ArenaSkeleton.VOID,
            // A plateau on the valley's levels with the lava void's floating rock, arch and stairway and a built hall
            // inside the rock.
            new BasinFeatures(false, false, true, true, false, true, false, true));

    // Keeps the lightning layouts apart from the lava layouts drawn from the same arena seed.
    private static final long ELEMENT_SALT = 0x7c3a91e5d24b6f08L;
    // Keeps the layout draw independent of the other random choices made from the same seed.
    private static final long LAYOUT_SALT = 0x3d6e8a1f52c9b047L;

    private final ResourceLocation templateId;
    private final ArenaSkeleton skeleton;
    private final BasinFeatures features;

    LightningArenaVariant(String path, ArenaSkeleton skeleton, BasinFeatures features) {
        templateId = ResourceLocations.create(SheeperMod.MODID, path);
        this.skeleton = skeleton;
        this.features = features;
    }

    /** Returns the skeleton this layout builds on. */
    ArenaSkeleton skeleton() {
        return skeleton;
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

    /** Finds the layout of a saved template ID; empty for an unknown or former ID. */
    static Optional<LightningArenaVariant> byTemplateId(ResourceLocation id) {
        return Arrays.stream(values()).filter(variant -> variant.templateId.equals(id)).findFirst();
    }

    /**
     * Chooses the layout of a new arena from its seed, so that the same arena code gives the same layout wherever the
     * same layouts are enabled.
     *
     * @param enabled the enabled layouts; none falls back to {@link #FOREST}
     */
    public static LightningArenaVariant forSeed(long seed, List<LightningArenaVariant> enabled) {
        List<LightningArenaVariant> choices = Arrays.stream(values()).filter(enabled::contains).toList();
        if (choices.isEmpty()) {
            return FOREST;
        }
        return choices.get(new SplittableRandom(seed ^ LAYOUT_SALT).nextInt(choices.size()));
    }
}
