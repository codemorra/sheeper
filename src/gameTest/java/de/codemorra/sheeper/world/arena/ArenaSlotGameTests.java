package de.codemorra.sheeper.world.arena;

import java.util.List;

import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.level.PistonEvent;

public final class ArenaSlotGameTests {
    /** Latest scene tick by which freshly reserved arenas must have been built. */
    private static final int BUILD_DEADLINE = 200;
    /** Period in which a player inside a releasing arena must keep its cleanup from starting. */
    private static final int PLAYER_WAIT_TICKS = 12;
    /**
     * Latest scene ticks of the cleanup test's stages; its timeout is 640 ticks. Entities of the forced
     * fixture chunk load asynchronously from disk, which can take many ticks while the server catches up.
     */
    private static final int CLEANUP_PROGRESS_DEADLINE = 260;
    private static final int CLEANUP_DEADLINE = 500;
    private static final int CHUNK_LOAD_DEADLINE = 540;
    private static final int REBUILD_DEADLINE = 640;

    private ArenaSlotGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("arena_grid_preserves_saved_spacing", ArenaSlotGameTests::grid));
        tests.add(new SheeperGameTests.Scenario("arena_slots_resume_placements", ArenaSlotGameTests::slots));
        tests.add(new SheeperGameTests.Scenario("arena_cleanup_resumes_and_reuses_clean_cells", 640,
                ArenaSlotGameTests::cleanup));
        tests.add(new SheeperGameTests.Scenario("arena_instances_protect_terrain_and_entrances",
                ArenaSlotGameTests::protectInstances));
        tests.add(new SheeperGameTests.Scenario("arena_state_is_released_between_tests", 400,
                ArenaSlotGameTests::releaseBetweenTests));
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

        // Reload while the first placement is incomplete but has already saved progress.
        context.awaitCondition(1, 40, "the first placement to save build progress",
                () -> "BUILDING".equals(snapshot(slots, first).getString("State"))
                        && snapshot(slots, first).getInt("Progress") > 0,
                () -> describe(snapshot(slots, first)), () -> reloadBuild(context, level, first, second));
    }

    private static void reloadBuild(GameTestContext context, ServerLevel level, ArenaSlots.Reservation first,
            ArenaSlots.Reservation second) {
        var layout = new LavaArenaTemplate(first.targetArea(), first.seed());
        var placement = new ArenaPlacement(layout, first.origin());
        // Model a metadata save ahead of the actual chunk writes.
        ArenaSlots resumed = SavedArenaSlots.reload(level,
                checkpoint -> SavedArenaSlots.slot(checkpoint, first).putInt("Progress", placement.chunkCount() - 1));
        context.expect(resumed.reserveLava(level, first.portal(), 20000, 67).orElseThrow().equals(first),
                "Reloading must preserve the portal binding and all frozen inputs");

        context.awaitCondition(context.tick() + 1, BUILD_DEADLINE, "both placements to finish after reloading",
                () -> resumed.state(first).orElseThrow() == ArenaSlots.State.READY
                        && resumed.state(second).orElseThrow() == ArenaSlots.State.READY,
                () -> "first " + resumed.state(first) + ", second " + resumed.state(second), () -> {
                    context.expect(level.getBlockState(placement.arrival().below()).is(Blocks.STONE),
                            "Resuming must rebuild the arrival floor that the metadata counted before it reached disk");
                    context.expect(level.getBlockState(placement.arrival().above(18)).is(Blocks.BARRIER),
                            "Resuming must rebuild the shell that the metadata counted before it reached disk");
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

        context.awaitCondition(1, BUILD_DEADLINE, "both arenas to be built before testing cleanup",
                () -> slots.state(reservation).orElseThrow() == ArenaSlots.State.READY
                        && slots.state(neighbor).orElseThrow() == ArenaSlots.State.READY,
                () -> "released " + slots.state(reservation) + ", neighbor " + slots.state(neighbor), () -> {
            player.teleportTo(level, floor.getX() + 0.5, floor.getY() + 1, floor.getZ() + 0.5, 0, 0);
            ArenaProtection.setInfrastructureBlock(level, chest, Blocks.CHEST.defaultBlockState(), Block.UPDATE_KNOWN_SHAPE);
            ((ChestBlockEntity) level.getBlockEntity(chest)).setItem(0, new ItemStack(Items.STICK));
            ArenaProtection.setInfrastructureBlock(level, lava, Blocks.LAVA.defaultBlockState(), Block.UPDATE_KNOWN_SHAPE);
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
                    && slots.state(reservation).orElseThrow() == ArenaSlots.State.RELEASING,
                    "A cleanup request must mark the arena as releasing");
            context.expect(slots.reserveLava(level, portal, ArenaSizeLimits.MIN_AREA, 74).isEmpty(),
                    "A releasing arena must keep the slot and prevent reservation at its portal");
            // A fixed period: cleanup must not start at all while the player stays inside.
            context.at(context.tick() + PLAYER_WAIT_TICKS, () -> {
                context.expect(snapshot(slots, reservation).getInt("Progress") == 0,
                        "Cleanup must wait while a player remains in the arena");
                context.expect(level.getBlockState(chest).is(Blocks.CHEST) && !player.isRemoved(),
                        "Cleanup must preserve the arena contents and the player while waiting");
                BlockPos safe = context.pos(8, 1, 8);
                player.teleportTo(context.level, safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5, 0, 0);
                reloadCleanup(context, level, slots, reservation, neighbor, portal, chest, lava, floor, fixtureChunk);
            });
        });
    }

    /** Reloads the registry with overstated cleanup progress, then checks that cleanup still completes. */
    private static void reloadCleanup(GameTestContext context, ServerLevel level, ArenaSlots slots,
            ArenaSlots.Reservation reservation, ArenaSlots.Reservation neighbor, BlockPos portal, BlockPos chest,
            BlockPos lava, BlockPos floor, ChunkPos fixtureChunk) {
        context.awaitCondition(context.tick() + 1, CLEANUP_PROGRESS_DEADLINE,
                "cleanup to make incremental progress after the player left",
                () -> snapshot(slots, reservation).getInt("Progress") > 0, () -> describe(snapshot(slots, reservation)), () -> {
            context.expect("RELEASING".equals(snapshot(slots, reservation).getString("State")),
                    "The arena must still be releasing while cleanup is in progress");
            // Model a metadata save ahead of the actual chunk and entity writes.
            ArenaSlots resumed = SavedArenaSlots.reload(level,
                    checkpoint -> SavedArenaSlots.slot(checkpoint, reservation).putInt("Progress", Integer.MAX_VALUE));
            context.awaitCondition(context.tick() + 1, CLEANUP_DEADLINE, "the resumed cleanup to release the slot",
                    () -> resumed.state(reservation).isEmpty(),
                    () -> describe(SavedArenaSlots.slot(resumed.save(new CompoundTag()), reservation)), () -> {
                context.expect(resumed.state(neighbor).orElseThrow() == ArenaSlots.State.READY
                        && level.getBlockState(arrival(neighbor).below()).is(Blocks.STONE),
                        "Only the released slot must become available");
                level.setChunkForced(fixtureChunk.x, fixtureChunk.z, true);
                context.awaitCondition(context.tick() + 1, CHUNK_LOAD_DEADLINE,
                        "the cleaned fixture chunk to load its entities",
                        () -> level.areEntitiesLoaded(fixtureChunk.toLong()),
                        () -> "chunk loaded " + (level.getChunkSource().getChunkNow(fixtureChunk.x, fixtureChunk.z) != null),
                        () -> expectCleaned(context, level, resumed, reservation, portal, chest, lava, floor, fixtureChunk));
            });
        });
    }

    private static void expectCleaned(GameTestContext context, ServerLevel level, ArenaSlots resumed,
            ArenaSlots.Reservation reservation, BlockPos portal, BlockPos chest, BlockPos lava, BlockPos floor,
            ChunkPos fixtureChunk) {
        context.expect(level.getBlockState(chest).isAir() && level.getBlockEntity(chest) == null,
                "The released arena must contain no container");
        context.expect(level.getFluidState(lava).isEmpty() && level.getBlockState(floor).isAir(),
                "The released arena must contain no terrain or lava");
        context.expect(!level.getBlockTicks().hasScheduledTick(chest, Blocks.CHEST)
                && !level.getFluidTicks().hasScheduledTick(lava, Fluids.LAVA),
                "The released arena must contain no scheduled block or liquid ticks");
        context.expect(level.getEntities((Entity) null, new AABB(chest).inflate(8, level.getHeight(), 8),
                entity -> entity instanceof ItemEntity || entity instanceof Arrow).isEmpty(),
                "The released arena must contain no item drops or projectile");
        level.setChunkForced(fixtureChunk.x, fixtureChunk.z, false);

        var reused = resumed.reserveLava(level, portal, 5000, 2).orElseThrow();
        context.expect(reused.slotId() == reservation.slotId() && !reused.id().equals(reservation.id()),
                "Reuse must preserve the slot and take a new instance");
        context.expect(reused.seed() == 2 && reused.targetArea() == 5000 && !resumed.requestCleanup(level, reservation),
                "Reuse must take the new seed and target area and ignore the old instance");
        context.awaitCondition(context.tick() + 1, REBUILD_DEADLINE, "a new layout to build in the cleaned slot",
                () -> resumed.state(reused).orElseThrow() == ArenaSlots.State.READY, () -> "state " + resumed.state(reused),
                () -> {
                    context.expect(level.getBlockState(arrival(reused).below()).is(Blocks.STONE),
                            "A new layout must build its floor in the cleaned slot");
                    context.pass();
                });
    }

    private static void releaseBetweenTests(GameTestContext context) {
        ServerLevel level = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        context.expect(ArenaSlots.get(level).save(new CompoundTag()).getList("Slots", Tag.TAG_COMPOUND).isEmpty(),
                "A scene that uses arenas must start with an empty arena registry");
        ArenaSlots slots = ArenaSlots.get(level);
        BlockPos portal = context.pos(5, 1, 5);
        var first = slots.reserveLava(level, portal, ArenaSizeLimits.MIN_AREA, 31).orElseThrow();
        var second = slots.reserveLava(level, portal.east(4), ArenaSizeLimits.MIN_AREA, 17).orElseThrow();
        slots.selectLavaPreview(level, ArenaSizeLimits.MIN_AREA, 5);
        context.expect(ArenaTestState.pending(level).isPresent(), "The reserved arenas must count as pending");

        ArenaTestState.releaseAll(level);
        context.expect(slots.state(first).orElseThrow() == ArenaSlots.State.RELEASING
                && slots.state(second).orElseThrow() == ArenaSlots.State.RELEASING,
                "Releasing must request the cleanup of every reserved arena");
        context.expect(ArenaTestState.awaitIdleAndReset(level).isPresent(),
                "The registry must not be reset while an arena is still being cleaned up");

        context.awaitCondition(1, 300, "the released arenas to be cleaned up",
                () -> ArenaTestState.pending(level).isEmpty(), () -> ArenaTestState.pending(level).orElse("idle"),
                () -> {
                    context.expect(ArenaTestState.awaitIdleAndReset(level).isEmpty(),
                            "An idle registry must be reset");
                    ArenaSlots empty = ArenaSlots.get(level);
                    CompoundTag saved = empty.save(new CompoundTag());
                    context.expect(saved.getList("Slots", Tag.TAG_COMPOUND).isEmpty() && !saved.contains("LavaPreview"),
                            "The reset must drop the freed slots and the staged preview");
                    var again = empty.reserveLava(level, portal, ArenaSizeLimits.MIN_AREA, 31).orElseThrow();
                    context.expect(again.slotId() == 0 && !again.id().equals(first.id()),
                            "A reset registry must hand out its first slot again");
                    context.pass();
                });
    }

    private static void protectInstances(GameTestContext context) {
        context.rule(GameRules.RULE_MOBGRIEFING, true);
        ServerLevel level = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(level);
        BlockPos portal = context.pos(5, 1, 5);
        var first = slots.reserveLava(level, portal, 2500, 39).orElseThrow();
        var second = slots.reserveLava(level, portal.east(4), 2500, 88).orElseThrow();
        BlockPos arrival = arrival(first);
        BlockPos floor = arrival.below();
        BlockPos field = arrival.east(8).above(5);
        BlockPos exit = arrival.south(3);

        context.expect(!ArenaProtection.setBossBlock(level, first, field, Blocks.STONE.defaultBlockState()),
                "Boss edits must wait until the arena is ready");
        context.awaitCondition(1, BUILD_DEADLINE, "both protected arenas to be built",
                () -> slots.state(first).orElseThrow() == ArenaSlots.State.READY
                        && slots.state(second).orElseThrow() == ArenaSlots.State.READY,
                () -> "first " + slots.state(first) + ", second " + slots.state(second), () -> {
            context.expect(level.getBlockState(floor).is(Blocks.STONE) && level.isEmptyBlock(field),
                    "The generator must still build protected arenas");
            context.expect(LavaArenaPortal.place(level, exit) && !level.isEmptyBlock(exit),
                    "Infrastructure must be able to place a return portal inside the protected entrance");

            var player = context.player(8, 1, 8);
            player.teleportTo(level, arrival.getX() + 0.5, arrival.getY(), arrival.getZ() + 0.5, 0, 0);
            context.expect(!player.gameMode.destroyBlock(floor), "Players must not mine the entrance floor");
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false);
            for (var item : List.of(Items.STONE, Items.FLINT_AND_STEEL, Items.WATER_BUCKET)) {
                ItemStack stack = new ItemStack(item);
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                context.expect(!player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, hit)
                        .consumesAction() && stack.getCount() == 1 && stack.getDamageValue() == 0,
                        "Player placement, ignition and bucket use must be blocked before changing the held item");
            }
            ItemStack bow = new ItemStack(Items.BOW);
            player.setItemInHand(InteractionHand.MAIN_HAND, bow);
            context.expect(player.gameMode.useItemOn(player, level, bow, InteractionHand.MAIN_HAND, hit)
                    == InteractionResult.PASS, "Aiming at arena terrain must still allow use of the bow");
            context.expect(level.isEmptyBlock(arrival)
                    && ForgeEventFactory.onChorusFruitTeleport(player, arrival(second).getX() + 0.5,
                            arrival(second).getY(), arrival(second).getZ() + 0.5).isCanceled(),
                    "Player interactions must keep the entrance clear and teleports inside the same arena");

            context.expect(ArenaProtection.setBossBlock(level, first, field, Blocks.PISTON.defaultBlockState()),
                    "An explicit boss edit must be allowed in its own combat area");
            context.expect(MinecraftForge.EVENT_BUS.post(new PistonEvent.Pre(level, field, Direction.EAST,
                    PistonEvent.PistonMoveType.EXTEND)), "Indirect piston movement must be blocked");
            context.expect(!level.removeBlock(field, false) && !level.destroyBlock(field, true)
                    && !level.setBlockAndUpdate(arrival, Blocks.FIRE.defaultBlockState()),
                    "Vanilla writes without a player interaction must remain protected");
            level.explode(null, field.getX() + 0.5, field.getY() + 0.5, field.getZ() + 0.5, 2,
                    Explosion.BlockInteraction.DESTROY);
            context.expect(level.getBlockState(field).is(Blocks.PISTON),
                    "Explosions must preserve the instance's blocks");
            context.expect(!ArenaProtection.setBossBlock(level, first, floor, Blocks.AIR.defaultBlockState())
                    && !ArenaProtection.setBossBlock(level, first, arrival, Blocks.STONE.defaultBlockState())
                    && !ArenaProtection.setBossBlock(level, first, exit, Blocks.AIR.defaultBlockState())
                    && !ArenaProtection.setBossBlock(level, first, arrival.above(18), Blocks.AIR.defaultBlockState())
                    && !ArenaProtection.setBossBlock(level, second, field, Blocks.AIR.defaultBlockState()),
                    "Boss edits must preserve the entrance, exit, shell and other instances");
            context.expect(ArenaProtection.setBossBlock(level, first, field, Blocks.AIR.defaultBlockState())
                    && level.isEmptyBlock(field), "The boss can remove its own combat terrain again");
            BlockPos outside = first.min().west(32);
            context.expect(level.setBlockAndUpdate(outside, Blocks.STONE.defaultBlockState())
                    && level.destroyBlock(outside, false), "The guard must only protect concrete arena bounds");
            context.pass();
        });
    }

    private static CompoundTag snapshot(ArenaSlots slots, ArenaSlots.Reservation reservation) {
        return SavedArenaSlots.slot(slots.save(new CompoundTag()), reservation);
    }

    private static String describe(CompoundTag slot) {
        return "state " + slot.getString("State") + ", progress " + slot.getInt("Progress");
    }

    private static BlockPos arrival(ArenaSlots.Reservation reservation) {
        return reservation.origin().offset(new LavaArenaTemplate(reservation.targetArea(), reservation.seed()).arrival());
    }
}
