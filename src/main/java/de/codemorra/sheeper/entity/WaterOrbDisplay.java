package de.codemorra.sheeper.entity;

import java.util.List;
import java.util.stream.IntStream;

import javax.annotation.Nullable;

import de.codemorra.sheeper.registry.ModParticles;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * The water orb as a client sees it: follows the synchronized settings and start, so the drawn beams lie where the
 * server's hit, also for a client that starts tracking the boss midway.
 */
public final class WaterOrbDisplay {
    /** Largest difference to the server's clock in ticks that is left alone, as its corrections arrive unevenly. */
    private static final int CLOCK_TOLERANCE = 1;
    private static final double BUBBLES_PER_BLOCK = 0.1;

    private final LeviaramEntity boss;
    @Nullable
    private WaterOrbSettings settings;
    private WaterOrbPaths paths;
    private int age;
    /** Each beam from the orb's center to its end, at this tick and the one before. */
    private List<Vec3> beams = List.of();
    private List<Vec3> previousBeams = List.of();

    WaterOrbDisplay(LeviaramEntity boss) {
        this.boss = boss;
    }

    /** Follows the synchronized orb. Call once per client tick. */
    void tick() {
        CompoundTag tag = boss.getWaterOrbData();
        WaterOrbSettings synced = WaterOrbSettings.load(tag);
        if (synced == null) {
            if (settings != null && boss.isAlive() && !boss.isInvisible()) {
                spawnBurst();
            }
            settings = null;
            beams = previousBeams = List.of();
            return;
        }
        int serverAge = (int) boss.level.getGameTime() - tag.getInt("Start");
        if (!synced.equals(settings)) {
            settings = synced;
            paths = synced.createPaths();
            beams = List.of();
            age = serverAge;
        } else {
            age++;
            if (Math.abs(serverAge - age) > CLOCK_TOLERANCE) {
                age = serverAge;
            }
        }
        previousBeams = beams;
        beams = isFiring() ? findBeams() : List.of();
        if (previousBeams.isEmpty()) {
            previousBeams = beams.stream().map(beam -> Vec3.ZERO).toList();
        }
        if (!boss.isInvisible()) {
            spawnBubbles();
        }
    }

    private boolean isFiring() {
        return settings != null && settings.firingTicks(age) > 0 && !settings.isOver(age);
    }

    private List<Vec3> findBeams() {
        Vec3 center = getCenter(1);
        double length = settings.beamLength(age);
        return paths.directions(settings.firingTicks(age)).stream()
                .map(direction -> WaterAttackBlocks.clipBeam(boss, center, center.add(direction.scale(length)))
                        .getLocation().subtract(center))
                .toList();
    }

    /** @return whether an orb forms or fires */
    public boolean isVisible() {
        return settings != null && !settings.isOver(age);
    }

    /**
     * @param partialTick interpolation fraction
     * @return the world position of the orb's center; only while it is visible
     */
    public Vec3 getCenter(float partialTick) {
        return boss.getWaterOrbCenter(boss.getPosition(partialTick), settings.orbRadius());
    }

    /**
     * @param partialTick interpolation fraction
     * @return the orb's current radius in blocks; only while it is visible
     */
    public double getRadius(float partialTick) {
        double progress = Mth.clamp((age - 1 + partialTick) / settings.preparationTicks(), 0, 1);
        return settings.orbRadius() * progress * (2 - progress);
    }

    /** @return the radius within which beams hit; only while the orb is visible */
    public double getBeamRadius() {
        return settings.beamRadius();
    }

    /**
     * @param partialTick interpolation fraction
     * @return each beam from the orb's center to its end; none while the orb forms
     */
    public List<Vec3> getBeams(float partialTick) {
        return IntStream.range(0, beams.size())
                .mapToObj(index -> previousBeams.get(index).lerp(beams.get(index), partialTick)).toList();
    }

    private void spawnBubbles() {
        if (!isVisible()) {
            return;
        }
        RandomSource random = boss.getRandom();
        Vec3 center = getCenter(1);
        if (beams.isEmpty()) {
            // Drawn in from all around while the orb grows.
            for (int index = 0; index < 10; index++) {
                Vec3 way = randomDirection(random).scale(settings.orbRadius() + 1.5);
                spawn(center.add(way), way.scale(-0.6));
            }
            return;
        }
        for (Vec3 beam : beams) {
            double length = beam.length();
            Vec3 motion = beam.normalize();
            // One bubble per stretch every other tick, spread over the beam's thickness.
            int count = Mth.ceil(length * BUBBLES_PER_BLOCK / 2);
            for (int index = 0; index < count; index++) {
                Vec3 spread = randomDirection(random).scale(settings.beamRadius() * random.nextDouble());
                spawn(center.add(beam.scale((index + random.nextDouble()) / count)).add(spread), motion);
            }
            if (boss.tickCount % 4 == 0) {
                boss.spawnBeamImpactBubbles(center.add(beam), beam);
            }
        }
    }

    /** Shows the orb falling apart at its end. */
    private void spawnBurst() {
        RandomSource random = boss.getRandom();
        Vec3 center = getCenter(1);
        for (int index = 0; index < 60; index++) {
            Vec3 way = randomDirection(random);
            spawn(center.add(way.scale(settings.orbRadius() * random.nextDouble())), way.scale(0.8));
        }
    }

    private void spawn(Vec3 point, Vec3 motion) {
        boss.level.addAlwaysVisibleParticle(ModParticles.ARENA_BUBBLE.get(), point.x, point.y, point.z,
                motion.x, motion.y, motion.z);
    }

    private static Vec3 randomDirection(RandomSource random) {
        return new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
    }
}
