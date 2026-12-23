package de.codemorra.sheeper.entity;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import de.codemorra.sheeper.config.SheeperConfig;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.registry.ModParticles;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Leviaram's answer to players who stay close: a tail spin that hits everyone in reach or, once the tail is gone, a
 * trident strike at the player who has stayed longest. Reach is measured from the main body and every tail segment
 * that can be hit, along a clear line. Each player in reach has a timer, which leaving or taking cover clears; an
 * expired one starts the action, which hits half a second later. Timers also run while another action holds this one
 * back, so it follows right after. Server only.
 */
final class LeviaramPushback {
    /** Short swing back before the tail sweeps around. */
    static final int WIND_UP_TICKS = 3;
    static final int SPIN_TICKS = 12;
    /** Just past half the sweep: clients draw the spin slightly late but apply the launch at once. */
    private static final int HIT_TICK = WIND_UP_TICKS + SPIN_TICKS / 2 + 1;
    /** Length of a spin or strike; two ticks longer than the sweep, so late clients can finish their animation. */
    static final int ACTION_TICKS = WIND_UP_TICKS + SPIN_TICKS + 2;
    /** Number of attached segments at which the configured launch speeds apply unscaled. */
    private static final double REFERENCE_SEGMENTS = 3;
    /** Faster motion would be cut off by the motion packet. */
    private static final double MAX_LAUNCH_SPEED = 3.9;
    private static final int IDLE = -1;

    private final LeviaramEntity boss;
    /** Ticks each player in reach has left; zero or less while an expired timer waits. */
    private final Map<UUID, Integer> remainingTicks = new HashMap<>();
    private int cooldownTicks;
    /** Ticks since the spin or strike began, or {@link #IDLE}. */
    private int actionTicks = IDLE;
    /** The player a running trident strike aims at; null during a tail spin. */
    @Nullable
    private UUID strikeTarget;
    /**
     * Centers of the body parts players are reached from, relative to the boss. A running action keeps those of its
     * start: the spinning tail rises and would lose the players below it who triggered the spin.
     */
    private List<Vec3> reachOffsets = List.of();

    LeviaramPushback(LeviaramEntity boss) {
        this.boss = boss;
    }

    /** @return whether a spin or strike is running, which holds back evasions */
    boolean isActing() {
        return actionTicks != IDLE;
    }

    /**
     * Advances the timers, the cooldown and a running spin or strike. Not called for NoAI, so disabling AI
     * preserves the players' reaction time.
     *
     * @param level the boss's level
     * @param participants current arena players, excluding dead and outside players
     */
    void tick(ServerLevel level, List<ServerPlayer> participants) {
        double radius = WaterSheeperConfig.WATER_TAIL_SPIN_RADIUS.get();
        boolean hasTail = boss.getLastAttachedSegment() >= 0;
        if (!WaterCombatSettings.isPushbackEffective(hasTail)) {
            reset();
            return;
        }
        if (cooldownTicks > 0) {
            cooldownTicks--;
        }
        Map<ServerPlayer, Vec3> reached = findReached(level, participants, radius);
        tickTimers(reached.keySet());

        if (isActing()) {
            actionTicks++;
            boolean tailLost = strikeTarget == null && !hasTail && actionTicks <= HIT_TICK;
            if (tailLost || boss.isInBubbleForm() || actionTicks >= ACTION_TICKS) {
                stopActing();
            } else if (actionTicks == HIT_TICK) {
                cooldownTicks = SheeperConfig.secondsToTicks(WaterSheeperConfig.WATER_TAIL_SPIN_COOLDOWN.get());
                if (strikeTarget == null) {
                    hitWithTail(level, reached);
                } else {
                    hitWithTrident(level, participants, reached);
                }
            }
        } else if (cooldownTicks == 0 && !boss.isRelocating() && !boss.isPerformingMaelstrom()) {
            reached.keySet().stream()
                    .filter(player -> remainingTicks.get(player.getUUID()) <= 0)
                    .min(Comparator.comparingInt(player -> remainingTicks.get(player.getUUID())))
                    .ifPresent(player -> start(player, hasTail));
        }
    }

