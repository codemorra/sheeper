package de.codemorra.sheeper.entity;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.registry.ModEntities;
import de.codemorra.sheeper.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.IndirectEntityDamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.network.NetworkHooks;

/**
 * The regular Water Sheeper's straight, weak shot, equally fast in water and in the air. It ends at blocks and at its
 * range and passes through other Sheepers.
 */
public final class WaterShot extends Projectile {
    private static final double SPREAD = 0.02D;
    /** Keeps the splash on the near side of the hit face, in blocks. */
    private static final double SPLASH_OFFSET = 0.12D;

    private double remainingRange;
    private float damage;

    public WaterShot(EntityType<? extends WaterShot> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    /**
     * @param origin where the shot starts
     * @param direction the way to the target, of any length
     * @param range how far the shot flies, in blocks
     */
    public WaterShot(WaterSheeperEntity owner, Vec3 origin, Vec3 direction, double range) {
        this(ModEntities.WATER_SHOT.get(), owner.level);
        setOwner(owner);
        setPos(origin);
        remainingRange = range;
        damage = WaterSheeperConfig.MOB_PROJECTILE_DAMAGE.get().floatValue();
        double speed = WaterSheeperConfig.MOB_PROJECTILE_SPEED_BLOCKS_PER_SECOND.get() / 20.0D;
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
                && !SheeperMod.MODID.equals(EntityType.getKey(entity.getType()).getNamespace())
                && !(entity instanceof Player player && player.isCreative()) && super.canHitEntity(entity);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 start = position();
        Vec3 motion = getDeltaMovement();
        if (level.isClientSide) {
            spawnTrail(start, motion);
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
            splash(entity.getLocation(), motion);
            return;
        }
        if (block.getType() != HitResult.Type.MISS) {
            // Do not call BlockState.onProjectileHit. The shot has no block effects.
            ForgeEventFactory.onProjectileImpact(this, block);
            splash(limit, motion);
            return;
        }
        setPos(end);
        remainingRange -= distance;
        if (remainingRange <= 0.0D) {
            splash(end, motion);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        LivingEntity target = (LivingEntity) hit.getEntity();
        DamageSource source = new IndirectEntityDamageSource("thrown", this, getOwner()).setProjectile();
        Vec3 previousMotion = target.getDeltaMovement();
        // A zero-damage shot can still push, but a shield can block it.
        boolean accepted = damage > 0.0F ? target.hurt(source, damage)
                : !target.isInvulnerableTo(source) && !target.isDamageSourceBlocked(source);
        if (accepted) {
            // Replaces vanilla's push away from the shooter with one in the shot's direction.
            target.setDeltaMovement(previousMotion.add(getDeltaMovement().normalize()
                    .scale(WaterSheeperConfig.MOB_PROJECTILE_KNOCKBACK.get())));
            target.hurtMarked = true;
        }
    }

    /** Ends the shot with a splash that suits water or air. */
    private void splash(Vec3 point, Vec3 motion) {
        Vec3 near = point.subtract(motion.normalize().scale(SPLASH_OFFSET));
        boolean inWater = isWater(near);
        ParticleOptions particle = inWater ? ModParticles.ARENA_BUBBLE.get() : ParticleTypes.SPLASH;
        ((ServerLevel) level).sendParticles(particle, near.x, near.y, near.z, 8, 0.1D, 0.1D, 0.1D, 0.2D);
        SoundEvent sound = inWater ? SoundEvents.BUBBLE_COLUMN_BUBBLE_POP : SoundEvents.GENERIC_SPLASH;
        level.playSound(null, near.x, near.y, near.z, sound, SoundSource.HOSTILE, inWater ? 0.6F : 0.2F, 1.3F);
        discard();
    }

    /** Leaves bubbles in water and falling drops in the air. */
    private void spawnTrail(Vec3 start, Vec3 motion) {
        for (int sample = 0; sample < 2; sample++) {
            Vec3 point = start.add(motion.scale(sample / 2.0D));
            if (isWater(point)) {
                level.addParticle(ModParticles.ARENA_BUBBLE.get(), point.x, point.y, point.z,
                        motion.x * 0.15D, motion.y * 0.15D, motion.z * 0.15D);
            } else if (sample == 0) {
                level.addParticle(ParticleTypes.FALLING_WATER, point.x, point.y, point.z, 0.0D, 0.0D, 0.0D);
            }
        }
    }

    private boolean isWater(Vec3 point) {
        return level.getFluidState(new BlockPos(point)).is(FluidTags.WATER);
    }

    @Override
    public Packet<?> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
