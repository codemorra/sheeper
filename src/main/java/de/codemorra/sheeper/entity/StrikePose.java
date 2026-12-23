package de.codemorra.sheeper.entity;

/**
 * Leviaram's drawn trident strike at one moment.
 *
 * @param aim how far the trident is lowered from its carried pose toward the target, 0 to 1
 * @param thrust how far the lowered trident is thrust forward, 0 (drawn back) to 1
 * @param pitch the target's direction in radians below the horizontal
 * @param turn the upper body's additional yaw toward the target in degrees
 */
public record StrikePose(float aim, float thrust, float pitch, float turn) {
}