    /**
     * Starts the spin or, without a tail, the strike at the given player, unless beam or water orb occupy the trident.
     */
    private void start(ServerPlayer longest, boolean hasTail) {
        if (hasTail) {
            actionTicks = 0;
            // While it aims a beam, throws mines or holds the water orb, only the tail swings.
            boss.setTailSpin(true, !boss.isPerformingBeam() && !boss.isPerformingWaterMines()
                    && !boss.isPerformingWaterOrb());
            boss.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.5F);
        } else if (!boss.isPerformingBeam() && !boss.isPerformingWaterOrb()) {
            actionTicks = 0;
            strikeTarget = longest.getUUID();
            boss.setStrikeTargetId(longest.getId());
            boss.playSound(SoundEvents.TRIDENT_THROW, 1, 0.7F);
        }
    }

    private void tickTimers(Set<ServerPlayer> reached) {
        int delay = SheeperConfig.secondsToTicks(WaterSheeperConfig.WATER_TAIL_SPIN_DELAY.get());
        Set<UUID> ids = new HashSet<>();
        for (ServerPlayer player : reached) {
            ids.add(player.getUUID());
            remainingTicks.merge(player.getUUID(), delay - 1, (ticks, ignored) -> ticks - 1);
        }
        remainingTicks.keySet().retainAll(ids);
    }

    /**
     * Finds the players in reach.
     *
     * @return each reached player with the center of the nearest body part that has a clear line to them
     */
    private Map<ServerPlayer, Vec3> findReached(ServerLevel level, List<ServerPlayer> participants, double radius) {
        if (!isActing()) {
            reachOffsets = boss.getHitBoxes().stream().map(box -> box.getCenter().subtract(boss.position())).toList();
        }
        List<Vec3> centers = reachOffsets.stream().map(boss.position()::add).toList();
        Map<ServerPlayer, Vec3> reached = new HashMap<>();
        for (ServerPlayer player : participants) {
            Vec3 origin = boss.containsAttackPoint(player.position())
                    ? findOrigin(level, centers, player.getBoundingBox().getCenter(), radius) : null;
            if (origin != null) {
                reached.put(player, origin);
            }
        }
        return reached;
    }

    @Nullable
    private Vec3 findOrigin(ServerLevel level, List<Vec3> centers, Vec3 target, double radius) {
        return centers.stream()
                .filter(center -> center.distanceToSqr(target) <= radius * radius)
                .sorted(Comparator.comparingDouble(center -> center.distanceToSqr(target)))
                .filter(center -> {
                    var cover = WaterAttackBlocks.clipLoaded(boss, level, center, target);
                    return cover != null && cover.getType() == HitResult.Type.MISS;
                })
                .findFirst().orElse(null);
    }

    /** Hits everyone in reach, harder with more segments left, and restarts all timers. */
    private void hitWithTail(ServerLevel level, Map<ServerPlayer, Vec3> reached) {
        remainingTicks.clear();
        double scale = (boss.getLastAttachedSegment() + 1) / REFERENCE_SEGMENTS;
        double horizontal = WaterSheeperConfig.WATER_TAIL_SPIN_HORIZONTAL_SPEED.get() * scale;
        double vertical = WaterSheeperConfig.WATER_TAIL_SPIN_UPWARD_SPEED.get() * scale;
        reached.forEach((player, origin) -> hit(player, origin, Math.min(horizontal, MAX_LAUNCH_SPEED),
                Math.min(vertical, MAX_LAUNCH_SPEED)));
        showSpinBubbles(level);
    }

    /** Hits only the strike's target, if still in reach, and restarts its timer; the other timers keep running. */
    private void hitWithTrident(ServerLevel level, List<ServerPlayer> participants,
            Map<ServerPlayer, Vec3> reached) {
        remainingTicks.remove(strikeTarget);
        participants.stream().filter(player -> player.getUUID().equals(strikeTarget)).findFirst().ifPresent(player -> {
            // Drawn before the hit, which can move the player.
            showStrikeBubbles(level, player.getBoundingBox().getCenter());
            Vec3 origin = reached.get(player);
            if (origin != null) {
                hit(player, origin, WaterSheeperConfig.WATER_TRIDENT_STRIKE_HORIZONTAL_SPEED.get(),
                        WaterSheeperConfig.WATER_TRIDENT_STRIKE_UPWARD_SPEED.get());
            }
        });
    }

    /**
     * Damages a player once and launches them away from the body part that reached them: downward from more below than
     * beside it, otherwise upward. Damage immunity does not suppress the launch.
     */
    private void hit(ServerPlayer player, Vec3 origin, double horizontal, double vertical) {
        // Read before the damage, which can move or kill the player.
        Vec3 offset = player.getBoundingBox().getCenter().subtract(origin);
        double damage = WaterSheeperConfig.WATER_TAIL_SPIN_DAMAGE.get();
        if (damage > 0) {
            player.hurt(DamageSource.mobAttack(boss), (float) damage);
        }
        if (!player.isAlive()) {
            return;
        }
        double distance = offset.horizontalDistance();
        Vec3 away = distance < 1.0E-4 ? new Vec3(1, 0, 0) : new Vec3(offset.x / distance, 0, offset.z / distance);
        boolean below = -offset.y > distance;
        WaterImpulse.apply(player, away.scale(horizontal).add(0, below ? -vertical : vertical, 0));
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        player.hurtMarked = false;
    }

    /** Sends one ring of bubbles outward from the waist per spin, however many players it hits. */
    private void showSpinBubbles(ServerLevel level) {
        Vec3 waist = boss.position();
        level.playSound(null, waist.x, waist.y, waist.z,
                SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.HOSTILE, 0.8F, 0.8F);
        double radius = boss.getBbWidth() * 0.5 + 0.25;
        for (int layer = -1; layer <= 1; layer++) {
            for (int index = 0; index < 32; index++) {
                double angle = (index + layer * 0.5) * Math.PI * 2 / 32;
                double x = Math.cos(angle);
                double z = Math.sin(angle);
                // Zero count preserves the outward velocity instead of randomizing it.
                level.sendParticles(ModParticles.ARENA_BUBBLE.get(),
                        waist.x + x * radius, waist.y + layer * 0.3 * boss.getSizeMultiplier(), waist.z + z * radius,
                        0, x * 1.5, 0.05, z * 1.5, 1);
            }
        }
    }

    /** Sends a jet of bubbles from the chest toward the target, up to the strike's reach or the first block. */
    private void showStrikeBubbles(ServerLevel level, Vec3 target) {
        Vec3 chest = boss.getBoundingBox().getCenter();
        level.playSound(null, chest.x, chest.y, chest.z,
                SoundEvents.TRIDENT_RIPTIDE_1, SoundSource.HOSTILE, 0.8F, 1.2F);
        Vec3 way = target.subtract(chest);
        Vec3 direction = way.normalize();
        Vec3 end = chest.add(direction.scale(Math.min(way.length(), WaterSheeperConfig.WATER_TAIL_SPIN_RADIUS.get())));
        var cover = WaterAttackBlocks.clipLoaded(boss, level, chest, end);
        double length = cover == null ? 0 : cover.getLocation().distanceTo(chest);
        for (double distance = boss.getBbWidth() / 2; distance < length; distance += 0.2) {
            Vec3 point = chest.add(direction.scale(distance));
            // Zero count preserves the forward velocity instead of randomizing it.
            level.sendParticles(ModParticles.ARENA_BUBBLE.get(), point.x, point.y, point.z,
                    0, direction.x, direction.y, direction.z, 0.8);
            level.sendParticles(ModParticles.ARENA_BUBBLE.get(), point.x, point.y, point.z, 2, 0.12, 0.12, 0.12, 0.02);
        }
    }

    /** Ends a running spin or strike where it is; the timers keep their progress. */
    void stopActing() {
        if (isActing()) {
            actionTicks = IDLE;
            strikeTarget = null;
            boss.setTailSpin(false, false);
            boss.setStrikeTargetId(LeviaramEntity.NO_STRIKE);
        }
    }

    /** Ends a running spin or strike and clears all timers and the cooldown, after the arena has fully reset. */
    void reset() {
        stopActing();
        remainingTicks.clear();
        cooldownTicks = 0;
    }

    /** @return the timers and the cooldown for entity persistence; a running spin or strike is not saved */
    CompoundTag save() {
        ListTag timers = new ListTag();
        remainingTicks.forEach((id, ticks) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Player", id);
            entry.putInt("Ticks", ticks);
            timers.add(entry);
        });
        CompoundTag tag = new CompoundTag();
        tag.put("Timers", timers);
        tag.putInt("Cooldown", cooldownTicks);
        return tag;
    }

    /** @param tag saved timers and cooldown; the next tick checks reach and cover again */
    void load(CompoundTag tag) {
        remainingTicks.clear();
        int delay = SheeperConfig.secondsToTicks(WaterSheeperConfig.WATER_TAIL_SPIN_DELAY.get());
        for (Tag value : tag.getList("Timers", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) value;
            if (entry.hasUUID("Player")) {
                remainingTicks.put(entry.getUUID("Player"), Math.min(entry.getInt("Ticks"), delay));
            }
        }
        cooldownTicks = Math.max(0, tag.getInt("Cooldown"));
    }
}
