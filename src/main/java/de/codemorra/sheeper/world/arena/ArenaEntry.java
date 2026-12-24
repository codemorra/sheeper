package de.codemorra.sheeper.world.arena;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;

/**
 * Who may fight a boss: the shared entry rules of a running arena encounter. The fight starts at the boss's appearance;
 * after a reset the boss waits until a player hits it, comes near it or has been in the fight area for a while. From
 * the fight start an entry window lets new players in; once it has ended only the players then in the fight stay
 * admitted. A player who leaves the running fight stays out until it ends. When every admitted player has left, entry
 * locks until the boss is back in its home zone, has recovered fully and at least {@link #MIN_LOCK_TICKS} have passed,
 * which resets the rules to waiting. Without recovery the rules return to waiting at once, so the arena never stays
 * locked. A fight that nobody has joined, for example after a summon in creative mode, returns to waiting as well.
 */
public final class ArenaEntry {
    /** A window that never ends, for a disabled entry window. */
    public static final int UNLIMITED = -1;
    /** A waiting boss starts its fight this long after the first player entered the fight area. */
    public static final int START_DELAY_TICKS = 10 * 20;
    /** A waiting boss starts its fight when a player in the fight area comes this near, in blocks. */
    public static final double START_DISTANCE = 16;
    /** Entry stays locked at least this long after everyone has left, also for an unharmed boss at home. */
    public static final int MIN_LOCK_TICKS = 5 * 20;

    public enum Stage {
        /** No fight runs; the boss waits and players may enter. */
        WAITING,
        /** The fight runs; the window decides who may still join. */
        FIGHT,
        /** Every participant has left; entry stays locked until the boss has fully recovered at home. */
        RECOVERING
    }

    private Stage stage;
    private int windowTicks;
    private int waitingTicks;
    private int lockTicks;
    private final Set<UUID> admitted = new LinkedHashSet<>();
    // Players who left the running fight; they stay out until it ends.
    private final Set<UUID> left = new LinkedHashSet<>();

    private ArenaEntry(Stage stage, int windowTicks) {
        this.stage = stage;
        this.windowTicks = windowTicks;
    }

    /**
     * Rules for a boss that has just appeared: its fight starts at once.
     *
     * @param windowTicks length of the entry window, or {@link #UNLIMITED}
     */
    static ArenaEntry fightingFrom(int windowTicks) {
        return new ArenaEntry(Stage.FIGHT, requireWindow(windowTicks));
    }

    /** Rules for a boss that waits for its fight. */
    static ArenaEntry waiting() {
        return new ArenaEntry(Stage.WAITING, 0);
    }

    public Stage stage() {
        return stage;
    }

    /** Returns whether new players may still join the running fight. */
    public boolean isWindowOpen() {
        return stage == Stage.FIGHT && windowTicks != 0;
    }

    /** Returns whether the player takes part in the running fight. */
    public boolean isParticipant(UUID player) {
        return stage == Stage.FIGHT && admitted.contains(player);
    }

    /** Returns whether the player is the only one left in the running fight. */
    public boolean isLastParticipant(UUID player) {
        return isParticipant(player) && admitted.size() == 1;
    }

    /**
     * Returns how many distinct players have joined this fight, those still in it and those who left; it lasts until
     * the boss has fully recovered.
     */
    public int joinedCount() {
        return admitted.size() + left.size();
    }

    /** Returns whether the player may still join the running fight: the window is open and they have not taken part. */
    public boolean mayJoin(UUID player) {
        return isWindowOpen() && !admitted.contains(player) && !left.contains(player);
    }

    /**
     * Returns whether the player may fight while in the fight area: the admitted, and during the window anyone who has
     * not left this fight.
     */
    public boolean admits(UUID player) {
        return stage == Stage.FIGHT && (admitted.contains(player) || windowTicks != 0 && !left.contains(player));
    }

    /**
     * Returns whether entry is closed to the player: while the boss recovers, and during the fight to everyone not
     * admitted who left it or comes after the window. Admitted players may still leave.
     */
    public boolean isClosedTo(UUID player) {
        return stage == Stage.RECOVERING
                || stage == Stage.FIGHT && !admitted.contains(player) && (windowTicks == 0 || left.contains(player));
    }

    /**
     * Starts the fight of a waiting boss; the players in the fight area join with the next {@link #tick}.
     *
     * @param windowTicks length of the entry window, or {@link #UNLIMITED}
     * @return whether the fight started now
     */
    boolean startFight(int windowTicks) {
        if (stage != Stage.WAITING) {
            return false;
        }
        stage = Stage.FIGHT;
        this.windowTicks = requireWindow(windowTicks);
        waitingTicks = 0;
        admitted.clear();
        left.clear();
        return true;
    }

