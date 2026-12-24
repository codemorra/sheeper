package de.codemorra.sheeper.world.arena;

import java.util.Optional;
import java.util.stream.Collectors;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Releases the shared arena registry between GameTests. It lives in the arena package because the
 * registry is only reachable through its saved form and package-private loading; no production code
 * is involved.
 * <p>
 * The registry is global to the test world and its cleanup runs asynchronously, so an arena that a
 * test leaves behind would otherwise delay the build and cleanup of the next one, take the place of
 * a free slot it expects to get back. A test therefore releases every
 * arena when it ends, and the next arena test waits until that has finished and then starts from an
 * empty registry.
 */
public final class ArenaTestState {
    private static final String FILE_NAME = "sheeper_arena_slots";

    private ArenaTestState() {
    }

    /**
     * Asks for the cleanup of every arena that is not already free. Cleanup is queued, not finished.
     * Does nothing while the test world has no arena registry.
     *
     * @param arenas the arena dimension
     * @throws IllegalStateException if the registry could not be loaded or saved
     */
    public static void releaseAll(ServerLevel arenas) {
        ArenaSlots slots = existing(arenas);
        if (slots == null) {
            return;
        }
        for (Tag entry : slots.save(new CompoundTag()).getList("Slots", Tag.TAG_COMPOUND)) {
            CompoundTag slot = (CompoundTag) entry;
            if (isInUse(slot)) {
                slots.requestCleanup(arenas, reservation(slot));
            }
        }
    }

    /**
     * Describes the arenas that are still being built or released, or that are in use.
     *
     * @param arenas the arena dimension
     * @return the description, or empty when every slot is free
     */
    public static Optional<String> pending(ServerLevel arenas) {
        ArenaSlots slots = existing(arenas);
        if (slots == null) {
            return Optional.empty();
        }
        String description = slots.save(new CompoundTag()).getList("Slots", Tag.TAG_COMPOUND).stream()
                .map(CompoundTag.class::cast).filter(ArenaTestState::isInUse)
                .map(slot -> "slot " + slot.getLong("Slot") + " " + slot.getString("State"))
                .collect(Collectors.joining(", "));
        return description.isEmpty() ? Optional.empty() : Optional.of(description);
    }

    /**
     * Waits for the arena registry to be idle and then replaces it with an empty one, which drops the
     * free slots and portal structures of earlier tests. Free slots have been cleaned,
     * so their cells are safe to allocate again.
     *
     * @param arenas the arena dimension
     * @return a description of what is still pending, or empty once the registry is empty
     */
    public static Optional<String> awaitIdleAndReset(ServerLevel arenas) {
        Optional<String> pending = pending(arenas);
        if (pending.isPresent()) {
            return pending;
        }
        ArenaSlots slots = existing(arenas);
        if (slots == null) {
            return Optional.empty();
        }
        CompoundTag checkpoint = slots.save(new CompoundTag());
        if (!checkpoint.getList("Slots", Tag.TAG_COMPOUND).isEmpty()
                || !checkpoint.getList("OverworldPortals", Tag.TAG_COMPOUND).isEmpty()) {
            checkpoint.put("Slots", new ListTag());
            checkpoint.put("OverworldPortals", new ListTag());
            ArenaSlots empty = ArenaSlots.load(checkpoint);
            arenas.getDataStorage().set(FILE_NAME, empty);
            empty.savePortalChanges(arenas);
        }
        return Optional.empty();
    }

    /** Removes a block that the arena protects from every normal change. */
    public static void removeBlock(ServerLevel arenas, BlockPos pos) {
        ArenaProtection.setInfrastructureBlock(arenas, pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_KNOWN_SHAPE);
    }

    /** Looks the registry up without creating it, so tests that never use arenas leave no data behind. */
    @Nullable
    private static ArenaSlots existing(ServerLevel arenas) {
        return arenas.getDataStorage().get(ArenaSlots::load, FILE_NAME);
    }

    private static boolean isInUse(CompoundTag slot) {
        return !ArenaSlots.State.FREE.name().equals(slot.getString("State"));
    }

    /** Rebuilds the reservation of a saved slot; the registry identifies it by slot and instance only. */
    private static ArenaSlots.Reservation reservation(CompoundTag slot) {
        return new ArenaSlots.Reservation(slot.getLong("Slot"), slot.getUUID("Instance"),
                ArenaSettings.load(ResourceLocation.tryParse(slot.getString("Element")),
                        ResourceLocation.tryParse(slot.getString("Template")), slot),
                BlockPos.of(slot.getLong("Origin")), BlockPos.of(slot.getLong("Min")), BlockPos.of(slot.getLong("Max")),
                BlockPos.of(slot.getLong("Portal")), slot.getLong("Seed"), slot.getInt("TargetArea"),
                slot.getInt("ActualArea"), slot.getString("Code"));
    }
}
