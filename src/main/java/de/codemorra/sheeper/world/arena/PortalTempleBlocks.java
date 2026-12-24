package de.codemorra.sheeper.world.arena;

import java.util.HashMap;
import java.util.Map;

import javax.annotation.Nullable;

import de.codemorra.sheeper.block.PortalInscriptionBlock;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Gives the {@link PortalTemple} of a layout and its {@link PortalTempleDecay} their blocks, in the layout's
 * coordinates. The masonry follows the undamaged plan, so the layout's rough rock shows in the holes; only beside a hole
 * in the ceiling the wall goes on.
 */
final class PortalTempleBlocks {
    /** A cover grows where its noise, at this feature size, exceeds the value (test values). */
    private static final double COVER_SCALE = 3;
    private static final double FLOOR_COVER_FROM = 0.62;
    private static final double WALL_COVER_FROM = 0.62;
    private static final double CEILING_COVER_FROM = 0.6;
    /** A wall's cover hangs at least this high above the floor. */
    private static final int WALL_COVER_HEIGHT = 2;

    private final LavaArenaLayout layout;
    private final LavaArenaEntrance entrance;
    private final PortalTempleDecay decay;
    private final PortalTempleStyle style;

    PortalTempleBlocks(LavaArenaLayout layout, PortalTempleStyle style) {
        this.layout = layout;
        entrance = layout.entrance();
        decay = entrance.decay();
        this.style = style;
    }

    /** Returns the masonry, floor or ceiling at a block outside the temple's air, or null where the layout's rock lies. */
    @Nullable
    Block rock(int x, int y, int z) {
        if (entrance.portalAt(x - layout.shape().outX(), y, z - layout.shape().outZ())
                == LavaArenaEntrance.PORTAL_OPENING) {
            return style.backdrop();
        }
        Block block = plainRock(x, y, z);
        if (block == null || !style.rainbow()) {
            return block;
        }
        return ArenaColors.wool(isPilaster(row(x, z), layout.shape().lateral(x, z)) && touchesAir(x, y, z)
                ? ArenaColors.band(y - entrance.caveFloor(), 1) : BasinArenaTemplate.rainbowColor(layout, x, y, z));
    }

    @Nullable
    private Block plainRock(int x, int y, int z) {
        byte kind = layout.entranceAt(x, z);
        if (kind != LavaArenaEntrance.CAVE && kind != LavaArenaEntrance.CAVE_ROCK) {
            return null;
        }
        int row = row(x, z);
        int lateral = layout.shape().lateral(x, z);
        boolean niche = PortalTemple.isNiche(row, lateral);
        if (kind == LavaArenaEntrance.CAVE && !niche && y <= entrance.surface(x, z)) {
            if (y == entrance.surface(x, z)) {
                return pick(lateral == 0 || lateral == 1 ? style.aisle() : style.floor(), x, y, z);
            }
            return touchesAir(x, y, z) ? pick(style.masonry(), x, y, z) : style.belowFloor();
        }
        if (!niche && isPlannedAir(x, y - 1, z)) {
            return pick(style.ceiling(), x, y, z);
        }
        if (!touchesAir(x, y, z)) {
            // The wall goes on behind a hole in the ceiling beside it.
            return besideCeilingHole(x, y, z) ? pick(style.masonry(), x, y, z) : null;
        }
        if (isPilaster(row, lateral)) {
            return isWallEnd(x, y, z) ? style.capital() : style.pilaster();
        }
        return isBelowCeiling(x, y, z) ? style.band() : pick(style.masonry(), x, y, z);
    }

    /** Returns the block in the temple's air: a fixture, rubble, growth or air. */
    BlockState air(int x, int y, int z) {
        int row = row(x, z);
        int lateral = layout.shape().lateral(x, z);
        int height = y - entrance.caveFloor();
        byte rubble = decay.rubble(row, lateral, height);
        if (rubble == PortalTempleDecay.GONE) {
            return Blocks.AIR.defaultBlockState();
        }
        if (rubble == PortalTempleDecay.SLAB) {
            return slab(x, y, z);
        }
        if (rubble == PortalTempleDecay.CEILING_SLAB) {
            return slab(x, y, z).setValue(SlabBlock.TYPE, SlabType.TOP);
        }
        if (rubble == PortalTempleDecay.BLOCK) {
            return (style.rainbow() ? ArenaColors.wool(BasinArenaTemplate.rainbowColor(layout, x, y, z))
                    : pick(style.masonry(), x, y, z)).defaultBlockState();
        }
        if (rubble >= PortalTempleDecay.STAIR) {
            return stairs(x, y, z).setValue(StairBlock.FACING,
                    Direction.from2DDataValue(rubble - PortalTempleDecay.STAIR));
        }
        if (!PortalTemple.isAir(row, lateral, height)) {
            return growth(x, y, z, row, lateral);
        }
        return switch (PortalTemple.fixture(row, lateral, height)) {
            case PortalTemple.CANDLE -> pick(style.candles(), x, y, z).defaultBlockState()
                    .setValue(CandleBlock.CANDLES, 1 + (int) (layout.hash(x ^ (y << 20), z, 601) % 3))
                    .setValue(CandleBlock.LIT, rubble != PortalTempleDecay.BURNT_OUT);
            case PortalTemple.STAIR -> stairs(x, y, z).setValue(StairBlock.FACING, inwards());
            // Its closed side faces the corridor, so the ceiling rises behind it.
            case PortalTemple.CEILING_STAIR -> stairs(x, y, z).setValue(StairBlock.FACING, inwards().getOpposite())
                    .setValue(StairBlock.HALF, Half.TOP);
            default -> growth(x, y, z, row, lateral);
        };
    }

