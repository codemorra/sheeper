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
    private final AbyssSheeperEntity boss;
    private final Set<String> warnings = new HashSet<>();

    WaterCombatSettings(AbyssSheeperEntity boss) {
        this.boss = boss;
    }

    /**
     * Keeps the stopping point inside melee entry and any enabled proximity
     * defense.
     */
    double meleeStopDistance() {
        double configured = WaterSheeperConfig.WATER_CLOSE_RANGE_STOP_DISTANCE.get();
        double entry = WaterSheeperConfig.WATER_CLOSE_RANGE_DISTANCE.get();
        // Very small custom entry distances still need a positive stopping point.
        double maximum = entry - Math.min(0.5D, entry * 0.5D);
        double pushRadius = WaterSheeperConfig.WATER_PROXIMITY_PUSH_RADIUS.get();
        boolean pushEnabled = WaterSheeperConfig.WATER_PROXIMITY_PUSH_ENABLED.get() && pushRadius > 0
                && (WaterSheeperConfig.WATER_PROXIMITY_PUSH_DAMAGE.get() > 0
                || WaterSheeperConfig.WATER_PROXIMITY_PUSH_STRENGTH.get() > 0
                || WaterSheeperConfig.WATER_PROXIMITY_PUSH_UPWARD_STRENGTH.get() > 0);
        if (pushEnabled) {
            maximum = Math.min(maximum, pushRadius);
        }
        double effective = Math.min(configured, maximum);
        if (effective < configured) {
            warnOnce("Melee stop distance " + configured + " exceeds the usable limit " + effective
                    + " (boss.movement.closeRange.distanceBlocks=" + entry + ", boss.attacks.proximityPush.radiusBlocks=" + pushRadius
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
            SheeperMod.LOGGER.warn("Abyss Sheeper {} at {}: {}", boss.getUUID(), boss.getArenaCenter(), message);
        }
    }
}
