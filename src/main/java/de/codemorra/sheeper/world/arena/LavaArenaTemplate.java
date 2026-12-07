package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Places the blocks of a {@link LavaArenaLayout}: a volcanic caldera with a crater lake in its mountain range. */
final class LavaArenaTemplate implements ArenaTemplate {
    static final ResourceLocation ID = ResourceLocations.create(SheeperMod.MODID, "lava");
    static final int HEIGHT = LavaArenaLayout.HEIGHT;

    private static final Block[] FLOOR_SURFACE = { Blocks.BASALT, Blocks.BASALT, Blocks.BASALT, Blocks.BASALT,
            Blocks.SMOOTH_BASALT, Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.TUFF };
    private static final Block[] RUBBLE = { Blocks.COBBLED_DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.TUFF,
            Blocks.BLACKSTONE, Blocks.DEEPSLATE };
    private static final Block[] ROCK = { Blocks.DEEPSLATE, Blocks.DEEPSLATE, Blocks.DEEPSLATE, Blocks.DEEPSLATE,
            Blocks.COBBLED_DEEPSLATE, Blocks.BASALT, Blocks.BLACKSTONE };

    private final LavaArenaLayout layout;
    private final Vec3i size;

    LavaArenaTemplate(int area, int craterLakePercent, long seed) {
        layout = new LavaArenaLayout(area, craterLakePercent, seed);
        size = new Vec3i(layout.width(), HEIGHT, layout.width());
    }

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public Vec3i size() {
        return size;
    }

    @Override
    public BlockPos arrival() {
        return new BlockPos(layout.arrivalX(), LavaArenaLayout.PLATFORM_HEIGHT + 1, layout.arrivalZ());
    }

    /** Returns the relative position of the crater's center, which the placement aligns with its grid cell. */
    BlockPos center() {
        return new BlockPos(layout.shape().center(), LavaArenaLayout.FLOOR, layout.shape().center());
    }

    int area() {
        return layout.shape().area();
    }

    @Override
    public boolean containsColumn(int x, int z) {
        return layout.shape().contains(x, z);
    }

    @Override
    public boolean isInsideShell(int x, int z) {
        return layout.shape().isInsideShell(x, z);
    }

    @Override
    public BlockState blockAt(int x, int y, int z) {
        if (!containsColumn(x, z)) {
            return Blocks.AIR.defaultBlockState();
        }
        if (y == 0) {
            return Blocks.BEDROCK.defaultBlockState();
        }
        if (y == HEIGHT - 1) {
            return Blocks.BARRIER.defaultBlockState();
        }
        int ground = layout.groundAt(x, z);
        if (y <= ground) {
            return solid(x, y, z, ground).defaultBlockState();
        }
        if (y <= layout.lavaTopAt(x, z)) {
            return Blocks.LAVA.defaultBlockState();
        }
        return (isInsideShell(x, z) ? Blocks.AIR : Blocks.BARRIER).defaultBlockState();
    }

    private Block solid(int x, int y, int z, int ground) {
        long roll = layout.hash(x ^ (y << 20), z, 20);
        if (layout.isLava(x, z)) {
            return y >= ground - 1 ? Blocks.BLACKSTONE : Blocks.DEEPSLATE;
        }
        if (layout.isPlatform(x, z) && y == ground) {
            return Blocks.POLISHED_BASALT;
        }
        float depth = layout.mountainDepth(x, z);
        if (depth > 0) {
            Block[] palette = depth < LavaArenaLayout.FOOT_WIDTH && y >= ground - 2 ? RUBBLE : ROCK;
            return palette[(int) (roll % palette.length)];
        }
        if (y == ground) {
            if (layout.isMagma(x, z)) {
                return Blocks.MAGMA_BLOCK;
            }
            return layout.isObsidian(x, z) ? Blocks.OBSIDIAN : FLOOR_SURFACE[(int) (roll % FLOOR_SURFACE.length)];
        }
        return y >= ground - 2 ? Blocks.BLACKSTONE : Blocks.DEEPSLATE;
    }
}
