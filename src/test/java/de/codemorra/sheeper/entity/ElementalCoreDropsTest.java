package de.codemorra.sheeper.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ElementalCoreDropsTest {
    @Test
    void lootingAddsTheBonusPerLevel() {
        assertEquals(5.0D, ElementalCoreDrops.chancePercent(5.0D, 2.0D, 0));
        assertEquals(7.0D, ElementalCoreDrops.chancePercent(5.0D, 2.0D, 1));
        assertEquals(11.0D, ElementalCoreDrops.chancePercent(5.0D, 2.0D, 3));
    }

    @Test
    void totalChanceIsLimitedTo100Percent() {
        assertEquals(100.0D, ElementalCoreDrops.chancePercent(99.0D, 2.0D, 1));
        assertEquals(100.0D, ElementalCoreDrops.chancePercent(100.0D, 100.0D, 5));
    }
}
