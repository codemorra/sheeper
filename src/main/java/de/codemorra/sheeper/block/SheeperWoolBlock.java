package de.codemorra.sheeper.block;

import de.codemorra.sheeper.entity.PrimedSheeperWool;
import de.codemorra.sheeper.registry.ModSounds;
import de.codemorra.sheeper.util.SheeperWoolMining;
import de.codemorra.sheeper.world.arena.ArenaPortals;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.common.ToolActions;
import javax.annotation.Nullable;

/**
 * Shared block type for all Sheeper wool colors.
 * Each color receives the properties of its matching vanilla wool block.
 * Block instances are shared by all placed blocks of the same registered type.
 */
public class SheeperWoolBlock extends TntBlock {
    // Color belongs to the registered variant; fuse state belongs to each primed
    // entity.
    private final DyeColor color;

    public SheeperWoolBlock(
            BlockBehaviour.Properties properties, DyeColor color) {
        super(properties);
        this.color = color;
    }

    public DyeColor getColor() {
        return color;
    }

    /**
     * Replaces the inherited TNT spawn with color-preserving primed wool.
     * The calling ignition path handles removal of the placed block.
     * The frame of an active portal never ignites.
     */
    @Override
    public void onCaughtFire(
            BlockState state, Level level, BlockPos pos,
            @Nullable Direction face, @Nullable LivingEntity igniter) {
        if (level.isClientSide || ArenaPortals.isFrameBlock(level, pos)) {
            return;
        }

        PrimedSheeperWool primed = new PrimedSheeperWool(level, pos, color, igniter);

        level.addFreshEntity(primed);
        level.playSound(
                null, primed.getX(), primed.getY(), primed.getZ(),
                ModSounds.WARNING_FUSE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        level.gameEvent(igniter, GameEvent.PRIME_FUSE, pos);
    }

    /**
     * Preserves the wool color when an explosion primes this block.
     * Uses the same shortened random fuse as vanilla TNT chain reactions.
     */
    @Override
    public void wasExploded(Level level, BlockPos pos, Explosion explosion) {
        if (level.isClientSide) {
            return;
        }

        PrimedSheeperWool primed = new PrimedSheeperWool(
                level, pos, color, explosion.getSourceMob());

        int fuse = primed.getFuse();
        // Configured fuses may be shorter than vanilla's; nextInt must stay positive.
        primed.setFuse(Math.max(1, level.random.nextInt(Math.max(1, fuse / 4)) + fuse / 8));

        level.addFreshEntity(primed);
    }

    /**
     * Keeps the frame of an active portal from being lit by hand, which the inherited TNT
     * behavior would do with flint and steel or a fire charge.
     */
    @Override
    public InteractionResult use(
            BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (ArenaPortals.isFrameBlock(level, pos)) {
            return InteractionResult.PASS;
        }
        return super.use(state, level, pos, player, hand, hit);
    }

    /**
     * Keeps the frame of an active portal from being lit by a burning projectile.
     */
    @Override
    public void onProjectileHit(
            Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
        if (!ArenaPortals.isFrameBlock(level, hit.getBlockPos())) {
            super.onProjectileHit(level, state, hit, projectile);
        }
    }

    /**
     * Keeps the frame of an active portal from being lit by redstone power.
     */
    @Override
    public void neighborChanged(
            BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos,
            boolean isMoving) {
        if (!ArenaPortals.isFrameBlock(level, pos)) {
            super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        }
    }

    /**
     * Matches the flammability of vanilla wool, except in the frame of an active portal.
     */
    @Override
    public int getFlammability(
            BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return ArenaPortals.isFrameBlock(level, pos) ? 0 : 60;
    }

    /**
     * Matches the fire spread speed of vanilla wool, except in the frame of an active portal.
     */
    @Override
    public int getFireSpreadSpeed(
            BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return ArenaPortals.isFrameBlock(level, pos) ? 0 : 30;
    }

    /**
     * Harvests safely with shears; other tools cause a small blast without drops
     * or surrounding block destruction. The block has already been removed.
     * Minecraft supplies a tool snapshot from before durability loss, so a
     * breaking pair of shears still counts as safe. Creative mining skips this
     * path.
     * In the frame of an active portal, shears take down and drop the whole frame,
     * while other tools let the whole portal explode as in its collapse.
     */
    @Override
    public void playerDestroy(
            Level level, Player player, BlockPos pos, BlockState state,
            @Nullable BlockEntity blockEntity, ItemStack tool) {
        if (level.isClientSide) {
            return;
        }

        boolean sheared = tool.canPerformAction(ToolActions.SHEARS_DIG);
        if (sheared) {
            super.playerDestroy(level, player, pos, state, blockEntity, tool);
        }
        boolean portalFrame = level instanceof ServerLevel overworld
                && ArenaPortals.deactivateByMining(overworld, pos, player, tool, sheared);
        if (sheared) {
            return;
        }
        if (portalFrame) {
            SheeperWoolMining.countHarvest(player, this);
        } else {
            SheeperWoolMining.unsafeHarvest(level, player, pos, this);
        }
    }
}
