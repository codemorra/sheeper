package de.codemorra.sheeper.network;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import de.codemorra.sheeper.client.LightningWeatherVisuals;
import de.codemorra.sheeper.config.LightningSheeperConfig;
import de.codemorra.sheeper.world.LightningWindField;
import de.codemorra.sheeper.world.LightningWindGust;
import de.codemorra.sheeper.world.ArenaLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/**
 * Full dimension snapshot; clients can render an arena without tracking its
 * boss.
 */
public record LightningWeatherPacket(ResourceLocation dimension, List<Arena> arenas, double boundarySlowdownWidth,
        double boundarySlowdownStrength, List<LightningWindField> winds) {
    public record Arena(BlockPos center, double radius, int minimumY, int maximumY, long start, int transition,
            long drainStart, int drainDuration, long quietStart, int quietFadeTicks,
            boolean rodDarkened, long rodDarkeningChangedAt) {
        public Arena(BlockPos center, double radius, int minimumY, int maximumY, long start, int transition,
                long drainStart, int drainDuration) {
            this(center, radius, minimumY, maximumY, start, transition, drainStart, drainDuration, -1, 0, false, -1);
        }

        public boolean quiet() {
            return quietStart >= 0;
        }

        /** Captures when the weather sound fade started so all listeners use the same clock. */
        public Arena withQuiet(long time, int fadeTicks) {
            return new Arena(center, radius, minimumY, maximumY, start, transition, drainStart, drainDuration,
                    time, fadeTicks, rodDarkened, rodDarkeningChangedAt);
        }

        public Arena withoutQuiet() {
            return withQuiet(-1, 0);
        }

        /** Shares the darkening transition with clients, including observers outside the storm. */
        public Arena withRodDarkening(boolean darkened, long time) {
            return new Arena(center, radius, minimumY, maximumY, start, transition, drainStart, drainDuration,
                    quietStart, quietFadeTicks, darkened, time);
        }

        /** Keeps wind lines keyed to arena geometry across changes in attack effects. */
        public Arena withoutAttackEffects() {
            return new Arena(center, radius, minimumY, maximumY, start, transition, drainStart, drainDuration);
        }

        /** @return the extra darkness from Lightning Rod, between zero and full strength */
        public float rodDarknessAt(double time) {
            if (rodDarkeningChangedAt < 0) {
                return 0;
            }
            float progress = (float) Mth.clamp((time - rodDarkeningChangedAt) / 20, 0, 1);
            return rodDarkened ? progress : 1 - progress;
        }

        /** @return the weather volume multiplier at the current storm tick */
        public float weatherGainAt(long time) {
            if (!quiet()) {
                return 1;
            }
            if (quietFadeTicks == 0) {
                return 0.25F;
            }
            // Include the start tick so the final quiet tick reaches full attenuation.
            float progress = Mth.clamp((time - quietStart + 1) / (float) quietFadeTicks, 0, 1);
            return Mth.lerp(progress, 1, 0.25F);
        }

        /** Applies the captured floor and exclusive ceiling to all storm effects. */
        public boolean containsY(double y) {
            return y >= minimumY && y < maximumY;
        }

        /** Scales the cloud thickness down for shallow arenas. */
        public double cloudHalfHeight() {
            return Math.min(4.5, (maximumY - center.getY()) / 3.0);
        }

        /** Centers the cloud bank on the arena ceiling so it is visible above the storm. */
        public double cloudCenterY() {
            return maximumY;
        }

        /** Follows the cloud bank's animated midline where rain or lightning originates. */
        public double cloudStrikeY(double x, double z, double time) {
            double variation = cloudVariation(x - center.getX() - 0.5, z - center.getZ() - 0.5, time);
            return cloudCenterY() + cloudHalfHeight() * variation * 0.5;
        }

        public static double cloudVariation(double x, double z, double time) {
            return (Math.sin(x * 0.14 + z * 0.11 - time * 0.018)
                    + Math.sin(z * 0.27 - x * 0.09 + time * 0.011)) * 0.5;
        }

        /** Checks the persisted geometry and the network bounds with the same limits. */
        public boolean isValid() {
            return ArenaLimits.isValidRadius(radius)
                    && containsY(center.getY()) && minimumY >= -2032 && maximumY <= 2032
                    && maximumY - minimumY <= 128 && transition >= 0 && transition <= 1200
                    && drainDuration >= 0 && drainDuration <= ArenaLimits.MAX_DRAIN_TICKS && (!isDraining() || drainStart >= start)
                    && quietStart >= -1 && (!quiet() || quietStart >= start)
                    && quietFadeTicks >= 0 && quietFadeTicks <= 1200
                    && ((!rodDarkened && rodDarkeningChangedAt == -1) || rodDarkeningChangedAt >= start);
        }

        public boolean isBuilding(double time) {
            return !isDraining() && time - start < transition;
        }

        public boolean isDraining() {
            return drainDuration > 0;
        }

        public boolean hasFinishedDraining(double time) {
            return isDraining() && time - drainStart >= drainDuration;
        }

        /** Uses the server's clock so observers and reloaded worlds resume the same retreat. */
        public Arena beginDrain(long time, int duration) {
            return new Arena(center, radius, minimumY, maximumY, start, transition, time, duration);
        }

        /** @return the fraction of storm opacity remaining during teardown */
        public float opacityAt(double time) {
            return isDraining() ? (float) Mth.clamp(1 - (time - drainStart) / drainDuration, 0, 1) : 1;
        }

        /** Uses the same expanding front for rain, clouds, and the visible boundary. */
        public double radiusAt(double time) {
            // A storm removed during buildup begins its retreat at the radius it already reached.
            double buildTime = isDraining() ? Math.min(time, drainStart) : time;
            double built = transition == 0 ? 1 : Mth.clamp((buildTime - start) / transition, 0, 1);
            return radius * built * opacityAt(time);
        }

        /** Fades the rain in just behind the front to soften the crossing. */
        public float intensityAt(double time, double x, double y, double z) {
            if (!containsY(y)) {
                return 0;
            }
            return columnIntensityAt(time, x, z);
        }

        /** Fades precipitation at the horizontal front even if it starts above the arena ceiling. */
        public float columnIntensityAt(double time, double x, double z) {
            double distance = Math.hypot(x - center.getX() - 0.5, z - center.getZ() - 0.5);
            double activeRadius = radiusAt(time);
            return (float) Mth.clamp((activeRadius - distance) / Math.min(3, radius), 0, 1) * opacityAt(time);
        }
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(dimension);
        buffer.writeVarInt(arenas.size());
        for (Arena arena : arenas) {
            buffer.writeBlockPos(arena.center());
            buffer.writeDouble(arena.radius());
            buffer.writeVarInt(arena.minimumY());
            buffer.writeVarInt(arena.maximumY());
            buffer.writeLong(arena.start());
            buffer.writeVarInt(arena.transition());
            buffer.writeLong(arena.drainStart());
            buffer.writeVarInt(arena.drainDuration());
            buffer.writeLong(arena.quietStart());
            buffer.writeVarInt(arena.quietFadeTicks());
            buffer.writeBoolean(arena.rodDarkened());
            buffer.writeLong(arena.rodDarkeningChangedAt());
        }
        buffer.writeDouble(boundarySlowdownWidth);
        buffer.writeDouble(boundarySlowdownStrength);
        buffer.writeVarInt(winds.size());
        for (LightningWindField wind : winds) {
            buffer.writeVarInt(arenas.indexOf(wind.arena()));
            buffer.writeDouble(wind.fromAngle());
            buffer.writeDouble(wind.turnAngle());
            buffer.writeLong(wind.turnStart());
            buffer.writeDouble(wind.strength());
            buffer.writeCollection(wind.gusts(), (output, gust) -> gust.encode(output));
        }
    }

    public static LightningWeatherPacket decode(FriendlyByteBuf buffer) {
        ResourceLocation dimension = buffer.readResourceLocation();
        int count = buffer.readVarInt();
        if (count < 0 || count > 4096) {
            throw new IllegalArgumentException("Invalid arena weather snapshot size: " + count);
        }
        List<Arena> arenas = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            BlockPos center = buffer.readBlockPos();
            double radius = buffer.readDouble();
            int minimumY = buffer.readVarInt();
            int maximumY = buffer.readVarInt();
            long start = buffer.readLong();
            int transition = buffer.readVarInt();
            long drainStart = buffer.readLong();
            int drainDuration = buffer.readVarInt();
            long quietStart = buffer.readLong();
            int quietFadeTicks = buffer.readVarInt();
            boolean rodDarkened = buffer.readBoolean();
            long rodDarkeningChangedAt = buffer.readLong();
            var arena = new Arena(center, radius, minimumY, maximumY, start, transition, drainStart, drainDuration,
                    quietStart, quietFadeTicks, rodDarkened, rodDarkeningChangedAt);
            if (!arena.isValid()) {
                throw new IllegalArgumentException("Invalid arena weather geometry");
            }
            arenas.add(arena);
        }
        double width = buffer.readDouble();
        double strength = buffer.readDouble();
        ForgeConfigSpec.ValueSpec widthSpec = LightningSheeperConfig.SPEC.getSpec()
                .get(LightningSheeperConfig.LIGHTNING_BOUNDARY_SLOWDOWN_WIDTH.getPath());
        ForgeConfigSpec.ValueSpec percentSpec = LightningSheeperConfig.SPEC.getSpec()
                .get(LightningSheeperConfig.LIGHTNING_BOUNDARY_SLOWDOWN_PERCENT.getPath());
        // Movement packets carry the slowdown as a fraction.
        if (!widthSpec.test(width) || !percentSpec.test(strength * 100.0D)) {
            throw new IllegalArgumentException("Invalid storm boundary slowdown settings");
        }
        int windCount = buffer.readVarInt();
        if (windCount < 0 || windCount > count) {
            throw new IllegalArgumentException("Invalid arena wind snapshot size: " + windCount);
        }
        ForgeConfigSpec.ValueSpec windStrengthSpec = LightningSheeperConfig.SPEC.getSpec()
                .get(LightningSheeperConfig.LIGHTNING_ROD_WIND_MULTIPLIER.getPath());
        List<LightningWindField> winds = new ArrayList<>(windCount);
        for (int index = 0; index < windCount; index++) {
            int arenaIndex = buffer.readVarInt();
            double from = buffer.readDouble();
            double turn = buffer.readDouble();
            long turnStart = buffer.readLong();
            double windStrength = buffer.readDouble();
            int gustCount = buffer.readVarInt();
            if (!(arenaIndex >= 0 && arenaIndex < count && Math.abs(from) <= 2 * Math.PI
                    && Math.abs(turn) <= Math.PI && turnStart >= 0 && windStrengthSpec.test(windStrength)
                    && gustCount >= 0 && gustCount <= 4)) {
                throw new IllegalArgumentException("Invalid arena wind data");
            }
            Arena arena = arenas.get(arenaIndex);
            List<LightningWindGust> gusts = new ArrayList<>(gustCount);
            for (int gust = 0; gust < gustCount; gust++) {
                gusts.add(LightningWindGust.decode(buffer, arena));
            }
            winds.add(new LightningWindField(arena, from, turn, turnStart, windStrength, List.copyOf(gusts)));
        }
        return new LightningWeatherPacket(dimension, List.copyOf(arenas), width, strength, List.copyOf(winds));
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        context.get().setPacketHandled(true);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> LightningWeatherVisuals.receive(this));
    }
}
