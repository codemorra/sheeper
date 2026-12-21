package de.codemorra.sheeper.entity;

import java.util.List;

import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.world.arena.ArenaBosses;
import de.codemorra.sheeper.world.arena.ArenaEntry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Binds the shared encounter rules to the Abyss Sheeper's own configuration. Recovery needs no grace period: the
 * arena's entry rules lock entry as soon as every fighter has left, so nobody can resume the fight before it ends.
 */
final class WaterArenaCombat extends ElementalArenaCombat {
    private final AbyssSheeperEntity boss;

    WaterArenaCombat(AbyssSheeperEntity boss) {
        super(boss, boss::canPlayerDamage, boss::resetArenaEncounter,
                WaterSheeperConfig.WATER_MAX_HEALTH::get, WaterSheeperConfig.WATER_HEALTH_PER_ADDITIONAL_PLAYER::get,
                () -> 0.0D,
                () -> WaterSheeperConfig.WATER_EMPTY_ARENA_RECOVERY_ENABLED.get()
                        ? WaterSheeperConfig.WATER_EMPTY_ARENA_REGENERATION.get() : 0);
        this.boss = boss;
    }

    @Override
    protected boolean exceedsHealthLimit() {
        return WaterSheeperConfig.WATER_EXCEED_HEALTH_LIMIT.get();
    }

    /** The count comes from the arena's entry rules, which remember every player who joined the fight. */
    @Override
    protected void updateHealthScaling(List<ServerPlayer> participants) {
    }

    /**
     * Counts every distinct player who joined the fight, also one replacing a player who left, until the boss has
     * fully recovered; health follows each tick and keeps its percentage.
     */
    @Override
    protected int scalingPlayerCount() {
        return boss.level instanceof ServerLevel level
                ? ArenaBosses.entry(level, boss).map(ArenaEntry::joinedCount).filter(count -> count > 1).orElse(1)
                : 1;
    }
}
