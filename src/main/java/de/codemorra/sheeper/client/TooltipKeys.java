package de.codemorra.sheeper.client;

import net.minecraft.client.gui.screens.Screen;

/** Reads the keys that change item tooltips; client only. */
public final class TooltipKeys {
    private TooltipKeys() {
    }

    /** Returns whether a Shift key is held. */
    public static boolean shiftDown() {
        return Screen.hasShiftDown();
    }
}
