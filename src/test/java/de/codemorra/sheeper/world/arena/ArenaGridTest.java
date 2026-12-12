package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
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
            assertTrue(cell.x() - cell.halfSize() >= 0 && cell.z() - cell.halfSize() >= 0,
                    "The entire cell must lie in the positive quadrant: " + cell);
        }
        assertFalse(next.overlaps(first) || later.overlaps(first) || later.overlaps(next),
                "Cells created with different envelopes must stay disjoint");
        assertFalse(veryWide.overlaps(first) || veryWide.overlaps(next) || veryWide.overlaps(later),
                "A larger envelope must still avoid all previously saved cells");
    }

    @Test
    void firstCellStartsAtTheOrigin() {
        ArenaGrid.Cell first = ArenaGrid.find(new WorldBorder(), ArenaShape.MAX_HALF_SPAN, List.of()).orElseThrow();
        assertEquals(first.halfSize(), first.x(), "first cell x edge at 0: " + first);
        assertEquals(first.halfSize(), first.z(), "first cell z edge at 0: " + first);
    }

    @Test
    void avoidsSavedCellsOfTheFormerSpacing() {
        // Cell of the former grid (buffer 512, first centre 3072), as saved by older worlds.
        ArenaGrid.Cell saved = new ArenaGrid.Cell(3072, 560, 816);
        List<ArenaGrid.Cell> occupied = new ArrayList<>(List.of(saved));
        for (int i = 0; i < 4; i++) {
            ArenaGrid.Cell cell = ArenaGrid.find(new WorldBorder(), ArenaShape.MAX_HALF_SPAN, occupied).orElseThrow();
            assertFalse(occupied.stream().anyMatch(cell::overlaps), "new cell " + cell + " overlaps " + occupied);
            occupied.add(cell);
        }
    }

    @Test
    void refusesABorderWithoutRoom() {
        WorldBorder border = new WorldBorder();
        // Reaches up to 1000, short of the 1120 one cell needs from the origin.
        border.setSize(2000);
        assertTrue(ArenaGrid.find(border, ArenaShape.MAX_HALF_SPAN, List.of()).isEmpty());
    }
}
