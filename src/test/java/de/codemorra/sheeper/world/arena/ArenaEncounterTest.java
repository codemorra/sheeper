package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;

import de.codemorra.sheeper.world.arena.ArenaEncounter.Phase;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class ArenaEncounterTest {
    private static final UUID BOSS = UUID.fromString("0f4b3c6e-6a6d-4d39-9a43-0d1f7e2b9c11");

    @Test
    void remainingTicksAreLimitedPerPhase() {
        new ArenaEncounter(BOSS, Phase.ACTIVE, 0);
        new ArenaEncounter(BOSS, Phase.RETIRING, 0);
        new ArenaEncounter(BOSS, Phase.VICTORY, 0);
        new ArenaEncounter(BOSS, Phase.VICTORY, ArenaEncounter.RETURN_TICKS);
        new ArenaEncounter(BOSS, Phase.COLLAPSING, 1);
        new ArenaEncounter(BOSS, Phase.COLLAPSING, ArenaEncounter.COLLAPSE_TICKS);

        assertInvalid(BOSS, Phase.ACTIVE, 1);
        assertInvalid(BOSS, Phase.RETIRING, 1);
        assertInvalid(BOSS, Phase.VICTORY, -1);
        assertInvalid(BOSS, Phase.VICTORY, ArenaEncounter.RETURN_TICKS + 1);
        assertInvalid(BOSS, Phase.COLLAPSING, 0);
        assertInvalid(BOSS, Phase.COLLAPSING, ArenaEncounter.COLLAPSE_TICKS + 1);
        assertInvalid(null, Phase.ACTIVE, 0);
        assertInvalid(BOSS, null, 0);
    }

    @Test
    void onlyVictoryReportsReturnTime() {
        assertEquals(120, new ArenaEncounter(BOSS, Phase.VICTORY, 120).remainingReturnTicks());
        assertEquals(0, new ArenaEncounter(BOSS, Phase.COLLAPSING, 50).remainingReturnTicks());
        assertEquals(0, new ArenaEncounter(BOSS, Phase.ACTIVE, 0).remainingReturnTicks());
    }

    @Test
    void saveAndLoadKeepEveryPhase() {
        for (ArenaEncounter encounter : new ArenaEncounter[] {
                new ArenaEncounter(BOSS, Phase.ACTIVE, 0),
                new ArenaEncounter(BOSS, Phase.VICTORY, 1234),
                new ArenaEncounter(BOSS, Phase.COLLAPSING, 37),
                new ArenaEncounter(BOSS, Phase.RETIRING, 0) }) {
            assertEquals(encounter, ArenaEncounter.load(encounter.save()));
        }
    }

    @Test
    void loadRejectsIncompleteOrInvalidData() {
        CompoundTag withoutBoss = new ArenaEncounter(BOSS, Phase.ACTIVE, 0).save();
        withoutBoss.remove("Boss");
        assertThrows(IllegalArgumentException.class, () -> ArenaEncounter.load(withoutBoss));

        CompoundTag withoutReturnTicks = new ArenaEncounter(BOSS, Phase.VICTORY, 10).save();
        withoutReturnTicks.remove("ReturnTicks");
        assertThrows(IllegalArgumentException.class, () -> ArenaEncounter.load(withoutReturnTicks));

        CompoundTag tooLong = new ArenaEncounter(BOSS, Phase.VICTORY, 10).save();
        tooLong.putInt("ReturnTicks", ArenaEncounter.RETURN_TICKS + 1);
        assertThrows(IllegalArgumentException.class, () -> ArenaEncounter.load(tooLong));

        CompoundTag unknownPhase = new ArenaEncounter(BOSS, Phase.ACTIVE, 0).save();
        unknownPhase.putString("Phase", "UNKNOWN");
        assertThrows(IllegalArgumentException.class, () -> ArenaEncounter.load(unknownPhase));
    }

    private static void assertInvalid(UUID boss, Phase phase, int remainingTicks) {
        assertThrows(IllegalArgumentException.class, () -> new ArenaEncounter(boss, phase, remainingTicks),
                phase + " with " + remainingTicks + " ticks");
    }
}
