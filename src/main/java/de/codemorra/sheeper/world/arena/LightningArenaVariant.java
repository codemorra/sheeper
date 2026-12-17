package de.codemorra.sheeper.world.arena;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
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
    FOREST("lightning_forest", ArenaSkeleton.MOUNTAINS, 0x292bddc29951f447L,
            // A calm valley with a built portal hall.
            new BasinFeatures(false, false, false, true, true, true, false, true)),
    /** An island alone in the open sea that fades into fog, with the portal cave in a rock standing in the sea at its edge. */
    ISLAND("lightning_island", ArenaSkeleton.ISLAND, 0xfa423ff62a9ee424L,
            // Alone in the open sea, its floor on the valley's levels, with a built portal hall.
            new BasinFeatures(false, false, false, true, false, false, false, true)),
    /** A sand desert surrounded by quicksand up to the fog, with water only in its oases. */
    DESERT("lightning_desert", ArenaSkeleton.ISLAND, 0x84d22f218af9c157L,
            // Land surrounded by quicksand up to the fog, its floor on the valley's levels.
            new BasinFeatures(false, false, false, true, false, false, true, true)),
    /**
     * A devastated plateau above the void with obsidian pillars and dark trees, with the portal cave in a floating rock
     * in front of it.
     */
    VOID("lightning_void", ArenaSkeleton.VOID, 0x016064500a03e824L,
            // A plateau on the valley's levels with the lava void's floating rock, arch and stairway and a built hall
            // inside the rock.
            new BasinFeatures(false, false, true, true, false, true, false, true)),
    /**
     * The forest's valley in rainbow colours: a floor on the island's levels with water inland, ringed by plateaus
     * behind barrier blocks, with the portal hall in the wall behind them, reached through a cut in the ring.
     */
    RAINBOW("lightning_rainbow", ArenaSkeleton.MOUNTAINS, 0x0e85808bdba99cd9L,
            // The forest's valley with a ring of plateaus in place of its foot.
            new BasinFeatures(false, false, false, true, true, true, false, true).withPlateauRing());

    // Keeps the layout draw independent of the other random choices made from the same seed.
    private static final long LAYOUT_SALT = 0x3d6e8a1f52c9b047L;

    private final ResourceLocation templateId;
    private final ArenaSkeleton skeleton;
    private final long salt;
    private final BasinFeatures features;

    LightningArenaVariant(String path, ArenaSkeleton skeleton, long salt, BasinFeatures features) {
        templateId = ResourceLocations.create(SheeperMod.MODID, path);
        this.skeleton = skeleton;
        this.salt = salt;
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
     * each layout and in each element. The salt is fixed per layout and independent of the declaration order; changing
     * it changes every arena of the layout.
     */
    long generationSeed(long seed) {
        return seed ^ salt;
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
     * Draws the layout of a random arena from a value with {@link ArenaLayoutDraw}, which activation takes apart from
     * the seed: a special layout with the given share, otherwise a normal one;
     * adding a layout moves only the values it wins, disabling one only the values it held, within its group.
     *
     * @param enabled the enabled layouts; none falls back to {@link #FOREST}
     * @param specialPercent share of values that draw a special layout, 0 to 100, or
     *        {@link ArenaLayoutDraw#WITHOUT_GROUPS} to draw every enabled layout alike
     */
    public static LightningArenaVariant forSeed(long seed, List<LightningArenaVariant> enabled, int specialPercent) {
        List<LightningArenaVariant> choices = Arrays.stream(values()).filter(enabled::contains).toList();
        return ArenaLayoutDraw.pick(seed, LAYOUT_SALT, choices, variant -> variant.salt,
                LightningArenaVariant::isSpecial, specialPercent, FOREST);
    }

    /** Returns the layout's fixed, language-independent token in arena codes, its name in lower case. */
    public String token() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * Returns the tokens of every layout in the order players see them listed: the special layouts last, the void
     * before the rainbow. The declaration order stays, as the random draw depends on it.
     */
    public static List<String> tokens() {
        return Arrays.stream(values()).sorted(Comparator.comparingInt(LightningArenaVariant::listRank))
                .map(LightningArenaVariant::token).toList();
    }

    private int listRank() {
        return this == RAINBOW ? 2 : this == VOID ? 1 : 0;
    }

    /** Finds the layout of a token; empty for an unknown token. */
    public static Optional<LightningArenaVariant> byToken(String token) {
        return Arrays.stream(values()).filter(variant -> variant.token().equals(token)).findFirst();
    }

    /** Returns whether the layout is a special one, drawn with its own share and rarer than the normal ones. */
    public boolean isSpecial() {
        return this == VOID || this == RAINBOW;
    }
}
