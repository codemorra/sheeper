package de.codemorra.sheeper.entity;

import java.util.EnumSet;
import java.util.List;

import javax.annotation.Nullable;

import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.config.SheeperConfig;
import de.codemorra.sheeper.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.ProtectionEnchantment;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A sheep-sized hostile elemental mob. */
public final class LavaSheeperEntity extends Monster {
    private static final double BASE_MOVEMENT_SPEED = 0.23F;

    static final int CONTACT_COOLDOWN_TICKS = 10;
    /** Absorbs rounding so bodies pressed against each other count as touching. */
    private static final double CONTACT_MARGIN = 0.05D;

    private final LavaSparks sparks = new LavaSparks(this);
    private int contactCooldownTicks;

    public LavaSheeperEntity(EntityType<? extends LavaSheeperEntity> type, Level level) {
        super(type, level);
        xpReward = 0;
        // Ignore the fire penalty on solid ground, but keep avoiding lava pools.
        setPathfindingMalus(BlockPathTypes.DAMAGE_FIRE, 0.0F);
        setPathfindingMalus(BlockPathTypes.DANGER_FIRE, 0.0F);
        if (!level.isClientSide) {
            applyConfiguredAttributes();
            setHealth(getMaxHealth());
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes()
                .add(Attributes.MAX_HEALTH, LavaSheeperConfig.MOB_MAX_HEALTH.getDefault())
                .add(Attributes.FOLLOW_RANGE, LavaSheeperConfig.MOB_FOLLOW_RANGE.getDefault())
                .add(Attributes.MOVEMENT_SPEED, BASE_MOVEMENT_SPEED);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (!level.isClientSide) {
            applyConfiguredAttributes();
            // Reapply the health cap after vanilla has loaded the saved attributes.
            setHealth(getHealth());
        }
    }

    private void applyConfiguredAttributes() {
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(LavaSheeperConfig.MOB_MAX_HEALTH.get());
        getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(LavaSheeperConfig.MOB_FOLLOW_RANGE.get());
        getAttribute(Attributes.MOVEMENT_SPEED)
                .setBaseValue(BASE_MOVEMENT_SPEED * LavaSheeperConfig.MOB_MOVEMENT_SPEED_MULTIPLIER.get());
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level.isClientSide) {
            sparks.tick();
            igniteTouchingPlayers();
        }
    }

    LavaSparks sparks() {
        return sparks;
    }

    /** Whether a player can be set alight by this mob; creative and spectator players are ignored. */
    static boolean isIgnitable(Player player) {
        return player.isAlive() && !player.isSpectator() && !player.isCreative();
    }

    /**
     * Sets a player alight for at least the configured time, reduced by Fire Protection.
     * Shared by projectile hits, sparks and body contact; does nothing when ignition is disabled.
     */
    static void ignite(Player player) {
        int ticks = SheeperConfig.secondsToTicks(LavaSheeperConfig.MOB_IGNITE_SECONDS.get());
        if (ticks > 0 && player.isAlive()) {
            player.setRemainingFireTicks(Math.max(player.getRemainingFireTicks(),
                    ProtectionEnchantment.getFireAfterDampener(player, ticks)));
        }
    }

