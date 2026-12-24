package de.codemorra.sheeper.network;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import javax.annotation.Nullable;

import de.codemorra.sheeper.block.ArenaBarrierBlock;
import de.codemorra.sheeper.world.arena.ArenaCave;
import de.codemorra.sheeper.world.arena.ArenaEdge;
import de.codemorra.sheeper.world.arena.ArenaLightShaft;
import de.codemorra.sheeper.world.arena.ArenaProtection;
import de.codemorra.sheeper.world.arena.ArenaVortex;
import de.codemorra.sheeper.world.arena.ArenaBoundary;
import de.codemorra.sheeper.world.arena.ArenaConfinement;
import de.codemorra.sheeper.world.arena.LightningArenaVariant;
import de.codemorra.sheeper.world.arena.LightningArenaWeather;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/**
 * Tells a player which arena bounds enclose them, so the client can predict collisions with them and draw the
 * fog of the arena's edge, the arena's weather stage with the layout that decides how it looks, and the shafts of
 * daylight through its roof, the box around its portal cave and the vortex in its middle.
 *
 * @param boundary the enclosing bounds, or null outside every arena
 * @param weather the enclosing arena's weather stage; sunny outside every arena and in arenas without weather
 * @param layout the enclosing lightning arena's layout, or null outside every lightning arena
 * @param shafts the shafts of daylight through the enclosing arena's roof; none outside every arena
 * @param cave the box around the enclosing arena's portal cave, or null outside every arena or without one
 * @param vortex the vortex in the enclosing arena's middle, or null outside every arena or without one
 * @param entryClosed whether the fight of the enclosing arena is closed to the player, so its barriers block them
 * @param barriers how the enclosing arena's barriers look; shown outside every arena
 */
