package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/**
 * The inputs of a water arena: its layout and the water depth and air vent density captured with it.
 *
 * @param variant the layout
 * @param depth blocks from the water surface down to the deepest point of the floor where the fight takes place
 * @param ventPercent the air vent density in percent of the highest sensible density, 0 to 100
 */
public record WaterArenaSettings(WaterArenaVariant variant, int depth, int ventPercent) implements ArenaSettings {
    public static final ResourceLocation ELEMENT = ArenaPortalBlock.Type.WATER.element();

    /**
     * @throws IllegalArgumentException if the depth lies outside {@link WaterDepthSettings#MIN_DEPTH} to
     *         {@link WaterDepthSettings#MAX_DEPTH} or the vent density outside 0 to 100
     */
    public WaterArenaSettings {
        if (!WaterDepthSettings.allows(depth)) {
            throw new IllegalArgumentException("Invalid water depth: " + depth);
        }
        if (ventPercent < 0 || ventPercent > 100) {
            throw new IllegalArgumentException("Invalid air vent density: " + ventPercent);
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
            case REEF -> new WaterReefTemplate(area, depth, ventPercent, seed);
            case HALL -> new WaterHallTemplate(area, depth, ventPercent, seed);
            case GROTTO -> new WaterGrottoTemplate(area, depth, ventPercent, seed);
            case RAINBOW -> new WaterRainbowTemplate(area, depth, ventPercent, seed);
            case VOID -> new WaterVoidTemplate(area, depth, ventPercent, seed);
        };
    }

    @Override
    public void save(CompoundTag tag) {
        tag.putInt("WaterDepth", depth);
        tag.putInt("AirVentPercent", ventPercent);
    }

    /**
     * @throws IllegalArgumentException if the template is no water layout or the depth or vent density is invalid
     */
    static WaterArenaSettings load(ResourceLocation template, CompoundTag tag) {
        WaterArenaVariant variant = template == null ? null : WaterArenaVariant.byTemplateId(template).orElse(null);
        if (variant == null) {
            throw new IllegalArgumentException("Unknown water arena template " + template);
        }
        return new WaterArenaSettings(variant, tag.getInt("WaterDepth"), tag.getInt("AirVentPercent"));
    }
}
