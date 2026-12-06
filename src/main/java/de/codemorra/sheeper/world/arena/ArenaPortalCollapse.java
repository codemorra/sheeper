package de.codemorra.sheeper.world.arena;

import java.util.Collection;

import de.codemorra.sheeper.config.SheeperConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * The effects of a collapsing portal: a small warning blast at the anchor every second and, at the
 * end, an explosion of every portal block. Neither damages players or blocks or drops anything.
 */
final class ArenaPortalCollapse {
    static final int PULSE_INTERVAL = 20;
    private static final double PUSH_RADIUS = 4;

    private ArenaPortalCollapse() {
    }

    /** Emits one warning blast at the anchor and pushes nearby players away. */
    static void pulse(ServerLevel level, BlockPos anchor) {
        Vec3 center = Vec3.atBottomCenterOf(anchor).add(0, 1, 0);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS,
                0.65F, 1.25F);
        level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 1, 0, 0, 0, 0);

        for (var player : level.players()) {
            double distance = player.position().distanceTo(center);
            if (!player.isAlive() || player.isSpectator() || distance >= PUSH_RADIUS) {
                continue;
            }
            Vec3 offset = new Vec3(player.getX() - center.x, 0, player.getZ() - center.z);
            Vec3 direction = offset.lengthSqr() < 1.0E-8 ? new Vec3(0, 0, -1) : offset.normalize();
            Vec3 impulse = direction.scale(0.35 * (1 - distance / PUSH_RADIUS));
            player.push(impulse.x, 0, impulse.z);
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
        }
    }

    /**
     * Lets every portal block explode with a blast and a sound, and pushes each nearby player away from
     * the middle of the portal once, as an unsafe wool blast would. Call before the blocks are removed.
     *
     * @param blocks the positions of all portal blocks
     */
    static void finale(ServerLevel level, Collection<BlockPos> blocks) {
        double sumX = 0;
        double sumY = 0;
        double sumZ = 0;
        for (BlockPos pos : blocks) {
            Vec3 middle = Vec3.atCenterOf(pos);
            sumX += middle.x;
            sumY += middle.y;
            sumZ += middle.z;
            level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS,
                    1.0F, 0.8F + level.random.nextFloat() * 0.4F);
            level.sendParticles(ParticleTypes.EXPLOSION, middle.x, middle.y, middle.z, 1, 0, 0, 0, 0);
        }
        Vec3 center = new Vec3(sumX, sumY, sumZ).scale(1.0 / blocks.size());
        double strength = SheeperConfig.WOOL_MINING_STRENGTH.get();
        for (var player : level.players()) {
            Vec3 knockback = player.isAlive() && !player.isSpectator()
                    ? knockback(center, player.getEyePosition(), strength) : Vec3.ZERO;
            if (knockback.lengthSqr() > 0) {
                player.push(knockback.x, knockback.y, knockback.z);
                player.connection.send(new ClientboundSetEntityMotionPacket(player));
            }
        }
    }

    /**
     * Computes the knockback of a blast like vanilla's: it reaches twice its strength, points away from
     * the center, and fades linearly with the distance.
     *
     * @param center the middle of the blast
     * @param target the point of the entity that is pushed
     * @param strength the explosion strength; 0 disables the knockback
     * @return the velocity to add, or {@link Vec3#ZERO} outside the reach
     */
    static Vec3 knockback(Vec3 center, Vec3 target, double strength) {
        double reach = strength * 2;
        double distance = target.distanceTo(center);
        if (strength <= 0 || distance >= reach || distance < 1.0E-4) {
            return Vec3.ZERO;
        }
        return target.subtract(center).normalize().scale(1 - distance / reach);
    }
}
