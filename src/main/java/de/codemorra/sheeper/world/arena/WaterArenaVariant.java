package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.util.ResourceLocations;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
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
     * few holes, around a clearing in a ring of reef rock; the portal temple opens at the waterline.
     */
    REEF("water_reef", ArenaBiomes.WATER, 0xcbf1183868edc36fL,
            // The basin's outline with its portal hall at floor level, which the water's top block meets; only the
            // hall and the outline are used.
            new BasinFeatures(false, false, false, false, true, false, false, true).withPortalTemple()),
    /**
     * A flooded, ruined hall of stone bricks, calcite and aged copper: pillars on a grid of bays under a ceiling on the
     * water with a few broken pockets of air, a sunken fountain ring in the middle; the portal temple behind one short
     * side lies halfway down the water, reached through a dry opening in the wall, one block of land before its barrier.
     */
    HALL("water_hall", ArenaBiomes.WATER_HALL, 0xd9db7765c4788a3aL,
            // The basin's outline with its portal temple raised in the rock; only the temple and the axis are used.
            new BasinFeatures(false, false, true, false, true, false, false, true).withPortalTemple()),
    /**
     * A flooded, closed cave of chambers under a rock ceiling hanging into the water, with pillars, dripstone, a few
     * domes of air and a ring of boulders and dripstone around the middle, lit only by glowing blocks; the portal
     * temple behind it lies halfway down the water, reached through a dry opening in the cave wall before its barrier.
     */
    GROTTO("water_grotto", ArenaBiomes.WATER_GROTTO, 0xebe6162603b4b8fdL,
            // The basin's outline with its portal temple raised in the rock; only the temple and the axis are used.
            new BasinFeatures(false, false, true, false, true, false, false, true).withPortalTemple()),
    /**
     * The grotto in rainbow colours: its cave of arena wool in large colour patches, pillars, boulders, stalactites and
     * stalagmites in rainbow bands, without seagrass or kelp; its glowing blocks stay, the water is bluer.
     */
    RAINBOW("water_rainbow", ArenaBiomes.WATER_RAINBOW, 0x9d8d948f3052f07bL,
            // As the grotto, on whose cave it builds.
            new BasinFeatures(false, false, true, false, true, false, false, true).withPortalTemple()),
    /**
     * A round arena flooded from floor to ceiling, with small floating plateaus over its lower half, inside a ring of
     * water that darkens into black and drowns, enclosed by barriers; the void's floating rock with its temple stands
     * at the circle, its flooded stairway ending in the open water.
     */
    VOID("water_void", ArenaBiomes.WATER_VOID, 0x5f3a9c1e7d2b4860L,
            // The lava void's floating rock with a portal temple, arch and stairway; only these are used.
            new BasinFeatures(false, false, true, false, false, true, false, true).withPortalTemple());

    // Keeps the layout draw independent of the other random choices made from the same seed.
    private static final long LAYOUT_SALT = 0x6a94d3e17b0c25f8L;

    private final ResourceLocation templateId;
    private final ResourceKey<Biome> biome;
    private final long salt;
    private final BasinFeatures features;

    WaterArenaVariant(String path, ResourceKey<Biome> biome, long salt, BasinFeatures features) {
        templateId = ResourceLocations.create(SheeperMod.MODID, path);
        this.biome = biome;
        this.salt = salt;
        this.features = features;
    }

    /**
     * Returns the skeleton the layout builds on, lifted by the water depth: the void's for the void layout, whose
     * floating rock it uses, the mountains' basin for the others.
     */
    ArenaSkeleton skeleton() {
        return this == VOID ? ArenaSkeleton.VOID : ArenaSkeleton.MOUNTAINS;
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

    /** Returns the biome written into this layout's arenas, which gives it its atmosphere and water colours. */
    ResourceKey<Biome> biome() {
        return biome;
    }

    /** Finds the layout of a saved template ID; empty for an unknown or former ID. */
    static Optional<WaterArenaVariant> byTemplateId(ResourceLocation id) {
        return Arrays.stream(values()).filter(variant -> variant.templateId.equals(id)).findFirst();
    }

    /**
     * Draws the layout of a random arena from a value with {@link ArenaLayoutDraw}, which activation takes apart from
     * the seed: a special layout with the given share, otherwise a normal one;
     * adding a layout moves only the values it wins, disabling one only the values it held, within its group.
     *
     * @param enabled the enabled layouts; none falls back to {@link #REEF}
     * @param specialPercent share of values that draw a special layout, 0 to 100, or
     *        {@link ArenaLayoutDraw#WITHOUT_GROUPS} to draw every enabled layout alike
     */
    public static WaterArenaVariant forSeed(long seed, List<WaterArenaVariant> enabled, int specialPercent) {
        List<WaterArenaVariant> choices = Arrays.stream(values()).filter(enabled::contains).toList();
        return ArenaLayoutDraw.pick(seed, LAYOUT_SALT, choices, variant -> variant.salt,
                WaterArenaVariant::isSpecial, specialPercent, REEF);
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
        return Arrays.stream(values()).sorted(Comparator.comparingInt(WaterArenaVariant::listRank))
                .map(WaterArenaVariant::token).toList();
    }

    private int listRank() {
        return this == RAINBOW ? 2 : this == VOID ? 1 : 0;
    }

    /** Finds the layout of a token; empty for an unknown token. */
    public static Optional<WaterArenaVariant> byToken(String token) {
        return Arrays.stream(values()).filter(variant -> variant.token().equals(token)).findFirst();
    }

    /** Returns whether the layout is a special one, drawn with its own share and rarer than the normal ones. */
    public boolean isSpecial() {
        return this == RAINBOW || this == VOID;
    }
}
