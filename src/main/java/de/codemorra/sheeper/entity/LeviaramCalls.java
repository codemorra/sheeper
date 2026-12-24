package de.codemorra.sheeper.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import de.codemorra.sheeper.registry.ModSounds;
import de.codemorra.sheeper.world.arena.ArenaLook;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Leviaram's screams from afar before it appears, in the voice of the arena's layout and with an echo. Everyone in the
 * arena hears them equally loud from the direction of their source, however far away it is. Runs on the server.
 */
public final class LeviaramCalls {
    /** Volume of the first and the last call; in between it rises by the same factor every time. */
    private static final float FIRST_VOLUME = 0.2F;
    private static final float LAST_VOLUME = 1.0F;
    /** Distance from the listener at which a call is played, in blocks. */
    private static final double HEARING_DISTANCE = 6;
    /** Keeps a call apart from the death sound that it follows. */
    private static final int DELAY_TICKS = 15;
    private static final LeviaramVoice.Echo ECHO = new LeviaramVoice.Echo(2, 8, 0.45F);
    private static final LeviaramVoice.Echo VOID_ECHO = new LeviaramVoice.Echo(5, 8, 0.7F);

    private record Repeat(long time, Vec3 source, Predicate<ServerPlayer> listeners, SoundEvent sound, float volume,
            LeviaramVoice.Layer layer) {
    }

    private final List<Repeat> repeats = new ArrayList<>();

    /**
     * Lets the boss scream once, in a moment.
     *
     * @param look the look of the arena's layout; the source may lie in an unloaded chunk, which does not know it
     * @param source where the boss will appear
     * @param listeners selects the players in the arena
     * @param nearness from 0 for the first call to 1 for the last one
     */
    public void call(ServerLevel level, ArenaLook look, BlockPos source, Predicate<ServerPlayer> listeners,
            float nearness) {
        SoundEvent sound = look == ArenaLook.RAINBOW ? ModSounds.LEVIARAM_CALL_BRIGHT.get()
                : ModSounds.LEVIARAM_CALL.get();
        LeviaramVoice.Echo echo = look == ArenaLook.VOID ? VOID_ECHO : ECHO;
        float volume = FIRST_VOLUME * (float) Math.pow(LAST_VOLUME / FIRST_VOLUME, Mth.clamp(nearness, 0, 1));
        List<LeviaramVoice.Layer> layers = LeviaramVoice.layers(look, level.random);
        for (int index = 0; index <= echo.count(); index++) {
            for (LeviaramVoice.Layer layer : layers) {
                repeats.add(new Repeat(level.getGameTime() + DELAY_TICKS + (long) index * echo.interval(),
                        Vec3.atCenterOf(source), listeners, sound, volume, layer));
            }
            volume *= echo.decay();
        }
    }

    /** Plays the calls and echoes that are due. Call once per server tick. */
    public void tick(ServerLevel level) {
        repeats.removeIf(repeat -> {
            if (repeat.time > level.getGameTime()) {
                return false;
            }
            level.players().stream().filter(repeat.listeners).forEach(player -> send(player, repeat));
            return true;
        });
    }

    private static void send(ServerPlayer player, Repeat repeat) {
        Vec3 ear = player.getEyePosition();
        Vec3 place = ear.add(repeat.source.subtract(ear).normalize().scale(HEARING_DISTANCE));
        player.connection.send(new ClientboundSoundPacket(repeat.sound, SoundSource.HOSTILE, place.x, place.y, place.z,
                repeat.volume, repeat.layer.pitch(), repeat.layer.seed()));
    }
}
