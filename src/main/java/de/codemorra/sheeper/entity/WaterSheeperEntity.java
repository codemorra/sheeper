package de.codemorra.sheeper.entity;

import javax.annotation.Nullable;

import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.entity.goal.WaterSheeperCombatGoal;
import de.codemorra.sheeper.entity.navigation.WaterSwimMoveControl;
import de.codemorra.sheeper.registry.ModItems;
import de.codemorra.sheeper.registry.ModParticles;
import de.codemorra.sheeper.world.arena.ArenaPlacement;
import de.codemorra.sheeper.world.arena.ArenaProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.fluids.FluidType;

/** A sheep-sized hostile elemental mob that swims freely in water and walks on land. */
public final class WaterSheeperEntity extends Monster {
    private static final double BASE_MOVEMENT_SPEED = 0.23F;
    /** Makes the mob swim at about 2.7 blocks per second at its base speed, a little faster than it walks. */
    private static final double SWIM_SPEED = 6.0D;
    /** Share of the body that must be under water for it to float instead of sinking slowly. */
    private static final double FLOATING_SHARE = 0.75D;
    /** Average ticks between two strolls, shorter in water, where the mob would otherwise hang still for long. */
    private static final int STROLL_INTERVAL_WATER = 40;
    private static final int STROLL_INTERVAL_LAND = 120;
    private static final int PARTICLE_INTERVAL = 8;
    private static final String PRE_ROUND_TAG = "PreRound";

    private final WaterSheeperPushback pushback = new WaterSheeperPushback(this);
    private boolean ofPreRound;

    public WaterSheeperEntity(EntityType<? extends WaterSheeperEntity> type, Level level) {
        super(type, level);
        xpReward = 0;
        moveControl = new WaterSwimMoveControl(this, this::isInWater, () -> 1.0D);
        // Water is this mob's home; ordinary mob water avoidance must not apply.
        setPathfindingMalus(BlockPathTypes.WATER, 0.0F);
        setPathfindingMalus(BlockPathTypes.WATER_BORDER, 0.0F);
        if (!level.isClientSide) {
            applyConfiguredAttributes();
            setHealth(getMaxHealth());
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes()
                .add(Attributes.MAX_HEALTH, WaterSheeperConfig.MOB_MAX_HEALTH.getDefault())
                .add(Attributes.FOLLOW_RANGE, WaterSheeperConfig.MOB_FOLLOW_RANGE.getDefault())
                .add(Attributes.MOVEMENT_SPEED, BASE_MOVEMENT_SPEED)
                .add(ForgeMod.SWIM_SPEED.get(), SWIM_SPEED);
    }

    /** Makes this a mob of the round before an arena's boss: it never despawns and drops no core. */
    public void joinPreRound() {
        ofPreRound = true;
        setPersistenceRequired();
    }

    public boolean isOfPreRound() {
        return ofPreRound;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (ofPreRound) {
            tag.putBoolean(PRE_ROUND_TAG, true);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        ofPreRound = tag.getBoolean(PRE_ROUND_TAG);
        if (!level.isClientSide) {
            applyConfiguredAttributes();
            // Reapply the health cap after vanilla has loaded the saved attributes.
            setHealth(getHealth());
        }
    }

    private void applyConfiguredAttributes() {
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(WaterSheeperConfig.MOB_MAX_HEALTH.get());
        getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(WaterSheeperConfig.MOB_FOLLOW_RANGE.get());
        getAttribute(Attributes.MOVEMENT_SPEED)
                .setBaseValue(BASE_MOVEMENT_SPEED * WaterSheeperConfig.MOB_MOVEMENT_SPEED_MULTIPLIER.get());
        // Saved with the mob, so a loaded one would otherwise keep the value it was created with.
        getAttribute(ForgeMod.SWIM_SPEED.get()).setBaseValue(SWIM_SPEED);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new AmphibiousPathNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new WaterSheeperCombatGoal(this));
        goalSelector.addGoal(2, new StrollGoal());
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<Player>(this, Player.class, false) {
            @Override
            protected void findTarget() {
                // Detect players behind cover; the combat goal finds the way around it.
                targetConditions.range(getFollowDistance()).ignoreLineOfSight();
                super.findTarget();
            }
        });
    }

