package de.codemorra.sheeper.world.arena;

import java.util.Arrays;
import java.util.Optional;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.resources.ResourceLocation;

/**
 * The layouts of the lava arena: the same interior inside a different outer ring and portal room. Each layout is its
 * own template, so a reservation keeps the layout it was built with.
 */
enum LavaArenaVariant {
    /** A caldera enclosed by its rim mountains, with the portal cave in a bulge of the range. */
    MOUNTAINS("lava_mountains");

    private final ResourceLocation templateId;

    LavaArenaVariant(String path) {
        templateId = ResourceLocations.create(SheeperMod.MODID, path);
    }

    /** Returns the template ID that a reservation of this layout stores. */
    ResourceLocation templateId() {
        return templateId;
    }

    /** Finds the layout of a saved template ID; empty for an unknown or former ID. */
    static Optional<LavaArenaVariant> byTemplateId(ResourceLocation id) {
        return Arrays.stream(values()).filter(variant -> variant.templateId.equals(id)).findFirst();
    }
}
