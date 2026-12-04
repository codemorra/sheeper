package de.codemorra.sheeper.world.arena;

import java.util.List;

import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;

public final class ArenaSlotGameTests {
    private ArenaSlotGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("arena_grid_preserves_saved_spacing", ArenaSlotGameTests::grid));
        tests.add(new SheeperGameTests.Scenario("arena_slots_resume_placements", ArenaSlotGameTests::slots));
        tests.add(new SheeperGameTests.Scenario("arena_cleanup_resumes_and_reuses_clean_cells", 640,
                ArenaSlotGameTests::cleanup));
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

    private static void cleanup(GameTestContext context) {
        ServerLevel level = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(level);
        BlockPos portal = context.pos(5, 1, 5);
        var reservation = slots.reserveLava(level, portal, ArenaSizeLimits.MIN_AREA, 73).orElseThrow();
        var neighbor = slots.reserveLava(level, portal.east(4), ArenaSizeLimits.MIN_AREA, 17).orElseThrow();
        BlockPos floor = arrival(reservation).below();
        BlockPos chest = reservation.max().offset(-4, -12, -4);
        BlockPos lava = chest.west();
        ChunkPos fixtureChunk = new ChunkPos(chest);
        var player = context.player(8, 1, 8);

        context.at(100, () -> {
            context.expect(slots.state(reservation).orElseThrow() == ArenaSlots.State.READY
                    && slots.state(neighbor).orElseThrow() == ArenaSlots.State.READY,
                    "Both arenas must be built before testing cleanup");
            player.teleportTo(level, floor.getX() + 0.5, floor.getY() + 1, floor.getZ() + 0.5, 0, 0);
            level.setBlock(chest, Blocks.CHEST.defaultBlockState(), Block.UPDATE_KNOWN_SHAPE);
            ((ChestBlockEntity) level.getBlockEntity(chest)).setItem(0, new ItemStack(Items.STICK));
            level.setBlock(lava, Blocks.LAVA.defaultBlockState(), Block.UPDATE_KNOWN_SHAPE);
            level.scheduleTick(chest, Blocks.CHEST, 12000);
            level.scheduleTick(lava, Fluids.LAVA, 12000);
            var item = new ItemEntity(level, chest.getX() + 0.5, chest.getY() + 2, chest.getZ() + 0.5,
                    new ItemStack(Items.DIAMOND));
            item.setNoGravity(true);
            level.addFreshEntity(item);
            var arrow = new Arrow(level, chest.getX() + 0.5, level.getMaxBuildHeight() + 1, chest.getZ() + 0.5);
            arrow.setNoGravity(true);
            level.addFreshEntity(arrow);
            level.save(null, true, false);

            context.expect(slots.requestCleanup(level, reservation)
                    && slots.state(reservation).orElseThrow() == ArenaSlots.State.RELEASING
                    && slots.reserveLava(level, portal, ArenaSizeLimits.MIN_AREA, 74).isEmpty(),
                    "A releasing arena must keep the slot and prevent reservation at its portal");
            context.at(112, () -> {
                context.expect(snapshot(slots, reservation).getInt("Progress") == 0
                        && level.getBlockState(chest).is(Blocks.CHEST) && !player.isRemoved(),
                        "Cleanup must wait while a player remains and preserve the arena contents");
                BlockPos safe = context.pos(8, 1, 8);
                player.teleportTo(context.level, safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5, 0, 0);
                reloadCleanup(context, level, slots, reservation, 113);
            });
        });

        context.at(460, () -> {
            ArenaSlots resumed = ArenaSlots.get(level);
            context.expect(resumed.state(reservation).isEmpty()
                    && resumed.state(neighbor).orElseThrow() == ArenaSlots.State.READY
                    && level.getBlockState(arrival(neighbor).below()).is(Blocks.STONE),
                    "Only the released slot must become available");
            level.setChunkForced(fixtureChunk.x, fixtureChunk.z, true);
        });
        context.at(480, () -> {
            context.expect(level.areEntitiesLoaded(fixtureChunk.toLong()), "The cleaned fixture chunk must be loaded");
            context.expect(level.getBlockState(chest).isAir() && level.getBlockEntity(chest) == null
                    && level.getFluidState(lava).isEmpty() && level.getBlockState(floor).isAir(),
                    "The released arena must contain no terrain, container or lava");
            context.expect(!level.getBlockTicks().hasScheduledTick(chest, Blocks.CHEST)
                    && !level.getFluidTicks().hasScheduledTick(lava, Fluids.LAVA),
                    "The released arena must contain no scheduled block or liquid ticks");
            context.expect(level.getEntities((Entity) null, new AABB(chest).inflate(8, level.getHeight(), 8),
                    entity -> entity instanceof ItemEntity || entity instanceof Arrow).isEmpty(),
                    "The released arena must contain no item drops or projectile");
            level.setChunkForced(fixtureChunk.x, fixtureChunk.z, false);

            ArenaSlots resumed = ArenaSlots.get(level);
            var reused = resumed.reserveLava(level, portal, 5000, 2).orElseThrow();
            context.expect(reused.slotId() == reservation.slotId() && !reused.id().equals(reservation.id())
                    && reused.seed() == 2 && reused.targetArea() == 5000 && !resumed.requestCleanup(level, reservation),
                    "Reuse must preserve the slot and take the new instance, seed and target area");
            context.at(600, () -> {
                context.expect(resumed.state(reused).orElseThrow() == ArenaSlots.State.READY
                        && level.getBlockState(arrival(reused).below()).is(Blocks.STONE),
                        "A new layout must build successfully in the cleaned slot");
                context.pass();
            });
        });
    }

    private static void reloadCleanup(GameTestContext context, ServerLevel level, ArenaSlots slots,
            ArenaSlots.Reservation reservation, int tick) {
        context.at(tick, () -> {
            CompoundTag checkpoint = slots.save(new CompoundTag());
            CompoundTag saved = savedSlot(checkpoint, reservation);
            if (saved.getInt("Progress") == 0 && tick < 160) {
                reloadCleanup(context, level, slots, reservation, tick + 1);
                return;
            }
            context.expect("RELEASING".equals(saved.getString("State")) && saved.getInt("Progress") > 0,
                    "Cleanup must make incremental progress after the player leaves");
            // Model a metadata save ahead of the actual chunk and entity writes.
            saved.putInt("Progress", Integer.MAX_VALUE);
            level.getDataStorage().set("sheeper_arena_slots", ArenaSlots.load(checkpoint));
        });
    }

    private static CompoundTag snapshot(ArenaSlots slots, ArenaSlots.Reservation reservation) {
        return savedSlot(slots.save(new CompoundTag()), reservation);
    }

    private static CompoundTag savedSlot(CompoundTag checkpoint, ArenaSlots.Reservation reservation) {
        return checkpoint.getList("Slots", Tag.TAG_COMPOUND).stream().map(CompoundTag.class::cast)
                .filter(slot -> slot.getLong("Slot") == reservation.slotId()).findFirst().orElseThrow();
    }

    private static BlockPos arrival(ArenaSlots.Reservation reservation) {
        return reservation.origin().offset(new LavaArenaTemplate(reservation.targetArea(), reservation.seed()).arrival());
    }
}
