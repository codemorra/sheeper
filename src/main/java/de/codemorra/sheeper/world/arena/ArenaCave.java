package de.codemorra.sheeper.world.arena;

import javax.annotation.Nullable;

import net.minecraft.world.phys.Vec3;

/**
 * The box around an arena's portal cave, so the client can play the cave quieter than the arena. Only how it sounds
 * depends on it.
 *
 * @param minX the lowest block x inside the cave
 * @param minY the lowest block y inside the cave
 * @param minZ the lowest block z inside the cave
 * @param maxX the highest block x inside the cave
 * @param maxY the highest block y inside the cave
 * @param maxZ the highest block z inside the cave
 */
public record ArenaCave(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
    /** A client rejects wider caves; the portal caves are far smaller. */
    public static final int MAX_SPAN = 256;

    // Received by the network thread, read by the client thread.
    @Nullable
    private static volatile ArenaCave client;

    /** @throws IllegalArgumentException if the box is inverted or implausibly large */
    public ArenaCave {
        if (maxX < minX || maxY < minY || maxZ < minZ || (long) maxX - minX > MAX_SPAN || (long) maxY - minY > MAX_SPAN
                || (long) maxZ - minZ > MAX_SPAN) {
            throw new IllegalArgumentException("Invalid arena cave: " + minX + ", " + minY + ", " + minZ + " to " + maxX
                    + ", " + maxY + ", " + maxZ);
        }
    }

    /** Returns how far a point lies outside the box, in blocks; 0 inside it. */
    public double distanceTo(Vec3 point) {
        double dx = Math.max(0, Math.max(minX - point.x, point.x - (maxX + 1)));
        double dy = Math.max(0, Math.max(minY - point.y, point.y - (maxY + 1)));
        double dz = Math.max(0, Math.max(minZ - point.z, point.z - (maxZ + 1)));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Stores the portal cave of the arena around the local player; null outside every arena or without a cave. */
    public static void receive(@Nullable ArenaCave cave) {
        client = cave;
    }

    /** Returns the portal cave of the arena around the local player, or null. */
    @Nullable
    public static ArenaCave client() {
        return client;
    }
}
