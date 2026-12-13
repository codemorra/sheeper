package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.block.ArenaBarrierBlock;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.WallSide;

/**
 * Places the blocks of a {@link LavaArenaLayout}: a volcanic caldera with a crater lake in its mountain range, a
 * portal cave with the return portal, a railed stairway from the cave's terrace down to the floor, lavafalls, rock
 * formations and decoration, and in the cave layout its rock ceiling.
 */
final class LavaArenaTemplate implements ArenaTemplate {
    static final int HEIGHT = LavaArenaLayout.HEIGHT;

    /**
     * The blocks that give a layout its look.
     *
     * @param floor the floor's top blocks; coarse dirt stands for soil, coarse dirt or podzol
     * @param rock the mix of the mountains, walls, ceiling and formations
     * @param slabs the bottom slabs of dips and bumps
     * @param shaft the blocks of pillar shafts, one per column, so they show vertical streaks
     * @param foot the blocks of pillar feet and heads
     */
    private record Palette(Block[] floor, Block[] rock, Block[] slabs, Block[] shaft, Block[] foot) {
    }

    private static final Palette MOUNTAINS = new Palette(
            new Block[] { Blocks.BASALT, Blocks.BASALT, Blocks.BASALT, Blocks.BASALT, Blocks.BASALT, Blocks.BASALT,
                    Blocks.BASALT, Blocks.BASALT, Blocks.SMOOTH_BASALT, Blocks.SMOOTH_BASALT, Blocks.SMOOTH_BASALT,
                    Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.BLACKSTONE,
                    Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.TUFF, Blocks.TUFF, Blocks.COARSE_DIRT },
            new Block[] { Blocks.DEEPSLATE, Blocks.DEEPSLATE, Blocks.DEEPSLATE, Blocks.DEEPSLATE,
                    Blocks.COBBLED_DEEPSLATE, Blocks.BASALT, Blocks.BLACKSTONE },
            new Block[] { Blocks.BLACKSTONE_SLAB, Blocks.BLACKSTONE_SLAB, Blocks.POLISHED_BLACKSTONE_SLAB,
                    Blocks.COBBLED_DEEPSLATE_SLAB },
            new Block[] { Blocks.BASALT }, new Block[] { Blocks.BLACKSTONE });
    /** Volcanic rock: mostly basalt and blackstone, hardly any soil or tuff. */
    private static final Palette ISLAND = new Palette(
            new Block[] { Blocks.BASALT, Blocks.BASALT, Blocks.BASALT, Blocks.BASALT, Blocks.BASALT, Blocks.BASALT,
                    Blocks.SMOOTH_BASALT, Blocks.SMOOTH_BASALT, Blocks.SMOOTH_BASALT, Blocks.SMOOTH_BASALT,
                    Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.BLACKSTONE,
                    Blocks.POLISHED_BLACKSTONE, Blocks.TUFF, Blocks.COARSE_DIRT },
            new Block[] { Blocks.BASALT, Blocks.BASALT, Blocks.BASALT, Blocks.BLACKSTONE, Blocks.BLACKSTONE,
                    Blocks.DEEPSLATE, Blocks.DEEPSLATE, Blocks.COBBLED_DEEPSLATE },
            new Block[] { Blocks.BLACKSTONE_SLAB, Blocks.BLACKSTONE_SLAB, Blocks.POLISHED_BLACKSTONE_SLAB,
                    Blocks.POLISHED_BLACKSTONE_SLAB },
            new Block[] { Blocks.BASALT }, new Block[] { Blocks.BLACKSTONE });
    /** Darker and stonier than the mountains: more deepslate and tuff, little soil, pillars of basalt. */
    private static final Palette CAVE = new Palette(
            new Block[] { Blocks.BASALT, Blocks.BASALT, Blocks.BASALT, Blocks.BASALT, Blocks.SMOOTH_BASALT,
                    Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.BLACKSTONE,
                    Blocks.BLACKSTONE, Blocks.DEEPSLATE, Blocks.DEEPSLATE, Blocks.DEEPSLATE, Blocks.TUFF, Blocks.TUFF,
                    Blocks.TUFF, Blocks.COBBLED_DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.COARSE_DIRT },
            new Block[] { Blocks.DEEPSLATE, Blocks.DEEPSLATE, Blocks.DEEPSLATE, Blocks.BLACKSTONE, Blocks.BLACKSTONE,
                    Blocks.COBBLED_DEEPSLATE, Blocks.TUFF, Blocks.BASALT },
            new Block[] { Blocks.COBBLED_DEEPSLATE_SLAB, Blocks.COBBLED_DEEPSLATE_SLAB, Blocks.BLACKSTONE_SLAB,
                    Blocks.DEEPSLATE_TILE_SLAB },
            new Block[] { Blocks.BASALT, Blocks.BASALT, Blocks.BASALT, Blocks.POLISHED_BASALT, Blocks.POLISHED_BASALT,
                    Blocks.SMOOTH_BASALT },
            new Block[] { Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.DEEPSLATE, Blocks.DEEPSLATE,
                    Blocks.COBBLED_DEEPSLATE, Blocks.BASALT });
    /** Dark weathered rock adrift: mostly blackstone, then basalt and deepslate, hardly any tuff. */
    private static final Palette VOID = new Palette(
            new Block[] { Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.BLACKSTONE,
                    Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.BASALT,
                    Blocks.BASALT, Blocks.BASALT, Blocks.SMOOTH_BASALT, Blocks.SMOOTH_BASALT, Blocks.POLISHED_BLACKSTONE,
                    Blocks.COBBLED_DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.DEEPSLATE, Blocks.TUFF, Blocks.COARSE_DIRT },
            new Block[] { Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.DEEPSLATE,
                    Blocks.DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.BASALT },
            new Block[] { Blocks.BLACKSTONE_SLAB, Blocks.BLACKSTONE_SLAB, Blocks.POLISHED_BLACKSTONE_SLAB },
            new Block[] { Blocks.BASALT }, new Block[] { Blocks.BLACKSTONE });
    private static final Block[] RUBBLE = { Blocks.COBBLED_DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.TUFF,
            Blocks.BLACKSTONE, Blocks.DEEPSLATE };
    private static final Block[] SCREE = { Blocks.GRAVEL, Blocks.GRAVEL, Blocks.COBBLED_DEEPSLATE, Blocks.TUFF,
            Blocks.COBBLED_DEEPSLATE };
    private static final Block[] CRACK = { Blocks.CRACKED_DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES,
            Blocks.DEEPSLATE };
    private static final Block[] CRUST = { Blocks.OBSIDIAN, Blocks.OBSIDIAN, Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN,
            Blocks.BLACKSTONE, Blocks.BLACKSTONE };
    private static final Block[] FLOE = { Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.BASALT };
    /** Lava that falls down a lavafall; still lava where a lavafall springs or runs level. */
    private static final BlockState FALLING_LAVA = Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 8);

    /**
     * Smoke drifts just above the island's lava sea. Biomes are sampled once per 4 blocks of height, so a band of four
     * heights from the surface up always holds exactly one sample.
     */
    private static final int SEA_HAZE_HEIGHT = 3;

    private final LavaArenaVariant variant;
    private final LavaArenaLayout layout;
    private final Palette palette;
    private final Vec3i size;

    LavaArenaTemplate(LavaArenaVariant variant, int area, LavaTerrain terrain, long seed) {
        this.variant = variant;
        layout = new LavaArenaLayout(variant, area, terrain, seed);
        palette = switch (variant) {
            case CAVE -> CAVE;
            case ISLAND -> ISLAND;
            case VOID -> VOID;
            default -> MOUNTAINS;
        };
        size = new Vec3i(layout.width(), HEIGHT, layout.width());
    }

    /** Returns how many further lava columns the enabled forms could not hold; 0 if the share was met. */
    int lavaShortfall() {
        return layout.lavaShortfall();
    }

    @Override
    public ResourceLocation id() {
        return variant.templateId();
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
    public LavaArenaBoundary boundary(BlockPos origin) {
        ArenaEdge edge = layout.shape().edge();
        double center = layout.shape().center() + 0.5;
        return LavaArenaBoundary.of(origin, size,
                edge == null ? null : edge.moved(origin.getX() + center, origin.getZ() + center),
                layout.shape().variant() == LavaArenaVariant.VOID, layout.ceiling() != null);
    }

    /** Above the void, an invisible block without collision marks placed chunks: nothing hides one there. */
    @Override
    public BlockState chunkMarker() {
        return variant == LavaArenaVariant.VOID ? Blocks.STRUCTURE_VOID.defaultBlockState()
                : ArenaTemplate.super.chunkMarker();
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
        if (layout.isVoidColumn(x, z) || y < layout.bottomAt(x, z)) {
            return Blocks.AIR.defaultBlockState();
        }
        if (y == 0 && variant != LavaArenaVariant.VOID) {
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
            return caveAir(x, y, z);
        }
        int ground = layout.groundAt(x, z);
        if (y == ground && entrance.isStair(x, z)) {
            return Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,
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
            return Blocks.LAVA.defaultBlockState();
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
            // Finished flow shapes: the arena's protection keeps the lava from spreading or drying up.
            return falls.top(x, z) == falls.bottom(x, z) ? Blocks.LAVA.defaultBlockState() : FALLING_LAVA;
        }
        if (falls.isFall(x, z) && y >= falls.roofBottom(x, z) && y <= falls.roofTop(x, z)) {
            // The rock above a lavafall's opening in the mountain.
            return pick(palette.rock(), layout.hash(x ^ (y << 20), z, 20)).defaultBlockState();
        }
        LavaArenaCeiling ceiling = layout.ceiling();
        if (ceiling != null) {
            BlockState cave = ceilingBlock(ceiling, x, y, z);
            if (cave != null) {
                return cave;
            }
        }
        if (y <= layout.lavaTopAt(x, z)) {
            return Blocks.LAVA.defaultBlockState();
        }
        return Blocks.AIR.defaultBlockState();
    }

    /**
     * The portal cave and its surrounding rock have their own, quieter biome; smoke drifts over the island's lava sea;
     * everything else is the arena's.
     */
    @Override
    public ResourceKey<Biome> biomeAt(int x, int y, int z) {
        if (containsColumn(x, z) && y >= LavaArenaEntrance.CAVE_FLOOR - 1 && y <= LavaArenaEntrance.ROOF_TOP) {
            byte kind = layout.entranceAt(x, z);
            if (kind == LavaArenaEntrance.CAVE || kind == LavaArenaEntrance.CAVE_ROCK) {
                return ArenaBiomes.LAVA_CAVE;
            }
        }
        if (variant == LavaArenaVariant.ISLAND && containsColumn(x, z) && layout.isSea(x, z)
                && y >= LavaArenaLayout.LAVA_LEVEL && y <= LavaArenaLayout.LAVA_LEVEL + SEA_HAZE_HEIGHT) {
            return ArenaBiomes.LAVA_SEA;
        }
        return ArenaBiomes.LAVA;
    }

    /**
     * Returns the block of the cave layout's ceiling above a column's ground: the lava of a lavafall or pool between
     * its layers, its rock with magma veins, the rock of a formation reaching up into it, or a stalactite; or null.
     */
    private BlockState ceilingBlock(LavaArenaCeiling ceiling, int x, int y, int z) {
        if (ceiling.isFall(x, y, z)) {
            return FALLING_LAVA;
        }
        if (ceiling.isPool(x, y, z)) {
            return Blocks.LAVA.defaultBlockState();
        }
        if (ceiling.isRock(x, y, z)) {
            if (ceiling.isFormationHang(x, y, z)) {
                return formation(ceiling.hangKindAt(x, z), x, y, z).defaultBlockState();
            }
            if (ceiling.isShroomlight(x, y, z)) {
                return Blocks.SHROOMLIGHT.defaultBlockState();
            }
            return ceiling.isVein(x, y, z) ? Blocks.MAGMA_BLOCK.defaultBlockState()
                    : mountainRock(x, y, z).defaultBlockState();
        }
        int underside = ceiling.underside(x, z);
        int length = ceiling.stalactiteLength(x, z);
        int tip = underside - length;
        if (length > 0 && y >= tip && y < underside) {
            if (y >= underside - ceiling.coneLength(x, z)) {
                return pick(palette.foot(), layout.hash(x ^ (y << 20), z, 21)).defaultBlockState();
            }
            return Blocks.POINTED_DRIPSTONE.defaultBlockState()
                    .setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN)
                    .setValue(PointedDripstoneBlock.THICKNESS, y == tip ? DripstoneThickness.TIP : DripstoneThickness.FRUSTUM);
        }
        int vine = ceiling.vineLength(x, z);
        if (vine > 0 && y >= underside - vine && y < underside) {
            // A grown-out tip, so random ticks do not lengthen the vine.
            return y == underside - vine ? Blocks.WEEPING_VINES.defaultBlockState().setValue(GrowingPlantHeadBlock.AGE,
                    GrowingPlantHeadBlock.MAX_AGE) : Blocks.WEEPING_VINES_PLANT.defaultBlockState();
        }
        return null;
    }

    /** Returns the block in the cave's air: a lantern, a plant, roots, lichen or air. */
    private BlockState caveAir(int x, int y, int z) {
        LavaArenaEntrance entrance = layout.entrance();
        LavaArenaDecor decor = layout.decor();
        int fixture = entrance.fixtureAt(x, y, z);
        if (fixture == LavaArenaEntrance.LANTERN) {
            return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        }
        if (fixture == LavaArenaEntrance.CHAIN) {
            return Blocks.CHAIN.defaultBlockState();
        }
        if (y == LavaArenaEntrance.CAVE_FLOOR + 1 && decor.coverAt(x, z) == LavaArenaDecor.MUSHROOM) {
            return Blocks.BROWN_MUSHROOM.defaultBlockState();
        }
        if (decor.isHangingRoots(x, y, z)) {
            return Blocks.HANGING_ROOTS.defaultBlockState();
        }
        return decor.isLichen(x, y, z) ? lichen(x, y, z) : Blocks.AIR.defaultBlockState();
    }

    /**
     * Returns the decoration above the ground of a column outside the cave: a plant, a stalagmite or a bump; or
     * null.
     */
    private BlockState decoration(int x, int y, int z, int ground) {
        LavaArenaDecor decor = layout.decor();
        if (layout.entranceAt(x, z) == LavaArenaEntrance.CAVE) {
            return null;
        }
        int up = y - ground;
        return switch (decor.coverAt(x, z)) {
            // A bottom slab, the default state, raises the floor by half a block.
            case LavaArenaDecor.BUMP -> up == 1 ? pick(palette.slabs(), layout.hash(x, z, 22)).defaultBlockState() : null;
            case LavaArenaDecor.DEAD_BUSH -> up == 1 ? Blocks.DEAD_BUSH.defaultBlockState() : null;
            case LavaArenaDecor.MUSHROOM -> up == 1 ? Blocks.BROWN_MUSHROOM.defaultBlockState() : null;
            case LavaArenaDecor.STALAGMITE -> stalagmite(up, decor.stalagmiteHeight(x, z));
            default -> null;
        };
    }

    /** Returns the mountains' rock at a block: one of its strata, otherwise the normal mix. */
    private Block mountainRock(int x, int y, int z) {
        Block stratum = stone(layout.decor().stratumAt(x, y, z));
        return stratum != null ? stratum : pick(palette.rock(), layout.hash(x ^ (y << 20), z, 20));
    }

    private boolean touchesCaveAir(int x, int y, int z) {
        LavaArenaEntrance cave = layout.entrance();
        return cave.isCaveAir(x + 1, y, z) || cave.isCaveAir(x - 1, y, z) || cave.isCaveAir(x, y + 1, z)
                || cave.isCaveAir(x, y - 1, z) || cave.isCaveAir(x, y, z + 1) || cave.isCaveAir(x, y, z - 1);
    }

    private static Block stone(byte kind) {
        return switch (kind) {
            case LavaArenaDecor.TUFF -> Blocks.TUFF;
            case LavaArenaDecor.BLACKSTONE -> Blocks.BLACKSTONE;
            case LavaArenaDecor.BASALT -> Blocks.BASALT;
            case LavaArenaDecor.CALCITE -> Blocks.CALCITE;
            default -> null;
        };
    }

    /** Returns the pointed dripstone of a stalagmite at a height above its ground, or null above its tip. */
    private static BlockState stalagmite(int up, int height) {
        if (up < 1 || up > height) {
            return null;
        }
        return Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.UP)
                .setValue(PointedDripstoneBlock.THICKNESS, up == height ? DripstoneThickness.TIP : DripstoneThickness.FRUSTUM);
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

    private Block formation(byte kind, int x, int y, int z) {
        if (kind == LavaArenaRocks.BASALT) {
            return Blocks.BASALT;
        }
        long roll = layout.hash(x ^ (y << 20), z, 21);
        if (kind == LavaArenaRocks.FLOE) {
            return FLOE[(int) (roll % FLOE.length)];
        }
        if (kind == LavaArenaRocks.HEAP) {
            return RUBBLE[(int) (roll % RUBBLE.length)];
        }
        if (kind == LavaArenaRocks.PILLAR || kind == LavaArenaRocks.THIN_PILLAR || kind == LavaArenaRocks.STUMP) {
            return pick(palette.shaft(), layout.hash(x, z, 23));
        }
        if (kind == LavaArenaRocks.PILLAR_FOOT) {
            return pick(palette.foot(), roll);
        }
        return pick(palette.rock(), roll);
    }

    private static Block pick(Block[] blocks, long roll) {
        return blocks[(int) (roll % blocks.length)];
    }

    private Block solid(int x, int y, int z, int ground) {
        long roll = layout.hash(x ^ (y << 20), z, 20);
        if (layout.isLava(x, z)) {
            return y >= ground - 1 ? Blocks.BLACKSTONE : deepRock(x, y, z);
        }
        byte entrance = layout.entranceAt(x, z);
        if (entrance == LavaArenaEntrance.CAVE && y <= LavaArenaEntrance.CAVE_FLOOR) {
            if (layout.entrance().isLanding(x, z)) {
                return y == LavaArenaEntrance.CAVE_FLOOR ? Blocks.POLISHED_BASALT : Blocks.BLACKSTONE;
            }
            Block patch = stone(layout.decor().caveStoneAt(x, y, z));
            if (patch != null) {
                return patch;
            }
            return y >= LavaArenaEntrance.CAVE_FLOOR - 2 ? Blocks.BLACKSTONE : Blocks.DEEPSLATE;
        }
        if (entrance == LavaArenaEntrance.CAVE || entrance == LavaArenaEntrance.CAVE_ROCK) {
            Block patch = stone(layout.decor().caveStoneAt(x, y, z));
            if (patch != null) {
                return patch;
            }
            // The strata run on through the mountain above and beside the cave, but not along its own walls.
            return touchesCaveAir(x, y, z) ? pick(palette.rock(), roll) : mountainRock(x, y, z);
        }
        if (entrance != LavaArenaEntrance.OPEN && entrance != LavaArenaEntrance.APRON) {
            // Terrace, landings, worn steps and the railing's base.
            return y == ground ? Blocks.POLISHED_BLACKSTONE : y >= ground - 2 ? Blocks.BLACKSTONE : Blocks.DEEPSLATE;
        }
        if (layout.falls().isFall(x, z)) {
            // The groove's bed, like the bed of the lava it flows into.
            return y >= ground - 1 ? Blocks.BLACKSTONE : layout.mountainDepth(x, z) > 0 ? pick(palette.rock(), roll)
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
        LavaArenaDecor decor = layout.decor();
        if (depth > 0) {
            if (decor.isGlowCrack(x, y, z)) {
                return Blocks.MAGMA_BLOCK;
            }
            if (y == ground && decor.floorAt(x, z) == LavaArenaDecor.SCREE) {
                return SCREE[(int) (roll % SCREE.length)];
            }
            if (variant == LavaArenaVariant.ISLAND && !layout.shape().isInBulge(x, z)
                    && layout.shape().rangeDepth(x, z) < 0) {
                // The island's shore sinking to the sea is floor, not a mountain's foot.
                if (y == ground) {
                    return decor.isSeaCrust(x, z) ? CRUST[(int) (roll % CRUST.length)] : floorSurface(roll);
                }
                return y >= ground - 2 ? Blocks.BLACKSTONE : Blocks.DEEPSLATE;
            }
            if (depth < layout.footWidth(x, z) && y >= ground - 2) {
                return RUBBLE[(int) (roll % RUBBLE.length)];
            }
            return mountainRock(x, y, z);
        }
        if (y == ground) {
            if (layout.isMagma(x, z)) {
                return Blocks.MAGMA_BLOCK;
            }
            if (layout.isObsidian(x, z)) {
                return Blocks.OBSIDIAN;
            }
            if (decor.isSeaCrust(x, z)) {
                return CRUST[(int) (roll % CRUST.length)];
            }
            return switch (decor.floorAt(x, z)) {
                case LavaArenaDecor.DIRT -> soil(roll);
                case LavaArenaDecor.CRACK -> CRACK[(int) (roll % CRACK.length)];
                case LavaArenaDecor.SCREE -> SCREE[(int) (roll % SCREE.length)];
                case LavaArenaDecor.CRUST -> CRUST[(int) (roll % CRUST.length)];
                // A bottom slab, the default state, sinks the top face by half a block.
                case LavaArenaDecor.DIP -> pick(palette.slabs(), roll);
                case LavaArenaDecor.GEYSER -> ModBlocks.GEYSER.get();
                default -> floorSurface(roll);
            };
        }
        return y >= ground - 2 ? Blocks.BLACKSTONE : deepRock(x, y, z);
    }

    /** Returns the rock deep below the floor; above the void it shows from below, so it takes the palette's rock. */
    private Block deepRock(int x, int y, int z) {
        return variant == LavaArenaVariant.VOID ? mountainRock(x, y, z) : Blocks.DEEPSLATE;
    }

    /** Returns a top block of the plain floor from the palette, soil standing for coarse dirt or podzol. */
    private Block floorSurface(long roll) {
        Block surface = pick(palette.floor(), roll);
        return surface == Blocks.COARSE_DIRT ? soil(roll / palette.floor().length) : surface;
    }

    /** Returns coarse dirt or podzol, each for half of the rolls. */
    private static Block soil(long roll) {
        return roll % 2 == 0 ? Blocks.PODZOL : Blocks.COARSE_DIRT;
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
