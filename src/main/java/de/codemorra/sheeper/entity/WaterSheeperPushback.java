package de.codemorra.sheeper.entity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import de.codemorra.sheeper.config.SheeperConfig;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.registry.ModParticles;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * The Water Sheeper's answer to players who stay close, since it does not retreat from them: a burst of water that
 * pushes everyone in reach away without hurting them. Each player in reach has a timer, which leaving or taking cover
 * clears. Server only.
 */
final class WaterSheeperPushback {
    /** Lifts players off the ground, whose friction would stop them at once. */
    private static final double GROUND_LIFT = 0.25;
    private static final int PARTICLES = 24;

    private final WaterSheeperEntity mob;
    /** Ticks each player has been in reach. */
    private final Map<UUID, Integer> ticksInReach = new HashMap<>();
    private int cooldownTicks;

    WaterSheeperPushback(WaterSheeperEntity mob) {
        this.mob = mob;
    }

    /** Advances the timers and the cooldown and pushes once both have run out. Call once per tick. */
    void tick() {
        if (cooldownTicks > 0) {
            cooldownTicks--;
        }
        double radius = WaterSheeperConfig.MOB_PUSHBACK_RADIUS_BLOCKS.get();
        ServerLevel level = (ServerLevel) mob.level;
        List<ServerPlayer> reached = radius == 0 ? List.of() : level.players().stream()
                .filter(player -> offset(player).lengthSqr() <= radius * radius && mob.canAttack(player)
                        && mob.hasLineOfSight(player))
                .toList();
        ticksInReach.keySet().retainAll(reached.stream().map(ServerPlayer::getUUID).toList());
        reached.forEach(player -> ticksInReach.merge(player.getUUID(), 1, Integer::sum));
        int delay = SheeperConfig.secondsToTicks(WaterSheeperConfig.MOB_PUSHBACK_DELAY_SECONDS.get());
        if (cooldownTicks == 0 && ticksInReach.values().stream().anyMatch(ticks -> ticks > delay)) {
            reached.forEach(this::push);
            showBurst(level);
            ticksInReach.clear();
            cooldownTicks = SheeperConfig.secondsToTicks(WaterSheeperConfig.MOB_PUSHBACK_COOLDOWN_SECONDS.get());
        }
    }

    private Vec3 offset(ServerPlayer player) {
        return player.getBoundingBox().getCenter().subtract(mob.getBoundingBox().getCenter());
    }

    private void push(ServerPlayer player) {
        Vec3 offset = offset(player);
        Vec3 away = offset.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : offset.normalize();
        player.setDeltaMovement(away.scale(WaterSheeperConfig.MOB_PUSHBACK_KNOCKBACK.get())
                .add(0, player.isOnGround() ? GROUND_LIFT : 0, 0));
        player.hurtMarked = true;
    }

    /** Sends a ring outward from the body, of bubbles in water and of drops in the air. */
    private void showBurst(ServerLevel level) {
        Vec3 center = mob.getBoundingBox().getCenter();
        boolean inWater = mob.isInWater();
        ParticleOptions particle = inWater ? ModParticles.ARENA_BUBBLE.get() : ParticleTypes.SPLASH;
        for (int index = 0; index < PARTICLES; index++) {
            double angle = Math.PI * 2 * index / PARTICLES;
            double x = Math.cos(angle);
            double z = Math.sin(angle);
            // Zero count preserves the outward velocity instead of randomizing it.
            level.sendParticles(particle, center.x + x * 0.7, center.y + (index % 3 - 1) * 0.3, center.z + z * 0.7,
                    0, x, 0.05, z, 0.8);
        }
        mob.playSound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.6F, 1.3F);
    }
}
