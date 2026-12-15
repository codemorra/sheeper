package de.codemorra.sheeper.block;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.util.ResourceLocations;
import de.codemorra.sheeper.world.arena.ArenaTravel;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The walk-through surface of an arena portal. The {@code axis} is the direction in which the
 * surface spans, as for the Nether portal; the {@code type} is the element of the arena it leads
 * to, which sets its look, particles and sounds.
 */
public final class ArenaPortalBlock extends Block {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final EnumProperty<Type> TYPE = EnumProperty.create("type", Type.class);

    private static final VoxelShape SURFACE_X = box(0, 0, 6, 16, 16, 10);
    private static final VoxelShape SURFACE_Z = box(6, 0, 0, 10, 16, 16);

    public ArenaPortalBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(TYPE, Type.LAVA));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, TYPE);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return surface(state);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return switch (rotation) {
            case COUNTERCLOCKWISE_90, CLOCKWISE_90 -> state.setValue(AXIS, state.getValue(AXIS) == Direction.Axis.X
                    ? Direction.Axis.Z : Direction.Axis.X);
            default -> state;
        };
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!(level instanceof ServerLevel source) || !(entity instanceof ServerPlayer player)
                || !player.isAlive() || player.isSpectator() || player.isPassenger() || player.isVehicle()
                || !touches(player, pos)
                || !Level.OVERWORLD.equals(level.dimension()) && !SheeperArenas.DIMENSION.equals(level.dimension())) {
            return;
        }
        if (player.isOnPortalCooldown()) {
            player.setPortalCooldown();
            return;
        }

        BlockPos portal = pos.immutable();
        // Finish the current movement and collision checks before changing levels.
        var server = source.getServer();
        server.tell(new TickTask(server.getTickCount(), () -> {
            if (player.isAlive() && !player.isOnPortalCooldown() && player.getLevel() == source
                    && source.getBlockState(portal).is(this) && touches(player, portal)) {
                ArenaTravel.travel(player, portal);
            }
        }));
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        ArenaPortalEffects.animate(state, level, pos, random);
    }

    /** Checks whether the player is inside the surface of the portal block at the position. */
    public static boolean touches(ServerPlayer player, BlockPos pos) {
        BlockState state = player.getLevel().getBlockState(pos);
        return state.getBlock() instanceof ArenaPortalBlock
                && player.getBoundingBox().intersects(surface(state).bounds().move(pos));
    }

    private static VoxelShape surface(BlockState state) {
        return state.getValue(AXIS) == Direction.Axis.Z ? SURFACE_Z : SURFACE_X;
    }

    /** The element of the arena behind a portal; its arena element ID is what reservations and portal records store. */
    public enum Type implements StringRepresentable {
        LAVA,
        LIGHTNING,
        WATER;

        private final ResourceLocation element = ResourceLocations.create(SheeperMod.MODID, getSerializedName());

        /** Returns the arena element ID, such as {@code sheeper:lava}. */
        public ResourceLocation element() {
            return element;
        }

        /** Finds the type of an arena element ID; empty for an element without a portal. */
        public static Optional<Type> byElement(ResourceLocation element) {
            return Arrays.stream(values()).filter(type -> type.element.equals(element)).findFirst();
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