    /**
     * Advances the rules by one game tick.
     *
     * @param present         players in the fight or still in its barrier on the way out who could fight (alive, not
     *                        creative, not spectating)
     * @param nearBoss        whether one of them is within {@link #START_DISTANCE} of the boss
     * @param recoveryEnabled whether the boss recovers when everyone has left
     * @param windowTicks     length of a window starting now, or {@link #UNLIMITED}
     */
    void tick(Set<UUID> present, boolean nearBoss, boolean recoveryEnabled, int windowTicks) {
        if (stage == Stage.RECOVERING) {
            if (recoveryEnabled) {
                lockTicks = Math.min(lockTicks + 1, MIN_LOCK_TICKS);
                return;
            }
            // Recovery switched off during the lock: the boss would never heal, so the lock ends here.
            toWaiting();
        }
        if (stage == Stage.WAITING) {
            waitingTicks = present.isEmpty() ? 0 : waitingTicks + 1;
            if (present.isEmpty() || !nearBoss && waitingTicks < START_DELAY_TICKS) {
                return;
            }
            startFight(windowTicks);
        }
        for (UUID player : admitted) {
            if (!present.contains(player)) {
                left.add(player);
            }
        }
        admitted.retainAll(present);
        if (this.windowTicks != 0) {
            for (UUID player : present) {
                if (!left.contains(player)) {
                    admitted.add(player);
                }
            }
            if (this.windowTicks > 0) {
                this.windowTicks--;
            }
        }
        if (admitted.isEmpty()) {
            // With nobody having joined there is no fight to recover from, and no player to lock out.
            if (recoveryEnabled && joinedCount() > 0) {
                this.windowTicks = 0;
                stage = Stage.RECOVERING;
                lockTicks = 0;
            } else {
                toWaiting();
            }
        }
    }

    /**
     * Ends the lock once the boss has fully recovered in its home zone: it waits for its next fight. Refused before
     * {@link #MIN_LOCK_TICKS} have passed.
     *
     * @return whether the lock ended now
     */
    boolean completeRecovery() {
        if (stage != Stage.RECOVERING || lockTicks < MIN_LOCK_TICKS) {
            return false;
        }
        toWaiting();
        return true;
    }

    private void toWaiting() {
        stage = Stage.WAITING;
        windowTicks = 0;
        waitingTicks = 0;
        lockTicks = 0;
        admitted.clear();
        left.clear();
    }

    private static int requireWindow(int windowTicks) {
        if (windowTicks <= 0 && windowTicks != UNLIMITED) {
            throw new IllegalArgumentException("Invalid entry window: " + windowTicks);
        }
        return windowTicks;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Stage", stage.name());
        tag.putInt("WindowTicks", windowTicks);
        tag.putInt("WaitingTicks", waitingTicks);
        tag.putInt("LockTicks", lockTicks);
        tag.put("Admitted", saveIds(admitted));
        tag.put("Left", saveIds(left));
        return tag;
    }

    /** @throws IllegalArgumentException for a stage, window or timer no running encounter can have */
    static ArenaEntry load(CompoundTag tag) {
        ArenaEntry entry = new ArenaEntry(Stage.valueOf(tag.getString("Stage")), tag.getInt("WindowTicks"));
        entry.waitingTicks = tag.getInt("WaitingTicks");
        entry.lockTicks = tag.getInt("LockTicks");
        if (entry.windowTicks < UNLIMITED || entry.windowTicks != 0 && entry.stage != Stage.FIGHT
                || entry.waitingTicks < 0 || entry.waitingTicks >= START_DELAY_TICKS
                || entry.lockTicks < 0 || entry.lockTicks > MIN_LOCK_TICKS
                || entry.lockTicks != 0 && entry.stage != Stage.RECOVERING) {
            throw new IllegalArgumentException("Invalid saved arena entry");
        }
        loadIds(tag.getList("Admitted", Tag.TAG_INT_ARRAY), entry.admitted);
        loadIds(tag.getList("Left", Tag.TAG_INT_ARRAY), entry.left);
        return entry;
    }

    private static ListTag saveIds(Set<UUID> ids) {
        ListTag list = new ListTag();
        ids.forEach(id -> list.add(NbtUtils.createUUID(id)));
        return list;
    }

    private static void loadIds(ListTag list, Set<UUID> ids) {
        for (Tag id : list) {
            ids.add(NbtUtils.loadUUID(id));
        }
    }
}