    /**
     * Ignites players whose bodies touch this mob. The shared cooldown keeps the ignition from being
     * reapplied every tick. Contact causes no damage and ignores mobGriefing.
     */
    void igniteTouchingPlayers() {
        if (contactCooldownTicks > 0) {
            contactCooldownTicks--;
            return;
        }
        if (!isAlive() || LavaSheeperConfig.MOB_IGNITE_SECONDS.get() <= 0.0D) {
            return;
        }
        List<Player> touching = level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(CONTACT_MARGIN),
                LavaSheeperEntity::isIgnitable);
        touching.forEach(LavaSheeperEntity::ignite);
        if (!touching.isEmpty()) {
            contactCooldownTicks = CONTACT_COOLDOWN_TICKS;
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new RangedCombatGoal());
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<Player>(this, Player.class, false) {
            @Override
            protected void findTarget() {
                // Detect players behind cover. The attack goal checks the shot separately.
                targetConditions.range(getFollowDistance()).ignoreLineOfSight();
                super.findTarget();
            }
        });
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) {
        return 0.95F * dimensions.height;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SHEEP_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SHEEP_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SHEEP_DEATH;
    }

    /**
     * Drops at most one Lava Core when a player killed the mob. Equipment, loot tables and
     * experience stay suppressed, so the super call is deliberately omitted.
     *
     * @param source the fatal damage source
     * @param lootingLevel the Looting level of the killer's weapon
     * @param recentlyHitByPlayer whether a player dealt the damage that led to the death
     */
    @Override
    protected void dropCustomDeathLoot(DamageSource source, int lootingLevel, boolean recentlyHitByPlayer) {
        if (!recentlyHitByPlayer) {
            return;
        }
        double chancePercent = LavaCoreDrops.chancePercent(LavaSheeperConfig.CORE_CHANCE_PERCENT.get(),
                LavaSheeperConfig.CORE_LOOTING_BONUS_PERCENT.get(), lootingLevel);
        if (random.nextDouble() * 100.0D < chancePercent) {
            spawnAtLocation(ModItems.LAVA_CORE.get());
        }
    }

    private final class RangedCombatGoal extends Goal {
        private static final double SHOT_BELOW_EYES = 0.15D;
        private static final double ORBIT_WAYPOINT_SPACING = 3.0D;

        private BlockPos lastPathTarget;
        private int ticksUntilRepath;
        private long nextShotTick;
        @Nullable
        private Player orbitTarget;
        private double orbitRadius;
        private int orbitDirection;
        private long nextDirectionChangeTick;

        private RangedCombatGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return canPursue(getTarget());
        }

        @Override
        public void start() {
            lastPathTarget = null;
            ticksUntilRepath = 0;
            orbitTarget = null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (!canPursue(target)) {
                getNavigation().stop();
                return;
            }
            getLookControl().setLookAt(target, 30.0F, 30.0F);

            Vec3 mouth = getEyePosition().add(0.0D, -SHOT_BELOW_EYES, 0.0D);
            Vec3 aim = new Vec3(target.getX(), target.getY(0.65D), target.getZ());
            double range = LavaSheeperConfig.PROJECTILE_RANGE_BLOCKS.get();
            if (target instanceof Player player && canShootFrom(mouth, aim, range)
                    && getSensing().hasLineOfSight(player)) {
                long now = level.getGameTime();
                if (now >= nextShotTick && level.addFreshEntity(
                        new LavaProjectile(LavaSheeperEntity.this, mouth, aim.subtract(mouth), range))) {
                    nextShotTick = now + SheeperConfig.secondsToTicks(LavaSheeperConfig.PROJECTILE_COOLDOWN_SECONDS.get());
                    playSound(SoundEvents.FIRECHARGE_USE, 0.8F, 1.0F);
                }
                orbit(player, aim, range, mouth.y, now);
                return;
            }

            if (orbitTarget != null) {
                orbitTarget = null;
                restartMovement();
            }
            pursue(target);
        }

        private boolean canShootFrom(Vec3 mouth, Vec3 aim, double range) {
            return mouth.distanceToSqr(aim) <= range * range
                    && level.clip(new ClipContext(mouth, aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                            LavaSheeperEntity.this)).getType() == HitResult.Type.MISS;
        }

        private void orbit(Player player, Vec3 aim, double range, double mouthY, long now) {
            Vec3 offset = position().subtract(player.position());
            if (orbitTarget != player) {
                orbitTarget = player;
                // Keep the entry radius across waypoints so cutting corners does not shrink the orbit.
                orbitRadius = Math.max(2.0D, offset.horizontalDistance());
                orbitDirection = random.nextBoolean() ? 1 : -1;
                scheduleDirectionChange(now);
                restartMovement();
            } else if (now >= nextDirectionChangeTick) {
                orbitDirection = -orbitDirection;
                scheduleDirectionChange(now);
                restartMovement();
            }
            if (!shouldRepath(player.blockPosition())) {
                return;
            }

            double followRange = getAttributeValue(Attributes.FOLLOW_RANGE);
            double limit = Math.min(range, followRange);
            double height = Math.max(Math.abs(getY() - player.getY()), Math.abs(mouthY - aim.y));
            // Leave room for block-aligned endpoints near the range boundary.
            double availableRadius = Math.sqrt(Math.max(0.0D, limit * limit - height * height)) - 0.75D;
            double radius = Math.min(orbitRadius, Math.max(0.5D, availableRadius));
            double angle = Math.atan2(offset.z, offset.x);
            double turn = Math.min(Math.PI / 4.0D, ORBIT_WAYPOINT_SPACING / radius);

            if (moveToOrbitPoint(player, aim, range, followRange, radius, angle + orbitDirection * turn)) {
                return;
            }
            if (moveToOrbitPoint(player, aim, range, followRange, radius, angle - orbitDirection * turn)) {
                orbitDirection = -orbitDirection;
                scheduleDirectionChange(now);
            } else {
                getNavigation().stop();
            }
        }

        private boolean moveToOrbitPoint(Player player, Vec3 aim, double range, double followRange,
                double radius, double angle) {
            PathNavigation navigation = getNavigation();
            BlockPos waypoint = new BlockPos(player.getX() + Math.cos(angle) * radius, getY(),
                    player.getZ() + Math.sin(angle) * radius);
            Path path = navigation.createPath(waypoint, 0);
            if (path == null || !path.canReach() || path.getNodeCount() < 2) {
                return false;
            }
            Vec3 end = path.getEntityPosAtNode(LavaSheeperEntity.this, path.getNodeCount() - 1);
            Vec3 mouth = end.add(0.0D, getEyeHeight() - SHOT_BELOW_EYES, 0.0D);
            if (end.subtract(position()).horizontalDistanceSqr() < 0.25D
                    || end.distanceToSqr(player.position()) > followRange * followRange
                    || !canShootFrom(mouth, aim, range)) {
                return false;
            }
            return path.sameAs(navigation.getPath()) ? !navigation.isDone() : navigation.moveTo(path, 1.0D);
        }

        private void scheduleDirectionChange(long now) {
            nextDirectionChangeTick = now + 100 + random.nextInt(61);
        }

        private void restartMovement() {
            getNavigation().stop();
            ticksUntilRepath = 0;
        }

        private boolean canPursue(@Nullable LivingEntity target) {
            if (target == null || !canAttack(target)) {
                return false;
            }
            double followRange = getAttributeValue(Attributes.FOLLOW_RANGE);
            return distanceToSqr(target) <= followRange * followRange;
        }

        private void pursue(LivingEntity target) {
            if (!shouldRepath(target.blockPosition())) {
                return;
            }
            PathNavigation navigation = getNavigation();
            // Leave an unchanged path alone so the navigator can detect a stuck mob.
            Path path = navigation.createPath(target, 0);
            if (path != null && path.getNodeCount() > 1 && !path.sameAs(navigation.getPath())
                    && navigation.moveTo(path, 1.0D)) {
                return;
            }
            if (navigation.isDone()) {
                Vec3 waypoint = LandRandomPos.getPosTowards(LavaSheeperEntity.this, 8, 4, target.position());
                if (waypoint != null) {
                    navigation.moveTo(waypoint.x, waypoint.y, waypoint.z, 1.0D);
                }
            }
        }

        private boolean shouldRepath(BlockPos targetPos) {
            if (ticksUntilRepath > 0) {
                ticksUntilRepath--;
                return false;
            }
            if (!getNavigation().isDone() && targetPos.equals(lastPathTarget)) {
                return false;
            }
            ticksUntilRepath = 10;
            lastPathTarget = targetPos;
            return true;
        }

        @Override
        public void stop() {
            orbitTarget = null;
            getNavigation().stop();
        }
    }
}
