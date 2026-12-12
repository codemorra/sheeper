package de.codemorra.sheeper.world.arena;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.resources.ResourceLocation;

/**
 * The layouts of the lava arena: each a complete arena with its own interior, outer ring and portal room, built from
 * the same interior elements. Each layout is its own template, so a reservation keeps the layout it was built with.
 */
public enum LavaArenaVariant {
    /** A caldera enclosed by its rim mountains, with the portal cave in a bulge of the range. */
    MOUNTAINS("lava_mountains"),
    /** An island in a lava sea that fades into fog, with the portal cave in a stretch of mountains on one side. */
    ISLAND("lava_island"),
    /** A plateau above the void with a crumbling edge, with the portal cave in a floating rock in front of it. */
    VOID("lava_void"),
    /**
     * A cave under a layered rock ceiling, enclosed by a rock wall that opens in bays of lava sea into the fog, with the
     * portal cave in the wall.
     */
    CAVE("lava_cave");

    // Keeps the layout draw independent of the other random choices made from the same seed.
    private static final long LAYOUT_SALT = 0x2f8c61d94b07a3e5L;

    private final ResourceLocation templateId;

    LavaArenaVariant(String path) {
        templateId = ResourceLocations.create(SheeperMod.MODID, path);
    }

    /**
     * Returns the seed from which this layout generates an arena, so the same arena seed gives a different arena in
     * each layout. The mountains keep the arena seed itself; the salt follows the declaration order, so new layouts
     * go at the end.
     */
    long generationSeed(long seed) {
        return seed ^ ordinal() * 0x9e3779b97f4a7c15L;
    }

    /** Returns the template ID that a reservation of this layout stores. */
    ResourceLocation templateId() {
        return templateId;
    }

    /** Finds the layout of a saved template ID; empty for an unknown or former ID. */
    static Optional<LavaArenaVariant> byTemplateId(ResourceLocation id) {
        return Arrays.stream(values()).filter(variant -> variant.templateId.equals(id)).findFirst();
    }

    /**
     * Chooses the layout of a new arena from its seed, so that the same arena code gives the same layout wherever the
     * same layouts are enabled.
     *
     * @param enabled the enabled layouts; none falls back to {@link #MOUNTAINS}
     */
    public static LavaArenaVariant forSeed(long seed, List<LavaArenaVariant> enabled) {
        List<LavaArenaVariant> choices = Arrays.stream(values()).filter(enabled::contains).toList();
        if (choices.isEmpty()) {
            return MOUNTAINS;
        }
        return choices.get(new SplittableRandom(seed ^ LAYOUT_SALT).nextInt(choices.size()));
    }
}
