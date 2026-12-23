package de.codemorra.sheeper.entity;

import java.util.HashSet;
import java.util.Set;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.config.WaterSheeperConfig;

/**
 * Resolves dependent combat settings without changing user configuration
 * values.
 */
final class WaterCombatSettings {
    private final LeviaramEntity boss;
    private final Set<String> warnings = new HashSet<>();

    WaterCombatSettings(LeviaramEntity boss) {
        this.boss = boss;
    }

    /** @return whether the config lets the tail spin reach players and do anything to them */
    static boolean isTailSpinEffective() {
        return WaterSheeperConfig.WATER_TAIL_SPIN_ENABLED.get() && WaterSheeperConfig.WATER_TAIL_SPIN_RADIUS.get() > 0
                && (WaterSheeperConfig.WATER_TAIL_SPIN_DAMAGE.get() > 0
                || WaterSheeperConfig.WATER_TAIL_SPIN_HORIZONTAL_SPEED.get() > 0
                || WaterSheeperConfig.WATER_TAIL_SPIN_UPWARD_SPEED.get() > 0);
    }

    /** Keeps the stopping point inside melee entry and the reach of an enabled tail spin. */
    double meleeStopDistance() {
        double configured = WaterSheeperConfig.WATER_CLOSE_RANGE_STOP_DISTANCE.get();
        double entry = WaterSheeperConfig.WATER_CLOSE_RANGE_DISTANCE.get();
        // Very small custom entry distances still need a positive stopping point.
        double maximum = entry - Math.min(0.5D, entry * 0.5D);
        double spinRadius = WaterSheeperConfig.WATER_TAIL_SPIN_RADIUS.get();
        if (isTailSpinEffective()) {
            maximum = Math.min(maximum, spinRadius);
        }
        double effective = Math.min(configured, maximum);
        if (effective < configured) {
            warnOnce("Melee stop distance " + configured + " exceeds the usable limit " + effective
                    + " (boss.movement.closeRange.distanceBlocks=" + entry
                    + ", boss.attacks.tailSpin.radiusBlocks=" + spinRadius
                    + "). Using " + effective + " without modifying the config.");
        }
        return effective;
    }

    /** Preserves a central danger region even when the arena radius is reduced. */
    double safeOuterWidth() {
        double configured = WaterSheeperConfig.WATER_MAELSTROM_SAFE_OUTER_WIDTH.get();
        double effective = Math.min(configured, boss.getArenaRadius() * 0.5D);
        if (effective < configured) {
            warnOnce("boss.attacks.maelstrom.safeOuterWidthBlocks=" + configured + " exceeds half of the arena radius="
                    + boss.getArenaRadius() + ". Using " + effective + " without modifying the config.");
        }
        return effective;
    }

    /**
     * Logs each distinct conflicting combination once per loaded boss, avoiding
     * tick spam.
     */
    private void warnOnce(String message) {
        if (!boss.level.isClientSide && warnings.add(message)) {
            SheeperMod.LOGGER.warn("Leviaram {} at {}: {}", boss.getUUID(), boss.getArenaCenter(), message);
        }
    }
}
