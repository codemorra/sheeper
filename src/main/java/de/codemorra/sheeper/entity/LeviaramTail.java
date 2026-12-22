package de.codemorra.sheeper.entity;

import java.util.ArrayDeque;
import java.util.Iterator;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Leviaram's tail: segments that follow the trail of its waist along the swum path, so they pass where the main body
 * passed. Each side keeps its own trail from the positions it sees; a client that starts tracking the boss receives
 * the server's trail once with the spawn data. After spawn, load or bubble form the trail is empty, so the tail starts
 * gathered at the waist and unfolds as the boss swims. Lengths below are at size 1 and scale with the boss.
 */
final class LeviaramTail {
    static final int SEGMENTS = 5;
    /** Distance between segment centers along the trail; five segments make a tail of about 1.3 blocks. */
    static final double SPACING = 0.26;
    /** Model diameters of the first and the last segment. */
    private static final double FRONT_DIAMETER = 0.6;
    private static final double TIP_DIAMETER = 0.3;
    /** Smallest segment hitbox, so the thin end stays hittable; neighbouring hitboxes overlap. */
    private static final double MINIMUM_HITBOX = 0.4;
    /** Height of the tail's center line above the feet: the first segment rests on the waist's bottom. */
    private static final double WAIST_HEIGHT = FRONT_DIAMETER / 2;
    /** Trail resolution. */
    private static final double TRAIL_STEP = 0.05;
    /** Bounds the trail a client accepts from the spawn data. */
    private static final int MAX_SENT_POINTS = 128;

    private final LeviaramEntity boss;
    private final LeviaramPart[] parts = new LeviaramPart[SEGMENTS];
    /** Past waist positions, newest first. */
    private final ArrayDeque<Vec3> trail = new ArrayDeque<>();
    private float placedSize;

    LeviaramTail(LeviaramEntity boss) {
        this.boss = boss;
        for (int index = 0; index < SEGMENTS; index++) {
            parts[index] = new LeviaramPart(boss, index, hitboxWidth(index, 1));
        }
    }

    LeviaramPart[] parts() {
        return parts;
    }

    /**
     * @param index segment index, 0 at the waist
     * @return the segment's model diameter at size 1
     */
    static double diameter(int index) {
        return Mth.lerp(index / (double) (SEGMENTS - 1), FRONT_DIAMETER, TIP_DIAMETER);
    }

    private static float hitboxWidth(int index, float size) {
        return (float) (Math.max(diameter(index), MINIMUM_HITBOX) * size);
    }

    /** Gathers the tail at the waist; it unfolds again along the path swum from here. */
    void gather() {
        trail.clear();
    }

    /**
     * Extends the trail by the waist's current position and places every segment on it. Call on both sides once per
     * tick after the boss has moved.
     */
    void tick() {
        float size = boss.getSizeMultiplier();
        if (size != placedSize) {
            for (int index = 0; index < SEGMENTS; index++) {
                parts[index].resize(hitboxWidth(index, size));
            }
        }
        boolean hidden = boss.isInBubbleForm();
        if (hidden) {
            gather();
        }
        boolean snap = trail.isEmpty() || size != placedSize;
        placedSize = size;
        Vec3 waist = boss.position().add(0, WAIST_HEIGHT * size, 0);
        if (trail.isEmpty() || trail.peekFirst().distanceToSqr(waist) >= TRAIL_STEP * size * TRAIL_STEP * size) {
            trail.addFirst(waist);
        }
        Iterator<Vec3> points = trail.iterator();
        Vec3 previous = waist;
        Vec3 next = points.next();
        double walked = 0;
        int used = 1;
        for (int index = 0; index < SEGMENTS; index++) {
            double target = (index + 0.5) * SPACING * size;
            double step = previous.distanceTo(next);
            while (walked + step < target && points.hasNext()) {
                walked += step;
                previous = next;
                next = points.next();
                used++;
                step = previous.distanceTo(next);
            }
            // A short trail leaves the remaining segments gathered at its end.
            Vec3 center = step < 1.0E-9 ? next : previous.lerp(next, Math.min(1, (target - walked) / step));
            boolean attached = index <= boss.getLastAttachedSegment();
            place(parts[index], center, snap, !hidden && attached && isOpenWater(boss.level, center));
        }
        while (trail.size() > used) {
            trail.removeLast();
        }
    }

    private static void place(LeviaramPart part, Vec3 center, boolean snap, boolean shown) {
        double feetY = center.y - part.getBbHeight() / 2;
        if (snap) {
            part.xo = part.xOld = center.x;
            part.yo = part.yOld = feetY;
            part.zo = part.zOld = center.z;
        } else {
            part.xo = part.xOld = part.getX();
            part.yo = part.yOld = part.getY();
            part.zo = part.zOld = part.getZ();
        }
        part.setPos(center.x, feetY, center.z);
        part.setShown(shown);
    }

    /** A segment shows only in water without collision, so it never sticks out of rock or air. */
    private static boolean isOpenWater(Level level, Vec3 point) {
        BlockPos pos = new BlockPos(point);
        return level.isLoaded(pos) && level.getFluidState(pos).is(FluidTags.WATER)
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    void write(FriendlyByteBuf buffer) {
        int count = Math.min(trail.size(), MAX_SENT_POINTS);
        buffer.writeVarInt(count);
        Iterator<Vec3> points = trail.iterator();
        for (int index = 0; index < count; index++) {
            Vec3 point = points.next();
            buffer.writeDouble(point.x);
            buffer.writeDouble(point.y);
            buffer.writeDouble(point.z);
        }
    }

    void read(FriendlyByteBuf buffer) {
        trail.clear();
        int count = Math.min(buffer.readVarInt(), MAX_SENT_POINTS);
        for (int index = 0; index < count; index++) {
            trail.addLast(new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()));
        }
    }
}
