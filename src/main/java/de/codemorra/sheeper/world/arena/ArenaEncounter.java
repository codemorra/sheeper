package de.codemorra.sheeper.world.arena;

import java.util.UUID;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Persistent combat status for the current reservation of an arena slot. */
public record ArenaEncounter(UUID bossId, Phase phase, int remainingReturnTicks) {
    public static final int RETURN_TICKS = 90 * 20;

    public enum Phase {
        ACTIVE, VICTORY
    }

    public ArenaEncounter {
        if (bossId == null || phase == null || remainingReturnTicks < 0 || remainingReturnTicks > RETURN_TICKS
                || (phase == Phase.ACTIVE && remainingReturnTicks != 0)) {
            throw new IllegalArgumentException("Invalid arena encounter");
        }
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Boss", bossId);
        tag.putString("Phase", phase.name());
        tag.putInt("ReturnTicks", remainingReturnTicks);
        return tag;
    }

    static ArenaEncounter load(CompoundTag tag) {
        if (!tag.hasUUID("Boss") || !tag.contains("ReturnTicks", Tag.TAG_INT)) {
            throw new IllegalArgumentException("Incomplete arena encounter");
        }
        return new ArenaEncounter(tag.getUUID("Boss"), Phase.valueOf(tag.getString("Phase")), tag.getInt("ReturnTicks"));
    }
}
