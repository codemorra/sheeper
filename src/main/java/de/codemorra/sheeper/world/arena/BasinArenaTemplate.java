package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.block.ArenaBarrierBlock;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.WallSide;

import javax.annotation.Nullable;

/**
 * Places the blocks of a {@link LavaArenaLayout}, the basin shared by the elements: the floor with its fluid forms in a
 * mountain range or another edge, a portal cave with the return portal, a railed stairway from the cave's terrace down
 * to the floor and falls from the mountain wall. This class decides
 * where each part goes; each element supplies its materials, its decoration and its biomes.
 */
abstract class BasinArenaTemplate implements ArenaTemplate {
    static final int HEIGHT = LavaArenaLayout.HEIGHT;

    /** Every this many blocks above the cave floor a band runs along a built hall's walls. */
    private static final int HALL_BAND_STEP = 4;
    /** Share of a built hall's floor of cracked blocks, in percent (test value). */
    private static final int HALL_CRACKED_FLOOR_PERCENT = 25;
    /** Salt of a rainbow layout's colour seed, which its hall and its own blocks share. */
    private static final int RAINBOW_COLOR_SALT = 1114;
    /**
     * A built hall's pillars stand against its side walls every this many rows, the first one row in front of the
     * portal's row; wall torches hang on their inner faces this high above the floor.
     */
    private static final int HALL_PILLAR_STEP = 3;
    private static final int HALL_PILLAR_OFFSET = 1;
    private static final int HALL_TORCH_HEIGHT = 3;
    /** Share of a built hall's floor columns along a wall with rubble, in percent (test value). */
    private static final int HALL_RUBBLE_PERCENT = 12;

    /**
     * Veins of obsidian run through a void layout's floating rock where their noise, at this feature size and slanting
     * with the height, exceeds the value; this share of them, in percent, is crying obsidian (test values).
     */
    private static final double VEIN_SCALE = 3;
    private static final double VEIN_FROM = 0.72;
    static final int CRYING_OBSIDIAN_PERCENT = 20;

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

    /**
     * Returns whether a block of the layout belongs to the barrier: by default the cave's, behind its mouth. A layout
     * that seals its arena elsewhere places its own barrier and returns false.
     */
    protected boolean isBarrier(int x, int y, int z) {
        return layout.entrance().isBarrier(x, y, z);
    }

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

    /** Returns the wall of the railing at a block: {@link #railingWall()} unless a layout varies it. */
    protected Block railingWall(int x, int y, int z) {
        return railingWall();
    }

    /** Returns the stairs at a block of the stairway: {@link #stairs()} unless a layout varies them. */
    protected Block stairs(int x, int y, int z) {
        return stairs();
    }

    /** Returns the rock of the mountains at a block, also used for passage roofs and floating debris. */
    protected abstract Block mountainRock(int x, int y, int z);

    /** Returns the rock above a fall's opening in the mountain. */
    protected abstract Block fallRoof(int x, int y, int z);

    /** Returns a block at or below the ground of a column outside the portal's fixtures and the cave's air. */
    protected abstract Block solid(int x, int y, int z, int ground);

    /** Returns the block in the portal cave's air: a fixture of its built hall or air. */
    protected abstract BlockState caveAir(int x, int y, int z);

    /** Returns the obsidian or crying obsidian of a vein through a void layout's floating rock at a block, or null. */
    protected Block obsidianVein(int x, int y, int z) {
        if (layout.noise(115, (x + 0.7 * y) / VEIN_SCALE, (z - 0.5 * y) / VEIN_SCALE) <= VEIN_FROM) {
            return null;
        }
        return Math.floorMod(layout.hash(x ^ (y << 20), z, 111), 100) < CRYING_OBSIDIAN_PERCENT
                ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN;
    }

    /** Returns the rock of the void layout's floating debris at a block: the mountains' rock unless a layout varies it. */
    protected Block debrisRock(int x, int y, int z) {
        return mountainRock(x, y, z);
    }

    /**
     * Returns the rock of a void layout's floating debris, or crying obsidian at every rock's
     * {@link LavaArenaDebris#isCryingSpot crying spot}.
     *
     * @param rock the debris' rock at the block otherwise
     */
    protected Block weepingDebrisRock(int x, int y, int z, Block rock) {
        return layout.debris().isCryingSpot(x, y, z) ? Blocks.CRYING_OBSIDIAN : rock;
    }

    /** Returns whether a block of the return portal's frame is a corner, which touches the opening only diagonally. */
    protected boolean isPortalCorner(int x, int y, int z) {
        LavaArenaEntrance entrance = layout.entrance();
        for (Direction side : Direction.values()) {
            if (entrance.portalAt(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ())
                    == LavaArenaEntrance.PORTAL_OPENING) {
                return false;
            }
        }
        return true;
    }

