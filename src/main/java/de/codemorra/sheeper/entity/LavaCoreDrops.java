package de.codemorra.sheeper.entity;

/** Drop chance of the Lava Core. */
final class LavaCoreDrops {
    private LavaCoreDrops() {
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
