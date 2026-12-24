package de.codemorra.sheeper.world.arena;

import java.util.List;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import de.codemorra.sheeper.gametest.TestPlayer;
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
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.EntityTeleportEvent;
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
    /**
     * Latest scene tick by which released arenas must be free; the test's timeout is 640 ticks. Their chunks load in
     * real time, while a server that catches up after a slow test may rush through more than 100 ticks at once.
     */
    private static final int RELEASE_DEADLINE = 600;

    private ArenaSlotGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("arena_slots_resume_placements", ArenaSlotGameTests::slots));
        tests.add(new SheeperGameTests.Scenario("arena_cleanup_resumes_and_reuses_clean_cells", 640,
                ArenaSlotGameTests::cleanup));
        tests.add(new SheeperGameTests.Scenario("arena_instances_protect_terrain_and_entrances",
                ArenaSlotGameTests::protectInstances));
        tests.add(new SheeperGameTests.Scenario("arena_state_is_released_between_tests", 640,
                ArenaSlotGameTests::releaseBetweenTests));
    }

    private static void slots(GameTestContext context) {
        ServerLevel level = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(level);
        BlockPos firstPortal = context.pos(5, 1, 5);
        BlockPos secondPortal = firstPortal.east(4);

        // Further lava with one form switched off, so reloading must keep every terrain setting.
        var first = slots.reserve(level, firstPortal,
                new LavaArenaSettings(LavaArenaVariant.MOUNTAINS, new LavaTerrain(20, 15, true, false, true, 0)),
                ArenaSizeLimits.MIN_AREA, 31, "").orElseThrow();
        var second = slots.reserve(level, secondPortal,
                new LavaArenaSettings(LavaArenaVariant.MOUNTAINS, LavaTerrain.craterOnly(20)),
                6500, -40, "").orElseThrow();
        context.expect(first.slotId() != second.slotId() && !first.id().equals(second.id())
                && !first.footprint().intersects(second.footprint()),
                "Concurrent reservations must have distinct slots, instances and footprints");
        context.expect(first.min().getX() > 0 && first.min().getZ() > 0
                && second.min().getX() > 0 && second.min().getZ() > 0,
                "Both measured footprints must be in the positive quadrant");

        context.fixedArea(ArenaPortalBlock.Type.LAVA, 13000);
        context.expect(slots.reserve(level, firstPortal,
                new LavaArenaSettings(LavaArenaVariant.MOUNTAINS, LavaTerrain.craterOnly(20)),
                LavaSheeperConfig.areaSettings().areaFor(99), 99, "")
                .orElseThrow().equals(first), "A configuration change must preserve the portal's saved layout");

        // Reload while the first placement is incomplete but has already saved progress.
        context.awaitCondition(1, 40, "the first placement to save build progress",
                () -> "BUILDING".equals(snapshot(slots, first).getString("State"))
                        && snapshot(slots, first).getInt("Progress") > 0,
                () -> describe(snapshot(slots, first)), () -> reloadBuild(context, level, first, second));
    }

    private static void reloadBuild(GameTestContext context, ServerLevel level, ArenaSlots.Reservation first,
            ArenaSlots.Reservation second) {
        var layout = first.settings().template(first.targetArea(), first.seed());
        var placement = new ArenaPlacement(layout, first.origin());
        // Model a metadata save ahead of the actual chunk writes.
        ArenaSlots resumed = SavedArenaSlots.reload(level,
                checkpoint -> SavedArenaSlots.slot(checkpoint, first).putInt("Progress", placement.chunkCount() - 1));
        context.expect(resumed.reserve(level, first.portal(),
                new LavaArenaSettings(LavaArenaVariant.MOUNTAINS, LavaTerrain.craterOnly(20)),
                20000, 67, "").orElseThrow().equals(first),
                "Reloading must preserve the portal binding and all frozen inputs");

        context.awaitCondition(context.tick() + 1, BUILD_DEADLINE, "both placements to finish after reloading",
                () -> resumed.state(first).orElseThrow() == ArenaSlots.State.READY
                        && resumed.state(second).orElseThrow() == ArenaSlots.State.READY,
                () -> "first " + resumed.state(first) + ", second " + resumed.state(second), () -> {
                    context.expect(level.getBlockState(placement.arrival().below()).is(arrivalFloor(first)),
                            "Resuming must rebuild the arrival floor that the metadata counted before it reached disk");
                    BlockPos bedrock = new BlockPos(placement.arrival().getX(), placement.origin().getY(),
                            placement.arrival().getZ());
                    context.expect(level.getBlockState(bedrock).is(Blocks.BEDROCK),
                            "Resuming must rebuild the bedrock that the metadata counted before it reached disk");
                    context.pass();
                });
    }

    private static void cleanup(GameTestContext context) {
        ServerLevel level = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(level);
        BlockPos portal = context.pos(5, 1, 5);
        var reservation = slots.reserve(level, portal,
                new LavaArenaSettings(LavaArenaVariant.MOUNTAINS, LavaTerrain.craterOnly(20)),
                ArenaSizeLimits.MIN_AREA, 73, "").orElseThrow();
        var neighbor = slots.reserve(level, portal.east(4),
                new LavaArenaSettings(LavaArenaVariant.MOUNTAINS, LavaTerrain.craterOnly(20)),
                ArenaSizeLimits.MIN_AREA, 17, "").orElseThrow();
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
            // The portal may be reactivated at once, as a new instance in a different cell.
            context.expect(slots.reservationForPortal(portal).isEmpty(),
                    "A releasing arena must give up its portal binding");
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
                        && level.getBlockState(arrival(neighbor).below()).is(arrivalFloor(neighbor)),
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

        var reused = resumed.reserve(level, portal,
                new LavaArenaSettings(LavaArenaVariant.MOUNTAINS, LavaTerrain.craterOnly(20)),
                5000, 2, "").orElseThrow();
        context.expect(reused.slotId() == reservation.slotId() && !reused.id().equals(reservation.id()),
                "Reuse must preserve the slot and take a new instance");
        context.expect(reused.seed() == 2 && reused.targetArea() == 5000 && !resumed.requestCleanup(level, reservation),
                "Reuse must take the new seed and target area and ignore the old instance");
        context.awaitCondition(context.tick() + 1, REBUILD_DEADLINE, "a new layout to build in the cleaned slot",
                () -> resumed.state(reused).orElseThrow() == ArenaSlots.State.READY, () -> "state " + resumed.state(reused),
                () -> {
                    context.expect(level.getBlockState(arrival(reused).below()).is(arrivalFloor(reused)),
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
        var first = slots.reserve(level, portal,
                new LavaArenaSettings(LavaArenaVariant.MOUNTAINS, LavaTerrain.craterOnly(20)),
                ArenaSizeLimits.MIN_AREA, 31, "").orElseThrow();
        var second = slots.reserve(level, portal.east(4),
                new LavaArenaSettings(LavaArenaVariant.MOUNTAINS, LavaTerrain.craterOnly(20)),
                ArenaSizeLimits.MIN_AREA, 17, "").orElseThrow();
        context.expect(ArenaTestState.pending(level).isPresent(), "The reserved arenas must count as pending");

        ArenaTestState.releaseAll(level);
        context.expect(slots.state(first).orElseThrow() == ArenaSlots.State.RELEASING
                && slots.state(second).orElseThrow() == ArenaSlots.State.RELEASING,
                "Releasing must request the cleanup of every reserved arena");
        context.expect(ArenaTestState.awaitIdleAndReset(level).isPresent(),
                "The registry must not be reset while an arena is still being cleaned up");

        context.awaitCondition(1, RELEASE_DEADLINE, "the released arenas to be cleaned up",
                () -> ArenaTestState.pending(level).isEmpty(), () -> ArenaTestState.pending(level).orElse("idle"),
                () -> {
                    context.expect(ArenaTestState.awaitIdleAndReset(level).isEmpty(),
                            "An idle registry must be reset");
                    ArenaSlots empty = ArenaSlots.get(level);
                    CompoundTag saved = empty.save(new CompoundTag());
                    context.expect(saved.getList("Slots", Tag.TAG_COMPOUND).isEmpty(),
                            "The reset must drop the freed slots");
                    var again = empty.reserve(level, portal,
                            new LavaArenaSettings(LavaArenaVariant.MOUNTAINS, LavaTerrain.craterOnly(20)),
                            ArenaSizeLimits.MIN_AREA, 31, "").orElseThrow();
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
        var first = slots.reserve(level, portal,
                new LavaArenaSettings(LavaArenaVariant.MOUNTAINS, LavaTerrain.craterOnly(20)),
                2500, 39, "").orElseThrow();
        var second = slots.reserve(level, portal.east(4),
                new LavaArenaSettings(LavaArenaVariant.MOUNTAINS, LavaTerrain.craterOnly(20)),
                2500, 88, "").orElseThrow();
        BlockPos arrival = arrival(first);
        BlockPos floor = arrival.below();
        // Above the crater lake, far from the protected entrance and the mountain range.
        BlockPos field = lakeCenter(first).above(8);
        // Towards the cave mouth, inside the protected cave.
        BlockPos exit = arrival.relative(template(first).arrivalFacing(), 3);

        context.expect(!ArenaProtection.setBossBlock(level, first, field, Blocks.STONE.defaultBlockState()),
                "Boss edits must wait until the arena is ready");
        context.awaitCondition(1, BUILD_DEADLINE, "both protected arenas to be built",
                () -> slots.state(first).orElseThrow() == ArenaSlots.State.READY
                        && slots.state(second).orElseThrow() == ArenaSlots.State.READY,
                () -> "first " + slots.state(first) + ", second " + slots.state(second), () -> {
            context.expect(level.getBlockState(floor).is(arrivalFloor(first)) && level.isEmptyBlock(field),
                    "The generator must still build protected arenas");
            context.expect(ArenaProtection.setInfrastructureBlock(level, exit, Blocks.OBSIDIAN.defaultBlockState(),
                    Block.UPDATE_KNOWN_SHAPE) && !level.isEmptyBlock(exit),
                    "Infrastructure must be able to place blocks inside the protected entrance");

            var player = context.player(8, 1, 8);
            player.teleportTo(level, arrival.getX() + 0.5, arrival.getY(), arrival.getZ() + 0.5, 0, 0);
            context.expect(!player.gameMode.destroyBlock(floor), "Players must not mine the entrance floor");
            player.setGameMode(GameType.CREATIVE);
            context.expect(!player.gameMode.destroyBlock(floor) && level.getBlockState(floor).is(arrivalFloor(first)),
                    "Creative mining must preserve the arena floor");
            context.expect(player.messages.isEmpty(), "Mining arena terrain must not warn about portals: "
                    + player.messages);
            player.setGameMode(GameType.SURVIVAL);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false);
            for (var item : List.of(Items.STONE, Items.FLINT_AND_STEEL, Items.WATER_BUCKET, Items.POWDER_SNOW_BUCKET)) {
                ItemStack stack = new ItemStack(item);
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                context.expect(!player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, hit)
                        .consumesAction() && stack.getCount() == 1 && stack.getDamageValue() == 0
                        && player.getMainHandItem().is(item),
                        "Player placement, ignition and bucket use must be blocked before changing the held item: " + item);
            }
            expectBucketsBlocked(context, level, player, arrival, lakeCenter(first));
            expectTeleportsContained(context, level, player, arrival, arrival(second),
                    ArenaProtection.placementAt(level, arrival).boundary(), first.min());
            ItemStack bow = new ItemStack(Items.BOW);
            player.setItemInHand(InteractionHand.MAIN_HAND, bow);
            context.expect(player.gameMode.useItemOn(player, level, bow, InteractionHand.MAIN_HAND, hit)
                    == InteractionResult.PASS, "Aiming at arena terrain must still allow use of the bow");
            context.expect(level.isEmptyBlock(arrival), "Player interactions must keep the entrance clear");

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
                    && !ArenaProtection.setBossBlock(level, first, new BlockPos(field.getX(), first.max().getY(), field.getZ()),
                            Blocks.AIR.defaultBlockState())
                    && !ArenaProtection.setBossBlock(level, second, field, Blocks.AIR.defaultBlockState()),
                    "Boss edits must preserve the entrance, exit, arena top and other instances");
            context.expect(ArenaProtection.setBossBlock(level, first, field, Blocks.AIR.defaultBlockState())
                    && level.isEmptyBlock(field), "The boss can remove its own combat terrain again");
            BlockPos outside = first.min().west(32);
            context.expect(level.setBlockAndUpdate(outside, Blocks.STONE.defaultBlockState())
                    && level.destroyBlock(outside, false), "The guard must only protect concrete arena bounds");
            TestPlayer overworldPlayer = context.player(12, 1, 16);
            context.setBlock(12, 1, 12, Blocks.STONE);
            context.expect(overworldPlayer.gameMode.destroyBlock(context.pos(12, 1, 12)),
                    "Mining in the overworld must still work");
            context.pass();
        });
    }

    /** Emptying and filling buckets without a clicked block face must leave the arena unchanged. */
    private static void expectBucketsBlocked(GameTestContext context, ServerLevel level, TestPlayer player,
            BlockPos arrival, BlockPos lakeCenter) {
        InteractionHand hand = InteractionHand.MAIN_HAND;
        player.setXRot(90);
        ItemStack water = new ItemStack(Items.WATER_BUCKET);
        player.setItemInHand(hand, water);
        context.expect(player.gameMode.useItem(player, level, water, hand) == InteractionResult.FAIL
                && player.getItemInHand(hand).is(Items.WATER_BUCKET) && level.isEmptyBlock(arrival),
                "Emptying a bucket must leave the arena dry");
        BlockPos lava = BlockPos.findClosestMatch(lakeCenter, 0, 4,
                pos -> level.getFluidState(pos).is(Fluids.LAVA)).orElseThrow();
        player.standAt(Vec3.atBottomCenterOf(lava.above(2)));
        ItemStack bucket = new ItemStack(Items.BUCKET);
        player.setItemInHand(hand, bucket);
        context.expect(player.gameMode.useItem(player, level, bucket, hand) == InteractionResult.FAIL
                && player.getItemInHand(hand).is(Items.BUCKET) && level.getFluidState(lava).is(Fluids.LAVA),
                "Filling a bucket must preserve the arena's lava source");
        player.teleportTo(level, arrival.getX() + 0.5, arrival.getY(), arrival.getZ() + 0.5, 0, 0);
    }

    /** Chorus fruit and ender pearls must keep the player inside the arena; operator teleports stay available. */
    private static void expectTeleportsContained(GameTestContext context, ServerLevel level, TestPlayer player,
            BlockPos arrival, BlockPos otherArrival, ArenaBoundary boundary, BlockPos footprintMin) {
        Vec3 inside = Vec3.atBottomCenterOf(arrival.east(2));
        Vec3 aboveRoof = new Vec3(inside.x, boundary.ceiling() + 5, inside.z);
        Vec3 beyondSide = new Vec3(footprintMin.getX() - 2.5, inside.y, inside.z);
        context.expect(!ForgeEventFactory.onChorusFruitTeleport(player, inside.x, inside.y, inside.z).isCanceled(),
                "Chorus fruit must allow targets inside the boundary");
        context.expect(ForgeEventFactory.onChorusFruitTeleport(player, aboveRoof.x, aboveRoof.y, aboveRoof.z).isCanceled()
                && ForgeEventFactory.onChorusFruitTeleport(player, beyondSide.x, beyondSide.y, beyondSide.z).isCanceled()
                && ForgeEventFactory.onChorusFruitTeleport(player, otherArrival.getX() + 0.5, otherArrival.getY(),
                        otherArrival.getZ() + 0.5).isCanceled(),
                "Chorus fruit must reject targets above the ceiling, beyond the mountain range and in another arena");

        // A center below the ceiling still leaves the player's body crossing it.
        Vec3 wall = new Vec3(inside.x, boundary.ceiling() - 0.1, inside.z);
        ThrownEnderpearl pearl = new ThrownEnderpearl(level, player);
        pearl.setPos(inside);
        context.expect(!ForgeEventFactory.onEnderPearlLand(player, inside.x, inside.y, inside.z, pearl, 5, null)
                .isCanceled(), "Ender pearls must allow landings inside the arena");
        context.expect(ForgeEventFactory.onEnderPearlLand(player, wall.x, wall.y, wall.z, pearl, 5, null).isCanceled(),
                "Ender pearl landings must keep the entire player below the ceiling");
        pearl.setPos(wall);
        context.expect(ForgeEventFactory.onEnderPearlLand(player, inside.x, inside.y, inside.z, pearl, 5, null)
                .isCanceled(), "The pearl impact point must be inside even when a mod adjusts the final target");
        context.expect(!MinecraftForge.EVENT_BUS.post(
                new EntityTeleportEvent.TeleportCommand(player, aboveRoof.x, aboveRoof.y, aboveRoof.z)),
                "Operator teleport commands must remain available");
    }

    private static CompoundTag snapshot(ArenaSlots slots, ArenaSlots.Reservation reservation) {
        return SavedArenaSlots.slot(slots.save(new CompoundTag()), reservation);
    }

    private static String describe(CompoundTag slot) {
        return "state " + slot.getString("State") + ", progress " + slot.getInt("Progress");
    }

    /**
     * @param reservation a lava arena reservation
     * @return the feet position in front of the return portal of the reserved arena
     */
    public static BlockPos arrival(ArenaSlots.Reservation reservation) {
        return reservation.origin().offset(template(reservation).arrival());
    }

    /**
     * Returns the block that the arena's template places under the arrival: the floor of its portal hall, which
     * differs between layouts.
     */
    public static Block arrivalFloor(ArenaSlots.Reservation reservation) {
        BlockPos floor = arrival(reservation).below().subtract(reservation.origin());
        return template(reservation).blockAt(floor.getX(), floor.getY(), floor.getZ()).getBlock();
    }

    /** Returns the floor-level position of the arena's crater center, which lies in the lake. */
    private static BlockPos lakeCenter(ArenaSlots.Reservation reservation) {
        return reservation.origin().offset(template(reservation).center());
    }

    private static ArenaTemplate template(ArenaSlots.Reservation reservation) {
        return reservation.settings().template(reservation.targetArea(), reservation.seed());
    }
}