    /** Returns the standing torch outside the cave: soul fire above the void, as in its hall, otherwise fire. */
    protected Block torch() {
        return layout.isVoid() ? Blocks.SOUL_TORCH : Blocks.TORCH;
    }

    /** Returns the wall torch outside the cave: soul fire above the void, as in its hall, otherwise fire. */
    protected Block wallTorch() {
        return layout.isVoid() ? Blocks.SOUL_WALL_TORCH : Blocks.WALL_TORCH;
    }

    /** Returns whether a block touches the portal cave's air on any side. */
    protected boolean touchesCaveAir(int x, int y, int z) {
        LavaArenaEntrance cave = layout.entrance();
        return cave.isCaveAir(x + 1, y, z) || cave.isCaveAir(x - 1, y, z) || cave.isCaveAir(x, y + 1, z)
                || cave.isCaveAir(x, y - 1, z) || cave.isCaveAir(x, y, z + 1) || cave.isCaveAir(x, y, z - 1);
    }

    /**
     * Returns the block of a built portal hall in a style at or below its floor, in its ceiling or in its walls where
     * they touch the hall's air, or null elsewhere, where the layout's own rock lies.
     */
    protected Block hallRock(PortalHallStyle style, int x, int y, int z) {
        Block block = plainHallRock(style, x, y, z);
        return block != null && style.rainbow() ? rainbowWool(x, y, z) : block;
    }

    private Block plainHallRock(PortalHallStyle style, int x, int y, int z) {
        LavaArenaEntrance entrance = layout.entrance();
        byte kind = layout.entranceAt(x, z);
        int caveFloor = entrance.caveFloor();
        if (kind == LavaArenaEntrance.CAVE && y <= entrance.surface(x, z)) {
            if (y < entrance.surface(x, z)) {
                return style.belowFloor();
            }
            return Math.floorMod(layout.hash(x, z, 112), 100) < HALL_CRACKED_FLOOR_PERCENT ? style.crackedFloor()
                    : style.floor();
        }
        if (kind != LavaArenaEntrance.CAVE && kind != LavaArenaEntrance.CAVE_ROCK) {
            return null;
        }
        if (entrance.isCaveAir(x, y - 1, z)) {
            return style.ceiling();
        }
        if (!touchesCaveAir(x, y, z)) {
            return null;
        }
        if (Math.floorMod(y - caveFloor, HALL_BAND_STEP) == HALL_BAND_STEP - 1) {
            return style.band();
        }
        return pick(style.masonry(), layout.hash(x ^ (y << 20), z, 21));
    }

    /**
     * Returns the block in a built portal hall's air in a style: lanterns on chains before the portal, pillars along
     * the hall's side walls with a wall torch on each one's inner face, and rubble along the walls; otherwise air.
     */
    protected BlockState hallAir(PortalHallStyle style, int x, int y, int z) {
        LavaArenaEntrance entrance = layout.entrance();
        int fixture = entrance.fixtureAt(x, y, z);
        if (fixture == LavaArenaEntrance.LANTERN) {
            return style.lantern().defaultBlockState().setValue(LanternBlock.HANGING, true);
        }
        if (fixture == LavaArenaEntrance.CHAIN) {
            return Blocks.CHAIN.defaultBlockState();
        }
        int lateral = layout.shape().lateral(x, z);
        boolean tunnel = entrance.isTunnel(x, z);
        int wallLeft = tunnel ? entrance.mouthLeft() : LavaArenaEntrance.BUILT_HALL_LEFT;
        int wallRight = tunnel ? entrance.mouthRight() : LavaArenaEntrance.BUILT_HALL_RIGHT;
        boolean againstWall = lateral == wallLeft || lateral == wallRight;
        boolean pillarRow = !tunnel
                && Math.floorMod(entrance.back() - layout.shape().axial(x, z), HALL_PILLAR_STEP) == HALL_PILLAR_OFFSET;
        if (pillarRow && againstWall) {
            return style.rainbow() ? rainbowWool(x, y, z).defaultBlockState() : style.pillar();
        }
        if (pillarRow && (lateral == wallLeft + 1 || lateral == wallRight - 1)
                && y == entrance.caveFloor() + HALL_TORCH_HEIGHT) {
            // Facing away from the pillar it hangs on, into the hall.
            int sign = lateral == wallLeft + 1 ? 1 : -1;
            Direction facing = Direction.fromNormal(-layout.shape().outZ() * sign, 0, layout.shape().outX() * sign);
            return style.wallTorch().defaultBlockState().setValue(WallTorchBlock.FACING, facing);
        }
        if (againstWall && y == entrance.caveFloor() + 1 && !entrance.isNearBarrier(x, z) && !entrance.isLanding(x, z)
                && Math.floorMod(layout.hash(x, z, 113), 100) < HALL_RUBBLE_PERCENT) {
            return style.rainbow() ? ModBlocks.getArenaWoolSlab(rainbowColor(x, y, z)).defaultBlockState()
                    : style.rubble().defaultBlockState();
        }
        return Blocks.AIR.defaultBlockState();
    }

