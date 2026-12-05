package de.codemorra.sheeper.world.arena;

import java.util.function.Consumer;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;

/**
 * Gives GameTests outside the arena package the persistence path of the arena registry: its saved
 * form and the package-private loading that a server restart uses. No production code is involved.
 */
public final class SavedArenaSlots {
    private static final String FILE_NAME = "sheeper_arena_slots";

    private SavedArenaSlots() {
    }

    /**
     * Saves the registry, lets the caller edit the saved form and replaces the registry with the
     * result of loading it, as after a restart with that saved state.
     *
     * @param arenas the arena dimension
     * @param edit   changes the saved form before it is loaded
     * @return the reloaded registry, which {@link ArenaSlots#get} returns from now on
     */
    public static ArenaSlots reload(ServerLevel arenas, Consumer<CompoundTag> edit) {
        CompoundTag checkpoint = ArenaSlots.get(arenas).save(new CompoundTag());
        edit.accept(checkpoint);
        ArenaSlots reloaded = ArenaSlots.load(checkpoint);
        arenas.getDataStorage().set(FILE_NAME, reloaded);
        return reloaded;
    }

    /**
     * @param checkpoint  the saved form of the registry
     * @param reservation the reservation whose slot is wanted
     * @return the saved slot of the reservation, which the caller may edit
     * @throws IllegalStateException if the saved form has no slot for the reservation
     */
    public static CompoundTag slot(CompoundTag checkpoint, ArenaSlots.Reservation reservation) {
        return checkpoint.getList("Slots", Tag.TAG_COMPOUND).stream().map(CompoundTag.class::cast)
                .filter(slot -> slot.getLong("Slot") == reservation.slotId()).findFirst()
                .orElseThrow(() -> new IllegalStateException("No saved slot for " + reservation.id()));
    }
}
