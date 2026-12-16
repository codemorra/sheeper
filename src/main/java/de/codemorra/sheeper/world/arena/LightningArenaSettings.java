package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/**
 * The inputs of a lightning arena: its layout and the water share captured with it.
 *
 * @param variant the layout
 * @param waterPercent share of the interior outside the clearing that rivers and the lake cover, in percent; 0 disables
 *        them
 */
public record LightningArenaSettings(LightningArenaVariant variant, int waterPercent) implements ArenaSettings {
    public static final ResourceLocation ELEMENT = ArenaPortalBlock.Type.LIGHTNING.element();
    /** Ponds and streams are the lava arena's side lakes and rivers, so they share the lava forms' limit. */
    public static final int MAX_WATER_PERCENT = LavaArenaLimits.MAX_LAVA_PERCENT;

    /**
     * @throws IllegalArgumentException if the water share lies outside 0 to {@link #MAX_WATER_PERCENT}
     */
    public LightningArenaSettings {
        if (waterPercent < 0 || waterPercent > MAX_WATER_PERCENT) {
            throw new IllegalArgumentException("Invalid water share: " + waterPercent);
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
    public LightningBasinTemplate template(int area, long seed) {
        return switch (variant) {
            case FOREST -> new LightningArenaTemplate(variant, area, waterPercent, seed);
            case ISLAND -> new LightningIslandTemplate(area, waterPercent, seed);
            case DESERT -> new LightningDesertTemplate(area, waterPercent, seed);
            case VOID -> new LightningVoidTemplate(area, waterPercent, seed);
            case RAINBOW -> new LightningRainbowTemplate(area, waterPercent, seed);
        };
    }

    @Override
    public LightningBasinTemplate newTemplate(int area, long seed) {
        LightningBasinTemplate template = template(area, seed);
        if (template.waterShortfall() > 0) {
            SheeperMod.LOGGER.warn("The lightning arena could not hold {} water columns of the requested water share of "
                    + "{} percent in the arena with seed {}; the arena keeps less water.",
                    template.waterShortfall(), waterPercent, seed);
        }
        return template;
    }

    @Override
    public void save(CompoundTag tag) {
        tag.putInt("WaterPercent", waterPercent);
    }

    /**
     * @throws IllegalArgumentException if the template is no lightning layout or the water share is invalid
     */
    static LightningArenaSettings load(ResourceLocation template, CompoundTag tag) {
        LightningArenaVariant variant = template == null ? null
                : LightningArenaVariant.byTemplateId(template).orElse(null);
        if (variant == null) {
            throw new IllegalArgumentException("Unknown lightning arena template " + template);
        }
        return new LightningArenaSettings(variant, tag.getInt("WaterPercent"));
    }
}
