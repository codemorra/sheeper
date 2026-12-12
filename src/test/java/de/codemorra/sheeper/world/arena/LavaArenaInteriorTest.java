package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

import org.junit.jupiter.api.Test;

/** Checks that every layout of a seed, area and terrain holds the same interior beyond the rim zone. */
class LavaArenaInteriorTest {
    private static final int[] AREAS = { ArenaSizeLimits.MIN_AREA, 10000, ArenaSizeLimits.MAX_AREA };
    // The last seed has a stairway that first leads sideways.
    private static final long[] SEEDS = { 0, 7, Long.MIN_VALUE, 4141891446189021344L };
    private static final LavaTerrain TERRAIN = new LavaTerrain(5, 15, true, true, true);

    @Test
    void everyLayoutHoldsTheSameInteriorBeyondTheRimZone() {
        for (int area : AREAS) {
            for (long seed : SEEDS) {
                LavaArenaLayout mountains = new LavaArenaLayout(LavaArenaVariant.MOUNTAINS, area, TERRAIN, seed);
                for (LavaArenaVariant variant : new LavaArenaVariant[] { LavaArenaVariant.ISLAND, LavaArenaVariant.VOID,
                        LavaArenaVariant.CAVE }) {
                    LavaArenaLayout other = new LavaArenaLayout(variant, area, TERRAIN, seed);
                    String description = variant + ", area " + area + ", seed " + seed;
                    assertEquals(mountains.width(), other.width(), "Footprint: " + description);
                    assertEquals(mountains.entrance().side(), other.entrance().side(), "Stairway: " + description);
                    compare(mountains, other, description);
                }
            }
        }
    }

    private static void compare(LavaArenaLayout mountains, LavaArenaLayout other, String description) {
        for (int x = 0; x < mountains.width(); x++) {
            for (int z = 0; z < mountains.width(); z++) {
                if (mountains.shape().distanceToRim(x, z) < LavaArenaLayout.RIM_ZONE) {
                    continue;
                }
                String at = " at " + x + "," + z + ": " + description;
                expectSame(mountains.groundAt(x, z), other.groundAt(x, z), "Ground", at);
                expectSame(mountains.lavaTopAt(x, z), other.lavaTopAt(x, z), "Lava", at);
                expectSame(mountains.entranceAt(x, z), other.entranceAt(x, z), "Entrance", at);
                expectSame(mountains.rocks().baseAt(x, z), other.rocks().baseAt(x, z), "Rock formation", at);
                expectSame(mountains.rocks().topAt(x, z), other.rocks().topAt(x, z), "Rock height", at);
                expectSame(mountains.decor().floorAt(x, z), other.decor().floorAt(x, z), "Floor decor", at);
                expectSame(mountains.decor().coverAt(x, z), other.decor().coverAt(x, z), "Cover decor", at);
                expectSame(mountains.decor().stalagmiteHeight(x, z), other.decor().stalagmiteHeight(x, z),
                        "Stalagmite", at);
            }
        }
    }

    /** Fails on the first difference only, so one shift does not report thousands of columns. */
    private static void expectSame(int mountains, int other, String what, String at) {
        if (mountains != other) {
            fail(what + " differs, " + mountains + " in the mountains, " + other + at);
        }
    }
}
