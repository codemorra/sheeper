package de.codemorra.sheeper.block;

import javax.annotation.Nullable;

import com.mojang.math.Vector3f;
import de.codemorra.sheeper.item.ElementalCoreItem;
import de.codemorra.sheeper.menu.ArenaAltarMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;

/**
 * The arena altar: a pedestal three quarters of a block high on which elemental cores are configured. A core lying
 * on it floats above it, turning and glowing in its element's colour; without one, faint sparks swirl into its top.
 * The cores stay with the players working at the altar, so breaking it drops only the altar.
 */
public class ArenaAltarBlock extends BaseEntityBlock {
    /** Height of the altar's top in blocks; the core floats above it. */
    public static final double TOP = 12.0D / 16.0D;
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 3, 16), Block.box(3, 3, 3, 13, 9, 13),
            Block.box(1, 9, 1, 15, 12, 15));

    public ArenaAltarBlock(Properties properties) {
        super(properties);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ArenaAltarBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("deprecation") // Overriding, not calling, the deprecated block method is intended.
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) {
            NetworkHooks.openScreen(serverPlayer, new SimpleMenuProvider((containerId, inventory, user) ->
                    new ArenaAltarMenu(containerId, inventory, ContainerLevelAccess.create(level, pos), pos),
                    Component.translatable("container.sheeper.arena_altar")), pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        ItemStack core = level.getBlockEntity(pos) instanceof ArenaAltarBlockEntity altar ? altar.displayedCore()
                : ItemStack.EMPTY;
        double x = pos.getX() + 0.5D;
        double y = pos.getY() + TOP + 0.45D;
        double z = pos.getZ() + 0.5D;
        // Enchantment glyphs fly from their start offset into the given point, which makes them swirl inwards.
        if (random.nextInt(core.isEmpty() ? 3 : 1) == 0) {
            level.addParticle(ParticleTypes.ENCHANT, x, y, z, random.nextDouble() * 1.6D - 0.8D,
                    random.nextDouble() * 0.6D - 0.1D, random.nextDouble() * 1.6D - 0.8D);
        }
        Vector3f colour = glowColour(core);
        if (colour != null) {
            for (int dust = 0; dust < 2; dust++) {
                double angle = random.nextDouble() * Math.PI * 2.0D;
                double radius = 0.25D + random.nextDouble() * 0.15D;
                level.addParticle(new DustParticleOptions(colour, 0.7F), x + Math.cos(angle) * radius,
                        y + random.nextDouble() * 0.4D - 0.2D, z + Math.sin(angle) * radius, 0.0D, 0.02D, 0.0D);
            }
        }
    }

    /** Returns the glow colour of a core's element, null without a core. */
    @Nullable
    public static Vector3f glowColour(ItemStack core) {
        if (!(core.getItem() instanceof ElementalCoreItem item)) {
            return null;
        }
        return switch (item.portalType()) {
            case LAVA -> new Vector3f(1.0F, 0.45F, 0.1F);
            case LIGHTNING -> new Vector3f(0.75F, 0.5F, 1.0F);
            case WATER -> new Vector3f(0.25F, 0.8F, 0.9F);
        };
    }
}
