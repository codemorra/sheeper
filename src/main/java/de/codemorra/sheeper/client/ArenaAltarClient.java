package de.codemorra.sheeper.client;

import java.util.Optional;

import de.codemorra.sheeper.menu.ArenaAltarMenu;
import de.codemorra.sheeper.network.ArenaAltarStatePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

/** Connects the local player's open arena altar menu to the server's states and to the altar's display. */
public final class ArenaAltarClient {
    private ArenaAltarClient() {
    }

    /** Hands a state to the open altar menu it belongs to; a state for a menu closed meanwhile is dropped. */
    public static void receive(ArenaAltarStatePacket packet) {
        var player = Minecraft.getInstance().player;
        if (player != null && player.containerMenu instanceof ArenaAltarMenu menu
                && menu.containerId == packet.containerId()) {
            menu.receive(packet.view(), packet.message(), packet.failed());
        }
    }

    /**
     * Returns the local player's own core at an altar while working at it, so the player sees the own core instead
     * of the one onlookers see.
     *
     * @param altar the altar's position
     * @return the core in the player's slot, empty as a stack when the slot is empty; empty without a menu open there
     */
    public static Optional<ItemStack> ownCore(BlockPos altar) {
        var player = Minecraft.getInstance().player;
        if (player != null && player.containerMenu instanceof ArenaAltarMenu menu && menu.altar().equals(altar)) {
            return Optional.of(menu.core());
        }
        return Optional.empty();
    }
}
