package de.codemorra.sheeper.world.arena;

import java.util.Arrays;
import java.util.Optional;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.resources.ResourceLocation;

/**
 * The layouts of the lightning arena: each a complete arena with its own interior, edge and portal room. Each layout is
 * its own template, so a reservation keeps the layout it was built with.
 */
public enum LightningArenaVariant {
    /** An alpine valley enclosed by mountains, with a spruce forest around a clearing with a stone circle. */
    FOREST("lightning_forest");

    // Keeps the lightning layouts apart from the lava layouts drawn from the same arena seed.
    private static final long ELEMENT_SALT = 0x7c3a91e5d24b6f08L;

    private final ResourceLocation templateId;

    LightningArenaVariant(String path) {
        templateId = ResourceLocations.create(SheeperMod.MODID, path);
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
}
