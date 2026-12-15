package de.codemorra.sheeper.world.arena;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/**
 * The element-specific inputs of an arena, frozen with its reservation: its element, its layout and the generation
 * settings of that element. Together with the reservation's seed and target area they rebuild the same template, so
 * later config changes never alter an existing arena.
 */
public interface ArenaSettings {
    /** Identifies the arena's element, such as {@code sheeper:lava}. */
    ResourceLocation element();

    /** Identifies the template of the arena's layout, as a reservation stores it. */
    ResourceLocation templateId();

    /** Builds the template these settings describe; the same inputs always give the same template. */
    ArenaTemplate template(int area, long seed);

    /**
     * Builds the template of a new reservation, reporting where the generator could not meet these settings.
     * Rebuilding a saved arena uses {@link #template} and stays quiet.
     */
    default ArenaTemplate newTemplate(int area, long seed) {
        return template(area, seed);
    }

    /** Writes the generation settings into a saved slot; element and template ID are written by the caller. */
    void save(CompoundTag tag);

    /**
     * Restores the settings of a saved slot.
     *
     * @param element the saved element ID, null if unparsable
     * @param template the saved template ID, null if unparsable
     * @param tag the saved slot
     * @return the settings
     * @throws IllegalArgumentException if the element, the template or a setting is unknown or invalid
     */
    static ArenaSettings load(ResourceLocation element, ResourceLocation template, CompoundTag tag) {
        if (LavaArenaSettings.ELEMENT.equals(element)) {
            return LavaArenaSettings.load(template, tag);
        }
        if (LightningArenaSettings.ELEMENT.equals(element)) {
            return LightningArenaSettings.load(template, tag);
        }
        if (WaterArenaSettings.ELEMENT.equals(element)) {
            return WaterArenaSettings.load(template, tag);
        }
        throw new IllegalArgumentException("Unknown arena element " + element);
    }
}
