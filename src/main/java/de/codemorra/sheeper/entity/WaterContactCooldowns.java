package de.codemorra.sheeper.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;

/** Limits a lasting contact attack to one accepted hit per player and second. */
final class WaterContactCooldowns {
    private static final int INTERVAL_TICKS = 20;
    private final Map<UUID, Integer> remainingTicks = new HashMap<>();

    /** Advances all intervals, also those of players who are out of contact or have left. */
    void tick() {
        remainingTicks.replaceAll((id, ticks) -> ticks - 1);
        remainingTicks.values().removeIf(ticks -> ticks <= 0);
    }

    /** @return whether a contact could hurt the player now */
    boolean isReady(ServerPlayer player) {
        return !remainingTicks.containsKey(player.getUUID());
    }

    /**
     * Hurts a player in contact unless their interval still runs. Only accepted damage starts the next interval;
     * invulnerability must not consume it.
     */
    void hurt(LeviaramEntity boss, ServerPlayer player, double damage) {
        if (isReady(player) && player.hurt(DamageSource.mobAttack(boss), (float) damage)) {
            remainingTicks.put(player.getUUID(), INTERVAL_TICKS);
        }
    }

    void clear() {
        remainingTicks.clear();
    }

    ListTag save() {
        ListTag contacts = new ListTag();
        remainingTicks.forEach((id, ticks) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Player", id);
            entry.putInt("Ticks", ticks);
            contacts.add(entry);
        });
        return contacts;
    }

    /** @param contacts saved intervals; invalid ones are left out */
    void load(ListTag contacts) {
        clear();
        for (Tag value : contacts) {
            CompoundTag entry = (CompoundTag) value;
            int ticks = Math.min(INTERVAL_TICKS, entry.getInt("Ticks"));
            if (entry.hasUUID("Player") && ticks > 0) {
                remainingTicks.put(entry.getUUID("Player"), ticks);
            }
        }
    }
}
