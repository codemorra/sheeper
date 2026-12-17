package de.codemorra.sheeper.world.arena;

import java.util.Locale;

import javax.annotation.Nullable;

/**
 * The weather stages of a lightning arena, from calm to storm; each stage adds to the ones before it. They change only
 * the arena's look and sound.
 */
public enum LightningArenaWeather {
    SUNNY,
    // Wind comes first: the quietest sign, which the desert's sandstorm and the void, with nothing but wind before the
    // storm, build on.
    WIND,
    DARKENED,
    RAIN,
    STORM;

    /** On the client, the weather stage of the arena the local player is in; sunny outside every arena. */
    private static volatile LightningArenaWeather client = SUNNY;
    /** On the client, the layout of the lightning arena the local player is in; null outside every lightning arena. */
    @Nullable
    private static volatile LightningArenaVariant clientLayout;

    /**
     * Stores the weather stage and layout of the local player's arena on the client.
     *
     * @param layout the lightning arena's layout, or null outside every lightning arena
     */
    public static void receive(LightningArenaWeather weather, @Nullable LightningArenaVariant layout) {
        client = weather;
        clientLayout = layout;
    }

    /** Returns the layout of the local player's lightning arena on the client, or null outside every one. */
    @Nullable
    public static LightningArenaVariant clientLayout() {
        return clientLayout;
    }

    /** Returns the weather stage of the local player's arena on the client; sunny outside every arena. */
    public static LightningArenaWeather client() {
        return client;
    }

    /** Returns the name used in commands, saved data and translation keys. */
    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * Returns the stage with a serialized name.
     *
     * @return the stage, or null for an unknown name
     */
    @Nullable
    public static LightningArenaWeather byName(String name) {
        for (LightningArenaWeather weather : values()) {
            if (weather.serializedName().equals(name)) {
                return weather;
            }
        }
        return null;
    }

    /**
     * Returns the stage with an ordinal, as sent over the network.
     *
     * @throws IllegalArgumentException for an ordinal outside the stages
     */
    public static LightningArenaWeather byOrdinal(int ordinal) {
        LightningArenaWeather[] values = values();
        if (ordinal < 0 || ordinal >= values.length) {
            throw new IllegalArgumentException("Invalid lightning arena weather: " + ordinal);
        }
        return values[ordinal];
    }
}
