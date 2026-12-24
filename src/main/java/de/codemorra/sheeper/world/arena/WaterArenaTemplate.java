package de.codemorra.sheeper.world.arena;

import java.util.HashMap;
import java.util.Map;

import de.codemorra.sheeper.block.ArenaBarrierBlock;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A water arena on the shared {@link BasinArenaTemplate}: the basin's data stage lifted by the arena's water depth, so
 * that a level of the basin becomes the water surface and the floor of the fight lies up to that depth below it. The
 * portal room and everything the layout keeps stand on the lifted basin unchanged; each layout decides which columns
 * it floods and how deep their floor lies.
 */
abstract class WaterArenaTemplate extends BasinArenaTemplate {
    protected final int depth;
    private final ResourceKey<Biome> biome;
    private final int waterLevel;
    private final Vec3i size;

    /**
     * @param variant the layout, whose template ID a reservation stores and whose biome its arenas get
     * @param layout the data stage to place, lifted by the depth
     * @param depth blocks from the water surface down to the deepest point of the floor where the fight takes place
     * @param waterLevel the basin's level, in its own coordinates, that becomes the water surface
     */
    WaterArenaTemplate(WaterArenaVariant variant, LavaArenaLayout layout, int depth, int waterLevel) {
        super(variant.templateId(), layout);
        this.depth = depth;
        biome = variant.biome();
        this.waterLevel = waterLevel;
        size = new Vec3i(layout.width(), HEIGHT + depth, layout.width());
    }

    /** Returns the y of the top water block. */
    int surface() {
        return waterLevel + depth;
    }

    /** Returns the y of the deepest water block where the fight takes place, right above the deepest floor. */
    int lowestWater() {
        return surface() - depth + 1;
    }

    /**
     * Returns the horizontal radius of the open clearing in the layout's middle, inside its ring if it has one, around
     * {@link #center()}: the boss's home zone, where it waits for its fight.
     */
    abstract double homeRadius();

    /** Returns the blocks of the layout's portal temple. */
    abstract PortalTempleBlocks temple();

    @Override
    public Map<BlockPos, BlockState> inscription() {
        Map<BlockPos, BlockState> lifted = new HashMap<>();
        temple().inscription().forEach((pos, state) -> lifted.put(pos.above(depth), state));
        return lifted;
    }

    /** Returns blocks from the water surface down to the deepest point of the floor where the fight takes place. */
    int depth() {
        return depth;
    }

    @Override
    public Vec3i size() {
        return size;
    }

    @Override
    public BlockPos center() {
        return super.center().above(depth);
    }

    @Override
    public BlockPos arrival() {
        return super.arrival().above(depth);
    }

    /** The basin's ceiling, lifted with it, over a floor on the bedrock below the deepest water. */
    @Override
    public ArenaBoundary boundary(BlockPos origin) {
        ArenaBoundary lifted = super.boundary(origin.above(depth));
        return new ArenaBoundary(lifted.minX(), lifted.minZ(), lifted.maxX(), lifted.maxZ(),
                origin.getY() + ArenaBoundary.BOTTOM, lifted.ceiling(), lifted.edge(), lifted.voidEdge(),
                lifted.roofed());
    }

    /**
     * Returns the block of a column that the layout places as it is, lifted by the depth, with the layout's rock below
     * its lowest layer down to the bedrock; air outside the portal cave up to the water surface is water, so no pocket
     * of air stands beside the flooded columns.
     */
    protected BlockState liftedBlock(int x, int y, int z) {
        int layoutY = y - depth;
        if (layoutY > 0) {
            BlockState block = super.blockAt(x, layoutY, z);
            return block.isAir() && y <= surface() && !layout.entrance().isCaveAir(x, layoutY, z) ? fluid() : block;
        }
        return y == 0 ? Blocks.BEDROCK.defaultBlockState() : mountainRock(x, y, z).defaultBlockState();
    }

    @Override
    protected BlockState fluid() {
        return Blocks.WATER.defaultBlockState();
    }

    @Override
    protected ArenaPortalBlock.Type portalType() {
        return ArenaPortalBlock.Type.WATER;
    }

    @Override
    protected ArenaBarrierBlock.Element barrierElement() {
        return ArenaBarrierBlock.Element.WATER;
    }

    @Override
    public ResourceKey<Biome> biomeAt(int x, int y, int z) {
        return biome;
    }
}
