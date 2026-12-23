package de.codemorra.sheeper.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import javax.annotation.Nullable;

import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.config.SheeperConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;

/**
 * Continuous beam timing and contact damage; the default attack's rounds own
 * its start and target.
 * Target distance changes direction only, never the configured maximum range.
 */
final class WaterBeamAttack {
    /** Nearer than this to the trident's tip, a target no longer steers the beam. */
    private static final double MINIMUM_AIM_DISTANCE = 0.5D;
    private final LeviaramEntity boss;
    private final Map<UUID, Integer> damageCooldowns = new HashMap<>();
    @Nullable
    private Vec3 aimPosition;
    private int preparationTicks;
    private int preparationDuration;
    private int remainingAttackTicks;
    private double beamLength;
    private int impactSoundTicks;

    /**
     * @param boss owner providing the trident's tip and synchronizing the beam's end
     */
    WaterBeamAttack(LeviaramEntity boss) {
        this.boss = boss;
    }

    /** Begins the warning and samples the subsequent firing duration. */
    void start() {
        preparationDuration = SheeperConfig.secondsToTicks(WaterSheeperConfig.WATER_BEAM_PREPARATION.get());
        preparationTicks = preparationDuration;
        int minimum = SheeperConfig.secondsToTicks(WaterSheeperConfig.WATER_BEAM_DURATION_MIN.get());
        int maximum = Math.max(minimum, SheeperConfig.secondsToTicks(WaterSheeperConfig.WATER_BEAM_DURATION_MAX.get()));
        remainingAttackTicks = minimum + boss.getRandom().nextInt(maximum - minimum + 1);
        beamLength = 0.0D;
        impactSoundTicks = 0;
        damageCooldowns.clear();
        aimPosition = null;
        boss.setBeamEnd(null);
        boss.setBeamCharge(0.0F);
        WaterAttackSounds.arenaCue(boss, boss.getTridentTip(1), SoundEvents.CONDUIT_ACTIVATE, 0.7F, 1.3F);
    }

    /**
     * @return delayed aim position used for both head tracking and beam direction
     */
    Vec3 getAimPosition() {
        return aimPosition == null ? boss.getEyePosition().add(boss.getLookAngle()) : aimPosition;
    }

    /**
     * Advances warning, extension and contact damage without rechecking entry
     * distance.
     *
     * @param target current eligible target; replacements retain gradual tracking
     * @return false when firing completes or the arena is gone
     */
    boolean tick(ServerPlayer target) {
        if (remainingAttackTicks == 0) {
            return false;
        }
        // Cooldowns advance even while a player is outside the beam or arena.
        damageCooldowns.replaceAll((id, ticks) -> ticks - 1);
        damageCooldowns.values().removeIf(ticks -> ticks <= 0);
        if (aimPosition == null) {
            aimPosition = target.getEyePosition();
        } else {
            // A gradual response leaves room to dodge without abrupt aiming steps.
            int trackingTicks = Math.max(1,
                    SheeperConfig.secondsToTicks(WaterSheeperConfig.WATER_BEAM_TRACKING_RESPONSE.get()));
            aimPosition = aimPosition.lerp(target.getEyePosition(), 1.0D / trackingTicks);
        }
        boss.setStance(LeviaramPosture.Stance.BEAM, aimPosition);
        if (preparationTicks > 0) {
            preparationTicks--;
            boss.setBeamCharge(1.0F - (float) preparationTicks / preparationDuration);
            // Keep the full warning visible before activating the beam.
            return true;
        }
        boss.setBeamCharge(1.0F);
        double range = WaterSheeperConfig.WATER_BEAM_RANGE.get();
        int extensionTicks = Math.max(1,
                SheeperConfig.secondsToTicks(WaterSheeperConfig.WATER_BEAM_EXTENSION.get()));
        beamLength = Math.min(range, beamLength + range / extensionTicks);
        Vec3 start = boss.getTridentTip(1);
        // Target movement controls direction only; length grows to a fixed range.
        Vec3 unit = direction(start);
        Vec3 tip = loadedTip(start, unit, beamLength);
        Vec3 end = WaterAttackBlocks.clipBeam(boss, start, tip).getLocation();
        if (end.distanceToSqr(start) < 1.0E-6D || !boss.isInFrontOfTerrain(start)) {
            // The trident reaches into or through a wall, which must not let the beam out on its other side.
            boss.setBeamEnd(null);
            return --remainingAttackTicks > 0;
        }
        boss.setBeamEnd(end);
        // Continuous flight audio follows the synchronized segment on each client;
        // only the distinct terrain-hit cue needs a server-side pulse.
        if (impactSoundTicks-- <= 0) {
            if (end.distanceToSqr(tip) > 0.001D) {
                WaterAttackSounds.segment(boss, end, end, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 0.7F, 0.8F);
            }
            impactSoundTicks = 39;
        }
        for (ServerPlayer player : boss.getCombatParticipants()) {
            if (!boss.containsAttackPoint(player.position())) {
                continue;
            }
            var bounds = player.getBoundingBox().inflate(LeviaramEntity.BEAM_RADIUS);
            if (!bounds.contains(start) && bounds.clip(start, end).isEmpty()) {
                continue;
            }
            // First contact is immediate. Only accepted damage starts the next
            // one-second interval; invulnerability must not consume that interval.
            if (!damageCooldowns.containsKey(player.getUUID())
                    && player.hurt(DamageSource.mobAttack(boss),
                            WaterSheeperConfig.WATER_BEAM_DAMAGE_PER_SECOND.get().floatValue())) {
                damageCooldowns.put(player.getUUID(), 20);
            }
        }
        return --remainingAttackTicks > 0;
    }

