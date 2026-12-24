package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;

/**
 * The round of regular mobs that a fresh arena starts with: how many there were, which are still to appear and which
 * live. Every one that is gone for good counts, whatever removed it. The arena's boss comes once none is left.
 */
public final class ArenaPreRound {
    /** A living mob counts as gone once it has been missing from its loaded chunk for this long. */
    static final int MISSING_TICKS = 3 * 20;

    private final int total;
    /** Feet positions of mobs still to appear. */
    private final List<BlockPos> pending = new ArrayList<>();
    /** Living mobs with their last known position. */
    private final Map<UUID, BlockPos> alive = new LinkedHashMap<>();
    // Starts anew after a restart, which only delays the count.
    private final Map<UUID, Integer> missing = new HashMap<>();
    private int bossDelay;

    private ArenaPreRound(int total) {
        this.total = total;
    }

    /** @param places the feet position of every mob of the round; without any the round is over at once */
    static ArenaPreRound of(List<BlockPos> places) {
        ArenaPreRound round = new ArenaPreRound(places.size());
        places.forEach(place -> round.pending.add(place.immutable()));
        return round;
    }

    /** Returns how many mobs the round started with. */
    public int total() {
        return total;
    }

    /** Returns how many of them are gone for good. */
    public int gone() {
        return total - pending.size() - alive.size();
    }

    public boolean isOver() {
        return pending.isEmpty() && alive.isEmpty();
    }

    /** Returns the places of the mobs still to appear. */
    public List<BlockPos> pending() {
        return List.copyOf(pending);
    }

    /** Returns the living mobs with their last known positions. */
    public Map<UUID, BlockPos> alive() {
        return Map.copyOf(alive);
    }

    boolean contains(UUID mob) {
        return alive.containsKey(mob);
    }

    /** Turns a mob still to appear into a living one. */
    void appeared(BlockPos place, UUID mob, BlockPos pos) {
        if (!pending.remove(place)) {
            throw new IllegalArgumentException("No mob of the round appears at " + place);
        }
        alive.put(mob, pos.immutable());
    }

    /** Counts a mob that cannot appear as gone, so that it does not block the arena. */
    void dropped(BlockPos place) {
        pending.remove(place);
    }

    /**
     * Counts a living mob as gone.
     *
     * @return whether it belonged to the living ones
     */
    boolean remove(UUID mob) {
        missing.remove(mob);
        return alive.remove(mob) != null;
    }

    /**
     * Notes where a living mob is.
     *
     * @return whether that changed anything to save
     */
    boolean seen(UUID mob, BlockPos pos) {
        missing.remove(mob);
        return !pos.equals(alive.replace(mob, pos.immutable()));
    }

    /**
     * Notes for one tick that a living mob is not where it should be although its chunk is loaded.
     *
     * @return whether it counts as gone from now on
     */
    boolean missed(UUID mob) {
        return missing.merge(mob, 1, Integer::sum) >= MISSING_TICKS && remove(mob);
    }

    /** Returns how far the round has come, from 0 with the first mob gone to 1 with the last one. */
    float progress() {
        return total <= 1 ? 1 : (gone() - 1F) / (total - 1);
    }

    /** Returns whether the boss may try to come in this tick; waits out the delay of {@link #delayBoss}. */
    boolean isBossDue() {
        return isOver() && (bossDelay == 0 || --bossDelay == 0);
    }

    /** Lets the boss wait before it tries to come again. */
    void delayBoss(int ticks) {
        bossDelay = ticks;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Total", total);
        ListTag places = new ListTag();
        pending.forEach(place -> places.add(LongTag.valueOf(place.asLong())));
        tag.put("Pending", places);
        ListTag mobs = new ListTag();
        alive.forEach((id, pos) -> {
            CompoundTag mob = new CompoundTag();
            mob.putUUID("Id", id);
            mob.putLong("Pos", pos.asLong());
            mobs.add(mob);
        });
        tag.put("Alive", mobs);
        return tag;
    }

    /** @throws IllegalArgumentException for more mobs than the round started with, or one without an ID */
    static ArenaPreRound load(CompoundTag tag) {
        ArenaPreRound round = new ArenaPreRound(tag.getInt("Total"));
        for (Tag place : tag.getList("Pending", Tag.TAG_LONG)) {
            round.pending.add(BlockPos.of(((LongTag) place).getAsLong()));
        }
        for (Tag entry : tag.getList("Alive", Tag.TAG_COMPOUND)) {
            CompoundTag mob = (CompoundTag) entry;
            if (!mob.hasUUID("Id")) {
                throw new IllegalArgumentException("Mob without an ID in a saved arena round");
            }
            round.alive.put(mob.getUUID("Id"), BlockPos.of(mob.getLong("Pos")));
        }
        if (!tag.contains("Total", Tag.TAG_INT) || round.gone() < 0) {
            throw new IllegalArgumentException("Invalid saved arena round");
        }
        return round;
    }
}
