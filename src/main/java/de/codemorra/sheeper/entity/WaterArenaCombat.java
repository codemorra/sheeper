package de.codemorra.sheeper.entity;

import de.codemorra.sheeper.config.WaterSheeperConfig;

/**
 * Binds the shared encounter rules to the Abyss Sheeper's own configuration. Recovery needs no grace period: the
 * arena's entry rules lock entry as soon as every fighter has left, so nobody can resume the fight before it ends.
 */
final class WaterArenaCombat extends ElementalArenaCombat {
    WaterArenaCombat(AbyssSheeperEntity boss) {
        super(boss, boss::canPlayerDamage, boss::resetArenaEncounter,
                WaterSheeperConfig.WATER_MAX_HEALTH::get, WaterSheeperConfig.WATER_HEALTH_PER_ADDITIONAL_PLAYER::get,
                () -> 0.0D,
                () -> WaterSheeperConfig.WATER_EMPTY_ARENA_RECOVERY_ENABLED.get()
                        ? WaterSheeperConfig.WATER_EMPTY_ARENA_REGENERATION.get() : 0);
    }
}
