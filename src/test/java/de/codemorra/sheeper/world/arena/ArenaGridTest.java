package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import net.minecraft.world.level.border.WorldBorder;
import org.junit.jupiter.api.Test;

class ArenaGridTest {
    @Test
    void cellsWithDifferentEnvelopesStayAlignedAndDisjoint() {
        WorldBorder border = new WorldBorder();
        ArenaGrid.Cell first = ArenaGrid.find(border, ArenaShape.MAX_HALF_SPAN, List.of()).orElseThrow();
        ArenaGrid.Cell next = ArenaGrid.find(border, ArenaShape.MAX_HALF_SPAN * 2, List.of(first)).orElseThrow();
        ArenaGrid.Cell later = ArenaGrid.find(border, ArenaShape.MAX_HALF_SPAN / 2, List.of(first, next)).orElseThrow();
        ArenaGrid.Cell veryWide = ArenaGrid.find(border, 3000, List.of(first, next, later)).orElseThrow();
        for (ArenaGrid.Cell cell : List.of(first, next, later, veryWide)) {
            assertEquals(0, cell.x() % 16, "chunk-aligned x of " + cell);
            assertEquals(0, cell.z() % 16, "chunk-aligned z of " + cell);
            assertEquals(0, cell.halfSize() % 16, "chunk-aligned size of " + cell);
            assertTrue(cell.x() - cell.halfSize() > 0 && cell.z() - cell.halfSize() > 0,
                    "The entire cell must lie in the positive quadrant: " + cell);
        }
        assertFalse(next.overlaps(first) || later.overlaps(first) || later.overlaps(next),
                "Cells created with different envelopes must stay disjoint");
        assertFalse(veryWide.overlaps(first) || veryWide.overlaps(next) || veryWide.overlaps(later),
                "A larger envelope must still avoid all previously saved cells");
    }

    @Test
    void refusesABorderWithoutRoom() {
        WorldBorder border = new WorldBorder();
        border.setSize(3000);
        assertTrue(ArenaGrid.find(border, ArenaShape.MAX_HALF_SPAN, List.of()).isEmpty());
    }
}
