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
 * the fight start an entry window lets every player in; once it has ended only the players then in the fight stay
 * admitted. When every admitted player has left, entry locks until the boss has recovered fully, which resets the
 * rules to waiting. Without recovery the rules return to waiting at once, so the arena never stays locked.
 */
public final class ArenaEntry {
    /** A window that never ends, for a disabled entry window. */
    public static final int UNLIMITED = -1;
    /** A waiting boss starts its fight this long after the first player entered the fight area. */
    public static final int START_DELAY_TICKS = 10 * 20;
    /** A waiting boss starts its fight when a player in the fight area comes this near, in blocks. */
    public static final double START_DISTANCE = 16;

    public enum Stage {
        /** No fight runs; the boss waits and players may enter. */
        WAITING,
        /** The fight runs; the window decides who may still join. */
        FIGHT,
        /** Every participant has left; entry stays locked until the boss has fully recovered. */
        RECOVERING
    }

    private Stage stage;
    private int windowTicks;
    private int waitingTicks;
    private final Set<UUID> admitted = new LinkedHashSet<>();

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

    /** Returns whether players may still join the running fight. */
    public boolean isWindowOpen() {
        return stage == Stage.FIGHT && windowTicks != 0;
    }

    /** Returns whether the player may fight while in the fight area: during the window anyone, after it the admitted. */
    public boolean admits(UUID player) {
        return stage == Stage.FIGHT && (windowTicks != 0 || admitted.contains(player));
    }

    /**
     * Returns whether entry is closed to the player: while the boss recovers, and after the window for everyone not
     * admitted to the running fight. Admitted players may still leave.
     */
    public boolean isClosedTo(UUID player) {
        return stage == Stage.RECOVERING || stage == Stage.FIGHT && windowTicks == 0 && !admitted.contains(player);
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
        return true;
    }

    /**
     * Advances the rules by one game tick.
     *
     * @param present         players in the fight area who could fight (alive, not creative, not spectating)
     * @param nearBoss        whether one of them is within {@link #START_DISTANCE} of the boss
     * @param recoveryEnabled whether the boss recovers when everyone has left
     * @param windowTicks     length of a window starting now, or {@link #UNLIMITED}
     */
    void tick(Set<UUID> present, boolean nearBoss, boolean recoveryEnabled, int windowTicks) {
        if (stage == Stage.RECOVERING && !recoveryEnabled) {
            // Recovery switched off during the lock: the boss would never heal, so the lock ends here.
            completeRecovery();
        }
        if (stage == Stage.WAITING) {
            waitingTicks = present.isEmpty() ? 0 : waitingTicks + 1;
            if (present.isEmpty() || !nearBoss && waitingTicks < START_DELAY_TICKS) {
                return;
            }
            startFight(windowTicks);
        }
        if (stage != Stage.FIGHT) {
            return;
        }
        if (this.windowTicks != 0) {
            admitted.addAll(present);
            if (this.windowTicks > 0) {
                this.windowTicks--;
            }
        }
        admitted.retainAll(present);
        if (admitted.isEmpty()) {
            if (recoveryEnabled) {
                stage = Stage.RECOVERING;
            } else {
                stage = Stage.WAITING;
                waitingTicks = 0;
            }
            this.windowTicks = 0;
        }
    }

    /**
     * Ends the lock after the boss has fully recovered: the boss waits for its next fight.
     *
     * @return whether the rules were recovering
     */
    boolean completeRecovery() {
        if (stage != Stage.RECOVERING) {
            return false;
        }
        stage = Stage.WAITING;
        waitingTicks = 0;
        admitted.clear();
        return true;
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
        ListTag players = new ListTag();
        admitted.forEach(player -> players.add(NbtUtils.createUUID(player)));
        tag.put("Admitted", players);
        return tag;
    }

    /** @throws IllegalArgumentException for a stage, window or timer no running encounter can have */
    static ArenaEntry load(CompoundTag tag) {
        ArenaEntry entry = new ArenaEntry(Stage.valueOf(tag.getString("Stage")), tag.getInt("WindowTicks"));
        entry.waitingTicks = tag.getInt("WaitingTicks");
        if (entry.windowTicks < UNLIMITED || entry.windowTicks != 0 && entry.stage != Stage.FIGHT
                || entry.waitingTicks < 0 || entry.waitingTicks >= START_DELAY_TICKS) {
            throw new IllegalArgumentException("Invalid saved arena entry");
        }
        for (Tag player : tag.getList("Admitted", Tag.TAG_INT_ARRAY)) {
            entry.admitted.add(NbtUtils.loadUUID(player));
        }
        return entry;
    }
}
