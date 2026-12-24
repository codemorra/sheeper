package de.codemorra.sheeper.block;

import java.util.Locale;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One quarter of the broken stone tablet with cryptic signs that hangs on the pier of an arena's portal temple. It is
 * flat and never in anybody's way. Only arenas put it up, once a player arrives.
 */
public final class PortalInscriptionBlock extends BaseEntityBlock {
    /** The direction of the readers. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    public static final EnumProperty<Style> STYLE = EnumProperty.create("style", Style.class);

    /** How far the tablet stands out from the wall, in pixels, as in its models. */
    public static final int THICKNESS = 2;
    private static final VoxelShape NORTH = Block.box(0, 0, 16 - THICKNESS, 16, 16, 16);
    private static final VoxelShape SOUTH = Block.box(0, 0, 0, 16, 16, THICKNESS);
    private static final VoxelShape WEST = Block.box(16 - THICKNESS, 0, 0, 16, 16, 16);
    private static final VoxelShape EAST = Block.box(0, 0, 0, THICKNESS, 16, 16);

    public PortalInscriptionBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.UPPER_LEFT)
                .setValue(STYLE, Style.MOSSY));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, STYLE);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PortalInscriptionBlockEntity(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case EAST -> EAST;
            default -> NORTH;
        };
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    /** A quarter of the tablet as its readers see it. */
    public enum Part implements StringRepresentable {
        UPPER_LEFT, UPPER_RIGHT, LOWER_LEFT, LOWER_RIGHT;

        public static Part of(boolean upper, boolean right) {
            return values()[(upper ? 0 : 2) + (right ? 1 : 0)];
        }

        public boolean isUpper() {
            return this == UPPER_LEFT || this == UPPER_RIGHT;
        }

        public boolean isRight() {
            return this == UPPER_RIGHT || this == LOWER_RIGHT;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** The tablet's material and damage, one per style of portal temple. */
    public enum Style implements StringRepresentable {
        MOSSY, COPPER, CAVE, VOID, RAINBOW;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
