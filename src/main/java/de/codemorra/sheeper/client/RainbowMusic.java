package de.codemorra.sheeper.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import de.codemorra.sheeper.config.SheeperClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/**
 * The rainbow layouts' music, played on note block sounds for as long as the camera is in one of them: a cheerful
 * tune in the arena and a waiting tune in the portal cave, cross-faded as the camera moves between them and muffled
 * under water. Both are original and loop without end. As the rainbow's ambience it plays in the ambient category,
 * keeps vanilla's music from starting over it and stays silent when {@link SheeperClientConfig#RAINBOW_MUSIC} is off.
 */
final class RainbowMusic {
    /** Volume of the tunes at full strength, before each voice's own (test value). */
    private static final float VOLUME = 0.5F;
    /** Share of the volume left with the camera under water (test value). */
    private static final float UNDER_WATER = 0.35F;
    private static final float SILENT = 0.01F;

    /**
     * The arena's tune in G major, two eight-bar halves of eighth notes, one every four ticks (150 beats per minute):
     * a bright harp melody over a bouncing bass and a light hi-hat on the off-beats.
     */
    private static final Tune ARENA = new Tune(4, List.of(
            Voice.of(Instrument.HARP, 0.8F,
                    "B4 . G4 . D4 . G4 B4 | C5 . B4 . G4 . E4 . | E4 . G4 . C5 . E5 D5 | D5 . C5 . A4 . F#4 . | "
                            + "G4 . B4 . D5 . B4 G4 | E5 . D5 . B4 . G4 . | C5 . E5 . D5 . F#5 . | "
                            + "G4 . D4 . G4 . . . | "
                            + "E5 . E5 D5 C5 . G4 . | F#5 . F#5 E5 D5 . A4 . | D5 . B4 . F#4 . B4 D5 | "
                            + "E5 . D5 . B4 . G4 . | C5 . C5 D5 E5 . C5 . | D5 . D5 E5 F#5 . D5 . | "
                            + "B4 . G4 . E4 . G4 B4 | A4 . F#4 . A4 . D5 ."),
            Voice.of(Instrument.BASS, 0.9F,
                    "G2 . . . D2 . . . | E2 . . . B1 . . . | C2 . . . G2 . . . | D2 . . . A2 . . . | "
                            + "G2 . . . D2 . . . | E2 . . . B1 . . . | C2 . . . D2 . . . | G2 . . . G2 . D2 . | "
                            + "C2 . . . G2 . . . | D2 . . . A2 . . . | B1 . . . F#2 . . . | E2 . . . B1 . . . | "
                            + "C2 . . . G2 . . . | D2 . . . A2 . . . | G2 . . . E2 . . . | D2 . . . A2 . F#2 ."),
            Voice.of(Instrument.HAT, 0.25F, repeat(". . F#4 . . . F#4 .", 16))));

    /**
     * The portal cave's waiting tune in F major, eight bars of eighth notes, one every six ticks (100 beats per
     * minute): a slow vibraphone line over a walking bass through the chords F, Dm, Gm and C, ticking along on the
     * hi-hat while visitors wait.
     */
    private static final Tune CAVE = new Tune(6, List.of(
            Voice.of(Instrument.IRON_XYLOPHONE, 0.7F,
                    "A4 . C5 . E5 . . C5 | D5 . . . A4 . . . | A#4 . D5 . F5 . . D5 | E5 . . . C5 . . . | "
                            + "A4 . C5 . E5 . F5 E5 | D5 . C5 . A4 . F4 . | G4 . A#4 . A4 . G4 . | E4 . G4 . C5 . . ."),
            Voice.of(Instrument.BASS, 0.8F,
                    "F2 . A2 . C3 . A2 . | D2 . F2 . A2 . F2 . | G2 . A#2 . D3 . A#2 . | C2 . E2 . G2 . A#2 . | "
                            + "F2 . A2 . C3 . A2 . | D2 . F2 . A2 . F2 . | G2 . A#2 . D3 . A#2 . | "
                            + "C2 . E2 . G2 . A#2 ."),
            Voice.of(Instrument.HAT, 0.2F, repeat("F#4 . F#4 . F#4 . F#4 .", 8))));

    private static int arenaTick;
    private static int caveTick;

    private RainbowMusic() {
    }

    /**
     * Plays the tunes' notes due this tick, or starts them from the beginning on the next entry once the camera has
     * left the rainbow layouts.
     *
     * @param playing whether the camera is in a rainbow layout; the client setting may still keep it silent
     * @param inCave how far the camera is inside the portal cave, from 0 in the arena to 1 inside it
     * @param underWater whether the camera is under water
     */
    static void tick(Minecraft minecraft, boolean playing, float inCave, boolean underWater) {
        if (!playing || !SheeperClientConfig.RAINBOW_MUSIC.get()) {
            arenaTick = 0;
            caveTick = 0;
            return;
        }
        // The music manager caps its own delay each tick, so stopping it here never holds vanilla's music back long.
        minecraft.getMusicManager().stopPlaying();
        float volume = VOLUME * (underWater ? UNDER_WATER : 1);
        arenaTick = ARENA.play(minecraft, arenaTick, volume * (1 - inCave));
        caveTick = CAVE.play(minecraft, caveTick, volume * inCave);
    }

