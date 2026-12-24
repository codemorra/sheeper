package de.codemorra.sheeper.entity;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ItemLike;

/** The core that a regular elemental Sheeper killed by a player may drop. */
final class ElementalCoreDrops {
    private ElementalCoreDrops() {
    }

    /**
     * Drops at most one core at a dead mob.
     *
     * @param core the core of the mob's element
     * @param chancePercent chance without Looting in percent
     * @param lootingBonusPercent additional percentage points per Looting level
     * @param lootingLevel Looting level of the killing weapon, 0 without Looting
     */
    static void drop(Mob mob, ItemLike core, double chancePercent, double lootingBonusPercent, int lootingLevel) {
        if (mob.getRandom().nextDouble() * 100.0D < chancePercent(chancePercent, lootingBonusPercent, lootingLevel)) {
            mob.spawnAtLocation(core);
        }
    }

    /**
     * Combines the base chance with the Looting bonus.
     *
     * @param baseChancePercent chance without Looting in percent
     * @param lootingBonusPercent additional percentage points per Looting level
     * @param lootingLevel Looting level of the killing weapon, 0 without Looting
     * @return the total chance in percent, limited to 100
     */
    static double chancePercent(double baseChancePercent, double lootingBonusPercent, int lootingLevel) {
        return Math.min(100.0D, baseChancePercent + lootingBonusPercent * lootingLevel);
    }
}
