package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/**
 * The inputs of a water arena: its layout and the water depth captured with it.
 *
 * @param variant the layout
 * @param depth blocks from the water surface down to the deepest point of the floor where the fight takes place
 */
public record WaterArenaSettings(WaterArenaVariant variant, int depth) implements ArenaSettings {
    public static final ResourceLocation ELEMENT = ArenaPortalBlock.Type.WATER.element();

    /**
     * @throws IllegalArgumentException if the depth lies outside {@link WaterDepthSettings#MIN_DEPTH} to
     *         {@link WaterDepthSettings#MAX_DEPTH}
     */
    public WaterArenaSettings {
        if (!WaterDepthSettings.allows(depth)) {
            throw new IllegalArgumentException("Invalid water depth: " + depth);
        }
    }

    @Override
    public ResourceLocation element() {
        return ELEMENT;
    }

    @Override
    public ResourceLocation templateId() {
        return variant.templateId();
    }

    @Override
    public WaterArenaTemplate template(int area, long seed) {
        return switch (variant) {
            case REEF -> new WaterReefTemplate(area, depth, seed);
        };
    }

    @Override
    public void save(CompoundTag tag) {
        tag.putInt("WaterDepth", depth);
    }

    /**
     * @throws IllegalArgumentException if the template is no water layout or the depth is invalid
     */
    static WaterArenaSettings load(ResourceLocation template, CompoundTag tag) {
        WaterArenaVariant variant = template == null ? null : WaterArenaVariant.byTemplateId(template).orElse(null);
        if (variant == null) {
            throw new IllegalArgumentException("Unknown water arena template " + template);
        }
        return new WaterArenaSettings(variant, tag.getInt("WaterDepth"));
    }
}