    /** Returns the inscription on the pier by position; its readers come from the portal. */
    Map<BlockPos, BlockState> inscription() {
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        ArenaShape shape = layout.shape();
        int axial = entrance.mouth() + PortalTemple.INSCRIPTION_ROW;
        // The readers look out of the temple.
        Direction right = inwards().getOpposite().getClockWise();
        boolean mirrored = shape.columnX(axial, 1) - shape.columnX(axial, 0) != right.getStepX()
                || shape.columnZ(axial, 1) - shape.columnZ(axial, 0) != right.getStepZ();
        for (int lateral = 0; lateral <= 1; lateral++) {
            for (int up = 0; up <= 1; up++) {
                blocks.put(new BlockPos(shape.columnX(axial, lateral),
                                entrance.caveFloor() + PortalTemple.INSCRIPTION_HEIGHT + up,
                                shape.columnZ(axial, lateral)),
                        ModBlocks.PORTAL_INSCRIPTION.get().defaultBlockState()
                                .setValue(PortalInscriptionBlock.FACING, inwards())
                                .setValue(PortalInscriptionBlock.PART,
                                        PortalInscriptionBlock.Part.of(up == 1, lateral == 1 != mirrored))
                                .setValue(PortalInscriptionBlock.STYLE, style.inscription()));
            }
        }
        return blocks;
    }

    private BlockState growth(int x, int y, int z, int row, int lateral) {
        BlockState air = Blocks.AIR.defaultBlockState();
        if (!PortalTemple.isOvergrown(row)) {
            return air;
        }
        if (y == entrance.surface(x, z) + 1) {
            return style.floorCover() != null && !entrance.isCaveAir(x, y - 1, z) && !PortalTemple.isChestPlace(row, lateral)
                    && layout.noise(602, x / COVER_SCALE, z / COVER_SCALE) > FLOOR_COVER_FROM
                    ? style.floorCover().defaultBlockState() : air;
        }
        if (style.wallCover() != null && y > entrance.surface(x, z) + WALL_COVER_HEIGHT) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                int nx = x + side.getStepX();
                int nz = z + side.getStepZ();
                if (!entrance.isCaveAir(nx, y, nz) && layout.noise(603, (nx + nz) / COVER_SCALE, y / COVER_SCALE
                        + side.get2DDataValue() * 16) > WALL_COVER_FROM) {
                    return style.wallCover().defaultBlockState().setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side),
                            true);
                }
            }
        }
        return style.ceilingCover() != null && !entrance.isCaveAir(x, y + 1, z)
                && layout.noise(604, x / COVER_SCALE, z / COVER_SCALE) > CEILING_COVER_FROM
                ? style.ceilingCover() : air;
    }

    private BlockState stairs(int x, int y, int z) {
        return (style.rainbow() ? ModBlocks.getArenaWoolStairs(BasinArenaTemplate.rainbowColor(layout, x, y, z))
                : style.stairs()).defaultBlockState();
    }

    private BlockState slab(int x, int y, int z) {
        return (style.rainbow() ? ModBlocks.getArenaWoolSlab(BasinArenaTemplate.rainbowColor(layout, x, y, z))
                : style.slab()).defaultBlockState();
    }

    /** Returns whether a column of rock is a pilaster or one of the pier's edges. */
    private static boolean isPilaster(int row, int lateral) {
        return PortalTemple.isPilasterRow(row) && (lateral == -2 || lateral == 3)
                || PortalTemple.isPier(row, lateral) && (lateral == -1 || lateral == 2);
    }

    /** Returns whether a block belongs to the undamaged temple's air. */
    private boolean isPlannedAir(int x, int y, int z) {
        return PortalTemple.isAir(row(x, z), layout.shape().lateral(x, z), y - entrance.caveFloor());
    }

    private int row(int x, int z) {
        return layout.shape().axial(x, z) - entrance.mouth();
    }

    /** Returns the direction from the mouth to the portal. */
    private Direction inwards() {
        return Direction.fromNormal(layout.shape().outX(), 0, layout.shape().outZ());
    }

    private boolean touchesAir(int x, int y, int z) {
        for (Direction side : Direction.values()) {
            if (isPlannedAir(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ())) {
                return true;
            }
        }
        return false;
    }

    private boolean besideCeilingHole(int x, int y, int z) {
        int height = y - entrance.caveFloor();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int row = row(x + side.getStepX(), z + side.getStepZ());
            int lateral = layout.shape().lateral(x + side.getStepX(), z + side.getStepZ());
            if (height == PortalTemple.roomTop(row) + 1 && PortalTemple.isOpen(row, lateral)
                    && !PortalTemple.isNiche(row, lateral) && decay.isGap(row, lateral, height)) {
                return true;
            }
        }
        return false;
    }

    /** Returns whether a block stands beside the air of a room rather than of a niche. */
    private boolean besideRoom(int x, int y, int z) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int nx = x + side.getStepX();
            int nz = z + side.getStepZ();
            if (isPlannedAir(nx, y, nz) && !PortalTemple.isNiche(row(nx, nz), layout.shape().lateral(nx, nz))) {
                return true;
            }
        }
        return false;
    }

    /** Returns whether a wall block belongs to the course below a room's ceiling. */
    private boolean isBelowCeiling(int x, int y, int z) {
        return besideRoom(x, y, z) && !besideRoom(x, y + 1, z);
    }

    private boolean isWallEnd(int x, int y, int z) {
        return isBelowCeiling(x, y, z) || !besideRoom(x, y - 1, z);
    }

    private Block pick(Block[] palette, int x, int y, int z) {
        return BasinArenaTemplate.pick(palette, layout.hash(x ^ (y << 20), z, 600));
    }
}
