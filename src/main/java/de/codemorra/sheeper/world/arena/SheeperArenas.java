package de.codemorra.sheeper.world.arena;

import java.util.Objects;

import javax.annotation.Nullable;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/** Dimension and fixed arena placements available in the prototype. */
public final class SheeperArenas {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registry.DIMENSION_REGISTRY,
            ResourceLocations.create(SheeperMod.MODID, "arenas"));
    static final BlockPos LAVA_CENTER = new BlockPos(512, 96, 512);
    private static final BlockPos LEGACY_ORIGIN = new BlockPos(0, 96, 0);
    private static final ArenaPlacement LEGACY_LAVA = new ArenaPlacement(new LegacyLavaArenaTemplate(), LEGACY_ORIGIN);

    private SheeperArenas() {
    }

    /** Resolves the local atmosphere for a camera position in the arena dimension. */
    public static ArenaAtmosphere atmosphereAt(BlockPos pos) {
        return LEGACY_LAVA.atmosphereAt(pos);
    }

    /** Returns the shared placement, taking the configured area on first use in a fresh world. */
    public static ArenaPlacement lava(ServerLevel level) {
        ArenaPlacement existing = existingLava(level);
        if (existing != null) {
            return existing;
        }
        LavaPrototypeData data = LavaPrototypeData.get(level);
        data.select(level, LavaSheeperConfig.LAVA_TARGET_AREA.get(), level.getSeed());
        return Objects.requireNonNull(data.placement());
    }

    /** Selects reproducible test inputs before the first build in a fresh world. */
    public static boolean selectLava(ServerLevel level, int area, long seed) {
        return ArenaSizeLimits.allows(area) && !hasLegacyLava(level)
                && LavaPrototypeData.get(level).select(level, area, seed);
    }

    /** Returns the placement already selected for this world, including the original prototype. */
    @Nullable
    public static ArenaPlacement existingLava(ServerLevel level) {
        ArenaPlacement selected = LavaPrototypeData.get(level).placement();
        return selected != null ? selected : hasLegacyLava(level) ? LEGACY_LAVA : null;
    }

    /** Includes the conservative client footprint until instanced bounds can be synchronized. */
    public static boolean protectsLavaPosition(Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel) {
            ArenaPlacement placement = existingLava(serverLevel);
            return placement != null && placement.contains(pos);
        }
        return isNearLavaPrototype(pos);
    }

    static boolean isNearLavaPrototype(BlockPos pos) {
        return LEGACY_LAVA.contains(pos) || (pos.getY() >= LAVA_CENTER.getY()
                && pos.getY() < LAVA_CENTER.getY() + LavaArenaTemplate.HEIGHT
                && Math.abs(pos.getX() - LAVA_CENTER.getX()) <= ArenaShape.MAX_HALF_SPAN
                && Math.abs(pos.getZ() - LAVA_CENTER.getZ()) <= ArenaShape.MAX_HALF_SPAN);
    }

    private static boolean hasLegacyLava(ServerLevel level) {
        return level.getBlockState(LEGACY_ORIGIN.below()).is(Blocks.BEDROCK);
    }
}
