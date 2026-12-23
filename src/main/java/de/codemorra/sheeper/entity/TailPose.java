package de.codemorra.sheeper.entity;

import net.minecraft.world.phys.Vec3;

/**
 * Where a tail segment of Leviaram lies and how it is turned.
 *
 * @param center the segment's center
 * @param direction unit vector along the segment toward the waist
 * @param side unit vector along the segment's width, at a right angle to {@code direction}
 */
public record TailPose(Vec3 center, Vec3 direction, Vec3 side) {
}
