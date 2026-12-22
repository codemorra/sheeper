package de.codemorra.sheeper.entity;

import de.codemorra.sheeper.config.LightningSheeperConfig;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.BossEvent;
import net.minecraft.world.item.DyeColor;

/**
 * An elemental boss, whatever body it has. Shared rules such as the arena encounter's health use this type; the
 * boss's state shared by all elements lies in its {@link ElementalBossCore}. The health methods are implemented by
 * the boss's living entity.
 */
public interface ElementalBoss {
    /** Element identity is fixed by the registered entity type. */
    enum Element {
        LIGHTNING(BossEvent.BossBarColor.YELLOW, DyeColor.GRAY, ParticleTypes.ELECTRIC_SPARK),
        WATER(BossEvent.BossBarColor.BLUE, DyeColor.CYAN, ParticleTypes.DRIPPING_WATER);

        final BossEvent.BossBarColor barColor;
        final DyeColor woolColor;
        final ParticleOptions particle;

        Element(BossEvent.BossBarColor barColor, DyeColor woolColor, ParticleOptions particle) {
            this.barColor = barColor;
            this.woolColor = woolColor;
            this.particle = particle;
        }

        float configuredSize() {
            return switch (this) {
                case LIGHTNING -> LightningSheeperConfig.LIGHTNING_SIZE.get().floatValue();
                case WATER -> WaterSheeperConfig.WATER_SIZE.get().floatValue();
            };
        }

        double configuredMaxHealth() {
            return switch (this) {
                case LIGHTNING -> LightningSheeperConfig.LIGHTNING_MAX_HEALTH.get();
                case WATER -> WaterSheeperConfig.WATER_MAX_HEALTH.get();
            };
        }
    }

    /** @return the shared boss state, available once the entity is constructed */
    ElementalBossCore bossCore();

    default Element getElement() {
        return bossCore().element();
    }

    /** @return the synced scale of the hitbox and the rendered body */
    float getSizeMultiplier();

    /** Element-specific preparation may postpone combat until its arena is ready. */
    boolean isCombatReady();

    /**
     * @return the configured maximum, optionally adjusted by an element's encounter rules; may exceed Minecraft's
     *         health limit
     */
    default double getConfiguredMaxHealth() {
        return getElement().configuredMaxHealth();
    }

    /**
     * Lets an arena boss update its bar's audience independently of entity tracking, through
     * {@link ElementalBossCore#updateArenaBossBarViewers}. Called every server level tick while the boss is loaded.
     */
    default void updateBossBarViewers() {
    }

    float getHealth();

    float getMaxHealth();

    void heal(float amount);
}
