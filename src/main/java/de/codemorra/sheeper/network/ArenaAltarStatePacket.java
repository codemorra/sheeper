package de.codemorra.sheeper.network;

import java.util.function.Supplier;

import javax.annotation.Nullable;

import de.codemorra.sheeper.client.ArenaAltarClient;
import de.codemorra.sheeper.menu.ArenaAltarView;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/**
 * Tells the arena altar's screen what it may offer for the core in the player's slot, and the outcome of the
 * player's last request.
 *
 * @param containerId the altar menu's ID
 * @param view the state of the core, null without a core
 * @param message a message about the last request, null if none
 * @param failed whether the message names a refusal
 */
public record ArenaAltarStatePacket(int containerId, @Nullable ArenaAltarView view, @Nullable Component message,
        boolean failed) {
    public void encode(FriendlyByteBuf buffer) {
        buffer.writeVarInt(containerId);
        buffer.writeBoolean(view != null);
        if (view != null) {
            view.encode(buffer);
        }
        buffer.writeBoolean(message != null);
        if (message != null) {
            buffer.writeComponent(message);
        }
        buffer.writeBoolean(failed);
    }

    public static ArenaAltarStatePacket decode(FriendlyByteBuf buffer) {
        int containerId = buffer.readVarInt();
        ArenaAltarView view = buffer.readBoolean() ? ArenaAltarView.decode(buffer) : null;
        Component message = buffer.readBoolean() ? buffer.readComponent() : null;
        return new ArenaAltarStatePacket(containerId, view, message, buffer.readBoolean());
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        context.get().setPacketHandled(true);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ArenaAltarClient.receive(this));
    }
}
