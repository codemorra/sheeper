package de.codemorra.sheeper.entity;

import java.util.ArrayList;
import java.util.List;

import de.codemorra.sheeper.registry.ModSounds;
import de.codemorra.sheeper.world.arena.ArenaLook;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;

/**
 * Leviaram's own sounds: two layers of a goat's voice, deep and slightly discordant. In the void they echo, in the
 * rainbow layout they are high and in harmony. Runs on the server.
 */
final class LeviaramVoice {
    /** Carries farther than a goat's, through most of an arena. */
    private static final float VOLUME = 1.8F;
    private static final float PITCH = 0.62F;
    /** The first layer's pitch in the rainbow layout. */
    private static final float BRIGHT_PITCH = 1.3F;
    private static final float PITCH_SPREAD = 0.08F;
    /**
     * Pitch of the second layer relative to the first: a discord that distorts the bleat, or a major third in the
     * rainbow layout.
     */
    private static final float DISCORD = 0.88F;
    private static final float THIRD = 1.25F;

    private static final Echo AMBIENT_ECHO = new Echo(4, 8, 0.7F);
    private static final Echo HURT_ECHO = new Echo(2, 8, 0.7F);
    private static final Echo DEATH_ECHO = new Echo(6, 10, 0.75F);

    private final LeviaramEntity boss;
    private final List<Repeat> repeats = new ArrayList<>();

    LeviaramVoice(LeviaramEntity boss) {
        this.boss = boss;
    }

    void playAmbient(SoundEvent sound) {
        play(sound, ModSounds.LEVIARAM_AMBIENT_ECHO.get(), AMBIENT_ECHO);
    }

    void playHurt(SoundEvent sound) {
        play(sound, ModSounds.LEVIARAM_HURT_ECHO.get(), HURT_ECHO);
    }

    void playDeath() {
        SoundEvent sound = look() == ArenaLook.RAINBOW ? ModSounds.LEVIARAM_DEATH_BRIGHT.get()
                : ModSounds.LEVIARAM_DEATH.get();
        play(sound, ModSounds.LEVIARAM_DEATH_ECHO.get(), DEATH_ECHO);
    }

    /** Plays the repeats that are due. Call once per server tick, also while the boss is dying. */
    void tick() {
        repeats.removeIf(repeat -> {
            if (repeat.tick > boss.tickCount) {
                return false;
            }
            send(repeat.sound, repeat.volume, repeat.layer);
            return true;
        });
    }

    /** Plays a sound in the layout's voice; it ends the echo of the one before. */
    private void play(SoundEvent sound, SoundEvent echoSound, Echo echo) {
        repeats.clear();
        ArenaLook look = look();
        List<Layer> layers = layers(look, boss.getRandom());
        layers.forEach(layer -> send(sound, VOLUME, layer));
        if (look != ArenaLook.VOID) {
            return;
        }
        float volume = 1;
        for (int index = 1; index <= echo.count; index++) {
            volume *= echo.decay;
            for (Layer layer : layers) {
                repeats.add(new Repeat(boss.tickCount + index * echo.interval, echoSound, volume, layer));
            }
        }
    }

    /** Returns the two sounds that make up the voice in a layout. */
    static List<Layer> layers(ArenaLook look, RandomSource random) {
        if (look == ArenaLook.RAINBOW) {
            // Only the same sample twice makes a clean chord.
            Layer first = new Layer(pitch(BRIGHT_PITCH, random), random.nextLong());
            return List.of(first, new Layer(first.pitch * THIRD, first.seed));
        }
        return List.of(new Layer(pitch(PITCH, random), random.nextLong()),
                new Layer(pitch(PITCH, random) * DISCORD, random.nextLong()));
    }

    private static float pitch(float middle, RandomSource random) {
        return middle + (random.nextFloat() - 0.5F) * PITCH_SPREAD;
    }

    private void send(SoundEvent sound, float volume, Layer layer) {
        if (!boss.isSilent()) {
            boss.level.playSeededSound(null, boss.getX(), boss.getY(), boss.getZ(), sound, boss.getSoundSource(),
                    volume, layer.pitch, layer.seed);
        }
    }

    private ArenaLook look() {
        return ArenaLook.at(boss.level, boss.blockPosition());
    }

    /**
     * @param count number of repeats
     * @param interval ticks between them
     * @param decay volume of each repeat relative to the one before
     */
    record Echo(int count, int interval, float decay) {
    }

    /** @param seed picks the sample, so a repeat sounds like its original */
    record Layer(float pitch, long seed) {
    }

    private record Repeat(int tick, SoundEvent sound, float volume, Layer layer) {
    }
}
