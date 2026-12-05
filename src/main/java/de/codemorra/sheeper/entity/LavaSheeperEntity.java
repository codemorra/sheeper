package de.codemorra.sheeper.entity;

import java.util.EnumSet;

import de.codemorra.sheeper.config.LavaSheeperConfig;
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
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.BlockPathTypes;

/** A sheep-sized hostile elemental mob. */
public final class LavaSheeperEntity extends Monster {
    private static final double BASE_MOVEMENT_SPEED = 0.23F;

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
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PursueTargetGoal());
        goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(3, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<Player>(this, Player.class, true) {
            @Override
            protected void findTarget() {
                // Vanilla initializes the search range before configured attributes are applied.
                targetConditions.range(getFollowDistance());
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

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    private final class PursueTargetGoal extends Goal {
        private int ticksUntilRepath;

        private PursueTargetGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = getTarget();
            return target != null && canAttack(target);
        }

        @Override
        public void start() {
            ticksUntilRepath = 0;
        }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (target == null) {
                return;
            }
            getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (--ticksUntilRepath <= 0) {
                ticksUntilRepath = adjustedTickDelay(10);
                getNavigation().moveTo(target, 1.0D);
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }
}
