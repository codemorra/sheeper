package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class ArenaPortalCollapseTest {
    private static final Vec3 CENTER = new Vec3(10, 70, 10);

    @Test
    void knockbackPointsAwayAndFadesWithDistance() {
        Vec3 near = ArenaPortalCollapse.knockback(CENTER, CENTER.add(1, 0, 0), 2);
        Vec3 far = ArenaPortalCollapse.knockback(CENTER, CENTER.add(3, 0, 0), 2);
        assertEquals(0.75, near.x, 1.0E-9);
        assertEquals(0.25, far.x, 1.0E-9);
        assertEquals(0, near.y, 1.0E-9);
        assertTrue(ArenaPortalCollapse.knockback(CENTER, CENTER.add(0, 0, -1), 2).z < 0);
    }

    @Test
    void knockbackStopsAtTwiceTheStrengthAndWithoutStrength() {
        assertEquals(Vec3.ZERO, ArenaPortalCollapse.knockback(CENTER, CENTER.add(2, 0, 0), 1));
        assertEquals(Vec3.ZERO, ArenaPortalCollapse.knockback(CENTER, CENTER.add(0.5, 0, 0), 0));
        assertEquals(Vec3.ZERO, ArenaPortalCollapse.knockback(CENTER, CENTER, 1));
    }
}
