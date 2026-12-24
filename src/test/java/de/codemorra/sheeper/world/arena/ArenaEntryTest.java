package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.UUID;

import de.codemorra.sheeper.world.arena.ArenaEntry.Stage;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class ArenaEntryTest {
    private static final UUID FIRST = UUID.fromString("5a0f1d7e-2c41-4f7b-9d3e-8b6a1c2e4f01");
    private static final UUID SECOND = UUID.fromString("5a0f1d7e-2c41-4f7b-9d3e-8b6a1c2e4f02");
    private static final UUID LATE = UUID.fromString("5a0f1d7e-2c41-4f7b-9d3e-8b6a1c2e4f03");
    private static final int WINDOW = 3;

    @Test
    void windowAdmitsEveryoneAndThenOnlyThePlayersInTheFight() {
        ArenaEntry entry = ArenaEntry.fightingFrom(WINDOW);
        assertTrue(entry.admits(LATE) && !entry.isClosedTo(LATE), "An open window must admit anyone");
        runWindowOut(entry, Set.of(FIRST, SECOND));

        assertFalse(entry.isWindowOpen(), "The window must end after its ticks");
        assertTrue(entry.admits(FIRST) && entry.admits(SECOND), "Players fighting at the window's end stay admitted");
        assertTrue(!entry.admits(LATE) && entry.isClosedTo(LATE), "Entry must close to everyone else");

        entry.tick(Set.of(FIRST), false, true, WINDOW);
        assertEquals(Stage.FIGHT, entry.stage(), "The fight must go on while a participant remains");
        assertTrue(entry.isClosedTo(SECOND), "A player who left after the window must stay out");
        assertFalse(entry.isClosedTo(FIRST), "A remaining participant must keep the way out and back");
    }

    @Test
    void leaversStayOutWhileNewPlayersMayStillJoin() {
        ArenaEntry entry = ArenaEntry.fightingFrom(100);
        entry.tick(Set.of(FIRST, SECOND), false, true, 100);
        entry.tick(Set.of(FIRST), false, true, 100);
        entry.tick(Set.of(FIRST, SECOND), false, true, 100);
        assertTrue(entry.isWindowOpen(), "The window must still be open");
        assertTrue(!entry.admits(SECOND) && entry.isClosedTo(SECOND), "A player who left must stay out");
        assertTrue(entry.admits(LATE) && !entry.isClosedTo(LATE), "A new player must still join within the window");
        assertTrue(entry.mayJoin(LATE) && !entry.mayJoin(FIRST) && !entry.mayJoin(SECOND),
                "Only a new player may still join, so only they see the open barrier");
    }

    @Test
    void everyoneLeavingLocksUntilFullRecovery() {
        ArenaEntry entry = ArenaEntry.fightingFrom(100);
        entry.tick(Set.of(FIRST), false, true, 100);
        entry.tick(Set.of(), false, true, 100);
        assertEquals(Stage.RECOVERING, entry.stage(), "Leaving within the window must lock too");
        assertTrue(entry.isClosedTo(FIRST) && entry.isClosedTo(LATE), "A recovering boss must be closed to everyone");
        entry.tick(Set.of(LATE), true, true, 100);
        assertEquals(Stage.RECOVERING, entry.stage(), "Players must not end the lock");

        assertFalse(entry.completeRecovery(), "The lock must last its minimum time");
        for (int tick = 0; tick < ArenaEntry.MIN_LOCK_TICKS; tick++) {
            entry.tick(Set.of(), false, true, 100);
        }
        assertTrue(entry.completeRecovery(), "Full recovery after the minimum time must end the lock");
        assertEquals(Stage.WAITING, entry.stage());
        assertFalse(entry.isClosedTo(FIRST) || entry.isClosedTo(LATE), "A waiting boss must be open to everyone");
        assertFalse(entry.completeRecovery(), "Only a recovering boss completes a recovery");
        entry.startFight(WINDOW);
        assertTrue(entry.admits(FIRST), "A new fight must let earlier leavers in again");
    }

    @Test
    void withoutRecoveryTheBossWaitsInsteadOfLocking() {
        ArenaEntry entry = ArenaEntry.fightingFrom(WINDOW);
        entry.tick(Set.of(FIRST), false, false, WINDOW);
        entry.tick(Set.of(), false, false, WINDOW);
        assertEquals(Stage.WAITING, entry.stage(), "Without recovery everyone leaving must not lock");

        ArenaEntry locked = ArenaEntry.fightingFrom(WINDOW);
        locked.tick(Set.of(FIRST), false, true, WINDOW);
        locked.tick(Set.of(), false, true, WINDOW);
        assertEquals(Stage.RECOVERING, locked.stage());
        locked.tick(Set.of(), false, false, WINDOW);
        assertEquals(Stage.WAITING, locked.stage(), "Switching recovery off must end a lock");
    }

    @Test
    void aFightNobodyJoinedWaitsAgain() {
        ArenaEntry entry = ArenaEntry.fightingFrom(100);
        entry.tick(Set.of(), false, true, 100);
        assertEquals(Stage.WAITING, entry.stage(), "Without any player the boss must wait instead of locking entry");
        assertFalse(entry.isClosedTo(FIRST), "Nobody may be shut out of a fight that nobody joined");
        entry.tick(Set.of(FIRST), true, true, WINDOW);
        assertTrue(entry.isParticipant(FIRST) && entry.isWindowOpen(), "An approach must then start the fight");
    }

    @Test
    void waitingBossStartsOnApproachOrAfterTheDelay() {
        ArenaEntry approached = ArenaEntry.waiting();
        approached.tick(Set.of(FIRST), true, true, WINDOW);
        assertEquals(Stage.FIGHT, approached.stage(), "An approach must start the fight");
        assertTrue(approached.admits(FIRST) && approached.isWindowOpen(), "The fight start must open the window");

        ArenaEntry waiting = ArenaEntry.waiting();
        for (int tick = 1; tick < ArenaEntry.START_DELAY_TICKS; tick++) {
            waiting.tick(Set.of(FIRST), false, true, WINDOW);
        }
        waiting.tick(Set.of(), false, true, WINDOW);
        waiting.tick(Set.of(FIRST), false, true, WINDOW);
        assertEquals(Stage.WAITING, waiting.stage(), "Leaving before the delay must start it again");
        for (int tick = 1; tick < ArenaEntry.START_DELAY_TICKS; tick++) {
            waiting.tick(Set.of(FIRST), false, true, WINDOW);
        }
        assertEquals(Stage.FIGHT, waiting.stage(), "The delay in the fight area must start the fight");

        ArenaEntry empty = ArenaEntry.waiting();
        empty.tick(Set.of(), true, true, WINDOW);
        assertEquals(Stage.WAITING, empty.stage(), "Nobody in the fight area must leave the boss waiting");
    }

    @Test
    void onlyAWaitingBossStartsItsFight() {
        ArenaEntry waiting = ArenaEntry.waiting();
        assertFalse(waiting.admits(FIRST), "A waiting boss has no participants");
        assertTrue(waiting.startFight(WINDOW), "A hit must start a waiting boss's fight");
        assertFalse(waiting.startFight(WINDOW), "A running fight must not start again");
    }

    @Test
    void disabledWindowNeverCloses() {
        ArenaEntry entry = ArenaEntry.fightingFrom(ArenaEntry.UNLIMITED);
        runWindowOut(entry, Set.of(FIRST));
        assertTrue(entry.isWindowOpen() && !entry.isClosedTo(LATE), "A disabled window must keep entry open");
        assertThrows(IllegalArgumentException.class, () -> ArenaEntry.fightingFrom(0));
    }

    @Test
    void savedRulesComeBackUnchanged() {
        ArenaEntry entry = ArenaEntry.fightingFrom(WINDOW);
        runWindowOut(entry, Set.of(FIRST));
        ArenaEntry loaded = ArenaEntry.load(entry.save());
        assertEquals(entry.save(), loaded.save());
        assertTrue(loaded.admits(FIRST) && loaded.isClosedTo(LATE), "Admission must survive a restart");

        CompoundTag broken = entry.save();
        broken.putString("Stage", Stage.WAITING.name());
        broken.putInt("WindowTicks", 5);
        assertThrows(IllegalArgumentException.class, () -> ArenaEntry.load(broken),
                "Only a running fight may have a window");
    }

    private static void runWindowOut(ArenaEntry entry, Set<UUID> present) {
        for (int tick = 0; tick < WINDOW + 2; tick++) {
            entry.tick(present, false, true, WINDOW);
        }
    }
}
