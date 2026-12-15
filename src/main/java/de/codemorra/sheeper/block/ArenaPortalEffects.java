package de.codemorra.sheeper.block;

import de.codemorra.sheeper.registry.ModSounds;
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
    private static final int SPARK_ODDS = 3;
    private static final int FLASH_ODDS = 400;
    private static final int CRACKLE_ODDS = 90;
    private static final int BUBBLE_ODDS = 4;
    private static final int WATER_SPLASH_ODDS = 12;
    private static final int WATER_SOUND_ODDS = 100;

    private ArenaPortalEffects() {
    }

    /** Spawns the effects of the portal's element. */
    static void animate(BlockState state, Level level, BlockPos pos, RandomSource random) {
        boolean alongX = state.getValue(ArenaPortalBlock.AXIS) == Direction.Axis.X;
        double x = pos.getX() + (alongX ? random.nextDouble() : 0.5D);
        double z = pos.getZ() + (alongX ? 0.5D : random.nextDouble());
        switch (state.getValue(ArenaPortalBlock.TYPE)) {
            case LAVA -> animateLava(state, level, pos, random, x, z);
            case LIGHTNING -> animateLightning(level, pos, random, x, z);
            case WATER -> animateWater(state, level, pos, random, x, z);
        }
    }

    private static void animateLava(BlockState state, Level level, BlockPos pos, RandomSource random, double x,
            double z) {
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

    /** Sparks jumping off the storm surface, a rare bright flash and a quiet electric crackle. */
    private static void animateLightning(Level level, BlockPos pos, RandomSource random, double x, double z) {
        double y = pos.getY() + random.nextDouble();
        if (random.nextInt(SPARK_ODDS) == 0) {
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y, z, (random.nextDouble() - 0.5D) * 0.3D,
                    (random.nextDouble() - 0.5D) * 0.3D, (random.nextDouble() - 0.5D) * 0.3D);
        }
        if (random.nextInt(FLASH_ODDS) == 0) {
            level.addParticle(ParticleTypes.FLASH, x, y, z, 0.0D, 0.0D, 0.0D);
        }
        if (random.nextInt(CRACKLE_ODDS) == 0) {
            level.playLocalSound(x, y, z, ModSounds.LIGHTNING_FAN_CRACKLE.get(), SoundSource.BLOCKS,
                    0.15F + random.nextFloat() * 0.1F, 1.2F + random.nextFloat() * 0.4F, false);
        }
    }

    /** Bubbles popping off the surface, drips from its top edge, small splashes and a quiet bubbling. */
    private static void animateWater(BlockState state, Level level, BlockPos pos, RandomSource random, double x,
            double z) {
        double y = pos.getY() + random.nextDouble();
        if (random.nextInt(BUBBLE_ODDS) == 0) {
            // Vanilla's rising bubble dies outside water, so the surface shows bubbles popping instead.
            level.addParticle(ParticleTypes.BUBBLE_POP, x, y, z, 0.0D, 0.04D, 0.0D);
        }
        boolean topEdge = !level.getBlockState(pos.above()).is(state.getBlock());
        if (topEdge && random.nextInt(DRIP_ODDS) == 0) {
            level.addParticle(ParticleTypes.DRIPPING_WATER, x, pos.getY() + 0.95D, z, 0.0D, 0.0D, 0.0D);
        }
        if (random.nextInt(WATER_SPLASH_ODDS) == 0) {
            level.addParticle(ParticleTypes.SPLASH, x, y, z, 0.0D, 0.0D, 0.0D);
        }
        if (random.nextInt(WATER_SOUND_ODDS) == 0) {
            level.playLocalSound(x, y, z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS,
                    0.3F + random.nextFloat() * 0.2F, 0.8F + random.nextFloat() * 0.3F, false);
        }
    }
}
