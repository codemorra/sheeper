package de.codemorra.sheeper.event;

import de.codemorra.sheeper.world.arena.ArenaSlots;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.eventbus.api.Event;

/** Fired after portal removal, exposing the original anchor for future rewards. */
public final class ArenaPortalCollapsedEvent extends Event {
    private final ServerLevel overworld;
    private final ArenaSlots.Reservation reservation;

    public ArenaPortalCollapsedEvent(ServerLevel overworld, ArenaSlots.Reservation reservation) {
        this.overworld = overworld;
        this.reservation = reservation;
    }

    public ServerLevel overworld() {
        return overworld;
    }

    /** The closed arena and the original Overworld anchor, even after its blocks have gone. */
    public ArenaSlots.Reservation reservation() {
        return reservation;
    }
}
