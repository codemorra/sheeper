package de.codemorra.sheeper.entity;

import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.config.SheeperConfig;
import de.codemorra.sheeper.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.IndirectEntityDamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.enchantment.ProtectionEnchantment;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.network.NetworkHooks;

/** A straight fire shot with server-side collision and no block effects. */
public final class LavaProjectile extends Projectile {
    private static final double SPREAD = 0.02D;

    private double remainingRange;
    private float damage;
    private int igniteTicks;

    public LavaProjectile(EntityType<? extends LavaProjectile> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    LavaProjectile(LavaSheeperEntity owner, Vec3 origin, Vec3 direction, double range) {
        this(ModEntities.LAVA_PROJECTILE.get(), owner.level);
        setOwner(owner);
        setPos(origin);
        remainingRange = range;
        damage = LavaSheeperConfig.PROJECTILE_DAMAGE.get().floatValue();
        igniteTicks = SheeperConfig.secondsToTicks(LavaSheeperConfig.PROJECTILE_PLAYER_IGNITE_SECONDS.get());
        double speed = LavaSheeperConfig.PROJECTILE_SPEED_BLOCKS_PER_SECOND.get() / 20.0D;
        Vec3 heading = direction.normalize().add(random.triangle(0.0D, SPREAD),
                random.triangle(0.0D, SPREAD), random.triangle(0.0D, SPREAD)).normalize();
        setDeltaMovement(heading.scale(speed));
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return entity instanceof LivingEntity && !ownedBy(entity)
                && !(entity instanceof Player player && player.isCreative()) && super.canHitEntity(entity);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 start = position();
        Vec3 motion = getDeltaMovement();
        if (level.isClientSide) {
            setPos(start.add(motion));
            return;
        }

        double speed = motion.length();
        if (remainingRange <= 0.0D || speed == 0.0D || level.getDifficulty() == Difficulty.PEACEFUL) {
            discard();
            return;
        }
        double distance = Math.min(remainingRange, speed);
        Vec3 step = motion.scale(distance / speed);
        Vec3 end = start.add(step);
        ChunkPos destination = new ChunkPos(new BlockPos(end));
        if (!level.getChunkSource().hasChunk(destination.x, destination.z)) {
            discard();
            return;
        }

        HitResult block = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 limit = block.getLocation();
        // Clip the entity ray at the first block and give the block priority at that boundary.
        EntityHitResult entity = start.equals(limit) ? null : ProjectileUtil.getEntityHitResult(
                this, start, limit, getBoundingBox().expandTowards(step).inflate(1.0D), this::canHitEntity,
                start.distanceToSqr(limit));
        if (entity != null) {
            if (!ForgeEventFactory.onProjectileImpact(this, entity)) {
                onHit(entity);
            }
            discard();
            return;
        }
        if (block.getType() != HitResult.Type.MISS) {
            // Do not call BlockState.onProjectileHit. The shot has no block effects.
            ForgeEventFactory.onProjectileImpact(this, block);
            discard();
            return;
        }
        setPos(end);
        remainingRange -= distance;
        if (remainingRange <= 0.0D) {
            discard();
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        LivingEntity target = (LivingEntity) hit.getEntity();
        DamageSource source = new IndirectEntityDamageSource("fireball", this, getOwner()).setIsFire().setProjectile();
        // A zero-damage shot can still ignite a player, but a shield can block it.
        boolean accepted = damage > 0.0F ? target.hurt(source, damage)
                : !target.isInvulnerableTo(source) && !target.isDamageSourceBlocked(source);
        if (accepted && igniteTicks > 0 && target instanceof Player player && player.isAlive()) {
            int duration = ProtectionEnchantment.getFireAfterDampener(player, igniteTicks);
            player.setRemainingFireTicks(Math.max(player.getRemainingFireTicks(), duration));
        }
    }

    @Override
    public Packet<?> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
