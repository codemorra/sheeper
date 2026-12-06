package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * The position of a vertical portal frame: a ring of 4 x 5 blocks around an opening of 2 x 3 blocks.
 *
 * @param axis the horizontal axis along which the frame is wide, as for the portal block
 * @param origin the frame's corner with the lowest coordinates
 */
public record PortalFrame(Direction.Axis axis, BlockPos origin) {
    static final int WIDTH = 4;
    static final int HEIGHT = 5;

    /**
     * Lists every frame that has the block as one of its 14 ring blocks, in both orientations.
     *
     * @param ringBlock the position of a ring block
     * @return the 28 candidate frames
     */
    public static List<PortalFrame> containing(BlockPos ringBlock) {
        List<PortalFrame> frames = new ArrayList<>();
        for (Direction.Axis axis : new Direction.Axis[] { Direction.Axis.X, Direction.Axis.Z }) {
            for (int across = 0; across < WIDTH; across++) {
                for (int up = 0; up < HEIGHT; up++) {
                    if (isRing(across, up)) {
                        frames.add(new PortalFrame(axis, offset(ringBlock, axis, -across, -up)));
                    }
                }
            }
        }
        return frames;
    }

    /** Returns the 14 ring blocks including the corners. */
    public List<BlockPos> ringBlocks() {
        return blocks(true);
    }

    /** Returns the 6 blocks of the opening. */
    public List<BlockPos> openingBlocks() {
        return blocks(false);
    }

    /** Returns the lowest opening block with the lowest coordinates, which identifies the portal. */
    public BlockPos anchor() {
        return at(1, 1);
    }

    /**
     * Tells whether a click on a ring block can be meant for this frame: a click on the front or back
     * of the ring, or on the side that faces the opening.
     *
     * @param clicked the clicked ring block
     * @param face the clicked side
     */
    public boolean isFacedBy(BlockPos clicked, Direction face) {
        Direction.Axis normal = axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        return face.getAxis() == normal || openingBlocks().contains(clicked.relative(face));
    }

    private List<BlockPos> blocks(boolean ring) {
        List<BlockPos> blocks = new ArrayList<>();
        for (int across = 0; across < WIDTH; across++) {
            for (int up = 0; up < HEIGHT; up++) {
                if (isRing(across, up) == ring) {
                    blocks.add(at(across, up));
                }
            }
        }
        return blocks;
    }

    private static boolean isRing(int across, int up) {
        return across == 0 || across == WIDTH - 1 || up == 0 || up == HEIGHT - 1;
    }

    private BlockPos at(int across, int up) {
        return offset(origin, axis, across, up);
    }

    private static BlockPos offset(BlockPos pos, Direction.Axis axis, int across, int up) {
        return axis == Direction.Axis.X ? pos.offset(across, up, 0) : pos.offset(0, up, across);
    }
}
