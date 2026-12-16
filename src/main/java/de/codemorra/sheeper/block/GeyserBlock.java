package de.codemorra.sheeper.block;

import org.jetbrains.annotations.Nullable;

import de.codemorra.sheeper.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import de.codemorra.sheeper.client.GeyserRainbowSteam;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A geyser's vent in a lava arena's floor, as low as a bottom slab, so it lies sunken like the floor's dips. It
 * steams lightly all the time; its block entity runs the eruptions. Only arena templates place it. In the rainbow
 * layout it looks like a slab of arena wool in its colour and steams in changing colours.
 */
public final class GeyserBlock extends BaseEntityBlock {
    /** Whether the vent is the rainbow layout's, of wool in {@link #COLOR} with coloured steam. */
    public static final BooleanProperty RAINBOW = BooleanProperty.create("rainbow");
    /** The wool's colour of a rainbow vent; a basalt vent ignores it. */
    public static final EnumProperty<DyeColor> COLOR = EnumProperty.create("color", DyeColor.class);
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 8, 16);

    public GeyserBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(RAINBOW, false).setValue(COLOR, DyeColor.WHITE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RAINBOW, COLOR);
    }

    /**
     * Adds a particle of the vent's steam: as it is for a basalt vent, in a random bright colour for a rainbow vent.
     *
     * @param level the client level
     * @param state the vent's state
     */
    static void steam(Level level, BlockState state, SimpleParticleType type, double x, double y, double z,
            double speedX, double speedY, double speedZ) {
        if (state.hasProperty(RAINBOW) && state.getValue(RAINBOW)) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> GeyserRainbowSteam.add(type, x, y, z, speedX, speedY, speedZ));
        } else {
            level.addParticle(type, x, y, z, speedX, speedY, speedZ);
        }
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GeyserBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.GEYSER.get(),
                level.isClientSide ? GeyserBlockEntity::clientTick : GeyserBlockEntity::serverTick);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        // Light steam while the geyser rests; the block entity draws the warning and the fountain.
        if (random.nextInt(3) == 0) {
            steam(level, state, ParticleTypes.CLOUD, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.55,
                    pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.03 + random.nextDouble() * 0.03, 0);
        }
    }
}
