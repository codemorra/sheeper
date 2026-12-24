package de.codemorra.sheeper.client;

import net.minecraft.client.Minecraft;

/** Thins out the air vents' bubbles, which the game's own particle setting does not reach. */
public final class AirVentBubbles {
    private AirVentBubbles() {
    }

    /**
     * Returns which share of an air vent's bubbles the player's particle setting leaves. It never gets as low as for
     * other particles, because players have to find the vents to breathe.
     *
     * @return the share from 0 to 1
     */
    public static float share() {
        return switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> 1;
            case DECREASED -> 0.65F;
            case MINIMAL -> 0.35F;
        };
    }
}
