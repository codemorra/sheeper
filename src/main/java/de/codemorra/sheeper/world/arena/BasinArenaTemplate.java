package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.block.ArenaBarrierBlock;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.WallSide;

/**
 * Places the blocks of a {@link LavaArenaLayout}, the basin shared by the elements: the floor with its fluid forms in a
 * mountain range or another edge, a portal cave with the return portal, a railed stairway from the cave's terrace down
 * to the floor, falls from the mountain wall and, above the void, rivers falling over the edge. This class decides
 * where each part goes; each element supplies its materials, its decoration and its biomes.
 */
abstract class BasinArenaTemplate implements ArenaTemplate {
    static final int HEIGHT = LavaArenaLayout.HEIGHT;

    private final ResourceLocation id;
    protected final LavaArenaLayout layout;
    private final Vec3i size;

    /**
     * @param id the template ID that a reservation of this layout stores
     * @param layout the data stage to place
     */
    BasinArenaTemplate(ResourceLocation id, LavaArenaLayout layout) {
        this.id = id;
        this.layout = layout;
        size = new Vec3i(layout.width(), HEIGHT, layout.width());
    }

    /** Returns the fluid of the element's lakes, rivers and pools, a still source block. */
    protected abstract BlockState fluid();

    /** Returns the portal type of the return portal in the cave. */
    protected abstract ArenaPortalBlock.Type portalType();

    /** Returns the element whose colour the barrier at the cave's mouth shows. */
    protected abstract ArenaBarrierBlock.Element barrierElement();

    /** Returns the block of the return portal's frame. */
    protected abstract Block portalFrame();

    /** Returns the block of the return portal's frame at a block of it: {@link #portalFrame()} unless a layout varies it. */
    protected Block portalFrame(int x, int y, int z) {
        return portalFrame();
    }

    /** Returns the stairs of the stairway from the terrace down to the floor. */
    protected abstract Block stairs();

    /** Returns the wall of the railing along the stairway. */
    protected abstract Block railingWall();

    /** Returns the rock of the mountains at a block, also used for passage roofs and floating debris. */
    protected abstract Block mountainRock(int x, int y, int z);

    /** Returns the rock above a fall's opening in the mountain. */
    protected abstract Block fallRoof(int x, int y, int z);

    /** Returns a block at or below the ground of a column outside the portal's fixtures and the cave's air. */
    protected abstract Block solid(int x, int y, int z, int ground);

    /** Returns the block in the portal cave's air: a lantern, a chain, a plant, roots, lichen or air. */
    protected BlockState caveAir(int x, int y, int z) {
        LavaArenaEntrance entrance = layout.entrance();
        LavaArenaDecor decor = layout.decor();
        int fixture = entrance.fixtureAt(x, y, z);
        if (fixture == LavaArenaEntrance.LANTERN) {
            return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        }
        if (fixture == LavaArenaEntrance.CHAIN) {
            return Blocks.CHAIN.defaultBlockState();
        }
        if (y == entrance.caveFloor() + 1 && decor.coverAt(x, z) == LavaArenaDecor.MUSHROOM) {
            return Blocks.BROWN_MUSHROOM.defaultBlockState();
        }
        if (decor.isHangingRoots(x, y, z)) {
            return Blocks.HANGING_ROOTS.defaultBlockState();
        }
        return decor.isLichen(x, y, z) ? lichen(x, y, z) : Blocks.AIR.defaultBlockState();
    }

    /** Glow lichen on every face of a cave air block that touches the cave's rock, except the floor. */
    private BlockState lichen(int x, int y, int z) {
        LavaArenaDecor decor = layout.decor();
        BlockState lichen = Blocks.GLOW_LICHEN.defaultBlockState();
        for (Direction direction : new Direction[] { Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST,
                Direction.EAST }) {
            lichen = lichen.setValue(MultifaceBlock.getFaceProperty(direction), decor.isCaveRock(x + direction.getStepX(),
                    y + direction.getStepY(), z + direction.getStepZ()));
        }
        return lichen;
    }

    /** Returns the decoration above the ground of a column outside the cave, or null. */
    protected abstract BlockState decoration(int x, int y, int z, int ground);

    /** Returns the block of a roofed layout's ceiling above a column's ground, or null; never called without one. */
    protected BlockState ceilingBlock(LavaArenaCeiling ceiling, int x, int y, int z) {
        return null;
    }

