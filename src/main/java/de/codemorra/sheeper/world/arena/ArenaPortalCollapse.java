package de.codemorra.sheeper.world.arena;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;

import de.codemorra.sheeper.config.SheeperConfig;
import de.codemorra.sheeper.util.SheeperWoolMining;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.enchantment.ProtectionEnchantment;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The effects of a collapsing portal: a small harmless warning blast at the anchor every second and,
 * at the end, an explosion of every portal block that hurts and pushes nearby entities like unsafely
 * mined wool. Neither breaks other blocks or drops anything.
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
     * Lets every portal block explode with a blast and a sound. Each nearby entity except dropped items
     * is then hurt and pushed once, as if the portal block nearest to it had blown up as unsafely mined
     * wool. One real explosion per block would add up the knockback of all blocks in reach, and a single
     * one in the middle would miss players beside or on top of the frame. Call after the blocks are
     * removed, so they do not shield anyone.
     *
     * @param blocks the positions of all portal blocks
     */
    static void finale(ServerLevel level, Collection<BlockPos> blocks) {
        List<Vec3> centers = blocks.stream().map(Vec3::atCenterOf).toList();
        for (Vec3 middle : centers) {
            level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS,
                    1.0F, 0.8F + level.random.nextFloat() * 0.4F);
            level.sendParticles(ParticleTypes.EXPLOSION, middle.x, middle.y, middle.z, 1, 0, 0, 0, 0);
        }
        double reach = SheeperConfig.WOOL_MINING_STRENGTH.get() * 2;
        if (reach <= 0) {
            return;
        }
        AABB area = new AABB(blocks.iterator().next());
        for (BlockPos pos : blocks) {
            area = area.minmax(new AABB(pos));
        }
        for (Entity entity : level.getEntities((Entity) null, area.inflate(reach + 1),
                entity -> !(entity instanceof ItemEntity) && !entity.isSpectator() && !entity.ignoreExplosion())) {
            Vec3 nearest = centers.stream().min(Comparator.comparingDouble(entity::distanceToSqr)).orElseThrow();
            blast(entity, nearest, reach);
        }
    }

    /** Hurts and pushes one entity like a vanilla explosion of the given reach at {@code center}. */
    private static void blast(Entity entity, Vec3 center, double reach) {
        double proximity = 1 - Math.sqrt(entity.distanceToSqr(center)) / reach;
        Vec3 offset = new Vec3(entity.getX(), entity.getEyeY(), entity.getZ()).subtract(center);
        if (proximity < 0 || offset.lengthSqr() == 0) {
            return;
        }
        double impact = proximity * Explosion.getSeenPercent(center, entity);
        entity.hurt(SheeperWoolMining.DAMAGE, (int) ((impact * impact + impact) / 2 * 7 * reach + 1));
        double push = entity instanceof LivingEntity living
                ? ProtectionEnchantment.getExplosionKnockbackAfterDampener(living, impact) : impact;
        entity.setDeltaMovement(entity.getDeltaMovement().add(offset.normalize().scale(push)));
        if (entity instanceof ServerPlayer player && !(player.isCreative() && player.getAbilities().flying)) {
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
        }
    }
}
