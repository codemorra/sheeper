package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import de.codemorra.sheeper.world.arena.ValleySamples.Sample;

/**
 * The desert's pillars, whose sandstone patches mark where their strikes will hurt, and the void's obsidian pillars,
 * which stand in the same way.
 */
class DesertPillarsTest {
    /** A patch reaches at most this far from its pillar: its radius and the most its edge wanders. */
    private static final double PATCH_REACH = 3;

    @Test
    void pillarsAreOneBlockWideAndAtLeastThreeHigh() {
        for (Sample sample : ValleySamples.LAYOUTS) {
            DesertPillars pillars = pillars(sample);
            if (pillars == null) {
                continue;
            }
            for (DesertPillars.Pillar pillar : pillars.pillars()) {
                String at = " at " + pillar.x() + "," + pillar.z() + ": " + sample.description();
                assertTrue(pillar.top() - pillar.ground() >= 3,
                        "A pillar " + (pillar.top() - pillar.ground()) + " blocks high" + at);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        assertFalse((dx != 0 || dz != 0) && pillars.pillarAt(pillar.x() + dx, pillar.top(),
                                pillar.z() + dz) != DesertPillars.Part.NONE, "A pillar wider than a block" + at);
                    }
                }
            }
        }
    }

    /** Sandstone, or the void's obsidian, lies in the open ground only around a pillar, where its strikes will hurt, never on the green. */
    @Test
    void sandstoneLiesOnlyAroundPillars() {
        for (Sample sample : ValleySamples.LAYOUTS) {
            DesertPillars pillars = pillars(sample);
            if (pillars == null) {
                continue;
            }
            int width = sample.layout().width();
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    if (!pillars.isPatch(x, z)) {
                        continue;
                    }
                    String at = " at " + x + "," + z + ": " + sample.description();
                    int px = x;
                    int pz = z;
                    assertTrue(pillars.pillars().stream()
                            .anyMatch(pillar -> Math.hypot(pillar.x() - px, pillar.z() - pz) <= PATCH_REACH),
                            "Sandstone far from every pillar" + at);
                    assertFalse(pillars.isGreen(x, z), "Sandstone on the green" + at);
                }
            }
        }
    }

    /** Returns the pillars as the desert or void template builds them, or null for a layout without pillars. */
    private static DesertPillars pillars(Sample sample) {
        LavaArenaLayout layout = sample.layout();
        if (ValleySamples.VOIDS.contains(sample)) {
            return new DesertPillars(layout, sample.circle()::isClearing, (x, z) -> false,
                    LightningArenaVariant.VOID.generationSeed(0) ^ sample.description().hashCode(),
                    DesertPillars.Kind.VOID);
        }
        if (!ValleySamples.DESERTS.contains(sample)) {
            return null;
        }
        // As the desert template marks its portal ruin and remnants.
        return new DesertPillars(layout, sample.circle()::isClearing, (x, z) -> layout.shape().contains(x, z)
                && (layout.isCaveHill(x, z) || layout.entranceAt(x, z) == LavaArenaEntrance.CAVE
                        || layout.entranceAt(x, z) == LavaArenaEntrance.CAVE_ROCK),
                LightningArenaVariant.DESERT.generationSeed(0) ^ sample.description().hashCode());
    }
}
