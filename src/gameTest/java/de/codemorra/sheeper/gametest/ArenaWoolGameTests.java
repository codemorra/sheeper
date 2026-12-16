package de.codemorra.sheeper.gametest;

import java.util.List;

import de.codemorra.sheeper.block.ArenaWoolBlock;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Contracts of the arena wool that rainbow arenas build with: it never burns, so neither lava nor fire beside it can
 * set an arena alight, and players cannot obtain it.
 */
final class ArenaWoolGameTests {
    private ArenaWoolGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("arena_wool_never_burns", ArenaWoolGameTests::neverBurns));
        tests.add(new SheeperGameTests.Scenario("arena_wool_has_no_item", ArenaWoolGameTests::noItem));
    }

    /** Lava and fire ask a neighbour's flammability on every face; for arena wool it is zero on all of them. */
    private static void neverBurns(GameTestContext context) {
        int x = 1;
        for (DyeColor color : DyeColor.values()) {
            ArenaWoolBlock wool = ModBlocks.getArenaWool(color);
            context.setBlock(x, 1, 1, wool);
            BlockPos pos = context.pos(x, 1, 1);
            BlockState state = context.level.getBlockState(pos);
            for (Direction face : Direction.values()) {
                context.expect(!state.isFlammable(context.level, pos, face)
                        && state.getFlammability(context.level, pos, face) == 0
                        && state.getFireSpreadSpeed(context.level, pos, face) == 0,
                        color + " arena wool must not burn from " + face);
            }
            x++;
        }
        context.pass();
    }

    private static void noItem(GameTestContext context) {
        for (DyeColor color : DyeColor.values()) {
            context.expect(ModBlocks.getArenaWool(color).asItem() == Items.AIR,
                    color + " arena wool must have no item");
        }
        context.pass();
    }
}
