package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class ArenaPreRoundTest {
    private static final UUID FIRST = UUID.fromString("5a0f1d7e-2c41-4f7b-9d3e-8b6a1c2e4f01");
    private static final UUID SECOND = UUID.fromString("5a0f1d7e-2c41-4f7b-9d3e-8b6a1c2e4f02");
    private static final BlockPos NEAR = new BlockPos(10, 60, -20);
    private static final BlockPos FAR = new BlockPos(-90, 48, 75);

    @Test
    void endsOnceEveryMobHasAppearedAndIsGone() {
        ArenaPreRound round = ArenaPreRound.of(List.of(NEAR, FAR));
        round.appeared(NEAR, FIRST, NEAR);
        assertFalse(round.remove(SECOND), "A mob of no round must not count");
        assertTrue(round.remove(FIRST), "A living mob must count when it is gone");
        assertFalse(round.remove(FIRST), "A mob must count only once");
        assertEquals(1, round.gone());
        assertEquals(0, round.progress(), "The first one gone must be the start of the progress");
        assertFalse(round.isOver(), "A mob still to appear must keep the round running");

        round.appeared(FAR, SECOND, FAR);
        assertTrue(round.remove(SECOND) && round.isOver() && round.gone() == round.total(),
                "The last mob must end the round");
        assertEquals(1, round.progress(), "The last one gone must complete the progress");
        assertTrue(ArenaPreRound.of(List.of()).isOver(), "A round without mobs must be over at once");
    }

    @Test
    void aMobCountsAsGoneOnlyAfterMissingForAWhile() {
        ArenaPreRound round = ArenaPreRound.of(List.of(NEAR));
        round.appeared(NEAR, FIRST, NEAR);
        for (int tick = 1; tick < ArenaPreRound.MISSING_TICKS; tick++) {
            assertFalse(round.missed(FIRST), "Missing for " + tick + " ticks must not count yet");
        }
        round.seen(FIRST, FAR);
        for (int tick = 1; tick < ArenaPreRound.MISSING_TICKS; tick++) {
            assertFalse(round.missed(FIRST), "A mob that came back must start its time anew");
        }
        assertTrue(round.missed(FIRST) && round.isOver(), "A mob missing for the whole time must count as gone");
        assertEquals(1, round.progress(), "The only one gone must complete the progress");
    }

    @Test
    void aFailedBossWaitsBeforeItsNextAttempt() {
        ArenaPreRound round = ArenaPreRound.of(List.of());
        assertTrue(round.isBossDue(), "The boss must be due as soon as the round is over");
        round.delayBoss(2);
        assertFalse(round.isBossDue());
        assertTrue(round.isBossDue(), "The boss must be due again after the delay");
        assertTrue(round.isBossDue(), "The boss must stay due until it has come");
    }

    @Test
    void savedRoundComesBackUnchanged() {
        ArenaPreRound round = ArenaPreRound.of(List.of(NEAR, FAR, NEAR.above(5)));
        round.appeared(NEAR, FIRST, NEAR);
        round.appeared(NEAR.above(5), SECOND, NEAR.above(5));
        round.seen(FIRST, NEAR.north());
        round.remove(SECOND);

        ArenaPreRound loaded = ArenaPreRound.load(round.save());
        assertEquals(3, loaded.total());
        assertEquals(1, loaded.gone());
        assertEquals(List.of(FAR), loaded.pending());
        assertEquals(Map.of(FIRST, NEAR.north()), loaded.alive());
    }

    @Test
    void invalidSavedRoundsAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> ArenaPreRound.load(new CompoundTag()));
        CompoundTag tooMany = ArenaPreRound.of(List.of(NEAR, FAR)).save();
        tooMany.putInt("Total", 1);
        assertThrows(IllegalArgumentException.class, () -> ArenaPreRound.load(tooMany));
    }
}