    /**
     * Returns the block of a column's standing fluid at a height, up to its surface: {@link #fluid()} unless a layout
     * fills its sea with something else.
     */
    protected BlockState fluidAt(int x, int y, int z) {
        return fluid();
    }

    /** Returns the fluid that falls down a fall; still fluid where a fall springs or runs level. */
    protected BlockState fallingFluid() {
        return fluid().setValue(LiquidBlock.LEVEL, 8);
    }

    @Override
    public ResourceLocation id() {
        return id;
    }

    @Override
    public Vec3i size() {
        return size;
    }

    @Override
    public BlockPos arrival() {
        return new BlockPos(layout.arrivalX(), layout.arrivalY(), layout.arrivalZ());
    }

    @Override
    public Direction arrivalFacing() {
        return Direction.fromNormal(layout.exitX(), 0, layout.exitZ());
    }

    @Override
    public boolean protectsEntrance(int x, int y, int z) {
        return layout.isProtectedEntrance(x, z);
    }

    /** Returns the relative position of the basin's center, which the placement aligns with its grid cell. */
    @Override
    public BlockPos center() {
        return new BlockPos(layout.shape().center(), LavaArenaLayout.FLOOR, layout.shape().center());
    }

    @Override
    public int area() {
        return layout.shape().area();
    }

    /** The arena's columns and those of the void layout's floating debris around it. */
    @Override
    public boolean containsColumn(int x, int z) {
        return layout.shape().contains(x, z) || layout.debris() != null && x >= 0 && z >= 0 && x < layout.width()
                && z < layout.width() && layout.debris().isColumn(x, z);
    }

    @Override
    public boolean isInsideShell(int x, int z) {
        return layout.shape().isInsideShell(x, z);
    }

    @Override
    public ArenaBoundary boundary(BlockPos origin) {
        ArenaEdge edge = layout.shape().edge();
        double center = layout.shape().center() + 0.5;
        return ArenaBoundary.of(origin, size,
                edge == null ? null : edge.moved(origin.getX() + center, origin.getZ() + center),
                layout.isVoid(), layout.ceiling() != null);
    }

    /** Above the void, an invisible block without collision marks placed chunks: nothing hides one there. */
    @Override
    public BlockState chunkMarker() {
        return layout.isVoid() ? Blocks.STRUCTURE_VOID.defaultBlockState() : ArenaTemplate.super.chunkMarker();
    }

    @Override
    public boolean holdsMobs(int x, int z) {
        return layout.holdsMobs(x, z);
    }

