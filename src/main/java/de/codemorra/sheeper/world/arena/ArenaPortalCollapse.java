package de.codemorra.sheeper.world.arena;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** One cosmetic blast at the portal anchor, with horizontal knockback for nearby players. */
final class ArenaPortalCollapse {
    static final int PULSE_INTERVAL = 20;
    private static final double PUSH_RADIUS = 4;

    private ArenaPortalCollapse() {
    }

    static void blast(ServerLevel level, BlockPos anchor, boolean finale) {
        Vec3 center = Vec3.atBottomCenterOf(anchor).add(0, 1, 0);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS,
                finale ? 3.0F : 0.65F, finale ? 0.75F : 1.25F);
        level.sendParticles(finale ? ParticleTypes.EXPLOSION_EMITTER : ParticleTypes.EXPLOSION,
                center.x, center.y, center.z, 1, 0, 0, 0, 0);

        for (var player : level.players()) {
            double distance = player.position().distanceTo(center);
            if (!player.isAlive() || player.isSpectator() || distance >= PUSH_RADIUS) {
                continue;
            }
            Vec3 offset = new Vec3(player.getX() - center.x, 0, player.getZ() - center.z);
            Vec3 direction = offset.lengthSqr() < 1.0E-8 ? new Vec3(0, 0, -1) : offset.normalize();
            Vec3 impulse = direction.scale((finale ? 0.65 : 0.35) * (1 - distance / PUSH_RADIUS));
            player.push(impulse.x, 0, impulse.z);
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
        }
    }
}
