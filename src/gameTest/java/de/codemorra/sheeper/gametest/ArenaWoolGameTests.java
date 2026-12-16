package de.codemorra.sheeper.gametest;

import java.util.ArrayList;
import java.util.List;

import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Contracts of the arena wool and its slabs, stairs and walls that rainbow arenas build with: they never burn, so
 * neither lava nor fire beside them can set an arena alight, and players cannot obtain them.
 */
final class ArenaWoolGameTests {
    private ArenaWoolGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("arena_wool_never_burns", ArenaWoolGameTests::neverBurns));
        tests.add(new SheeperGameTests.Scenario("arena_wool_has_no_item", ArenaWoolGameTests::noItem));
    }

    /** Every colour's arena wool and its slab, stairs and wall. */
    private static List<Block> allShapes() {
        List<Block> blocks = new ArrayList<>();
        for (DyeColor color : DyeColor.values()) {
            blocks.add(ModBlocks.getArenaWool(color));
            blocks.add(ModBlocks.getArenaWoolSlab(color));
            blocks.add(ModBlocks.getArenaWoolStairs(color));
            blocks.add(ModBlocks.getArenaWoolWall(color));
        }
        return blocks;
    }

    /**
     * Lava and fire ask a neighbour's flammability on every face; for arena wool and its shapes it is zero on all of
     * them.
     */
    private static void neverBurns(GameTestContext context) {
        int x = 1;
        for (Block block : allShapes()) {
            context.setBlock(x % 16, 1, 1 + x / 16, block);
            BlockPos pos = context.pos(x % 16, 1, 1 + x / 16);
            BlockState state = context.level.getBlockState(pos);
            for (Direction face : Direction.values()) {
                context.expect(!state.isFlammable(context.level, pos, face)
                        && state.getFlammability(context.level, pos, face) == 0
                        && state.getFireSpreadSpeed(context.level, pos, face) == 0,
                        ForgeRegistries.BLOCKS.getKey(block) + " must not burn from " + face);
            }
            x++;
        }
        context.pass();
    }

    private static void noItem(GameTestContext context) {
        for (Block block : allShapes()) {
            context.expect(block.asItem() == Items.AIR, ForgeRegistries.BLOCKS.getKey(block) + " must have no item");
        }
        context.pass();
    }
}
