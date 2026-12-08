package de.codemorra.sheeper.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import de.codemorra.sheeper.block.ArenaBarrierBlock;
import net.minecraft.core.BlockPos;

/**
 * Collects the barrier blocks visible in the current frame and merges them into vertical columns, so the fog shader
 * needs one pass per column instead of one per block. Render thread only.
 */
public final class ArenaBarrierFog {
    // A set, because shader packs may render block entities in extra passes of the same frame.
    private static final Map<BlockPos, ArenaBarrierBlock.Element> MARKED = new HashMap<>();

    /** A vertical run of barrier blocks of one element, from {@code bottom} to {@code top} inclusive. */
    record Column(int x, int z, int bottom, int top, ArenaBarrierBlock.Element element) {
    }

    private ArenaBarrierFog() {
    }

    /** Registers a barrier block that vanilla found visible in this frame. */
    public static void mark(BlockPos pos, ArenaBarrierBlock.Element element) {
        MARKED.put(pos.immutable(), element);
    }

    static boolean isEmpty() {
        return MARKED.isEmpty();
    }

    /** Returns the merged columns of this frame and forgets the marks for the next frame. */
    static List<Column> take() {
        List<BlockPos> positions = new ArrayList<>(MARKED.keySet());
        positions.sort(Comparator.<BlockPos>comparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ)
                .thenComparingInt(BlockPos::getY));
        List<Column> columns = new ArrayList<>();
        Column open = null;
        for (BlockPos pos : positions) {
            ArenaBarrierBlock.Element element = MARKED.get(pos);
            if (open != null && open.x() == pos.getX() && open.z() == pos.getZ() && open.top() + 1 == pos.getY()
                    && open.element() == element) {
                open = new Column(open.x(), open.z(), open.bottom(), pos.getY(), element);
            } else {
                if (open != null) {
                    columns.add(open);
                }
                open = new Column(pos.getX(), pos.getZ(), pos.getY(), pos.getY(), element);
            }
        }
        if (open != null) {
            columns.add(open);
        }
        MARKED.clear();
        return columns;
    }

    /** Drops marks of a frame whose fog was not drawn, for example while the player is blind. */
    static void clear() {
        MARKED.clear();
    }
}