    /** Never attacks players in the portal cave of an arena, where they are safe. */
    @Override
    public boolean canAttack(LivingEntity target) {
        if (!super.canAttack(target)) {
            return false;
        }
        ArenaPlacement arena = arenaAt(target.blockPosition());
        return arena == null || arena.isInFightArea(target.position());
    }

    /** Returns whether an arena lets mobs be at a place: anywhere except in the water void's ring. */
    public boolean mayBeAt(Vec3 point) {
        ArenaPlacement arena = arenaAt(new BlockPos(point));
        return arena == null || arena.holdsMobs(point.x, point.z);
    }

    @Nullable
    private ArenaPlacement arenaAt(BlockPos pos) {
        return level instanceof ServerLevel server ? ArenaProtection.placementAt(server, pos) : null;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        pushback.tick();
        if (!isInWater()) {
            // Walking uses only forward input; what swimming left of the others would push the mob sideways.
            setXxa(0);
            setYya(0);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level.isClientSide && isAlive() && !isInvisible() && (tickCount + getId()) % PARTICLE_INTERVAL == 0) {
            ParticleOptions particle = isUnderWater() ? ModParticles.ARENA_BUBBLE.get() : ParticleTypes.FALLING_WATER;
            level.addParticle(particle, getRandomX(0.6D), getRandomY(), getRandomZ(0.6D), 0.0D, 0.0D, 0.0D);
        }
    }

    /** Keeps the mob's height in the water; at the surface it sinks until most of its body is under water. */
    @Override
    public Vec3 getFluidFallingAdjustedMovement(double gravity, boolean falling, Vec3 movement) {
        return getFluidTypeHeight(ForgeMod.WATER_TYPE.get()) >= FLOATING_SHARE * getBbHeight() ? movement
                : super.getFluidFallingAdjustedMovement(gravity, falling, movement);
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean isPushedByFluid(FluidType type) {
        return type != ForgeMod.WATER_TYPE.get() && super.isPushedByFluid(type);
    }

    /** Bubble columns do not move the mob, so the air vents of an arena neither carry nor hold it. */
    @Override
    public void onAboveBubbleCol(boolean downwards) {
    }

    @Override
    public void onInsideBubbleColumn(boolean downwards) {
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
     * Drops at most one Water Core when a player killed the mob, never in the round before an arena's boss. Equipment,
     * loot tables and experience stay suppressed, so the super call is deliberately omitted.
     */
    @Override
    protected void dropCustomDeathLoot(DamageSource source, int lootingLevel, boolean recentlyHitByPlayer) {
        if (recentlyHitByPlayer && !ofPreRound) {
            ElementalCoreDrops.drop(this, ModItems.WATER_CORE.get(), WaterSheeperConfig.MOB_CORE_CHANCE_PERCENT.get(),
                    WaterSheeperConfig.MOB_CORE_LOOTING_BONUS_PERCENT.get(), lootingLevel);
        }
    }

    /** Swims to random places in the water around it, and strolls like other mobs on land. */
    private final class StrollGoal extends RandomStrollGoal {
        private StrollGoal() {
            super(WaterSheeperEntity.this, 1.0D);
        }

        @Override
        public boolean canUse() {
            setInterval(isInWater() ? STROLL_INTERVAL_WATER : STROLL_INTERVAL_LAND);
            return super.canUse();
        }

        @Override
        @Nullable
        protected Vec3 getPosition() {
            return isInWater() ? BehaviorUtils.getRandomSwimmablePos(mob, 10, 7) : super.getPosition();
        }
    }
}
