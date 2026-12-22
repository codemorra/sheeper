package de.codemorra.sheeper.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Base of elemental bosses with a body of their own, without sheep behaviour. It is no enemy, so peaceful
 * difficulty does not remove it. Until the bosses get their own sounds they keep the sheep's.
 */
public abstract class ElementalBossEntity extends PathfinderMob implements ElementalBoss {
    private static final EntityDataAccessor<Float> DATA_SIZE = SynchedEntityData
            .defineId(ElementalBossEntity.class, EntityDataSerializers.FLOAT);

    private final ElementalBossCore core;

    /** Creates a persistent boss with the registered element's size, health and bar color. */
    protected ElementalBossEntity(EntityType<? extends ElementalBossEntity> type, Level level, Element element) {
        super(type, level);
        core = new ElementalBossCore(this, element, DATA_SIZE);
        core.initialize();
    }

    /** The sheep's movement speed, which the bosses had on the sheep base; maximum health follows the config. */
    public static AttributeSupplier.Builder createBossAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 200.0D).add(Attributes.MOVEMENT_SPEED, 0.23D);
    }

    @Override
    public ElementalBossCore bossCore() {
        return core;
    }

    @Override
    public float getSizeMultiplier() {
        return entityData.get(DATA_SIZE);
    }

    @Override
    public boolean isCombatReady() {
        return true;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_SIZE, 1.0F);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return super.getDimensions(pose).scale(getSizeMultiplier());
    }

    /** Rebuilds collision bounds and eye height on both sides after a size update. */
    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_SIZE.equals(key)) {
            refreshDimensions();
        }
    }

    @Override
    public void heal(float amount) {
        super.heal(amount / core.healthScale());
    }

    @Override
    protected void actuallyHurt(DamageSource source, float amount) {
        super.actuallyHurt(source, amount / core.healthScale());
    }

    @Override
    public void tick() {
        super.tick();
        if (!level.isClientSide) {
            core.tickServer();
        }
    }

    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        core.addedToWorld();
    }

    @Override
    public void onRemovedFromWorld() {
        super.onRemovedFromWorld();
        core.removedFromWorld();
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        core.removed();
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    /** Covers items, equipment, and experience together, including custom loot NBT. */
    @Override
    protected void dropAllDeathLoot(DamageSource source) {
    }

    /** The sheep's interval, kept with its sounds. */
    @Override
    public int getAmbientSoundInterval() {
        return 120;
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
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.SHEEP_STEP, 0.15F, 1.0F);
    }
}