    /** Returns the arena wool of a rainbow layout at a block, in its colour patches. */
    protected Block rainbowWool(int x, int y, int z) {
        return ArenaColors.wool(rainbowColor(x, y, z));
    }

    /** Returns the colour of a rainbow layout's patches at a block, the same for every pass over the layout. */
    protected DyeColor rainbowColor(int x, int y, int z) {
        return rainbowColor(layout, x, y, z);
    }

    /** Returns the colour of a rainbow layout's patches at a block in the layout's coordinates. */
    static DyeColor rainbowColor(LavaArenaLayout layout, int x, int y, int z) {
        return ArenaColors.patch(layout.hash(0, 0, RAINBOW_COLOR_SALT), x, y, z);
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

    /** The portal hall's columns, from its floor up to its roof, wherever the template places its arrival. */
    @Override
    public ArenaCave portalCave(BlockPos origin) {
        return caveBox(origin, (x, z) -> layout.entranceAt(x, z) == LavaArenaEntrance.CAVE);
    }

    /** The portal hall's columns behind the barrier, so the tunnel in front of it still belongs to the fight. */
    @Override
    public ArenaCave restZone(BlockPos origin) {
        return caveBox(origin, layout.entrance()::isBehindBarrier);
    }

    /** Returns the box around the cave columns that match, from their lowest floor up to the roof; null without any. */
    @Nullable
    private ArenaCave caveBox(BlockPos origin, ColumnFilter columns) {
        int minX = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        int floor = Integer.MAX_VALUE;
        LavaArenaEntrance entrance = layout.entrance();
        for (int x = 0; x < layout.width(); x++) {
            for (int z = 0; z < layout.width(); z++) {
                if (columns.test(x, z)) {
                    floor = Math.min(floor, entrance.surface(x, z));
                    minX = Math.min(minX, x);
                    minZ = Math.min(minZ, z);
                    maxX = Math.max(maxX, x);
                    maxZ = Math.max(maxZ, z);
                }
            }
        }
        if (maxX < minX) {
            return null;
        }
        // An element may lift the layout, and its arrival with it.
        int base = origin.getY() + arrival().getY() - layout.arrivalY();
        return new ArenaCave(origin.getX() + minX, base + floor, origin.getZ() + minZ, origin.getX() + maxX,
                base + entrance.roofTop(), origin.getZ() + maxZ);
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
                return debrisRock(x, y, z).defaultBlockState();
            }
            if (!layout.shape().contains(x, z)) {
                return Blocks.AIR.defaultBlockState();
            }
        }
        if (layout.isVoidColumn(x, z)) {
            return Blocks.AIR.defaultBlockState();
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
        if (isBarrier(x, y, z)) {
            return ModBlocks.ARENA_BARRIER.get().defaultBlockState().setValue(ArenaBarrierBlock.ELEMENT,
                    barrierElement());
        }
        if (entrance.isCaveAir(x, y, z)) {
            return caveAir(x, y, z);
        }
        int ground = layout.groundAt(x, z);
        if (y > ground && entrance.isTorch(x, y, z)) {
            return wallTorch().defaultBlockState().setValue(WallTorchBlock.FACING,
                    Direction.fromNormal(entrance.exitX(), 0, entrance.exitZ()));
        }
        if (y == ground && entrance.isStair(x, z)) {
            return stairs(x, y, z).defaultBlockState().setValue(StairBlock.FACING,
                    Direction.fromNormal(entrance.ascentX(x, z), 0, entrance.ascentZ(x, z)));
        }
        if (y == ground + 1 && entrance.kind(x, z) == LavaArenaEntrance.RAIL) {
            return railing(x, y, z);
        }
        if (y == ground + 2 && entrance.kind(x, z) == LavaArenaEntrance.RAIL && layout.decor().isRailTorch(x, z)) {
            return torch().defaultBlockState();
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
        BlockState wall = railingWall(x, y, z).defaultBlockState();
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

    @FunctionalInterface
    private interface ColumnFilter {
        boolean test(int x, int z);
    }
}
