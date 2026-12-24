package de.codemorra.sheeper.block;

import de.codemorra.sheeper.client.AirVentBubbles;
import de.codemorra.sheeper.client.WaterArenaSight;
import de.codemorra.sheeper.registry.ModBlockEntities;
import de.codemorra.sheeper.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/**
 * Draws an air vent's column of rising bubbles on the client, in the colours of the arena's layout: from the
 * floor above the buried vent up through the water. It keeps no state worth saving; the column is measured again now
 * and then, as nothing in an arena changes it.
 */
public final class AirVentBlockEntity extends BlockEntity {
    /** The floor and the water above the vent are searched this many blocks up, again after this many ticks. */
    private static final int MAX_REACH = 96;
    private static final int MEASURE_INTERVAL = 40;

    /** The y of the column's lowest water block and its height; no column while the height is 0. */
    private int columnBottom;
    private int columnHeight;
    private int untilMeasure;
    /**
     * The column is drawn while a player is as close to any part of it as the water arena's fog lets players see:
     * farther in the water void, whose view reaches the render distance. Measured with the column.
     */
    private double visibleDistance = WaterArenaSight.SIGHT;
    /** The share of the bubbles that the player's particle setting leaves; read when the column is measured. */
    private float bubbleShare = 1;

    public AirVentBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AIR_VENT.get(), pos, state);
    }

    static void clientTick(Level level, BlockPos pos, BlockState state, AirVentBlockEntity vent) {
        vent.tickClient(level, pos);
    }

    private void tickClient(Level level, BlockPos pos) {
        if (--untilMeasure <= 0) {
            untilMeasure = MEASURE_INTERVAL;
            measure(level, pos);
            visibleDistance = DistExecutor.unsafeCallWhenOn(Dist.CLIENT,
                    () -> () -> WaterArenaSight.sightAt(level, pos));
            bubbleShare = DistExecutor.unsafeCallWhenOn(Dist.CLIENT, () -> AirVentBubbles::share);
        }
        double x = pos.getX() + 0.5;
        double z = pos.getZ() + 0.5;
        if (columnHeight == 0 || !isSeen(level, x, z)) {
            return;
        }
        RandomSource random = level.getRandom();
        // Forced past the 32 blocks beyond which the game drops ordinary particles, so only the fog hides them. Forced
        // ones also ignore the particle setting, so its share is applied here.
        for (int i = 0; i < 2; i++) {
            if (random.nextFloat() < bubbleShare) {
                level.addParticle(ModParticles.ARENA_BUBBLE_COLUMN.get(), true,
                        x + (random.nextDouble() - 0.5) * 0.6, columnBottom + random.nextDouble() * columnHeight,
                        z + (random.nextDouble() - 0.5) * 0.6, 0, 0.04, 0);
            }
        }
        if (random.nextFloat() < bubbleShare) {
            level.addParticle(ModParticles.ARENA_BUBBLE.get(), true, x + (random.nextDouble() - 0.5) * 0.4,
                    columnBottom + 0.05, z + (random.nextDouble() - 0.5) * 0.4, 0, 0.1, 0);
        }
        if (random.nextInt(200) == 0) {
            level.playLocalSound(x, columnBottom + 0.5, z, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT,
                    SoundSource.BLOCKS, 0.6F, 0.9F + random.nextFloat() * 0.2F, false);
        }
    }

    /** Returns whether a player is within sight of any part of the column. */
    private boolean isSeen(Level level, double x, double z) {
        for (Player player : level.players()) {
            double dy = Math.max(0, Math.max(columnBottom - player.getEyeY(),
                    player.getEyeY() - (columnBottom + columnHeight)));
            double dx = player.getX() - x;
            double dz = player.getZ() - z;
            if (dx * dx + dy * dy + dz * dz <= visibleDistance * visibleDistance) {
                return true;
            }
        }
        return false;
    }

    /** Finds the first water above the vent, which lies on the floor, and how far the water reaches up from there. */
    private void measure(Level level, BlockPos pos) {
        columnHeight = 0;
        int up = 1;
        while (up < MAX_REACH && !level.getFluidState(pos.above(up)).is(FluidTags.WATER)) {
            up++;
        }
        columnBottom = pos.getY() + up;
        while (up < MAX_REACH && level.getFluidState(pos.above(up)).is(FluidTags.WATER)) {
            columnHeight++;
            up++;
        }
    }
}
