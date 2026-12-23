package de.codemorra.sheeper.entity;

import java.util.List;

import javax.annotation.Nullable;

import de.codemorra.sheeper.config.WaterSheeperConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The water orb: the boss sinks until the orb has room, raises its trident and stands still while the orb forms above
 * it and then sends out wandering beams. Terrain gives cover from them. Server only; clients draw the orb from its
 * synchronized settings.
 */
final class WaterOrbAttack {
    private static final double SINK_BLOCKS_PER_TICK = 0.2;
    /** Vertical step of the search for room. */
    private static final double SEARCH_STEP = 0.25;
    /** Alternating projections until the nearest points of a beam's axis and a player's body are close enough. */
    private static final int CONTACT_ITERATIONS = 8;

    private final LeviaramEntity boss;
    private final WaterContactCooldowns damageCooldowns = new WaterContactCooldowns();
    /** Null without an orb. */
    @Nullable
    private WaterOrbSettings settings;
    private WaterOrbPaths paths;
    /** Feet height at which the orb has room. */
    private double targetY;
    /** Ticks since the orb began to form, 0 while the boss still sinks. */
    private int age;

    /** @param boss owner that holds the orb and synchronizes it */
    WaterOrbAttack(LeviaramEntity boss) {
        this.boss = boss;
    }

    /** @return whether the attack began; not without room for the orb here or straight below */
    boolean start() {
        stop();
        WaterOrbSettings chosen = WaterOrbSettings.create(boss.getRandom());
        double height = findRoom(chosen.orbRadius());
        if (Double.isNaN(height)) {
            return false;
        }
        begin(chosen);
        targetY = height;
        return true;
    }

    private void begin(WaterOrbSettings chosen) {
        settings = chosen;
        paths = chosen.createPaths();
    }

    /** Returns the highest feet height from the current one downward at which the orb has room, or NaN. */
    private double findRoom(double radius) {
        Vec3 feet = boss.position();
        for (double y = feet.y; y >= boss.getArenaWaterMinimumY(); y -= SEARCH_STEP) {
            Vec3 lowered = new Vec3(feet.x, y, feet.z);
            if (y < feet.y && !boss.canSwimAt(lowered)) {
                return Double.NaN;
            }
            Vec3 center = boss.getWaterOrbCenter(lowered, radius);
            if (boss.isOpenWater(AABB.ofSize(center, radius * 2, radius * 2, radius * 2))
                    && boss.hasClearLine(lowered.add(0, boss.getBbHeight() / 2, 0), center)) {
                return y;
            }
        }
        return Double.NaN;
    }

    /**
     * Advances sinking, warning and beams.
     *
     * @param participants current arena players
     * @return false when the beams are over or the way down is blocked
     */
    boolean tick(List<ServerPlayer> participants) {
        if (settings == null) {
            return false;
        }
        boss.stopMovement();
        if (age == 0) {
            if (boss.getStrikeTargetId() != LeviaramEntity.NO_STRIKE) {
                // The trident finishes its strike first.
                return true;
            }
            double distance = boss.getY() - targetY;
            if (distance > 1.0E-4) {
                double before = boss.getY();
                boss.move(MoverType.SELF,
                        new Vec3(0, -Math.min(distance, SINK_BLOCKS_PER_TICK * boss.getSpeedFactor()), 0));
                return boss.getY() < before;
            }
            WaterAttackSounds.arenaCue(boss, center(), SoundEvents.BEACON_ACTIVATE, 1.2F, 0.6F);
        }
        age++;
        boss.showWaterOrb(settings, age);
        damageCooldowns.tick();
        int firingTicks = settings.firingTicks(age);
        if (settings.isOver(age)) {
            WaterAttackSounds.arenaCue(boss, center(), SoundEvents.CONDUIT_DEACTIVATE, 1.2F, 0.8F);
            return false;
        }
        if (firingTicks == 1) {
            WaterAttackSounds.arenaCue(boss, center(), SoundEvents.TRIDENT_RIPTIDE_3, 1.2F, 0.6F);
        }
        if (firingTicks > 0) {
            hitPlayers(participants, firingTicks);
        }
        return true;
    }

    private Vec3 center() {
        return boss.getWaterOrbCenter(boss.position(), settings.orbRadius());
    }

    private void hitPlayers(List<ServerPlayer> participants, int firingTicks) {
        Vec3 center = center();
        double length = settings.beamLength(age);
        List<Vec3> ends = paths.directions(firingTicks).stream()
                .map(direction -> WaterAttackBlocks.clipBeam(boss, center,
                        WaterAttackBlocks.loadedTip(boss, center, direction, length)).getLocation())
                .toList();
        for (ServerPlayer player : participants) {
            if (boss.containsAttackPoint(player.position()) && damageCooldowns.isReady(player)
                    && ends.stream().anyMatch(end -> touches(center, end, player))) {
                damageCooldowns.hurt(boss, player, WaterSheeperConfig.WATER_ORB_DAMAGE_PER_SECOND.get());
            }
        }
    }

    /** Returns whether a beam reaches a player's body, without terrain between its axis and the nearest body point. */
    private boolean touches(Vec3 start, Vec3 end, ServerPlayer player) {
        double radius = settings.beamRadius();
        AABB bounds = player.getBoundingBox().inflate(radius);
        if (!bounds.contains(start) && bounds.clip(start, end).isEmpty()) {
            return false;
        }
        Vec3 body = player.getBoundingBox().getCenter();
        Vec3 axis = start;
        for (int iteration = 0; iteration < CONTACT_ITERATIONS; iteration++) {
            axis = WaterAttackBlocks.nearestOnSegment(start, end, body);
            body = WaterAttackBlocks.nearestBodyPoint(axis, player);
        }
        return axis.distanceToSqr(body) <= radius * radius && boss.hasClearLine(axis, body);
    }

    /** @return whether the boss sinks for the orb or holds it */
    boolean isActive() {
        return settings != null;
    }

    /** @return whether the boss must stand still, which it does from the orb's forming on */
    boolean isStationary() {
        return isActive() && age > 0;
    }

    /** Removes the orb and its beams at once. */
    void stop() {
        settings = null;
        paths = null;
        age = 0;
        targetY = 0;
        damageCooldowns.clear();
        boss.hideWaterOrb();
    }

    /** @return the orb with its elapsed time; unloaded time does not advance it */
    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        if (settings != null) {
            tag.put("Settings", settings.save());
            tag.putInt("Age", age);
            tag.putDouble("TargetY", targetY);
            tag.put("DamageCooldowns", damageCooldowns.save());
        }
        return tag;
    }

    /** @param tag saved orb, or an empty tag without one */
    void load(CompoundTag tag) {
        stop();
        WaterOrbSettings saved = WaterOrbSettings.load(tag.getCompound("Settings"));
        double savedY = tag.getDouble("TargetY");
        if (saved == null || !Double.isFinite(savedY)) {
            return;
        }
        begin(saved);
        targetY = savedY;
        age = Math.max(0, tag.getInt("Age"));
        damageCooldowns.load(tag.getList("DamageCooldowns", Tag.TAG_COMPOUND));
    }
}
