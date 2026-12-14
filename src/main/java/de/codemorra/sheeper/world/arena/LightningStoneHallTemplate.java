package de.codemorra.sheeper.world.arena;

import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The portal hall that the forest and the island share, built like the desert's temple inside their natural, mossy
 * rock: a straight corridor and a rectangular hall with walls of stone bricks, partly mossy and cracked, with a band of
 * chiseled stone bricks every few blocks; a stone brick floor with patches of mossy cobblestone and moss; a stone brick
 * ceiling, partly mossy, with hanging roots and vines. Pillars stand along the hall's side walls, of the layout's
 * {@link #hallPillar kind}, and carry wall torches, two lanterns hang on chains before the portal, mossy rubble lies along the walls and some glow lichen
 * grows on them. The portal's frame is mossy cobblestone with chiseled stone brick corners.
 */
abstract class LightningStoneHallTemplate extends LightningBasinTemplate {
    /** The hall's walls between their bands: stone bricks, partly mossy and cracked (test values). */
    private static final Block[] MASONRY = { Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS,
            Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS };
    /** Every this many blocks above the cave floor a band of chiseled stone bricks runs along the hall's walls. */
    private static final int BAND_STEP = 4;
    /**
     * The floor's patches lie where their noise, at this feature size, exceeds the value; half of them are moss, the
     * rest mossy cobblestone, and moss carpet covers this share of the moss beside the way to the portal, in percent
     * (test values).
     */
    private static final double FLOOR_PATCH_SCALE = 3;
    private static final double FLOOR_PATCH_FROM = 0.25;
    private static final int MOSS_PERCENT = 50;
    private static final int MOSS_CARPET_PERCENT = 40;
    /** Share of the ceiling of mossy stone bricks, in percent (test value). */
    private static final int MOSSY_CEILING_PERCENT = 25;
    /** Share of the air below the ceiling with hanging roots or vines, in percent (test value). */
    private static final int HANGING_PERCENT = 6;
    /**
     * The hall's pillars stand against its side walls every this many rows, the first one row in front of the portal's
     * row, as in the desert's temple; torches hang on their inner faces this high above the floor.
     */
    private static final int PILLAR_STEP = 3;
    private static final int PILLAR_OFFSET = 1;
    private static final int TORCH_HEIGHT = 3;
    /** Share of the cave floor's columns along a wall with rubble, in percent (test value). */
    private static final int RUBBLE_PERCENT = 12;
    /** Share of the air blocks against a wall with glow lichen, in percent (test value). */
    private static final int LICHEN_PERCENT = 4;

    LightningStoneHallTemplate(ResourceLocation id, LavaArenaLayout layout) {
        super(id, layout);
    }

    /** Mossy cobblestone, with chiseled stone bricks in the corners, which touch the opening only diagonally. */
    @Override
    protected Block portalFrame(int x, int y, int z) {
        LavaArenaEntrance entrance = layout.entrance();
        for (Direction side : Direction.values()) {
            if (entrance.portalAt(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ())
                    == LavaArenaEntrance.PORTAL_OPENING) {
                return portalFrame();
            }
        }
        return Blocks.CHISELED_STONE_BRICKS;
    }

    /** The hall's walls: stone bricks with a band of chiseled stone bricks every few blocks above the cave floor. */
    private Block masonry(int x, int y, int z) {
        if (Math.floorMod(y - layout.entrance().caveFloor(), BAND_STEP) == BAND_STEP - 1) {
            return Blocks.CHISELED_STONE_BRICKS;
        }
        return pick(MASONRY, layout.hash(x ^ (y << 20), z, 21));
    }

    /** Returns whether a cave floor column lies in a patch of moss or mossy cobblestone. */
    private boolean isFloorPatch(int x, int z) {
        return layout.noise(116, x / FLOOR_PATCH_SCALE, z / FLOOR_PATCH_SCALE) > FLOOR_PATCH_FROM;
    }

    private boolean isMoss(int x, int z) {
        return isFloorPatch(x, z) && Math.floorMod(layout.hash(x, z, 117), 100) < MOSS_PERCENT;
    }

    /**
     * The built hall: a stone brick floor with mossy patches on stone, a ceiling of stone bricks and walls of masonry
     * where they touch the cave's air; null elsewhere, where the layout's natural rock lies.
     */
    @Override
    protected Block caveRock(int x, int y, int z, long roll) {
        LavaArenaEntrance entrance = layout.entrance();
        byte kind = layout.entranceAt(x, z);
        int caveFloor = entrance.caveFloor();
        if (kind == LavaArenaEntrance.CAVE && y <= caveFloor) {
            if (y < caveFloor) {
                return Blocks.STONE;
            }
            if (!isFloorPatch(x, z)) {
                return Blocks.STONE_BRICKS;
            }
            return isMoss(x, z) ? Blocks.MOSS_BLOCK : Blocks.MOSSY_COBBLESTONE;
        }
        if (kind != LavaArenaEntrance.CAVE && kind != LavaArenaEntrance.CAVE_ROCK) {
            return null;
        }
        if (entrance.isCaveAir(x, y - 1, z)) {
            return Math.floorMod(layout.hash(x ^ (y << 20), z, 118), 100) < MOSSY_CEILING_PERCENT
                    ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS;
        }
        return touchesCaveAir(x, y, z) ? masonry(x, y, z) : null;
    }

    /**
     * Pillars along the hall's side walls with a torch on each one's inner face, lanterns on chains before
     * the portal, rubble along the walls, moss carpet on moss beside the way, roots and vines below the ceiling and
     * glow lichen on the walls; otherwise air.
     */
    @Override
    protected BlockState caveAir(int x, int y, int z) {
        LavaArenaEntrance entrance = layout.entrance();
        int fixture = entrance.fixtureAt(x, y, z);
        if (fixture == LavaArenaEntrance.LANTERN) {
            return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        }
        if (fixture == LavaArenaEntrance.CHAIN) {
            return Blocks.CHAIN.defaultBlockState();
        }
        int caveFloor = entrance.caveFloor();
        int lateral = layout.shape().lateral(x, z);
        boolean tunnel = entrance.isTunnel(x, z);
        int wallLeft = tunnel ? entrance.mouthLeft() : LavaArenaEntrance.BUILT_HALL_LEFT;
        int wallRight = tunnel ? entrance.mouthRight() : LavaArenaEntrance.BUILT_HALL_RIGHT;
        boolean againstWall = lateral == wallLeft || lateral == wallRight;
        boolean pillarRow = !tunnel
                && Math.floorMod(entrance.back() - layout.shape().axial(x, z), PILLAR_STEP) == PILLAR_OFFSET;
        if (pillarRow && againstWall) {
            return hallPillar(x, y, z);
        }
        if (pillarRow && (lateral == wallLeft + 1 || lateral == wallRight - 1) && y == caveFloor + TORCH_HEIGHT) {
            // Facing away from the pillar it hangs on, into the hall.
            int sign = lateral == wallLeft + 1 ? 1 : -1;
            Direction facing = Direction.fromNormal(-layout.shape().outZ() * sign, 0, layout.shape().outX() * sign);
            return Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, facing);
        }
        boolean decorated = !entrance.isNearBarrier(x, z) && !entrance.isLanding(x, z);
        if (decorated && y == caveFloor + 1) {
            if (againstWall && Math.floorMod(layout.hash(x, z, 119), 100) < RUBBLE_PERCENT) {
                return Blocks.MOSSY_COBBLESTONE_SLAB.defaultBlockState();
            }
            // Beside the way to the portal only, so the way stays level.
            if ((lateral < -1 || lateral > 2) && isMoss(x, z)
                    && Math.floorMod(layout.hash(x, z, 120), 100) < MOSS_CARPET_PERCENT) {
                return Blocks.MOSS_CARPET.defaultBlockState();
            }
        }
        if (decorated && !entrance.isCaveAir(x, y + 1, z)
                && Math.floorMod(layout.hash(x ^ (y << 20), z, 121), 100) < HANGING_PERCENT) {
            return layout.hash(x, z, 122) % 2 == 0 ? Blocks.HANGING_ROOTS.defaultBlockState()
                    : Blocks.VINE.defaultBlockState().setValue(VineBlock.UP, true);
        }
        if (decorated && y > caveFloor + 1 && Math.floorMod(layout.hash(x ^ (y << 20), z, 123), 100) < LICHEN_PERCENT) {
            return lichen(x, y, z);
        }
        return Blocks.AIR.defaultBlockState();
    }

    /** Returns a block of a pillar against the hall's side walls: spruce logs, as in the forest. */
    protected BlockState hallPillar(int x, int y, int z) {
        return Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
    }

    /** Glow lichen on the faces of an air block that touch the hall's walls, or air if none does. */
    private BlockState lichen(int x, int y, int z) {
        LavaArenaEntrance entrance = layout.entrance();
        BlockState lichen = Blocks.GLOW_LICHEN.defaultBlockState();
        boolean any = false;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int nx = x + side.getStepX();
            int nz = z + side.getStepZ();
            boolean wall = !entrance.isCaveAir(nx, y, nz)
                    && entrance.portalAt(nx, y, nz) == LavaArenaEntrance.NO_PORTAL;
            lichen = lichen.setValue(MultifaceBlock.getFaceProperty(side), wall);
            any |= wall;
        }
        return any ? lichen : Blocks.AIR.defaultBlockState();
    }
}
