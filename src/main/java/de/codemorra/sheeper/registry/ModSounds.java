package de.codemorra.sheeper.registry;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Identifies mod cues separately so local volume settings do not alter vanilla
 * sounds.
 * Sound descriptions can reference bundled samples or vanilla sound events.
 */
public final class ModSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,
            SheeperMod.MODID);
    /** Blocks, at least the largest {@code attenuation_distance} of the echoes in sounds.json. */
    private static final float ECHO_RANGE = 24;

    public static final RegistryObject<SoundEvent> WARNING_BLEAT = register("warning_bleat");
    public static final RegistryObject<SoundEvent> WARNING_FUSE = register("warning_fuse");
    public static final RegistryObject<SoundEvent> RAW_INTERNAL_EXPLOSION = register("internal_explosion_raw");
    public static final RegistryObject<SoundEvent> COOKED_INTERNAL_EXPLOSION = register("internal_explosion_cooked");
    public static final RegistryObject<SoundEvent> LIGHTNING_FAN_CRACKLE = register("lightning_fan_crackle");
    public static final RegistryObject<SoundEvent> LEVIARAM_AMBIENT = register("leviaram_ambient");
    public static final RegistryObject<SoundEvent> LEVIARAM_HURT = register("leviaram_hurt");
    public static final RegistryObject<SoundEvent> LEVIARAM_DEATH = register("leviaram_death");
    public static final RegistryObject<SoundEvent> LEVIARAM_DEATH_BRIGHT = register("leviaram_death_bright");
    /** Leviaram's scream from afar before it appears, and the one of the rainbow layout. */
    public static final RegistryObject<SoundEvent> LEVIARAM_CALL = register("leviaram_call");
    public static final RegistryObject<SoundEvent> LEVIARAM_CALL_BRIGHT = register("leviaram_call_bright");
    // The echoes have no subtitle and list the samples in the order of the sound they repeat, so the same seed picks
    // the same sample. They reach as far as the voice although they are quieter.
    public static final RegistryObject<SoundEvent> LEVIARAM_AMBIENT_ECHO = registerEcho("leviaram_ambient_echo");
    public static final RegistryObject<SoundEvent> LEVIARAM_HURT_ECHO = registerEcho("leviaram_hurt_echo");
    public static final RegistryObject<SoundEvent> LEVIARAM_DEATH_ECHO = registerEcho("leviaram_death_echo");

    private ModSounds() {
    }

    /**
     * Registers a variable-range cue; sound contents are supplied by sounds.json.
     */
    private static RegistryObject<SoundEvent> register(String name) {
        return SOUNDS.register(name,
                () -> new SoundEvent(ResourceLocations.create(SheeperMod.MODID, name)));
    }

    /** Registers a cue that the server sends as far as the loudest echo is heard, whatever its volume. */
    private static RegistryObject<SoundEvent> registerEcho(String name) {
        return SOUNDS.register(name,
                () -> new SoundEvent(ResourceLocations.create(SheeperMod.MODID, name), ECHO_RANGE));
    }

    /** Connects sound registration to the mod bus on both physical sides. */
    public static void register(IEventBus eventBus) {
        SOUNDS.register(eventBus);
    }
}
