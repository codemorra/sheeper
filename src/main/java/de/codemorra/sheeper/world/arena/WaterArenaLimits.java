package de.codemorra.sheeper.world.arena;

import java.util.Optional;

/** Limits of the water arena's generation values that depend on its layout, checked by codes and the altar. */
public final class WaterArenaLimits {
    /** The water void has no air but its vents, so its vent density never drops below this, in percent (D179). */
    public static final int MIN_VOID_VENT_PERCENT = 10;
    /** The void layout's token in arena codes, as {@link WaterArenaVariant#token()} gives it. */
    static final String VOID_TOKEN = "void";

    private WaterArenaLimits() {
    }

    /**
     * Returns the lowest air vent density a water arena of a layout may have, in percent.
     *
     * @param layout the layout's token, empty for a random layout, which is raised once it is drawn
     */
    public static int minVentPercent(Optional<String> layout) {
        return layout.filter(VOID_TOKEN::equals).isPresent() ? MIN_VOID_VENT_PERCENT : 0;
    }
}