public record ArenaBoundaryPacket(@Nullable ArenaBoundary boundary, LightningArenaWeather weather,
        @Nullable LightningArenaVariant layout, List<ArenaLightShaft> shafts, @Nullable ArenaCave cave,
        @Nullable ArenaVortex vortex, boolean entryClosed, ArenaBarrierBlock.Visibility barriers) {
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
        return placement == null
                ? new ArenaBoundaryPacket(null, LightningArenaWeather.SUNNY, null, List.of(), null, null, false,
                        ArenaBarrierBlock.Visibility.SHOWN)
                : new ArenaBoundaryPacket(placement.boundary(), ArenaProtection.weather(player.getLevel(), placement),
                        placement.lightningLayout(), placement.lightShafts(), placement.portalCave(),
                        ArenaProtection.vortex(player.getLevel(), placement),
                        ArenaProtection.isEntryClosedTo(player),
                        ArenaProtection.barrierVisibility(player, placement));
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeBoolean(entryClosed);
        buffer.writeByte(barriers.ordinal());
        buffer.writeByte(weather.ordinal());
        buffer.writeByte(layout == null ? 0 : layout.ordinal() + 1);
        buffer.writeByte(shafts.size());
        for (ArenaLightShaft shaft : shafts) {
            buffer.writeDouble(shaft.x());
            buffer.writeDouble(shaft.z());
            buffer.writeDouble(shaft.radius());
            buffer.writeDouble(shaft.top());
            buffer.writeDouble(shaft.surface());
            buffer.writeDouble(shaft.bottom());
        }
        buffer.writeBoolean(cave != null);
        if (cave != null) {
            buffer.writeInt(cave.minX());
            buffer.writeInt(cave.minY());
            buffer.writeInt(cave.minZ());
            buffer.writeInt(cave.maxX());
            buffer.writeInt(cave.maxY());
            buffer.writeInt(cave.maxZ());
        }
        buffer.writeBoolean(vortex != null);
        if (vortex != null) {
            buffer.writeDouble(vortex.x());
            buffer.writeDouble(vortex.z());
            buffer.writeDouble(vortex.surface());
            buffer.writeDouble(vortex.bottom());
            buffer.writeFloat(vortex.growth());
            buffer.writeBoolean(vortex.swollen());
        }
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
            buffer.writeBoolean(boundary.waterRing());
        }
    }

    /** Rejects bounds that would cover an implausible area or leave no room between the planes. */
    public static ArenaBoundaryPacket decode(FriendlyByteBuf buffer) {
        boolean entryClosed = buffer.readBoolean();
        int barrierIndex = buffer.readByte();
        ArenaBarrierBlock.Visibility[] visibilities = ArenaBarrierBlock.Visibility.values();
        if (barrierIndex < 0 || barrierIndex >= visibilities.length) {
            throw new IllegalArgumentException("Invalid barrier visibility: " + barrierIndex);
        }
        ArenaBarrierBlock.Visibility barriers = visibilities[barrierIndex];
        LightningArenaWeather weather = LightningArenaWeather.byOrdinal(buffer.readByte());
        int layoutIndex = buffer.readByte();
        LightningArenaVariant[] layouts = LightningArenaVariant.values();
        if (layoutIndex < 0 || layoutIndex > layouts.length) {
            throw new IllegalArgumentException("Invalid lightning arena layout: " + layoutIndex);
        }
        LightningArenaVariant layout = layoutIndex == 0 ? null : layouts[layoutIndex - 1];
        int shaftCount = buffer.readByte();
        if (shaftCount < 0 || shaftCount > ArenaLightShaft.MAX_COUNT) {
            throw new IllegalArgumentException("Invalid light shaft count: " + shaftCount);
        }
        List<ArenaLightShaft> shafts = new ArrayList<>(shaftCount);
        for (int i = 0; i < shaftCount; i++) {
            // The shaft rejects non-finite values, implausible radii and shafts without height.
            shafts.add(new ArenaLightShaft(buffer.readDouble(), buffer.readDouble(), buffer.readDouble(),
                    buffer.readDouble(), buffer.readDouble(), buffer.readDouble()));
        }
        // The cave rejects inverted and implausibly large boxes.
        ArenaCave cave = buffer.readBoolean() ? new ArenaCave(buffer.readInt(), buffer.readInt(), buffer.readInt(),
                buffer.readInt(), buffer.readInt(), buffer.readInt()) : null;
        // The vortex rejects non-finite values, water without depth and an implausible growth.
        ArenaVortex vortex = buffer.readBoolean() ? new ArenaVortex(buffer.readDouble(), buffer.readDouble(),
                buffer.readDouble(), buffer.readDouble(), buffer.readFloat(), buffer.readBoolean()) : null;
        if (!buffer.readBoolean()) {
            return new ArenaBoundaryPacket(null, weather, layout, List.copyOf(shafts), cave, vortex, entryClosed,
                barriers);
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
        boolean waterRing = buffer.readBoolean();
        var boundary = new ArenaBoundary(minX, minZ, maxX, maxZ, bottom, ceiling, edge, voidEdge, roofed, waterRing);
        long spanX = (long) boundary.maxX() - boundary.minX();
        long spanZ = (long) boundary.maxZ() - boundary.minZ();
        if (spanX < 0 || spanZ < 0 || spanX > MAX_SPAN || spanZ > MAX_SPAN || boundary.ceiling() <= boundary.bottom()) {
            throw new IllegalArgumentException("Invalid arena boundary: " + boundary);
        }
        return new ArenaBoundaryPacket(boundary, weather, layout, List.copyOf(shafts), cave, vortex, entryClosed,
                barriers);
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        context.get().setPacketHandled(true);
        ArenaConfinement.receive(boundary, entryClosed);
        LightningArenaWeather.receive(weather, layout);
        ArenaLightShaft.receive(shafts);
        ArenaCave.receive(cave);
        ArenaVortex.receive(vortex);
        ArenaBarrierBlock.receive(barriers);
    }
}
