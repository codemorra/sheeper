package de.codemorra.sheeper.world.arena;

import java.util.List;

import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.border.WorldBorder;

public final class ArenaSlotGameTests {
    private ArenaSlotGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("arena_grid_preserves_saved_spacing", ArenaSlotGameTests::grid));
        tests.add(new SheeperGameTests.Scenario("arena_slots_resume_and_reuse_clean_cells", ArenaSlotGameTests::slots));
    }

    private static void grid(GameTestContext context) {
        WorldBorder border = new WorldBorder();
        ArenaGrid.Cell first = ArenaGrid.find(border, ArenaShape.MAX_HALF_SPAN, List.of()).orElseThrow();
        ArenaGrid.Cell next = ArenaGrid.find(border, ArenaShape.MAX_HALF_SPAN * 2, List.of(first)).orElseThrow();
        ArenaGrid.Cell later = ArenaGrid.find(border, ArenaShape.MAX_HALF_SPAN / 2, List.of(first, next)).orElseThrow();
        ArenaGrid.Cell veryWide = ArenaGrid.find(border, 3000, List.of(first, next, later)).orElseThrow();
        for (ArenaGrid.Cell cell : List.of(first, next, later, veryWide)) {
            context.expect(cell.x() % 16 == 0 && cell.z() % 16 == 0 && cell.halfSize() % 16 == 0
                    && cell.x() - cell.halfSize() > 0 && cell.z() - cell.halfSize() > 0,
                    "The entire cell must align to chunks in the positive quadrant");
        }
        context.expect(!next.overlaps(first) && !later.overlaps(first) && !later.overlaps(next),
                "Cells created with different envelopes must stay disjoint");
        context.expect(!veryWide.overlaps(first) && !veryWide.overlaps(next) && !veryWide.overlaps(later),
                "A larger envelope must still avoid all previously saved cells");
        border.setSize(3000);
        context.expect(ArenaGrid.find(border, ArenaShape.MAX_HALF_SPAN, List.of()).isEmpty(),
                "The allocator must refuse a world border that leaves no room");
        context.pass();
    }

    private static void slots(GameTestContext context) {
        ServerLevel level = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(level);
        BlockPos firstPortal = context.pos(5, 1, 5);
        BlockPos secondPortal = firstPortal.east(4);
        BlockPos thirdPortal = firstPortal.east(8);

        var first = slots.reserveLava(level, firstPortal, ArenaSizeLimits.MIN_AREA, 31).orElseThrow();
        var second = slots.reserveLava(level, secondPortal, 6500, -40).orElseThrow();
        context.expect(first.slotId() != second.slotId() && !first.id().equals(second.id())
                && !first.footprint().intersects(second.footprint()),
                "Concurrent reservations must have distinct slots, instances and footprints");
        context.expect(first.min().getX() > 0 && first.min().getZ() > 0
                && second.min().getX() > 0 && second.min().getZ() > 0,
                "Both measured footprints must be in the positive quadrant");

        context.set(LavaSheeperConfig.LAVA_TARGET_AREA, 13000);
        context.expect(slots.reserveLava(level, firstPortal, LavaSheeperConfig.LAVA_TARGET_AREA.get(), 99)
                .orElseThrow().equals(first), "A configuration change must preserve the portal's saved layout");

        // Cancel before any chunks have been written so this cell can be treated as clean.
        var cancelled = slots.reserveLava(level, thirdPortal, 3000, 1).orElseThrow();
        context.expect(!slots.finishCleanup(level, cancelled) && slots.requestCleanup(level, cancelled)
                && slots.reserveLava(level, thirdPortal, 3000, 1).isEmpty()
                && slots.finishCleanup(level, cancelled), "A slot must be cleaned before it is reusable");
        var reused = slots.reserveLava(level, thirdPortal, LavaSheeperConfig.LAVA_TARGET_AREA.get(), 2).orElseThrow();
        context.expect(reused.slotId() == cancelled.slotId() && !reused.id().equals(cancelled.id())
                && reused.seed() == 2 && reused.targetArea() == 13000 && slots.state(cancelled).isEmpty(),
                "Reuse must keep the cell and take the new instance, seed and area");
        context.expect(slots.requestCleanup(level, reused) && slots.finishCleanup(level, reused),
                "The unused third reservation can be removed");

        context.at(8, () -> reloadBuild(context, level, slots, first, second));
    }

    private static void reloadBuild(GameTestContext context, ServerLevel level, ArenaSlots slots,
            ArenaSlots.Reservation first, ArenaSlots.Reservation second) {
        CompoundTag checkpoint = slots.save(new CompoundTag());
        CompoundTag saved = checkpoint.getList("Slots", Tag.TAG_COMPOUND).getCompound(0);
        context.expect("BUILDING".equals(saved.getString("State")) && saved.getInt("Progress") > 0,
                "The saved reservation must record incomplete terrain and its progress");
        // Model a metadata save ahead of the actual chunk writes.
        var layout = new LavaArenaTemplate(first.targetArea(), first.seed());
        var placement = new ArenaPlacement(layout, first.origin());
        saved.putInt("Progress", placement.chunkCount() - 1);
        ArenaSlots resumed = ArenaSlots.load(checkpoint);
        level.getDataStorage().set("sheeper_arena_slots", resumed);
        context.expect(resumed.reserveLava(level, first.portal(), 20000, 67).orElseThrow().equals(first),
                "Reloading must preserve the portal binding and all frozen inputs");

        context.at(100, () -> {
            context.expect(resumed.state(first).orElseThrow() == ArenaSlots.State.READY
                    && resumed.state(second).orElseThrow() == ArenaSlots.State.READY,
                    "Both placements must finish after reloading");
            context.expect(level.getBlockState(placement.arrival().below()).is(Blocks.STONE)
                    && level.getBlockState(placement.arrival().above(18)).is(Blocks.BARRIER),
                    "Resuming must rebuild chunks that the metadata counted before they reached disk");
            context.pass();
        });
    }
}
