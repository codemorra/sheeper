package de.codemorra.sheeper.network;

import java.util.function.Supplier;

import javax.annotation.Nullable;

import de.codemorra.sheeper.world.arena.ArenaEdge;
import de.codemorra.sheeper.world.arena.ArenaProtection;
import de.codemorra.sheeper.world.arena.ArenaBoundary;
import de.codemorra.sheeper.world.arena.ArenaConfinement;
import de.codemorra.sheeper.world.arena.LightningArenaVariant;
import de.codemorra.sheeper.world.arena.LightningArenaWeather;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/**
 * Tells a player which arena bounds enclose them, so the client can predict collisions with them and draw the
 * fog of the arena's edge, and the arena's weather stage with the layout that decides how it looks.
 *
 * @param boundary the enclosing bounds, or null outside every arena
 * @param weather the enclosing arena's weather stage; sunny outside every arena and in arenas without weather
 * @param layout the enclosing lightning arena's layout, or null outside every lightning arena
 */
public record ArenaBoundaryPacket(@Nullable ArenaBoundary boundary, LightningArenaWeather weather,
        @Nullable LightningArenaVariant layout) {
    /** Limits the footprint a client accepts; arena footprints are far smaller. */
    private static final int MAX_SPAN = 4096;

    /**
     * Describes the arena at the player's position, or none outside every arena. An arena above the void
     * stays described well around it at any height, so its darkness keeps surrounding a player who fell or
     * jumped off.
     */
    public static ArenaBoundaryPacket capture(ServerPlayer player) {
        var placement = ArenaProtection.placementAt(player.getLevel(), player.blockPosition());
        if (placement == null) {
            placement = ArenaProtection.voidPlacementAround(player.getLevel(), player.blockPosition());
        }
        return placement == null ? new ArenaBoundaryPacket(null, LightningArenaWeather.SUNNY, null)
                : new ArenaBoundaryPacket(placement.boundary(), ArenaProtection.weather(player.getLevel(), placement),
                        placement.lightningLayout());
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeByte(weather.ordinal());
        buffer.writeByte(layout == null ? 0 : layout.ordinal() + 1);
        buffer.writeBoolean(boundary != null);
        if (boundary != null) {
            buffer.writeInt(boundary.minX());
            buffer.writeInt(boundary.minZ());
            buffer.writeInt(boundary.maxX());
            buffer.writeInt(boundary.maxZ());
            buffer.writeInt(boundary.bottom());
            buffer.writeInt(boundary.ceiling());
            ArenaEdge edge = boundary.edge();
            buffer.writeBoolean(edge != null);
            if (edge != null) {
                buffer.writeDouble(edge.centerX());
                buffer.writeDouble(edge.centerZ());
                for (double coefficient : edge.coefficients()) {
                    buffer.writeDouble(coefficient);
                }
                buffer.writeBoolean(boundary.voidEdge());
            }
            buffer.writeBoolean(boundary.roofed());
        }
    }

    /** Rejects bounds that would cover an implausible area or leave no room between the planes. */
    public static ArenaBoundaryPacket decode(FriendlyByteBuf buffer) {
        LightningArenaWeather weather = LightningArenaWeather.byOrdinal(buffer.readByte());
        int layoutIndex = buffer.readByte();
        LightningArenaVariant[] layouts = LightningArenaVariant.values();
        if (layoutIndex < 0 || layoutIndex > layouts.length) {
            throw new IllegalArgumentException("Invalid lightning arena layout: " + layoutIndex);
        }
        LightningArenaVariant layout = layoutIndex == 0 ? null : layouts[layoutIndex - 1];
        if (!buffer.readBoolean()) {
            return new ArenaBoundaryPacket(null, weather, layout);
        }
        int minX = buffer.readInt();
        int minZ = buffer.readInt();
        int maxX = buffer.readInt();
        int maxZ = buffer.readInt();
        int bottom = buffer.readInt();
        int ceiling = buffer.readInt();
        ArenaEdge edge = null;
        boolean voidEdge = false;
        if (buffer.readBoolean()) {
            double centerX = buffer.readDouble();
            double centerZ = buffer.readDouble();
            double[] coefficients = new double[ArenaEdge.COEFFICIENTS];
            for (int i = 0; i < coefficients.length; i++) {
                coefficients[i] = buffer.readDouble();
            }
            // The edge rejects non-finite values and radii that are not positive.
            edge = new ArenaEdge(centerX, centerZ, coefficients);
            if (edge.maxRadius() > MAX_SPAN) {
                throw new IllegalArgumentException("Invalid arena edge: " + edge);
            }
            voidEdge = buffer.readBoolean();
        }
        boolean roofed = buffer.readBoolean();
        var boundary = new ArenaBoundary(minX, minZ, maxX, maxZ, bottom, ceiling, edge, voidEdge, roofed);
        long spanX = (long) boundary.maxX() - boundary.minX();
        long spanZ = (long) boundary.maxZ() - boundary.minZ();
        if (spanX < 0 || spanZ < 0 || spanX > MAX_SPAN || spanZ > MAX_SPAN || boundary.ceiling() <= boundary.bottom()) {
            throw new IllegalArgumentException("Invalid arena boundary: " + boundary);
        }
        return new ArenaBoundaryPacket(boundary, weather, layout);
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        context.get().setPacketHandled(true);
        ArenaConfinement.receive(boundary);
        LightningArenaWeather.receive(weather, layout);
    }
}
