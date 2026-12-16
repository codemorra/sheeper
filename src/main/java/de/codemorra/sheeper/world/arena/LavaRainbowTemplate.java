package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.block.ArenaBarrierBlock;
import de.codemorra.sheeper.block.RainbowGeyserBlock;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The lava arena's rainbow layout: the mountains' caldera built of arena wool and its slabs, stairs and walls. Floor,
 * mountains, bridges, the stairway with its railing and the portal hall lie in large colour patches, rock formations
 * and stalagmites in stacked rainbow bands from their foot; the floor's bumps and dips are wool slabs as in the
 * mountains. Lava, lavafalls, magma, the portal and its white barrier stay; the geysers are wool vents steaming in
 * colours. There are no plants, and the whole arena lies in the rainbow layouts' biome.
 */
final class LavaRainbowTemplate extends LavaArenaTemplate {
    /** Blocks per band of a rock formation. */
    private static final int FORMATION_BAND = 2;

    LavaRainbowTemplate(int area, LavaTerrain terrain, long seed) {
        super(LavaArenaVariant.RAINBOW, area, terrain, seed);
    }

    @Override
    protected Block portalFrame(int x, int y, int z) {
        return rainbowWool(x, y, z);
    }

    @Override
    protected ArenaBarrierBlock.Element barrierElement() {
        return ArenaBarrierBlock.Element.RAINBOW;
    }

    @Override
    protected Block stairs(int x, int y, int z) {
        return ModBlocks.getArenaWoolStairs(rainbowColor(x, y, z));
    }

    @Override
    protected Block railingWall(int x, int y, int z) {
        return ModBlocks.getArenaWoolWall(rainbowColor(x, y, z));
    }

    @Override
    protected Block fallRoof(int x, int y, int z) {
        return rainbowWool(x, y, z);
    }

    @Override
    public ResourceKey<Biome> biomeAt(int x, int y, int z) {
        return ArenaBiomes.LAVA_RAINBOW;
    }

    /** The floor's bumps as wool slabs and the stalagmites as rainbow-banded wool posts; no plants. */
    @Override
    protected BlockState decoration(int x, int y, int z, int ground) {
        LavaArenaDecor decor = layout.decor();
        if (layout.entranceAt(x, z) == LavaArenaEntrance.CAVE) {
            return null;
        }
        int up = y - ground;
        return switch (decor.coverAt(x, z)) {
            case LavaArenaDecor.BUMP -> up == 1 ? ModBlocks.getArenaWoolSlab(rainbowColor(x, y, z)).defaultBlockState()
                    : null;
            case LavaArenaDecor.STALAGMITE -> up >= 1 && up <= decor.stalagmiteHeight(x, z)
                    ? ArenaColors.wool(ArenaColors.band(up - 1, 1)).defaultBlockState()
                    : null;
            default -> null;
        };
    }

    @Override
    protected Block mountainRock(int x, int y, int z) {
        return rainbowWool(x, y, z);
    }

    @Override
    protected BlockState caveAir(int x, int y, int z) {
        return hallAir(PortalHallStyle.RAINBOW, x, y, z);
    }

    /** Returns the block as the mountains place it, with each geyser a wool vent in its patch's colour. */
    @Override
    public BlockState blockAt(int x, int y, int z) {
        BlockState state = super.blockAt(x, y, z);
        if (!state.is(ModBlocks.GEYSER.get())) {
            return state;
        }
        return ModBlocks.RAINBOW_GEYSER.get().defaultBlockState().setValue(RainbowGeyserBlock.COLOR,
                rainbowColor(x, y, z));
    }

    @Override
    protected Block solid(int x, int y, int z, int ground) {
        byte entrance = layout.entranceAt(x, z);
        if (entrance == LavaArenaEntrance.CAVE || entrance == LavaArenaEntrance.CAVE_ROCK) {
            Block hall = hallRock(PortalHallStyle.RAINBOW, x, y, z);
            return hall != null ? hall : rainbowWool(x, y, z);
        }
        LavaArenaRocks rocks = layout.rocks();
        if (entrance == LavaArenaEntrance.OPEN && rocks.isBase(x, z) && y > rocks.footingAt(x, z)) {
            return ArenaColors.wool(ArenaColors.band(y - rocks.footingAt(x, z) - 1, FORMATION_BAND));
        }
        LavaArenaDecor decor = layout.decor();
        if (entrance == LavaArenaEntrance.OPEN || entrance == LavaArenaEntrance.APRON) {
            if (layout.mountainDepth(x, z) > 0) {
                return decor.isGlowCrack(x, y, z) ? Blocks.MAGMA_BLOCK : rainbowWool(x, y, z);
            }
            if (y == ground && !layout.isLava(x, z)) {
                if (layout.isMagma(x, z)) {
                    return Blocks.MAGMA_BLOCK;
                }
                switch (decor.floorAt(x, z)) {
                    case LavaArenaDecor.GEYSER:
                        return ModBlocks.GEYSER.get();
                    case LavaArenaDecor.DIP:
                        // A bottom slab sinks the top face by half a block, as in the mountains.
                        return ModBlocks.getArenaWoolSlab(rainbowColor(x, y, z));
                    default:
                        break;
                }
            }
        }
        return rainbowWool(x, y, z);
    }
}
