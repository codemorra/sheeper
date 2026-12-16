package de.codemorra.sheeper.network;

import java.util.function.Supplier;

import de.codemorra.sheeper.menu.ArenaAltarMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/**
 * Asks the server to configure the core in the player's arena altar slot with a full code. The server checks the
 * request like any other: the menu must still be open and valid.
 *
 * @param containerId the altar menu's ID
 * @param code the full code to apply
 */
public record ArenaAltarApplyPacket(int containerId, String code) {
    /** Limits the code a server accepts; full codes stay far shorter. */
    public static final int MAX_CODE_LENGTH = 256;

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeVarInt(containerId);
        buffer.writeUtf(code, MAX_CODE_LENGTH);
    }

    public static ArenaAltarApplyPacket decode(FriendlyByteBuf buffer) {
        return new ArenaAltarApplyPacket(buffer.readVarInt(), buffer.readUtf(MAX_CODE_LENGTH));
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        var sender = context.get().getSender();
        context.get().setPacketHandled(true);
        if (sender != null && sender.containerMenu instanceof ArenaAltarMenu menu
                && menu.containerId == containerId && menu.stillValid(sender)) {
            menu.apply(sender, code);
        }
    }
}
