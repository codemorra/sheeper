package de.codemorra.sheeper.world.arena;

import javax.annotation.Nullable;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

/** Gives the {@link PortalTemple} of a layout its blocks, in the layout's coordinates. */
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
    private final PortalTempleStyle style;

    PortalTempleBlocks(LavaArenaLayout layout, PortalTempleStyle style) {
        this.layout = layout;
        entrance = layout.entrance();
        this.style = style;
    }

    /** Returns the masonry, floor or ceiling at a block outside the temple's air, or null where the layout's rock lies. */
    @Nullable
    Block rock(int x, int y, int z) {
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
        if (!niche && entrance.isCaveAir(x, y - 1, z)) {
            return pick(style.ceiling(), x, y, z);
        }
        if (!touchesAir(x, y, z)) {
            return null;
        }
        if (PortalTemple.isPilasterRow(row) && (lateral == -2 || lateral == 3)
                || PortalTemple.isPier(row, lateral) && (lateral == -1 || lateral == 2)) {
            return isWallEnd(x, y, z) ? style.capital() : style.pilaster();
        }
        return isBelowCeiling(x, y, z) ? style.band() : pick(style.masonry(), x, y, z);
    }

    /** Returns the block in the temple's air: a fixture, growth or air. */
    BlockState air(int x, int y, int z) {
        int row = row(x, z);
        int lateral = layout.shape().lateral(x, z);
        return switch (PortalTemple.fixture(row, lateral, y - entrance.caveFloor())) {
            case PortalTemple.CANDLE -> pick(style.candles(), x, y, z).defaultBlockState()
                    .setValue(CandleBlock.CANDLES, 1 + (int) (layout.hash(x ^ (y << 20), z, 601) % 3))
                    .setValue(CandleBlock.LIT, true);
            case PortalTemple.STAIR -> style.stairs().defaultBlockState().setValue(StairBlock.FACING, inwards());
            // Its closed side faces the corridor, so the ceiling rises behind it.
            case PortalTemple.CEILING_STAIR -> style.stairs().defaultBlockState()
                    .setValue(StairBlock.FACING, inwards().getOpposite()).setValue(StairBlock.HALF, Half.TOP);
            default -> growth(x, y, z, row, lateral);
        };
    }

    private BlockState growth(int x, int y, int z, int row, int lateral) {
        BlockState air = Blocks.AIR.defaultBlockState();
        if (!PortalTemple.isOvergrown(row)) {
            return air;
        }
        if (y == entrance.surface(x, z) + 1) {
            return style.floorCover() != null && !PortalTemple.isChestPlace(row, lateral)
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
                ? style.ceilingCover().defaultBlockState() : air;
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
            if (entrance.isCaveAir(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ())) {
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
            if (entrance.isCaveAir(nx, y, nz) && !PortalTemple.isNiche(row(nx, nz), layout.shape().lateral(nx, nz))) {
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
