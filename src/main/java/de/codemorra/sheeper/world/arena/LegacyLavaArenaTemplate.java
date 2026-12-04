package de.codemorra.sheeper.world.arena;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Original prototype terrain, kept for worlds with an existing fixed arena. */
final class LegacyLavaArenaTemplate implements ArenaTemplate {
    private static final int WIDTH = 48;
    private static final int HEIGHT = 24;
    private static final int FLOOR = 4;
    private static final Vec3i SIZE = new Vec3i(WIDTH, HEIGHT, WIDTH);
    private static final BlockPos ARRIVAL = new BlockPos(WIDTH / 2, FLOOR + 1, WIDTH / 2);

    @Override
    public ResourceLocation id() {
        return LavaArenaTemplate.ID;
    }

    @Override
    public Vec3i size() {
        return SIZE;
    }

    @Override
    public BlockPos arrival() {
        return ARRIVAL;
    }

    @Override
    public BlockState blockAt(int x, int y, int z) {
        if (y == 0) {
            return Blocks.BEDROCK.defaultBlockState();
        }
        int edge = Math.min(Math.min(x, WIDTH - 1 - x), Math.min(z, WIDTH - 1 - z));
        if (edge == 0 || y == HEIGHT - 1) {
            return Blocks.BARRIER.defaultBlockState();
        }
        if (Math.abs(x - ARRIVAL.getX()) <= 3 && Math.abs(z - ARRIVAL.getZ()) <= 3) {
            return y <= FLOOR ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState();
        }

        if (insideLake(x, z, 12, 15) || insideLake(x, z, 35, 32)) {
            if (y <= FLOOR - 3) {
                return Blocks.BLACKSTONE.defaultBlockState();
            }
            return y < FLOOR ? Blocks.LAVA.defaultBlockState() : Blocks.AIR.defaultBlockState();
        }

        int ridge = 9 + (int) (3 * Mth.sin(x * 0.25F) + 3 * Mth.sin(z * 0.31F));
        int surface = FLOOR + Math.max(0, ridge - edge * 2);
        if (y > surface) {
            return Blocks.AIR.defaultBlockState();
        }
        if (y == surface && (x * 19 + z * 31 + x * z) % 17 < 3) {
            return Blocks.MAGMA_BLOCK.defaultBlockState();
        }
        return (surface > FLOOR ? Blocks.BASALT : Blocks.BLACKSTONE).defaultBlockState();
    }

    private static boolean insideLake(int x, int z, int centerX, int centerZ) {
        int dx = x - centerX;
        int dz = z - centerZ;
        return dx * dx + dz * dz < 48 + 8 * Mth.sin(x * 0.7F + z * 0.4F);
    }
}
