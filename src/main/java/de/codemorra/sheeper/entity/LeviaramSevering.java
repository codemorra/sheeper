package de.codemorra.sheeper.entity;

import javax.annotation.Nullable;

import de.codemorra.sheeper.config.WaterSheeperConfig;
import net.minecraft.world.damagesource.DamageSource;

/**
 * Counts the damage that severs Leviaram's tail: only hits on the last attached segment count, as the share of the
 * boss's maximum health they actually removed. That share stays the same above Minecraft's health limit, where real
 * health and real maximum both stand for more health points. Server only; the counted progress lives in the boss's
 * synced data.
 */
final class LeviaramSevering {
    private final LeviaramEntity boss;
    // The explosion of the current hits: it hits the main body and several segments in one go but counts once.
    @Nullable
    private DamageSource explosion;
    private float explosionRemoved;
    private float explosionCounted;
    private boolean explosionReachedLast;

    LeviaramSevering(LeviaramEntity boss) {
        this.boss = boss;
    }

    /**
     * Records a hit on the boss, also one that its damage immunity rejected.
     *
     * @param part the tail segment hit, or null for the main body
     * @param source the hit's damage source
     * @param removedShare the share of maximum health the hit removed, from 0 to 1
     */
    void record(@Nullable LeviaramPart part, DamageSource source, float removedShare) {
        int last = boss.getLastAttachedSegment();
        boolean onLast = part != null && part.index() == last;
        float counted;
        if (source.isExplosion()) {
            if (source != explosion) {
                explosion = source;
                explosionRemoved = 0;
                explosionCounted = 0;
                explosionReachedLast = false;
            }
            explosionRemoved += removedShare;
            explosionReachedLast |= onLast;
            if (!explosionReachedLast) {
                return;
            }
            // Everything the explosion removed counts once it reached the last segment, whichever part it hit first.
            counted = explosionRemoved - explosionCounted;
            explosionCounted = explosionRemoved;
        } else if (onLast) {
            counted = removedShare;
        } else {
            return;
        }
        if (counted <= 0 || last < 0 || !boss.isAlive()) {
            return;
        }
        float progress = boss.getSeverProgress() + counted;
        if (progress >= WaterSheeperConfig.WATER_SEVER_THRESHOLD.get() / 100) {
            boss.severLastSegment();
        } else {
            boss.setSeverProgress(progress);
        }
    }
}
