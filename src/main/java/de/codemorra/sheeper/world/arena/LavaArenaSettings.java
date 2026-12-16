package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/**
 * The inputs of a lava arena: its layout and the lava shares, forms and geyser density captured with it.
 *
 * @param variant the layout
 * @param terrain the lava terrain settings
 */
public record LavaArenaSettings(LavaArenaVariant variant, LavaTerrain terrain) implements ArenaSettings {
    public static final ResourceLocation ELEMENT = ArenaPortalBlock.Type.LAVA.element();

    @Override
    public ResourceLocation element() {
        return ELEMENT;
    }

    @Override
    public ResourceLocation templateId() {
        return variant.templateId();
    }

    @Override
    public LavaArenaTemplate template(int area, long seed) {
        return variant == LavaArenaVariant.RAINBOW ? new LavaRainbowTemplate(area, terrain, seed)
                : new LavaArenaTemplate(variant, area, terrain, seed);
    }

    @Override
    public LavaArenaTemplate newTemplate(int area, long seed) {
        LavaArenaTemplate template = template(area, seed);
        if (template.lavaShortfall() > 0) {
            SheeperMod.LOGGER.warn("The enabled lava forms could not hold {} lava columns of the requested further lava "
                    + "share of {} percent in the arena with seed {}; the arena keeps less lava.",
                    template.lavaShortfall(), terrain.lavaPercent(), seed);
        }
        return template;
    }

    @Override
    public void save(CompoundTag tag) {
        tag.putInt("CraterLakePercent", terrain.craterLakePercent());
        tag.putInt("LavaPercent", terrain.lavaPercent());
        tag.putBoolean("Lakes", terrain.lakes());
        tag.putBoolean("Rivers", terrain.rivers());
        tag.putBoolean("Puddles", terrain.puddles());
        tag.putInt("AreaPerGeyser", terrain.areaPerGeyser());
    }

    /**
     * @throws IllegalArgumentException if the template is no lava layout or a terrain value is invalid
     */
    static LavaArenaSettings load(ResourceLocation template, CompoundTag tag) {
        LavaArenaVariant variant = template == null ? null : LavaArenaVariant.byTemplateId(template).orElse(null);
        if (variant == null) {
            throw new IllegalArgumentException("Unknown lava arena template " + template);
        }
        return new LavaArenaSettings(variant, new LavaTerrain(tag.getInt("CraterLakePercent"), tag.getInt("LavaPercent"),
                tag.getBoolean("Lakes"), tag.getBoolean("Rivers"), tag.getBoolean("Puddles"),
                tag.getInt("AreaPerGeyser")));
    }
}