    /** Aims from the trident's tip, but never back past the boss at a target nearer than the tip. */
    private Vec3 direction(Vec3 tip) {
        Vec3 ahead = aimPosition.subtract(boss.getShoulders());
        Vec3 way = aimPosition.subtract(tip);
        if (way.length() < MINIMUM_AIM_DISTANCE || way.dot(ahead) <= 0) {
            way = ahead.lengthSqr() < 1.0E-8D ? boss.getLookAngle() : ahead;
        }
        return way.normalize();
    }

    /**
     * Stops before an unloaded chunk instead of letting a long collision ray load
     * terrain, and where the fight area ends (arena edge, portal cave). The beam
     * also crosses the water surface. At chunk corners, both adjacent columns must
     * also be loaded.
     */
    private Vec3 loadedTip(Vec3 start, Vec3 direction, double length) {
        Vec3 end = start;
        for (double distance = Math.min(0.5D, length); distance <= length; distance += 0.5D) {
            Vec3 candidate = start.add(direction.scale(distance));
            if (!isSegmentLoaded(end, candidate) || !boss.containsAttackPoint(candidate)) {
                return end;
            }
            end = candidate;
        }
        Vec3 tip = start.add(direction.scale(length));
        return isSegmentLoaded(end, tip) && boss.containsAttackPoint(tip) ? tip : end;
    }

    /**
     * Checks every chunk touched by one short ray step, including diagonal
     * crossings.
     */
    private boolean isSegmentLoaded(Vec3 from, Vec3 to) {
        BlockPos first = new BlockPos(from);
        BlockPos second = new BlockPos(to);
        for (int x = Math.min(first.getX() >> 4, second.getX() >> 4); x <= Math.max(first.getX() >> 4,
                second.getX() >> 4); x++) {
            for (int z = Math.min(first.getZ() >> 4, second.getZ() >> 4); z <= Math.max(first.getZ() >> 4,
                    second.getZ() >> 4); z++) {
                if (!WaterAttackBlocks.isLoaded((ServerLevel) boss.level, new BlockPos(x * 16, 0, z * 16))) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Clears all visible and damaging beam state when completed, aborted or reset.
     */
    void stop() {
        boss.setBeamEnd(null);
        remainingAttackTicks = 0;
        damageCooldowns.clear();
    }

    /**
     * @return beam extension, tracking and remaining per-player damage cooldowns;
     *         unloaded time does not advance the attack
     */
    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("PreparationDuration", preparationDuration);
        tag.putInt("PreparationTicks", preparationTicks);
        tag.putInt("RemainingAttackTicks", remainingAttackTicks);
        tag.putDouble("BeamLength", beamLength);
        if (aimPosition != null) {
            tag.putDouble("AimX", aimPosition.x);
            tag.putDouble("AimY", aimPosition.y);
            tag.putDouble("AimZ", aimPosition.z);
        }
        ListTag contacts = new ListTag();
        damageCooldowns.forEach((id, ticks) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Player", id);
            entry.putInt("Ticks", ticks);
            contacts.add(entry);
        });
        tag.put("DamageCooldowns", contacts);
        return tag;
    }

    /**
     * @param tag saved beam state, validated before it can affect tracking or
     *            damage
     */
    void load(CompoundTag tag) {
        impactSoundTicks = 0;
        preparationDuration = Math.max(1, Math.min(1200, tag.getInt("PreparationDuration")));
        preparationTicks = Math.max(0, Math.min(preparationDuration, tag.getInt("PreparationTicks")));
        remainingAttackTicks = Math.max(0, Math.min(1200, tag.getInt("RemainingAttackTicks")));
        double savedLength = tag.getDouble("BeamLength");
        beamLength = Double.isFinite(savedLength) ? Math.max(0.0D, Math.min(128.0D, savedLength)) : 0.0D;
        aimPosition = null;
        if (tag.contains("AimX", Tag.TAG_DOUBLE) && tag.contains("AimY", Tag.TAG_DOUBLE)
                && tag.contains("AimZ", Tag.TAG_DOUBLE)) {
            Vec3 savedAim = new Vec3(tag.getDouble("AimX"), tag.getDouble("AimY"), tag.getDouble("AimZ"));
            if (Double.isFinite(savedAim.x) && Double.isFinite(savedAim.y) && Double.isFinite(savedAim.z)) {
                aimPosition = savedAim;
            }
        }
        damageCooldowns.clear();
        for (Tag value : tag.getList("DamageCooldowns", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) value;
            if (entry.hasUUID("Player")) {
                int remaining = Math.max(0, Math.min(20, entry.getInt("Ticks")));
                if (remaining > 0) {
                    damageCooldowns.put(entry.getUUID("Player"), remaining);
                }
            }
        }
    }
}
