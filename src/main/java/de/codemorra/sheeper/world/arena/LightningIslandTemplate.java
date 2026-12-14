package de.codemorra.sheeper.world.arena;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The materials of the lightning arena's island layout on the shared {@link BasinArenaTemplate}: an island alone in
 * the open sea that fades into fog, without the lava island's mountains and the islands around it. Its grassy floor
 * lies on the three {@link ValleyTerraces levels} of the forest valley and sinks to sandy beaches at the sea's level;
 * the sea lies shallow in front of the beaches and deepens further out. The portal cave opens at floor level in a rock
 * headland of stone and andesite on the shore, with moss and grass on top, that drops in a cliff to the sea.
 */
final class LightningIslandTemplate extends LightningBasinTemplate {
    private static final Block[] ROCK = { Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.ANDESITE,
            Blocks.ANDESITE };
    /** The headland's surface: its rock with some moss. */
    private static final Block[] HEADLAND = { Blocks.STONE, Blocks.STONE, Blocks.STONE, Blocks.ANDESITE,
            Blocks.ANDESITE, Blocks.MOSSY_COBBLESTONE, Blocks.MOSS_BLOCK };

    /**
     * @param area the interior's target area
     * @param seed the arena seed
     */
    LightningIslandTemplate(int area, long seed) {
        // Water on the island follows with its own rules.
        super(LightningArenaVariant.ISLAND.templateId(), new LavaArenaLayout(LavaArenaVariant.ISLAND, area,
                new LavaTerrain(CLEARING_PERCENT, 0, true, true, false, 0),
                LightningArenaVariant.ISLAND.generationSeed(seed), BasinFeatures.OPEN_ISLAND));
    }

    @Override
    protected Block mountainRock(int x, int y, int z) {
        return pick(ROCK, layout.hash(x ^ (y << 20), z, 20));
    }

    @Override
    protected Block fallRoof(int x, int y, int z) {
        return mountainRock(x, y, z);
    }

    @Override
    protected Block solid(int x, int y, int z, int ground) {
        long roll = layout.hash(x ^ (y << 20), z, 20);
        if (layout.isLava(x, z)) {
            // The sea's sandy bed.
            return y >= ground - 2 ? Blocks.SAND : Blocks.STONE;
        }
        Block caveRock = caveRock(x, y, z, roll);
        if (caveRock != null) {
            return caveRock;
        }
        byte entrance = layout.entranceAt(x, z);
        if (layout.isCaveHill(x, z) || entrance == LavaArenaEntrance.CAVE || entrance == LavaArenaEntrance.CAVE_ROCK) {
            // The headland's rock: grass holds only on its level spots.
            if (y >= ground - 1 && isGentle(x, z, ground)) {
                return y == ground ? Blocks.GRASS_BLOCK : Blocks.DIRT;
            }
            return y == ground ? pick(HEADLAND, roll) : mountainRock(x, y, z);
        }
        if (layout.mountainDepth(x, z) > 0 || ground < LavaArenaLayout.FLOOR) {
            // The beach, from the lowest level down to the sea.
            return y >= ground - 2 ? Blocks.SAND : y >= ground - 4 ? Blocks.SANDSTONE : Blocks.STONE;
        }
        return y == ground ? Blocks.GRASS_BLOCK : soil(y, ground);
    }

    /** No decoration yet: trees, the stone circle and the island's plants follow. */
    @Override
    protected BlockState decoration(int x, int y, int z, int ground) {
        return null;
    }
}
