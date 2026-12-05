package de.codemorra.sheeper.gametest;

import java.util.Locale;

/**
 * Functional areas used to select GameTests. A test may belong to several groups.
 */
public enum GameTestGroup {
    /** Ordinary Sheeper, breeding, basic behavior and general mechanics. */
    GENERAL,
    /** Wool, carpets, meat and further item mechanics. */
    ITEMS,
    /** Lava Sheeper and lava-specific mechanics. */
    LAVA,
    /** Water Sheeper and water boss mechanics. */
    WATER,
    /** Lightning Sheeper and lightning boss mechanics. */
    LIGHTNING,
    /** Arena generation, instances, protection, persistence and cleanup. */
    ARENA,
    /** Portal management, teleportation, return and collapse. */
    PORTAL;

    /** @return the lower-case identifier used on the command line */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
