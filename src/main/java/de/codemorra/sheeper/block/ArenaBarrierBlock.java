package de.codemorra.sheeper.block;

import java.util.Locale;

import de.codemorra.sheeper.world.arena.ArenaConfinement;
import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An arena barrier shared by all arena types: players pass through it with resistance, while every other entity,
 * including mobs, bosses and projectiles, collides with it. Projectiles find it because they trace blocks with their
 * own collision context. Players shut out of their arena's running fight collide with it too; those still admitted
 * pass, so they can always leave. In an arena the fog shows only while a fight runs, stronger while its entry is
 * locked, and a hidden barrier does not slow players; outside arenas it always shows. Clients compute the same shapes
 * and slowdown from the arena state they receive with their boundary, so movement prediction matches the server.
 * The block has no model; the client draws it as moving fog in the colour of its element. Outside arenas it works
 * like the vanilla barrier block, and only commands or arena templates place it.
 */
public final class ArenaBarrierBlock extends BaseEntityBlock {
    public static final EnumProperty<Element> ELEMENT = EnumProperty.create("element", Element.class);

    /** How the barriers of the local player's arena look; received with the arena boundary. */
    private static volatile Visibility clientVisibility = Visibility.SHOWN;

    /** Movement factor inside the barrier; a walking player keeps about 45 percent of the usual speed. */
    private static final double SLOWDOWN = 0.72D;

    public ArenaBarrierBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ELEMENT, Element.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ELEMENT);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ArenaBarrierBlockEntity(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        // The block entity renderer hands the block to the arena fog instead.
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // Contexts without an entity, such as path finding, see a solid block, so mobs do not plan routes through it.
        if (context instanceof EntityCollisionContext entityContext
                && entityContext.getEntity() instanceof Player player) {
            // A shut-out player is stopped before the barrier; one already in it is never trapped there.
            return ArenaConfinement.isEntryClosedTo(player) && !player.getBoundingBox().intersects(new AABB(pos))
                    ? Shapes.block() : Shapes.empty();
        }
        return Shapes.block();
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // Like the light block: only creative players can target it, so others see no outline and click through it.
        return context instanceof EntityCollisionContext entityContext
                && entityContext.getEntity() instanceof Player player && player.isCreative()
                ? Shapes.block() : Shapes.empty();
    }

    @Override
    public VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        // Runs on both sides, so the local player predicts the same slowdown.
        if (entity instanceof Player player && !player.isSpectator()
                && !ArenaConfinement.areBarriersHiddenFor(player)) {
            player.makeStuckInBlock(state, new Vec3(SLOWDOWN, SLOWDOWN, SLOWDOWN));
        }
    }

    /** Stores how the barriers of the local player's arena look. */
    public static void receive(Visibility visibility) {
        clientVisibility = visibility;
    }

    /** Returns how the barriers around the local player look on the client. */
    public static Visibility clientVisibility() {
        return clientVisibility;
    }

    /** How the barriers of an arena look to a player; it never changes whom they block. */
    public enum Visibility {
        /** The usual fog: outside arenas, and to a player who may still join the running fight. */
        SHOWN,
        /** No fog: an arena without a running fight. */
        HIDDEN,
        /** A denser, stronger coloured fog: to the fight's participants and to everyone shut out of it. */
        LOCKED
    }

    /** The arena type whose colour a barrier's fog shows; {@code NONE} is a neutral light grey. */
    public enum Element implements StringRepresentable {
        NONE(0.86F, 0.86F, 0.84F),
        LAVA(0.95F, 0.38F, 0.08F),
        // Violet like the lightning portal's storm (test value).
        LIGHTNING(0.62F, 0.48F, 0.96F),
        // Blue-green like the water portal's surface (test value).
        WATER(0.3F, 0.72F, 0.74F),
        // The rainbow layouts of every element: a dense white veil, which stands out from their coloured wool (test
        // values).
        RAINBOW(1.0F, 1.0F, 1.0F, 2.0F);

        private final float red;
        private final float green;
        private final float blue;
        private final float density;

        Element(float red, float green, float blue) {
            this(red, green, blue, 1);
        }

        Element(float red, float green, float blue, float density) {
            this.red = red;
            this.green = green;
            this.blue = blue;
            this.density = density;
        }

        /** Returns the factor on the barrier fog's density, 1 for the usual veil. */
        public float density() {
            return density;
        }

        public float red() {
            return red;
        }

        public float green() {
            return green;
        }

        public float blue() {
            return blue;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
