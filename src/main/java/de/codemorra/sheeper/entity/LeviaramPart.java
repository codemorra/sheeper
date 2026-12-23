package de.codemorra.sheeper.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraftforge.entity.PartEntity;

/**
 * One segment of Leviaram's tail. It has no collision and is never saved or sent: each side places it on its own tail
 * chain. A hit on it damages the boss as a whole, under the same rules as a hit on the main body; hits on the last
 * attached segment sever it.
 */
public final class LeviaramPart extends PartEntity<LeviaramEntity> {
    private final int index;
    private EntityDimensions size;
    private boolean shown;

    LeviaramPart(LeviaramEntity boss, int index, float width) {
        super(boss);
        this.index = index;
        size = EntityDimensions.scalable(width, width);
        noPhysics = true;
        refreshDimensions();
    }

    /** @return the segment's place from the waist, 0 for the first segment */
    public int index() {
        return index;
    }

    /** @return the segment's drawn width at size 1; the hitbox may be larger */
    public double modelWidth() {
        return LeviaramTail.width(index);
    }

    /** @return the segment's drawn depth at size 1; the hitbox may be larger */
    public double modelDepth() {
        return LeviaramTail.depth(index);
    }

    /** @return the segment's length along the tail at size 1 */
    public static double modelLength() {
        return LeviaramTail.LENGTH;
    }

    /**
     * @return whether the segment is drawn: it is attached, lies in open water and the boss is not a bubble cloud
     */
    public boolean isShown() {
        return shown;
    }

    void setShown(boolean shown) {
        this.shown = shown;
    }

    /** Changes the cube hitbox's edge length when the boss's size changes. */
    void resize(float width) {
        if (size.width != width) {
            size = EntityDimensions.scalable(width, width);
            refreshDimensions();
        }
    }

    @Override
    public boolean isPickable() {
        return shown && getParent().isAlive();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return isPickable() && !isInvulnerableTo(source) && getParent().hurt(this, source, amount);
    }

    @Override
    public boolean ignoreExplosion() {
        return !isPickable();
    }

    @Override
    public boolean is(Entity entity) {
        return this == entity || getParent() == entity;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return size;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
