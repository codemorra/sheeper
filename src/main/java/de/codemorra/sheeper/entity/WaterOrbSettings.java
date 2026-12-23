package de.codemorra.sheeper.entity;

import javax.annotation.Nullable;

import de.codemorra.sheeper.config.SheeperConfig;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * Everything that shapes one water orb, fixed at its start: a later config change must not move beams that already
 * run, and clients draw them from these values.
 *
 * @param seed selects the beams' paths
 * @param preparationTicks how long the orb forms before the beams leave it
 * @param durationTicks how long the beams last
 * @param beamCount number of beams
 * @param beamRadius half the beams' thickness in blocks
 * @param degreesPerSecond how fast each beam turns
 * @param range the beams' greatest length in blocks
 */
record WaterOrbSettings(int seed, int preparationTicks, int durationTicks, int beamCount, double beamRadius,
        double degreesPerSecond, double range) {
    /** Ticks the beams take to reach their full range. */
    private static final int EXTENSION_TICKS = 10;
    private static final double MIN_ORB_RADIUS = 1.5;
    /** Keeps the orb thicker than wide beams. */
    private static final double ORB_PER_BEAM_RADIUS = 1.2;

    /** Takes the current config and draws new paths. */
    static WaterOrbSettings create(RandomSource random) {
        return new WaterOrbSettings(random.nextInt(),
                SheeperConfig.secondsToTicks(WaterSheeperConfig.WATER_ORB_PREPARATION.get()),
                SheeperConfig.secondsToTicks(WaterSheeperConfig.WATER_ORB_DURATION.get()),
                WaterSheeperConfig.WATER_ORB_BEAM_COUNT.get(), WaterSheeperConfig.WATER_ORB_BEAM_DIAMETER.get() / 2,
                WaterSheeperConfig.WATER_ORB_BEAM_SPEED.get(), WaterSheeperConfig.WATER_ORB_RANGE.get());
    }

    /** @return the radius of the fully grown orb in blocks */
    double orbRadius() {
        return Math.max(MIN_ORB_RADIUS, beamRadius * ORB_PER_BEAM_RADIUS);
    }

    /** @return the paths of the beams, starting when they leave the orb */
    WaterOrbPaths createPaths() {
        return new WaterOrbPaths(seed, beamCount, degreesPerSecond);
    }

    /**
     * @param age ticks since the orb began to form
     * @return ticks since the beams left the orb, 0 or less before
     */
    int firingTicks(int age) {
        return age - preparationTicks;
    }

    /** @return the beams' length at an age before any terrain shortens them */
    double beamLength(int age) {
        return range * Mth.clamp((double) firingTicks(age) / EXTENSION_TICKS, 0, 1);
    }

    /** @return whether the orb is over at an age */
    boolean isOver(int age) {
        return firingTicks(age) > durationTicks;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Seed", seed);
        tag.putInt("PreparationTicks", preparationTicks);
        tag.putInt("DurationTicks", durationTicks);
        tag.putInt("BeamCount", beamCount);
        tag.putDouble("BeamRadius", beamRadius);
        tag.putDouble("DegreesPerSecond", degreesPerSecond);
        tag.putDouble("Range", range);
        return tag;
    }

    /** @return the saved settings within the config's limits, or null without any */
    @Nullable
    static WaterOrbSettings load(CompoundTag tag) {
        if (!tag.contains("Seed")) {
            return null;
        }
        return new WaterOrbSettings(tag.getInt("Seed"), Mth.clamp(tag.getInt("PreparationTicks"), 1, 100),
                Mth.clamp(tag.getInt("DurationTicks"), 1, 1200), Mth.clamp(tag.getInt("BeamCount"), 1, 32),
                Mth.clamp(tag.getDouble("BeamRadius"), 0.25, 3), Mth.clamp(tag.getDouble("DegreesPerSecond"), 0, 90),
                Mth.clamp(tag.getDouble("Range"), 1, 128));
    }
}
