package de.codemorra.sheeper.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

class MuttonVisualPacketTest {
    private static final UUID PLAYER = UUID.fromString("3ba45ff4-9dca-4cc6-9616-b99ee2861951");

    @Test
    void roundTripKeepsEveryFieldAndFlag() {
        for (int flags = 0; flags < 8; flags++) {
            // Zero remaining ticks with a burst flag represents the final actual pulse.
            MuttonVisualPacket original = new MuttonVisualPacket(PLAYER, 0, 12000,
                    (flags & 1) != 0, (flags & 2) != 0, (flags & 4) != 0);
            FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                original.encode(buffer);
                assertEquals(original, MuttonVisualPacket.decode(buffer), "flags " + flags);
                assertEquals(0, buffer.readableBytes(), "The decoder must consume the complete packet");
            } finally {
                buffer.release();
            }
        }
    }
}
