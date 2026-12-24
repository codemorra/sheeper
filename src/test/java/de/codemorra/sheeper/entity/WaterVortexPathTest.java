package de.codemorra.sheeper.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class WaterVortexPathTest {
    private static final BlockPos START = BlockPos.ZERO;
    private static final BlockPos TARGET = new BlockPos(10, 0, 0);
    /** The wall stands across the way and leaves only the cells beyond this z open. */
    private static final int WALL_X = 5;
    private static final int WALL_END = 4;

    @Test
    void wayLeadsAroundAWall() {
        List<BlockPos> way = find(cell -> cell.getX() != WALL_X || cell.getZ() > WALL_END);
        assertEquals(TARGET, way.get(way.size() - 1));
        BlockPos previous = START;
        for (BlockPos cell : way) {
            assertEquals(1, previous.distManhattan(cell), "Every step must lead to a neighbouring cell: " + way);
            assertTrue(cell.getX() != WALL_X || cell.getZ() > WALL_END, "The way must not cross the wall: " + way);
            previous = cell;
        }
    }

    @Test
    void wayEndsAtTheNearestCellIfTheTargetIsOutOfReach() {
        List<BlockPos> way = find(cell -> cell.getX() < WALL_X);
        assertEquals(new BlockPos(WALL_X - 1, 0, 0), way.get(way.size() - 1));
    }

    /** Searches on a level floor, so that no way leads over the wall. */
    private static List<BlockPos> find(Predicate<BlockPos> open) {
        return WaterVortexPath.find(START, Vec3.atBottomCenterOf(TARGET), 0.1,
                (from, to) -> to.getY() == 0 && Math.abs(to.getX()) <= 12 && Math.abs(to.getZ()) <= 12
                        && open.test(to));
    }
}
