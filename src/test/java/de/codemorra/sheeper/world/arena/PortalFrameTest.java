package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class PortalFrameTest {
    private static final BlockPos CLICKED = new BlockPos(100, 70, -40);

    @Test
    void aFrameHas14RingBlocksAroundAnOpeningOf6() {
        for (Direction.Axis axis : List.of(Direction.Axis.X, Direction.Axis.Z)) {
            PortalFrame frame = new PortalFrame(axis, CLICKED);
            Set<BlockPos> ring = new HashSet<>(frame.ringBlocks());
            Set<BlockPos> opening = new HashSet<>(frame.openingBlocks());
            assertEquals(14, ring.size(), axis + " ring");
            assertEquals(6, opening.size(), axis + " opening");
            assertTrue(ring.stream().noneMatch(opening::contains), "The opening must not overlap the ring");
            assertTrue(ring.contains(CLICKED) && opening.contains(frame.anchor()), axis + " corner and anchor");
            for (BlockPos pos : ring) {
                assertEquals(axis == Direction.Axis.X ? CLICKED.getZ() : CLICKED.getX(),
                        axis == Direction.Axis.X ? pos.getZ() : pos.getX(), "The frame must stay in one plane");
            }
        }
    }

    @Test
    void everyCandidateContainsTheClickedRingBlock() {
        List<PortalFrame> candidates = PortalFrame.containing(CLICKED);
        assertEquals(28, candidates.size(), "14 positions in each of the 2 orientations");
        assertEquals(28, new HashSet<>(candidates).size(), "All candidates must differ");
        assertTrue(candidates.stream().allMatch(frame -> frame.ringBlocks().contains(CLICKED)));
    }

    @Test
    void theAnchorIsTheLowestOpeningBlockWithTheLowestCoordinates() {
        assertEquals(new BlockPos(101, 71, -40), new PortalFrame(Direction.Axis.X, CLICKED).anchor());
        assertEquals(new BlockPos(100, 71, -39), new PortalFrame(Direction.Axis.Z, CLICKED).anchor());
    }

    @Test
    void aClickCountsForTheFrameItFacesOnly() {
        PortalFrame frame = new PortalFrame(Direction.Axis.X, CLICKED);
        BlockPos rightColumn = CLICKED.offset(3, 1, 0);
        assertTrue(frame.isFacedBy(rightColumn, Direction.NORTH) && frame.isFacedBy(rightColumn, Direction.SOUTH),
                "The front and back of the ring face the frame");
        assertTrue(frame.isFacedBy(rightColumn, Direction.WEST), "The side toward the opening faces the frame");
        assertFalse(frame.isFacedBy(rightColumn, Direction.EAST), "The outer side does not face the frame");
        assertTrue(frame.isFacedBy(CLICKED.offset(1, 0, 0), Direction.UP), "The top of the bottom beam faces the opening");
        assertFalse(frame.isFacedBy(CLICKED.offset(1, 0, 0), Direction.DOWN));
    }
}
