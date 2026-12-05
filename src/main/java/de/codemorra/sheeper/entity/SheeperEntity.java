package de.codemorra.sheeper.entity;

import java.util.UUID;
import java.util.List;
import de.codemorra.sheeper.config.SheeperConfig;
import de.codemorra.sheeper.entity.goal.ApproachUnobservedPlayerGoal;
import de.codemorra.sheeper.entity.goal.BabyBumpPlayerGoal;
import de.codemorra.sheeper.entity.goal.RetaliatePlayerGoal;
import de.codemorra.sheeper.registry.ModEntities;
import de.codemorra.sheeper.registry.ModBlocks;
import de.codemorra.sheeper.registry.ModSounds;
import de.codemorra.sheeper.util.ResourceLocations;
import de.codemorra.sheeper.util.SheeperBurst;
import de.codemorra.sheeper.SheeperMod;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraftforge.event.ForgeEventFactory;
import javax.annotation.Nullable;

/**
 * A custom entity that inherits vanilla sheep behavior.
 */
public class SheeperEntity extends Sheep {
    private static final EntityDataAccessor<Boolean> DATA_WARNING_ACTIVE = SynchedEntityData
            .defineId(SheeperEntity.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<Float> DATA_FUSE_PROGRESS = SynchedEntityData
            .defineId(SheeperEntity.class, EntityDataSerializers.FLOAT);

    private static final EntityDataAccessor<Boolean> DATA_FIRE_DEATH_ACTIVE = SynchedEntityData
            .defineId(SheeperEntity.class, EntityDataSerializers.BOOLEAN);

    private static final String FIRE_DEATH_TAG = "SheeperFireDeath";

    private static final UUID BABY_SPEED_BOOST_ID = UUID.fromString("d38eec79-e36c-4c91-b01e-dce9bc04792d");

    private float previousVisualFuseProgress;
    private float visualFuseProgress;
    private float previousVisualWarningIntensity;
    private float visualWarningIntensity;
    private boolean exploded;
    private int fireDeathTicks;
    private int fireDeathDuration;

    @Nullable
    private Player retaliationTarget;

    /**
     * Constructs a new Sheeper entity with the specified entity type and level.
     *
     * @param entityType the type of the entity
     * @param level      the level in which the entity exists
     */
    public SheeperEntity(EntityType<? extends Sheep> entityType, Level level) {
        super(entityType, level);
    }

    /**
     * Saves a pending fatal-fire fuse so unloading the chunk cannot skip the final
     * explosion. Ordinary sheep state is still handled by the inherited method.
     *
     * @param tag the entity's saved data
     */
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);

