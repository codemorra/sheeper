package de.codemorra.sheeper.world.arena;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.resources.ResourceLocation;

/**
 * The layouts of the lava arena: each a complete arena with its own interior, outer ring and portal room, built from
 * the same interior elements. Each layout is its own template, so a reservation keeps the layout it was built with.
 */
public enum LavaArenaVariant {
    /** A caldera enclosed by its rim mountains, with the portal cave in a bulge of the range. */
    MOUNTAINS("lava_mountains", ArenaSkeleton.MOUNTAINS, 0xcb61d7255c9a239cL, BasinFeatures.ALL),
    /** An island in a lava sea that fades into fog, with the portal cave in a stretch of mountains on one side. */
    ISLAND("lava_island", ArenaSkeleton.ISLAND, 0xa99f0af086acbd91L, BasinFeatures.ALL),
    /** A plateau above the void with a crumbling edge, with the portal cave in a floating rock in front of it. */
    VOID("lava_void", ArenaSkeleton.VOID, 0x2783e60799edb689L, BasinFeatures.ALL),
    /**
     * A cave under a layered rock ceiling, enclosed by a rock wall that opens in bays of lava sea into the fog, with the
     * portal cave in the wall.
     */
    CAVE("lava_cave", ArenaSkeleton.CAVE, 0x801278ee82c8d455L, BasinFeatures.ALL),
    /**
     * The mountains in rainbow colours: a caldera of arena wool whose floor lies on three terraces beyond the crater
     * lake's surroundings, under a rainbow sky.
     */
    RAINBOW("lava_rainbow", ArenaSkeleton.MOUNTAINS, 0xcbdd86f9c0a0d6f6L, BasinFeatures.ALL.withFlatFloor());

    // Keeps the layout draw independent of the other random choices made from the same seed.
    private static final long LAYOUT_SALT = 0x2f8c61d94b07a3e5L;

    private final ResourceLocation templateId;
    private final ArenaSkeleton skeleton;
    private final long salt;
    private final BasinFeatures features;

    LavaArenaVariant(String path, ArenaSkeleton skeleton, long salt, BasinFeatures features) {
        templateId = ResourceLocations.create(SheeperMod.MODID, path);
        this.skeleton = skeleton;
        this.salt = salt;
        this.features = features;
    }

    /**
     * Returns the seed from which this layout generates an arena, so the same arena seed gives a different arena in
     * each layout and in each element. The salt is fixed per layout and independent of the declaration order; changing
     * it changes every arena of the layout.
     */
    long generationSeed(long seed) {
        return seed ^ salt;
    }

    /** Returns the skeleton this layout builds on. */
    ArenaSkeleton skeleton() {
        return skeleton;
    }

    /** Returns the parts of the basin this layout builds: every part, and for the rainbow its terraced floor. */
    BasinFeatures features() {
        return features;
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
     * Chooses the layout of a new arena from its seed with {@link ArenaLayoutDraw}, so that the same arena code gives
     * the same layout wherever that layout is enabled: a special layout with the given share, otherwise a normal one;
     * adding a layout moves only the seeds it wins, disabling one only the seeds it held, within its group.
     *
     * @param enabled the enabled layouts; none falls back to {@link #MOUNTAINS}
     * @param specialPercent share of seeds that draw a special layout, 0 to 100, or
     *        {@link ArenaLayoutDraw#WITHOUT_GROUPS} to draw every enabled layout alike
     */
    public static LavaArenaVariant forSeed(long seed, List<LavaArenaVariant> enabled, int specialPercent) {
        List<LavaArenaVariant> choices = Arrays.stream(values()).filter(enabled::contains).toList();
        return ArenaLayoutDraw.pick(seed, LAYOUT_SALT, choices, variant -> variant.salt,
                LavaArenaVariant::isSpecial, specialPercent, MOUNTAINS);
    }

    /** Returns whether the layout is a special one, drawn with its own share and rarer than the normal ones. */
    public boolean isSpecial() {
        return this == VOID || this == RAINBOW;
    }
}