    private static String repeat(String bar, int times) {
        return String.join(" | ", Collections.nCopies(times, bar));
    }

    /** A note block instrument: its sound and the lowest of its 25 pitches as a MIDI note. */
    private enum Instrument {
        HARP(SoundEvents.NOTE_BLOCK_HARP, 54), BASS(SoundEvents.NOTE_BLOCK_BASS, 30),
        IRON_XYLOPHONE(SoundEvents.NOTE_BLOCK_IRON_XYLOPHONE, 54),
        HAT(SoundEvents.NOTE_BLOCK_HAT, 54);

        private final SoundEvent sound;
        private final int lowest;

        Instrument(SoundEvent sound, int lowest) {
            this.sound = sound;
            this.lowest = lowest;
        }
    }

    /** One note: the step it falls on and the pitch factor of its sound. */
    private record Note(int step, float pitch) {
    }

    /** One instrument's part of a tune: its notes and its length in steps. */
    private record Voice(Instrument instrument, float volume, List<Note> notes, int steps) {
        private static final Map<String, Integer> NAMES = Map.ofEntries(Map.entry("C", 0), Map.entry("C#", 1),
                Map.entry("D", 2), Map.entry("D#", 3), Map.entry("E", 4), Map.entry("F", 5), Map.entry("F#", 6),
                Map.entry("G", 7), Map.entry("G#", 8), Map.entry("A", 9), Map.entry("A#", 10), Map.entry("B", 11));

        /**
         * Reads a score.
         *
         * @param volume the voice's share of the tune's volume
         * @param score the steps, separated by spaces and grouped into bars by {@code |}: a note such as {@code F#4}
         *        or {@code .} for none
         */
        static Voice of(Instrument instrument, float volume, String score) {
            List<Note> notes = new ArrayList<>();
            int step = 0;
            for (String token : score.split("\\s+")) {
                if (token.equals("|")) {
                    continue;
                }
                if (!token.equals(".")) {
                    notes.add(new Note(step, pitch(instrument, token)));
                }
                step++;
            }
            return new Voice(instrument, volume, List.copyOf(notes), step);
        }

        /**
         * @throws IllegalArgumentException if the note is unknown or beyond the instrument's 25 pitches, so a wrong
         *         score fails as the game loads instead of sounding off key
         */
        private static float pitch(Instrument instrument, String note) {
            Integer name = NAMES.get(note.substring(0, note.length() - 1));
            if (name == null || !Character.isDigit(note.charAt(note.length() - 1))) {
                throw new IllegalArgumentException("Unknown note " + note);
            }
            int midi = 12 * (note.charAt(note.length() - 1) - '0' + 1) + name;
            int key = midi - instrument.lowest;
            if (key < 0 || key > 24) {
                throw new IllegalArgumentException(note + " lies beyond the " + instrument + "'s range");
            }
            // As a note block: key 12 sounds the sound at its own pitch, each key a semitone apart.
            return (float) Math.pow(2, (key - 12) / 12.0);
        }
    }

    /**
     * A looping tune of voices of equal length.
     *
     * @param ticksPerStep client ticks from one step to the next
     */
    private record Tune(int ticksPerStep, List<Voice> voices) {
        Tune {
            for (Voice voice : voices) {
                if (voice.steps() != voices.get(0).steps()) {
                    throw new IllegalArgumentException("Voices of " + voice.steps() + " and "
                            + voices.get(0).steps() + " steps");
                }
            }
        }

        /**
         * Plays the notes on the step that begins at this tick, if any, at the volume.
         *
         * @return the next tick of the tune
         */
        int play(Minecraft minecraft, int tick, float volume) {
            int steps = voices.get(0).steps();
            if (volume > SILENT && tick % ticksPerStep == 0) {
                int step = tick / ticksPerStep;
                for (Voice voice : voices) {
                    for (Note note : voice.notes()) {
                        if (note.step() == step) {
                            minecraft.getSoundManager().play(new SimpleSoundInstance(
                                    voice.instrument().sound.getLocation(), SoundSource.AMBIENT,
                                    volume * voice.volume(), note.pitch(), RandomSource.create(), false, 0,
                                    SoundInstance.Attenuation.NONE, 0, 0, 0, true));
                        }
                    }
                }
            }
            return (tick + 1) % (steps * ticksPerStep);
        }
    }
}
