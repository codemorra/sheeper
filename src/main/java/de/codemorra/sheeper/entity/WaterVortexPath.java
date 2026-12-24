package de.codemorra.sheeper.entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.function.BiPredicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Finds a way around obstacles for a player whom the vortex pulls to the middle of the arena. The search prefers the
 * direct way over the shortest one, so open water costs next to nothing.
 */
final class WaterVortexPath {
    /** Cells looked at before the search settles for the nearest one found; keeps a search to a few milliseconds. */
    private static final int MAX_CELLS = 6000;
    /** How much more the distance left counts than the way so far. */
    private static final double DIRECTNESS = 2;

    private record Node(BlockPos cell, Node parent, int steps, double left) {
        double cost() {
            return steps + left * DIRECTNESS;
        }
    }

    private WaterVortexPath() {
    }

    /**
     * @param start the cell of the player's feet
     * @param target the point to reach
     * @param reach the distance from the target that suffices, in blocks
     * @param passable whether a player's feet may go from the first cell to the second, neighbouring one
     * @return the cells after the start up to the target, or up to the nearest one found if the target is out of reach
     */
    static List<BlockPos> find(BlockPos start, Vec3 target, double reach, BiPredicate<BlockPos, BlockPos> passable) {
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::cost));
        Map<BlockPos, Integer> best = new HashMap<>();
        Node nearest = new Node(start.immutable(), null, 0, distance(start, target));
        open.add(nearest);
        best.put(nearest.cell, 0);
        while (!open.isEmpty() && nearest.left > reach && best.size() < MAX_CELLS) {
            Node node = open.poll();
            if (node.steps > best.get(node.cell)) {
                continue;
            }
            if (node.left < nearest.left) {
                nearest = node;
            }
            for (Direction direction : Direction.values()) {
                BlockPos next = node.cell.relative(direction);
                int steps = node.steps + 1;
                if (best.getOrDefault(next, Integer.MAX_VALUE) > steps && passable.test(node.cell, next)) {
                    best.put(next, steps);
                    open.add(new Node(next, node, steps, distance(next, target)));
                }
            }
        }
        List<BlockPos> path = new ArrayList<>();
        for (Node node = nearest; node.parent != null; node = node.parent) {
            path.add(node.cell);
        }
        Collections.reverse(path);
        return path;
    }

    private static double distance(BlockPos cell, Vec3 target) {
        return Vec3.atBottomCenterOf(cell).distanceTo(target);
    }
}
