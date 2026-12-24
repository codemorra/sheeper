package de.codemorra.sheeper.world.arena;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;

/**
 * The vortex in the middle of a water arena that announces its boss: it stands there from the first Water Sheeper of
 * the {@link ArenaPreRound} that is gone and grows with every further one. Clients only draw it, it pulls nobody.
 *
 * @param x the vortex's axis
 * @param z the vortex's axis
 * @param surface the y of the water's surface, which the full-grown vortex almost reaches
 * @param bottom the y of the deepest floor where the fight takes place, below which the vortex never reaches
 * @param growth from 0 with the first one gone to 1 once only the last one is left
 * @param swollen whether the boss is appearing in it; the vortex then is many times stronger, and bursts at its end
 */
public record ArenaVortex(double x, double z, double surface, double bottom, float growth,
        boolean swollen) {
    @Nullable
    private static ArenaVortex client;

    /** @throws IllegalArgumentException if a value is not finite, the water has no depth or the growth lies outside 0 to 1 */
    public ArenaVortex {
        if (!Double.isFinite(x) || !Double.isFinite(z) || !Double.isFinite(surface) || !Double.isFinite(bottom)
                || surface <= bottom || !(growth >= 0 && growth <= 1)) {
            throw new IllegalArgumentException("Invalid vortex: " + x + ", " + z + ", " + surface + ", " + bottom + ", "
                    + growth);
        }
    }

    /** Returns the vortex of a water arena's running round, or null while none of its mobs is gone. */
    @Nullable
    static ArenaVortex of(ArenaPlacement placement, ArenaPreRound round) {
        return round.gone() == 0 ? null : create(placement, growth(round.gone(), round.total()), false);
    }

    /** Returns the vortex in which a water arena's boss appears; null for an arena of another element. */
    @Nullable
    static ArenaVortex swollen(ArenaPlacement placement) {
        return create(placement, 1, true);
    }

    @Nullable
    private static ArenaVortex create(ArenaPlacement placement, float growth, boolean swollen) {
        if (!(placement.template() instanceof WaterArenaTemplate template)) {
            return null;
        }
        BlockPos center = placement.origin().offset(template.center());
        return new ArenaVortex(center.getX() + 0.5, center.getZ() + 0.5,
                placement.origin().getY() + template.surface() + 1,
                placement.origin().getY() + template.lowestWater(), growth, swollen);
    }

    /** Returns the growth, which is complete before the last mob is gone. */
    static float growth(int gone, int total) {
        return total <= 2 ? 1 : Math.min(1, (gone - 1F) / (total - 2));
    }

    /** Stores the vortex of the arena around the local player; null outside every arena or without one. */
    public static void receive(@Nullable ArenaVortex vortex) {
        client = vortex;
    }

    /** Returns the vortex of the arena around the local player, or null. */
    @Nullable
    public static ArenaVortex client() {
        return client;
    }
}
