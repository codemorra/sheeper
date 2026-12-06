package de.codemorra.sheeper.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Ambient particles and sounds of arena portals. They only run on the client, where the level
 * methods used here take effect; the server ignores them.
 */
final class ArenaPortalEffects {
    private static final int DRIP_ODDS = 8;
    private static final int SMOKE_ODDS = 40;
    private static final int SPLASH_ODDS = 30;
    private static final int BUBBLE_SOUND_ODDS = 120;

    private ArenaPortalEffects() {
    }

    /** Spawns the lava effects; later elements get their own once the block distinguishes them. */
    static void animate(BlockState state, Level level, BlockPos pos, RandomSource random) {
        boolean alongX = state.getValue(ArenaPortalBlock.AXIS) == Direction.Axis.X;
        double x = pos.getX() + (alongX ? random.nextDouble() : 0.5D);
        double z = pos.getZ() + (alongX ? 0.5D : random.nextDouble());
        boolean topEdge = !level.getBlockState(pos.above()).is(state.getBlock());
        if (topEdge && random.nextInt(DRIP_ODDS) == 0) {
            level.addParticle(ParticleTypes.DRIPPING_LAVA, x, pos.getY() + 0.95D, z, 0.0D, 0.0D, 0.0D);
        }
        if (topEdge && random.nextInt(SMOKE_ODDS) == 0) {
            level.addParticle(ParticleTypes.LARGE_SMOKE, x, pos.getY() + 1.0D, z, 0.0D, 0.03D, 0.0D);
        }
        if (random.nextInt(SPLASH_ODDS) == 0) {
            double y = pos.getY() + random.nextDouble();
            level.addParticle(ParticleTypes.LAVA, x, y, z, 0.0D, 0.0D, 0.0D);
            level.playLocalSound(x, y, z, SoundEvents.LAVA_POP, SoundSource.BLOCKS,
                    0.2F + random.nextFloat() * 0.2F, 0.6F + random.nextFloat() * 0.3F, false);
        }
        if (random.nextInt(BUBBLE_SOUND_ODDS) == 0) {
            level.playLocalSound(x, pos.getY() + 0.5D, z, SoundEvents.LAVA_AMBIENT, SoundSource.BLOCKS,
                    0.3F + random.nextFloat() * 0.2F, 0.8F + random.nextFloat() * 0.3F, false);
        }
    }
}
