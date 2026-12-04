package de.codemorra.sheeper.world.arena;

import java.util.UUID;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Persistent combat status for the current reservation of an arena slot. */
public record ArenaEncounter(UUID bossId, Phase phase, int remainingTicks) {
    public static final int RETURN_TICKS = 90 * 20;
    public static final int COLLAPSE_TICKS = 5 * 20;

    public enum Phase {
        ACTIVE, VICTORY, COLLAPSING, RETIRING
    }

    public ArenaEncounter {
        int limit = phase == Phase.VICTORY ? RETURN_TICKS : phase == Phase.COLLAPSING ? COLLAPSE_TICKS : 0;
        if (bossId == null || phase == null || remainingTicks < 0 || remainingTicks > limit
                || (phase == Phase.COLLAPSING && remainingTicks == 0)) {
            throw new IllegalArgumentException("Invalid arena encounter");
        }
    }

    public int remainingReturnTicks() {
        return phase == Phase.VICTORY ? remainingTicks : 0;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Boss", bossId);
        tag.putString("Phase", phase.name());
        tag.putInt("ReturnTicks", remainingReturnTicks());
        if (phase == Phase.COLLAPSING) {
            tag.putInt("CollapseTicks", remainingTicks);
        }
        return tag;
    }

    static ArenaEncounter load(CompoundTag tag) {
        if (!tag.hasUUID("Boss") || !tag.contains("ReturnTicks", Tag.TAG_INT)) {
            throw new IllegalArgumentException("Incomplete arena encounter");
        }
        Phase phase = Phase.valueOf(tag.getString("Phase"));
        int remaining = phase == Phase.COLLAPSING ? tag.getInt("CollapseTicks") : tag.getInt("ReturnTicks");
        return new ArenaEncounter(tag.getUUID("Boss"), phase, remaining);
    }
}