    @Override
    public BlockState blockAt(int x, int y, int z) {
        if (!containsColumn(x, z)) {
            return Blocks.AIR.defaultBlockState();
        }
        LavaArenaDebris debris = layout.debris();
        if (debris != null && debris.isColumn(x, z)) {
            if (debris.isRock(x, y, z)) {
                return mountainRock(x, y, z).defaultBlockState();
            }
            if (!layout.shape().contains(x, z)) {
                return Blocks.AIR.defaultBlockState();
            }
        }
        if (layout.isVoidColumn(x, z)) {
            // Water falling over the void's edge from a river's end, down to the arena's lowest layer.
            int fall = layout.edgeFallTop(x, z);
            return fall > 0 && y <= fall ? fallingFluid() : Blocks.AIR.defaultBlockState();
        }
        if (y < layout.bottomAt(x, z)) {
            return Blocks.AIR.defaultBlockState();
        }
        if (y == 0 && !layout.isVoid()) {
            return Blocks.BEDROCK.defaultBlockState();
        }
        LavaArenaEntrance entrance = layout.entrance();
        int portal = entrance.portalAt(x, y, z);
        if (portal == LavaArenaEntrance.PORTAL_FRAME) {
            return portalFrame(x, y, z).defaultBlockState();
        }
        if (portal == LavaArenaEntrance.PORTAL_OPENING) {
            return ModBlocks.ARENA_PORTAL.get().defaultBlockState()
                    .setValue(ArenaPortalBlock.AXIS, entrance.portalAlongX() ? Direction.Axis.X : Direction.Axis.Z)
                    .setValue(ArenaPortalBlock.TYPE, portalType());
        }
        if (entrance.isBarrier(x, y, z)) {
            return ModBlocks.ARENA_BARRIER.get().defaultBlockState().setValue(ArenaBarrierBlock.ELEMENT,
                    barrierElement());
        }
        if (entrance.isCaveAir(x, y, z)) {
            return caveAir(x, y, z);
        }
        int ground = layout.groundAt(x, z);
        if (y > ground && entrance.isTorch(x, y, z)) {
            return Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING,
                    Direction.fromNormal(entrance.exitX(), 0, entrance.exitZ()));
        }
        if (y == ground && entrance.isStair(x, z)) {
            return stairs().defaultBlockState().setValue(StairBlock.FACING,
                    Direction.fromNormal(entrance.ascentX(x, z), 0, entrance.ascentZ(x, z)));
        }
        if (y == ground + 1 && entrance.kind(x, z) == LavaArenaEntrance.RAIL) {
            return railing(x, y, z);
        }
        if (y == ground + 2 && entrance.kind(x, z) == LavaArenaEntrance.RAIL && layout.decor().isRailTorch(x, z)) {
            return Blocks.TORCH.defaultBlockState();
        }
        if (y == layout.notchLevel(x, z)) {
            // A river's end flowing into the mountain below the rock.
            return fluid();
        }
        if (y <= ground) {
            return solid(x, y, z, ground).defaultBlockState();
        }
        if (layout.isPassageRoof(x, y, z)) {
            return mountainRock(x, y, z).defaultBlockState();
        }
        BlockState decoration = decoration(x, y, z, ground);
        if (decoration != null) {
            return decoration;
        }
        LavaArenaFalls falls = layout.falls();
        if (falls.isFall(x, z) && y <= falls.top(x, z)) {
            // Finished flow shapes: the arena's protection keeps the fluid from spreading or drying up.
            return falls.top(x, z) == falls.bottom(x, z) ? fluid() : fallingFluid();
        }
        if (falls.isFall(x, z) && y >= falls.roofBottom(x, z) && y <= falls.roofTop(x, z)) {
            return fallRoof(x, y, z).defaultBlockState();
        }
        LavaArenaCeiling ceiling = layout.ceiling();
        if (ceiling != null) {
            BlockState cave = ceilingBlock(ceiling, x, y, z);
            if (cave != null) {
                return cave;
            }
        }
        if (y <= layout.lavaTopAt(x, z)) {
            return fluidAt(x, y, z);
        }
        if (y <= layout.cascadeTopAt(x, z)) {
            // Water of a higher level cascading down into this column.
            return fallingFluid();
        }
        return Blocks.AIR.defaultBlockState();
    }

    protected static Block pick(Block[] blocks, long roll) {
        return blocks[(int) (roll % blocks.length)];
    }

    /** Returns a railing wall that joins the neighboring railing and the solid blocks beside it. */
    private BlockState railing(int x, int y, int z) {
        BlockState wall = railingWall().defaultBlockState();
        boolean north = joins(x, y, z - 1);
        boolean south = joins(x, y, z + 1);
        boolean west = joins(x - 1, y, z);
        boolean east = joins(x + 1, y, z);
        wall = side(wall, WallBlock.NORTH_WALL, north);
        wall = side(wall, WallBlock.SOUTH_WALL, south);
        wall = side(wall, WallBlock.WEST_WALL, west);
        wall = side(wall, WallBlock.EAST_WALL, east);
        // Like a placed wall: only a straight piece between two opposite sides has no post, unless a torch stands on it.
        boolean straight = north && south && !west && !east || west && east && !north && !south;
        return wall.setValue(WallBlock.UP, !straight || layout.decor().isRailTorch(x, z));
    }

    private static BlockState side(BlockState wall, EnumProperty<WallSide> property, boolean joined) {
        return wall.setValue(property, joined ? WallSide.LOW : WallSide.NONE);
    }

    /** Returns whether a railing wall joins the block at a position: another railing wall or a full solid block. */
    private boolean joins(int x, int y, int z) {
        if (!containsColumn(x, z)) {
            return false;
        }
        LavaArenaEntrance entrance = layout.entrance();
        int ground = layout.groundAt(x, z);
        if (entrance.kind(x, z) == LavaArenaEntrance.RAIL && y == ground + 1) {
            return true;
        }
        return y <= ground && !(y == ground && entrance.isStair(x, z)) && !entrance.isCaveAir(x, y, z)
                && entrance.portalAt(x, y, z) == LavaArenaEntrance.NO_PORTAL;
    }
}