        if (isFireDeathActive()) {
            CompoundTag fireDeath = new CompoundTag();
            fireDeath.putInt("Ticks", fireDeathTicks);
            fireDeath.putInt("Duration", fireDeathDuration);
            tag.put(FIRE_DEATH_TAG, fireDeath);
        }
    }

    /**
     * Restores the fatal-fire sequence without repeating death events or loot.
     *
     * @param tag the entity's saved data
     */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);

        if (!isBaby() && isDeadOrDying() && tag.contains(FIRE_DEATH_TAG, 10)) {
            CompoundTag fireDeath = tag.getCompound(FIRE_DEATH_TAG);
            fireDeathDuration = Math.max(1, fireDeath.getInt("Duration"));
            fireDeathTicks = Mth.clamp(fireDeath.getInt("Ticks"), 0, fireDeathDuration);
            entityData.set(DATA_FIRE_DEATH_ACTIVE, true);
            dead = true;
            deathTime = 0;
            setWarningState(true, (float) fireDeathTicks / fireDeathDuration);
        }
    }

    /**
     * Preserves inherited shearing state, sounds, and quantities while replacing
     * vanilla wool with Sheeper wool. The caller spawns the returned stacks.
     */
    @Override
    public List<ItemStack> onSheared(
            @Nullable Player player, ItemStack item, Level world, BlockPos pos, int fortune) {
        List<ItemStack> drops = super.onSheared(player, item, world, pos, fortune);

        drops.replaceAll(stack -> new ItemStack(ModBlocks.getWool(getColor()), stack.getCount()));

        return drops;
    }

    /**
     * Handles direct shearing, including dispensers, on the server.
     * Callers check readiness before invoking this method. Unlike onSheared, this
     * path spawns its own drops with vanilla quantities and motion.
     *
     * @param soundSource the sound category supplied by the caller
     */
    @Override
    public void shear(SoundSource soundSource) {
        if (getLevel().isClientSide) {
            return;
        }

        getLevel().playSound(
                null, this, SoundEvents.SHEEP_SHEAR, soundSource, 1.0F, 1.0F);
        setSheared(true);

        int count = 1 + random.nextInt(3);

        for (int i = 0; i < count; i++) {
            ItemEntity drop = spawnAtLocation(ModBlocks.getWool(getColor()), 1);

            if (drop != null) {
                drop.setDeltaMovement(drop.getDeltaMovement().add(
                        (random.nextFloat() - random.nextFloat()) * 0.1F,
                        random.nextFloat() * 0.05F,
                        (random.nextFloat() - random.nextFloat()) * 0.1F));
            }
        }
    }

    /**
     * Selects meat-only loot when sheared, or meat and matching wool otherwise.
     * Baby and doMobLoot checks remain in the inherited death-loot pipeline.
     *
     * @return the loot table for the current fleece state
     */
    @Override
    public ResourceLocation getDefaultLootTable() {
        if (isSheared()) {
            return ResourceLocations.create(
                    SheeperMod.MODID, "entities/sheeper");
        }

        return ResourceLocations.create(
                SheeperMod.MODID,
                "entities/sheeper/" + getColor().getName());
    }

    /**
     * Creates offspring with vanilla sheep color inheritance.
     * Two Sheeper always produce a Sheeper. Mixed pairs use the configured
     * Sheeper offspring chance; vanilla color inheritance remains unchanged.
     *
     * @param level       the server level in which the offspring will exist
     * @param otherParent the other parent involved in breeding
     * @return the sheep or Sheeper offspring, or null if Sheeper creation fails
     */
    @Override
    @Nullable
    public Sheep getBreedOffspring(ServerLevel level, AgeableMob otherParent) {
        // Use vanilla breeding to determine the inherited wool color for either baby
        // type.
        Sheep vanillaOffspring = super.getBreedOffspring(level, otherParent);

        // Roll only for mixed pairs; two Sheeper must always produce a Sheeper.
        if (!(otherParent instanceof SheeperEntity)
                && random.nextDouble() >= SheeperConfig.MIXED_BREEDING_CHANCE_PERCENT.get() / 100.0D) {
            return vanillaOffspring;
        }

        SheeperEntity offspring = ModEntities.SHEEPER.get().create(level);

        // Abort if entity creation failed.
        if (offspring == null) {
            return null;
        }

        offspring.setColor(vanillaOffspring.getColor());
        return offspring;
    }

    /**
     * Allows breeding with another sheep or Sheeper when both are in love.
     *
     * @param other the other animal to check for mating compatibility
     * @return true if this entity can mate with the other animal, false otherwise
     */
    @Override
    public boolean canMate(Animal other) {
        return other != this && other instanceof Sheep && isInLove() && other.isInLove();
    }

    /**
     * Handles the age boundary reached event, applying the baby speed boost if
     * applicable.
     */
    @Override
    protected void ageBoundaryReached() {
        super.ageBoundaryReached();

        if (getLevel().isClientSide) {
            return;
        }

        // Apply the baby speed boost if this entity is a baby.
        AttributeInstance movementSpeed = getAttribute(Attributes.MOVEMENT_SPEED);

        if (movementSpeed == null) {
            return;
        }

        // Remove any existing baby speed boost modifier before applying a new one.
        movementSpeed.removeModifier(BABY_SPEED_BOOST_ID);

        // Apply the baby speed boost only if the entity is a baby.
        if (isBaby()) {
            double speedBoost = SheeperConfig.BABY_SPEED_BOOST_PERCENT.get() / 100.0;

            AttributeModifier modifier = new AttributeModifier(
                    BABY_SPEED_BOOST_ID, "Sheeper baby speed boost", speedBoost,
                    AttributeModifier.Operation.MULTIPLY_TOTAL);

            movementSpeed.addTransientModifier(modifier);
        }
    }

    /**
     * Defines the synchronized data for this Sheeper entity, including the warning
     * active state and fuse progress.
     */
    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_WARNING_ACTIVE, false);
        this.entityData.define(DATA_FUSE_PROGRESS, 0.0f);
        this.entityData.define(DATA_FIRE_DEATH_ACTIVE, false);
    }

    /**
     * Registers ordinary sheep goals, mixed breeding, and special Sheeper behavior.
     */
    @Override
    protected void registerGoals() {
        super.registerGoals();

        // Replace the inherited same-class partner search with one that includes both
        // sheep types.
        this.goalSelector.getAvailableGoals().removeIf(goal -> goal.getGoal() instanceof BreedGoal);
        this.goalSelector.addGoal(2, new BreedGoal(this, 1.0D, Sheep.class));

        // Retaliation overrides panic and stealth, but does not reserve jumping.
        this.goalSelector.addGoal(0, new RetaliatePlayerGoal(this));
        this.goalSelector.addGoal(2, new ApproachUnobservedPlayerGoal(this));
        this.goalSelector.addGoal(2, new BabyBumpPlayerGoal(this));
    }

    /**
     * Plays ordinary ambient sounds only outside retaliation and stealth pursuit.
     * Each pursuit goal handles its own explicit fuse warning.
     */
    @Override
    public void playAmbientSound() {
        if (!level.isClientSide && !isAggressive() && findApproachingTarget() == null) {
            super.playAmbientSound();
        }
    }

    /**
     * Updates the visual warning state from the server side to the client side.
     * Inactive warnings always have zero fuse progress.
     *
     * @param active       whether the warning state is active
     * @param fuseProgress the current fuse progress, clamped between 0.0 and 1.0
     */
    public void setWarningState(boolean active, float fuseProgress) {
        entityData.set(DATA_WARNING_ACTIVE, active);
        entityData.set(DATA_FUSE_PROGRESS, active ? Mth.clamp(fuseProgress, 0.0f, 1.0f) : 0.0f);
    }

    /**
     * Checks whether a pursuit warning or persistent retaliation eyes are active.
     *
     * @return true if the warning is active, false otherwise
     */
    public boolean isWarningActive() {
        return entityData.get(DATA_WARNING_ACTIVE) || isAggressive();
    }

    /** @return true while a fatal fire hit is counting down to self-detonation */
    public boolean isFireDeathActive() {
        return entityData.get(DATA_FIRE_DEATH_ACTIVE);
    }

    /**
     * Retrieves the current fuse progress of the Sheeper.
     *
     * @return the fuse progress, clamped between 0.0 and 1.0
     */
    public float getFuseProgress() {
        return entityData.get(DATA_FUSE_PROGRESS);
    }

    /**
     * Updates the visual fuse progress and warning intensity for the client side.
     * This is done every tick to smoothly interpolate the fuse progress and warning
     * intensity.
     */
    @Override
    public void tick() {
        if (!getLevel().isClientSide && retaliationTarget != null && getRetaliationTarget() == null) {
            // Clear invalid focus before the goals choose this tick's behavior.
            retaliationTarget = null;
            setAggressive(false);
            setWarningState(false, 0.0F);
        }

        super.tick();

        if (getLevel().isClientSide) {
            previousVisualFuseProgress = visualFuseProgress;
            visualFuseProgress = Mth.approach(
                    visualFuseProgress, getFuseProgress(), 1.0F / 6.0F);

            previousVisualWarningIntensity = visualWarningIntensity;
            visualWarningIntensity = Mth.approach(
                    visualWarningIntensity,
                    isWarningActive() ? 1.0F : 0.0F,
                    1.0F / 6.0F);
        }
    }

    /**
     * Returns the interpolated visual fuse progress.
     *
     * @param partialTicks the partial tick time for interpolation
     * @return the interpolated visual fuse progress
     */
    public float getVisualFuseProgress(float partialTicks) {
        return Mth.lerp(partialTicks, previousVisualFuseProgress, visualFuseProgress);
    }

    /**
     * Returns the interpolated visual warning intensity.
     *
     * @param partialTicks the partial tick time for interpolation
     * @return the interpolated visual warning intensity
     */
    public float getVisualWarningIntensity(float partialTicks) {
        // Mob's inherited synchronized aggression flag lights the eyes immediately.
        if (isAggressive()) {
            return 1.0F;
        }

        return Mth.lerp(partialTicks, previousVisualWarningIntensity, visualWarningIntensity);
    }

    /**
     * Returns the retained attacker while that player can still be pursued.
     * Observation does not matter; death, removal, changing dimensions or game
     * mode, and leaving the ordinary detection radius end eligibility.
     *
     * @return the valid retaliation target, or null if retaliation must end
     */
    @Nullable
    public Player getRetaliationTarget() {
        if (retaliationTarget == null || isBaby() || !isAlive()
                || retaliationTarget.isRemoved() || retaliationTarget.getLevel() != getLevel()
                || !isEligiblePlayer(retaliationTarget)) {
            return null;
        }

        double radius = SheeperConfig.DETECTION_RADIUS.get();
        return distanceToSqr(retaliationTarget) <= radius * radius ? retaliationTarget : null;
    }

    /**
     * Checks whether a player observes this Sheeper within the configured
     * detection radius and observation angle.
     * Uses the player's eye position and look direction for the calculation.
     * 
     * @param player the player to check for observation
     * @return true if the player is observing the Sheeper, false otherwise
     */
    public boolean isObservedBy(Player player) {
        double radius = SheeperConfig.DETECTION_RADIUS.get();

        // Check if the player is within the detection radius.
        if (distanceToSqr(player) > radius * radius) {
            return false;
        }

        // Check if the player has line of sight to the Sheeper.
        if (!player.hasLineOfSight(this)) {
            return false;
        }

        // Calculate the direction vector from the player to the Sheeper.
        Vec3 directionToSheeper = getEyePosition()
                .subtract(player.getEyePosition());

        // Check if the direction vector is too small to be meaningful.
        if (directionToSheeper.lengthSqr() < 1.0E-8) {
            return true;
        }

        // Calculate the dot product between the player's look direction and the
        // direction to the Sheeper.
        double dot = player.getLookAngle()
                .dot(directionToSheeper.normalize());

        // Convert the observation angle from degrees to radians and calculate the
        // half-angle.
        double halfAngleRadians = Math.toRadians(
                SheeperConfig.OBSERVATION_ANGLE.get() / 2.0);

        return dot >= Math.cos(halfAngleRadians);
    }

    /**
     * Checks whether a player can be a pursuit target or prevent pursuit by
     * observing the Sheeper.
     *
     * @param player the player to check
     * @return true if the player is alive and in Survival or Adventure mode
     */
    public boolean isEligiblePlayer(Player player) {
        return player.isAlive() && !player.isSpectator() && !player.isCreative();
    }

    /**
     * Finds the nearest living Survival or Adventure player within detection range.
     *
     * @return the nearest eligible player, or null if observed or no target exists
     */
    @Nullable
    public Player findApproachingTarget() {
        double radius = SheeperConfig.DETECTION_RADIUS.get();
        double nearestDistanceSquared = radius * radius;
        Player nearestPlayer = null;

        // Iterate through all players in the level to find the nearest eligible target.
        for (Player player : getLevel().players()) {
            // Skip players who are not alive, are spectators, or are in Creative mode.
            if (!isEligiblePlayer(player)) {
                continue;
            }

            // Any observer prevents pursuit.
            if (isObservedBy(player)) {
                return null;
            }

            // Calculate the squared distance to the player.
            double distanceSquared = distanceToSqr(player);

            // Update the nearest player if this one is closer than the current nearest.
            if (distanceSquared <= nearestDistanceSquared) {
                nearestDistanceSquared = distanceSquared;
                nearestPlayer = player;
            }
        }

        return nearestPlayer;
    }

    /**
     * Applies ordinary damage and knockback before reacting to a real health or
     * absorption loss. Babies explode; surviving adults retain the first eligible
     * player attacker until that focus becomes invalid, including projectile hits.
     * Non-fatal fire damage also triggers a burst without harming its source.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        float healthBefore = getHealth() + getAbsorptionAmount();

        boolean hitAccepted = super.hurt(source, amount);

        float healthAfter = getHealth() + getAbsorptionAmount();

        if (!getLevel().isClientSide && hitAccepted && healthAfter < healthBefore) {
            if (isBaby()) {
                explode();
            } else if (isAlive()) {
                if (getRetaliationTarget() == null
                        && source.getEntity() instanceof Player player && isEligiblePlayer(player)
                        && player.getLevel() == getLevel()
                        && distanceToSqr(player) <= Mth.square(SheeperConfig.DETECTION_RADIUS.get())) {
                    retaliationTarget = player;
                    setAggressive(true);
                    setWarningState(true, 0.0F);
                }

                if (source.isFire()) {
                    SheeperBurst.explode(this);
                }
            }
        }

        return hitAccepted;
    }

    /**
     * Preserves the inherited death hooks and kill credit. Ordinary adult deaths
     * burst after loot has dropped; fatal fire damage bursts once and starts an
     * irreversible final fuse. Being on fire alone does not change a non-fire
     * killing blow.
     *
     * @param source the damage source that caused death
     */
    @Override
    public void die(DamageSource source) {
        if (getLevel().isClientSide || isBaby()) {
            super.die(source);
            return;
        }

        if (dead || exploded || isRemoved()) {
            return;
        }

        // Set this before super.die so its loot callback can suppress fire drops.
        entityData.set(DATA_FIRE_DEATH_ACTIVE, source.isFire());
        super.die(source);

        if (!dead) {
            // A cancelled Forge death must not leave a fatal-fire sequence active.
            entityData.set(DATA_FIRE_DEATH_ACTIVE, false);
            return;
        }

        retaliationTarget = null;
        setAggressive(false);
        getNavigation().stop();

        if (isFireDeathActive()) {
            fireDeathTicks = 0;
            fireDeathDuration = SheeperConfig.secondsToTicks(SheeperConfig.FUSE_DURATION_SECONDS.get());
            deathTime = 0;
            setWarningState(true, 0.0F);
            playSound(ModSounds.WARNING_FUSE.get(), 1.0F, 1.0F);
            // The fatal fire hit still bursts before the final self-explosion.
            SheeperBurst.explode(this);
        } else {
            setWarningState(false, 0.0F);
            SheeperBurst.explodeOnDeath(this);
        }
    }

    /**
     * Suppresses all death drops, including equipment and experience, only for the
     * fatal-fire sequence. Other deaths retain vanilla loot and Forge drop hooks.
     *
     * @param source the fatal damage source
     */
    @Override
    protected void dropAllDeathLoot(DamageSource source) {
        if (!isFireDeathActive()) {
            super.dropAllDeathLoot(source);
        }
    }

    /**
     * Keeps a fire-killed adult upright and visible while the synchronized warning
     * reaches full swelling and tint. Ordinary deaths retain vanilla removal.
     */
    @Override
    protected void tickDeath() {
        if (!isFireDeathActive()) {
            super.tickDeath();
            return;
        }

        // Do not advance vanilla's death roll or its twenty-tick removal timer.
        deathTime = 0;
        if (!getLevel().isClientSide) {
            fireDeathTicks++;
            setWarningState(true, Math.min(1.0F, (float) fireDeathTicks / fireDeathDuration));

            if (fireDeathTicks >= fireDeathDuration) {
                explode();
            }
        }
    }

    /**
     * Explodes with the configured strength for this entity's age.
     * Respects mob griefing and runs only on the server, at most once per entity.
     */
    public void explode() {
        // Prevent multiple explosions or explosions on the client side.
        if (getLevel().isClientSide || exploded || isRemoved()) {
            return;
        }

        exploded = true;

        // Determine the explosion strength based on the entity's age.
        float strength = isBaby()
                ? SheeperConfig.BABY_EXPLOSION_STRENGTH.get().floatValue()
                : SheeperConfig.ADULT_EXPLOSION_STRENGTH.get().floatValue();

        // Determine the block interaction based on the mob griefing game rule.
        Explosion.BlockInteraction blockInteraction = ForgeEventFactory.getMobGriefingEvent(getLevel(), this)
                ? Explosion.BlockInteraction.DESTROY
                : Explosion.BlockInteraction.NONE;

        dead = true;
        getLevel().explode(
                this, getX(), getY(), getZ(), strength, blockInteraction);
        discard();
    }
}
