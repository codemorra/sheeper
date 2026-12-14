package de.codemorra.sheeper.block;

import de.codemorra.sheeper.config.LightningSheeperConfig;
import java.lang.reflect.Field;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

/**
 * Quicksand around the lightning desert: a border to avoid, not ground to fight on. It has no collision, so
 * entities sink through it to the solid bed below and walk there very slowly; there is no swimming and no jumping
 * in it. The only way up is climbing at an edge: a living entity that pushes against a solid face while holding
 * jump rises slowly, so it gets out over the next shallower step. An entity whose eyes are in quicksand runs out
 * of air (see {@code QuicksandEvents}). Only arena templates and the Creative tab place it.
 *
 * <p>The static helpers serve this block and {@link QuicksandSlabBlock} alike: quicksand fills the block's shape,
 * so the space above a slab is free. Movement runs on both sides, since clients move their own player; the speeds
 * come from the synced server config.
 */
public final class QuicksandBlock extends Block {
    /** Hurts like drowning, so armor does not help. */
    public static final DamageSource DAMAGE = new DamageSource("sheeper.quicksand").bypassArmor();

    /** Vanilla's default gravity and vertical air drag per tick. */
    private static final double GRAVITY = 0.08;
    private static final double DRAG = 0.98;
    /**
     * Ratio of a steady walk on sand (friction 0.6, so a speed of {@code a / (1 - 0.6 * 0.91)}) to the single
     * acceleration step left each tick while stuck, which drops all momentum.
     */
    private static final double WALK_TO_STEP_RATIO = 1.0 / (1.0 - 0.6 * 0.91);
    private static final Field JUMPING = ObfuscationReflectionHelper.findField(LivingEntity.class, "f_20899_");

    public QuicksandBlock(Properties properties) {
        super(properties);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        affect(state, level, pos, entity);
    }

    @Override
    public BlockPathTypes getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        // Impassable for pathfinding, and the ground beside it counts as dangerous, so mobs keep out of it.
        return BlockPathTypes.DAMAGE_OTHER;
    }

    /**
     * Slows an entity whose box reaches into the quicksand of a block: it sinks, or climbs while pushing against
     * an edge with jump held. Climbing holds in the block's whole space, also above a slab's half: the edge beside
     * a slab reaches up to the top of the block, and the entity would fall back before it.
     *
     * @param state  the quicksand block's state
     * @param level  the level
     * @param pos    the block's position
     * @param entity the entity touching the block's space
     */
    static void affect(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (entity instanceof Player player && player.getAbilities().flying) {
            return;
        }
        double horizontal = LightningSheeperConfig.QUICKSAND_WALK_SPEED_PERCENT.get() / 100.0 * WALK_TO_STEP_RATIO;
        boolean climbing = entity instanceof LivingEntity living && entity.horizontalCollision && isJumping(living);
        VoxelShape shape = state.getShape(level, pos);
        if (!climbing && (entity.getBoundingBox().minY >= pos.getY() + shape.max(Direction.Axis.Y)
                || entity.getBoundingBox().maxY <= pos.getY() + shape.min(Direction.Axis.Y))) {
            return;
        }
        entity.resetFallDistance();
        if (climbing && entity instanceof LivingEntity living) {
            // Being stuck drops the momentum before each move, and travel applies gravity and drag after this
            // call, so the next move rises by exactly the climbing speed.
            double rise = LightningSheeperConfig.QUICKSAND_CLIMB_SPEED.get() / 20.0;
            double gravity = living.isNoGravity() ? 0 : living.getAttributeValue(ForgeMod.ENTITY_GRAVITY.get());
            entity.makeStuckInBlock(state, new Vec3(horizontal, 1.0, horizontal));
            entity.setDeltaMovement(entity.getDeltaMovement().x, rise / DRAG + gravity, entity.getDeltaMovement().z);
            return;
        }
        // From rest, one tick of gravity moves an entity by GRAVITY * DRAG; scaling it gives the sinking speed.
        double sink = LightningSheeperConfig.QUICKSAND_SINK_SPEED.get() / 20.0 / (GRAVITY * DRAG);
        entity.makeStuckInBlock(state, new Vec3(horizontal, sink, horizontal));
    }

    /**
     * Tells whether a point lies in quicksand: in a quicksand block or slab and within its shape.
     *
     * @param level the level
     * @param point the point, such as an entity's feet or eyes
     * @return whether the point is in quicksand
     */
    public static boolean contains(BlockGetter level, Vec3 point) {
        BlockPos pos = new BlockPos(point);
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof QuicksandBlock) && !(state.getBlock() instanceof QuicksandSlabBlock)) {
            return false;
        }
        return state.getShape(level, pos).bounds().move(pos).contains(point);
    }

    /**
     * Reads whether a living entity holds jump: the player's input or a mob's jump control.
     *
     * @param living the entity
     * @return whether it wants to jump this tick
     * @throws IllegalStateException if the field cannot be read
     */
    private static boolean isJumping(LivingEntity living) {
        try {
            return JUMPING.getBoolean(living);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Cannot read LivingEntity.jumping", e);
        }
    }
}
