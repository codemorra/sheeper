package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.block.ArenaBarrierBlock;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.registry.ModBlocks;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.WallSide;

/**
 * Places the blocks of a {@link LavaArenaLayout}: a volcanic caldera with a crater lake in its mountain range, a
 * portal cave with the return portal, a railed stairway from the cave's terrace down to the floor, lavafalls and rock
 * formations.
 */
final class LavaArenaTemplate implements ArenaTemplate {
    static final ResourceLocation ID = ResourceLocations.create(SheeperMod.MODID, "lava");
    static final int HEIGHT = LavaArenaLayout.HEIGHT;

    private static final Block[] FLOOR_SURFACE = { Blocks.BASALT, Blocks.BASALT, Blocks.BASALT, Blocks.BASALT,
            Blocks.SMOOTH_BASALT, Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.TUFF };
    private static final Block[] RUBBLE = { Blocks.COBBLED_DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.TUFF,
            Blocks.BLACKSTONE, Blocks.DEEPSLATE };
    private static final Block[] ROCK = { Blocks.DEEPSLATE, Blocks.DEEPSLATE, Blocks.DEEPSLATE, Blocks.DEEPSLATE,
            Blocks.COBBLED_DEEPSLATE, Blocks.BASALT, Blocks.BLACKSTONE };
    /** Lava that falls down a lavafall; still lava where a lavafall springs or runs level. */
    private static final BlockState FALLING_LAVA = Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 8);

    private final LavaArenaLayout layout;
    private final Vec3i size;

    LavaArenaTemplate(int area, LavaTerrain terrain, long seed) {
        layout = new LavaArenaLayout(area, terrain, seed);
        size = new Vec3i(layout.width(), HEIGHT, layout.width());
    }

    /** Returns how many further lava columns the enabled forms could not hold; 0 if the share was met. */
    int lavaShortfall() {
        return layout.lavaShortfall();
    }

    @Override
    public ResourceLocation id() {
        return ID;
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

    /** Returns the relative position of the crater's center, which the placement aligns with its grid cell. */
    BlockPos center() {
        return new BlockPos(layout.shape().center(), LavaArenaLayout.FLOOR, layout.shape().center());
    }

    int area() {
        return layout.shape().area();
    }

    @Override
    public boolean containsColumn(int x, int z) {
        return layout.shape().contains(x, z);
    }

    @Override
    public boolean isInsideShell(int x, int z) {
        return layout.shape().isInsideShell(x, z);
    }

    @Override
    public LavaArenaBoundary boundary(BlockPos origin) {
        return LavaArenaBoundary.of(origin, size);
    }

    @Override
    public BlockState blockAt(int x, int y, int z) {
        if (!containsColumn(x, z)) {
            return Blocks.AIR.defaultBlockState();
        }
        if (y == 0) {
            return Blocks.BEDROCK.defaultBlockState();
        }
        LavaArenaEntrance entrance = layout.entrance();
        int portal = entrance.portalAt(x, y, z);
        if (portal == LavaArenaEntrance.PORTAL_FRAME) {
            return Blocks.POLISHED_BASALT.defaultBlockState();
        }
        if (portal == LavaArenaEntrance.PORTAL_OPENING) {
            return ModBlocks.ARENA_PORTAL.get().defaultBlockState().setValue(ArenaPortalBlock.AXIS,
                    entrance.portalAlongX() ? Direction.Axis.X : Direction.Axis.Z);
        }
        if (entrance.isBarrier(x, y, z)) {
            return ModBlocks.ARENA_BARRIER.get().defaultBlockState().setValue(ArenaBarrierBlock.ELEMENT,
                    ArenaBarrierBlock.Element.LAVA);
        }
        if (entrance.isCaveAir(x, y, z)) {
            return Blocks.AIR.defaultBlockState();
        }
        int ground = layout.groundAt(x, z);
        if (y == ground && entrance.isStair(x, z)) {
            return Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,
                    Direction.fromNormal(entrance.ascentX(x, z), 0, entrance.ascentZ(x, z)));
        }
        if (y == ground + 1 && entrance.kind(x, z) == LavaArenaEntrance.RAIL) {
            return railing(x, y, z);
        }
        if (y == layout.notchLevel(x, z)) {
            // A river's end flowing into the mountain below the rock.
            return Blocks.LAVA.defaultBlockState();
        }
        if (y <= ground) {
            return solid(x, y, z, ground).defaultBlockState();
        }
        LavaArenaFalls falls = layout.falls();
        if (falls.isFall(x, z) && y <= falls.top(x, z)) {
            // Finished flow shapes: the arena's protection keeps the lava from spreading or drying up.
            return falls.top(x, z) == falls.bottom(x, z) ? Blocks.LAVA.defaultBlockState() : FALLING_LAVA;
        }
        if (falls.isFall(x, z) && y >= falls.roofBottom(x, z) && y <= falls.roofTop(x, z)) {
            // The rock above a lavafall's opening in the mountain.
            return ROCK[(int) (layout.hash(x ^ (y << 20), z, 20) % ROCK.length)].defaultBlockState();
        }
        if (y <= layout.lavaTopAt(x, z)) {
            return Blocks.LAVA.defaultBlockState();
        }
        return Blocks.AIR.defaultBlockState();
    }

    /** The portal cave and its surrounding rock have their own, quieter biome; everything else is the arena's. */
    @Override
    public ResourceKey<Biome> biomeAt(int x, int y, int z) {
        if (containsColumn(x, z) && y >= LavaArenaEntrance.CAVE_FLOOR - 1 && y <= LavaArenaEntrance.ROOF_TOP) {
            byte kind = layout.entranceAt(x, z);
            if (kind == LavaArenaEntrance.CAVE || kind == LavaArenaEntrance.CAVE_ROCK) {
                return ArenaBiomes.LAVA_CAVE;
            }
        }
        return ArenaBiomes.LAVA;
    }

    private Block formation(byte kind, int x, int y, int z) {
        if (kind == LavaArenaRocks.BASALT) {
            return Blocks.BASALT;
        }
        return ROCK[(int) (layout.hash(x ^ (y << 20), z, 21) % ROCK.length)];
    }

    private Block solid(int x, int y, int z, int ground) {
        long roll = layout.hash(x ^ (y << 20), z, 20);
        if (layout.isLava(x, z)) {
            return y >= ground - 1 ? Blocks.BLACKSTONE : Blocks.DEEPSLATE;
        }
        byte entrance = layout.entranceAt(x, z);
        if (entrance == LavaArenaEntrance.CAVE && y <= LavaArenaEntrance.CAVE_FLOOR) {
            if (y == LavaArenaEntrance.CAVE_FLOOR) {
                return layout.entrance().isLanding(x, z) ? Blocks.POLISHED_BASALT : Blocks.BLACKSTONE;
            }
            return y >= LavaArenaEntrance.CAVE_FLOOR - 2 ? Blocks.BLACKSTONE : Blocks.DEEPSLATE;
        }
        if (entrance == LavaArenaEntrance.CAVE || entrance == LavaArenaEntrance.CAVE_ROCK) {
            return ROCK[(int) (roll % ROCK.length)];
        }
        if (entrance != LavaArenaEntrance.OPEN && entrance != LavaArenaEntrance.APRON) {
            // Terrace, landings, worn steps and the railing's base.
            return y == ground ? Blocks.POLISHED_BLACKSTONE : y >= ground - 2 ? Blocks.BLACKSTONE : Blocks.DEEPSLATE;
        }
        if (layout.falls().isFall(x, z)) {
            // The groove's bed, like the bed of the lava it flows into.
            return y >= ground - 1 ? Blocks.BLACKSTONE : layout.mountainDepth(x, z) > 0 ? ROCK[(int) (roll % ROCK.length)]
                    : Blocks.DEEPSLATE;
        }
        LavaArenaRocks rocks = layout.rocks();
        if (rocks.isBase(x, z)) {
            int footing = rocks.footingAt(x, z);
            return y > footing ? formation(rocks.baseAt(x, z), x, y, z)
                    : y >= footing - 2 ? Blocks.BLACKSTONE : Blocks.DEEPSLATE;
        }
        LavaArenaForms forms = layout.forms();
        if (forms.isBridge(x, z)) {
            // Rubble stands out from the basalt floor, so crossings are easy to spot.
            return y >= ground - 1 ? RUBBLE[(int) (roll % RUBBLE.length)] : Blocks.DEEPSLATE;
        }
        float depth = layout.mountainDepth(x, z);
        if (depth > 0) {
            Block[] palette = depth < layout.footWidth(x, z) && y >= ground - 2 ? RUBBLE : ROCK;
            return palette[(int) (roll % palette.length)];
        }
        if (y == ground) {
            if (layout.isMagma(x, z)) {
                return Blocks.MAGMA_BLOCK;
            }
            return layout.isObsidian(x, z) ? Blocks.OBSIDIAN : FLOOR_SURFACE[(int) (roll % FLOOR_SURFACE.length)];
        }
        return y >= ground - 2 ? Blocks.BLACKSTONE : Blocks.DEEPSLATE;
    }

    /** Returns a railing wall that joins the neighboring railing and the solid blocks beside it. */
    private BlockState railing(int x, int y, int z) {
        BlockState wall = Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState();
        boolean north = joins(x, y, z - 1);
        boolean south = joins(x, y, z + 1);
        boolean west = joins(x - 1, y, z);
        boolean east = joins(x + 1, y, z);
        wall = side(wall, WallBlock.NORTH_WALL, north);
        wall = side(wall, WallBlock.SOUTH_WALL, south);
        wall = side(wall, WallBlock.WEST_WALL, west);
        wall = side(wall, WallBlock.EAST_WALL, east);
        // Like a placed wall: only a straight piece between two opposite sides has no post.
        boolean straight = north && south && !west && !east || west && east && !north && !south;
        return wall.setValue(WallBlock.UP, !straight);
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
