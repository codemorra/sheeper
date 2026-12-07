package de.codemorra.sheeper.network;

import java.util.function.Supplier;

import javax.annotation.Nullable;

import de.codemorra.sheeper.world.arena.ArenaProtection;
import de.codemorra.sheeper.world.arena.LavaArenaBoundary;
import de.codemorra.sheeper.world.arena.LavaArenaConfinement;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/**
 * Tells a player which lava arena planes enclose them, so the client can predict collisions with them.
 *
 * @param boundary the enclosing planes, or null outside every lava arena
 */
public record LavaArenaBoundaryPacket(@Nullable LavaArenaBoundary boundary) {
    /** Limits the footprint a client accepts; arena footprints are far smaller. */
    private static final int MAX_SPAN = 4096;

    /** Describes the lava arena at the player's position, or none outside every lava arena. */
    public static LavaArenaBoundaryPacket capture(ServerPlayer player) {
        var placement = ArenaProtection.placementAt(player.getLevel(), player.blockPosition());
        return new LavaArenaBoundaryPacket(placement == null ? null : placement.boundary());
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeBoolean(boundary != null);
        if (boundary != null) {
            buffer.writeInt(boundary.minX());
            buffer.writeInt(boundary.minZ());
            buffer.writeInt(boundary.maxX());
            buffer.writeInt(boundary.maxZ());
            buffer.writeInt(boundary.bottom());
            buffer.writeInt(boundary.ceiling());
        }
    }

    /** Rejects planes that would cover an implausible area or leave no room between them. */
    public static LavaArenaBoundaryPacket decode(FriendlyByteBuf buffer) {
        if (!buffer.readBoolean()) {
            return new LavaArenaBoundaryPacket(null);
        }
        var boundary = new LavaArenaBoundary(buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readInt(),
                buffer.readInt(), buffer.readInt());
        long spanX = (long) boundary.maxX() - boundary.minX();
        long spanZ = (long) boundary.maxZ() - boundary.minZ();
        if (spanX < 0 || spanZ < 0 || spanX > MAX_SPAN || spanZ > MAX_SPAN || boundary.ceiling() <= boundary.bottom()) {
            throw new IllegalArgumentException("Invalid lava arena boundary: " + boundary);
        }
        return new LavaArenaBoundaryPacket(boundary);
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        context.get().setPacketHandled(true);
        LavaArenaConfinement.receive(boundary);
    }
}
