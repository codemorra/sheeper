package de.codemorra.sheeper.gametest;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.world.arena.ArenaEncounter;
import de.codemorra.sheeper.world.arena.ArenaSlots;
import de.codemorra.sheeper.world.arena.ArenaTravel;
import de.codemorra.sheeper.world.arena.PortalFrame;
import de.codemorra.sheeper.world.arena.SavedArenaSlots;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

final class PortalCollapseGameTests {
    /** Latest scene tick by which the visitor must have entered the freshly built arena. */
    private static final int ARRIVAL_DEADLINE = 130;
    /** Latest scene tick by which the collapsed portal's arena must be cleaned up; the timeout is 490 ticks. */
    private static final int CLEANUP_DEADLINE = 485;
    /** Return window left after reloading the won encounter; short enough to wait for in real time. */
    private static final int SHORT_RETURN_TICKS = 40;

    private PortalCollapseGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("portal_collapse_preserves_frame_until_final_blast", 490,
                PortalCollapseGameTests::collapse));
        tests.add(new SheeperGameTests.Scenario("portal_collapse_returns_visitors_at_deadline", 300,
                PortalCollapseGameTests::deadline));
    }

    private static void collapse(GameTestContext context) {
        context.fixedArea(ArenaPortalBlock.Type.LAVA, 2500);
        PortalFrame frame = TestPortals.activate(context, 11, 12, null);
        BlockPos portal = frame.anchor();
        ServerLevel overworld = context.level;
        // Players beside, in front of and on top of the frame are each in reach of the default blast of
        // their nearest block; on Peaceful it could not hurt them.
        context.difficulty(Difficulty.NORMAL);
        TestPlayer observer = context.player(overworld, Vec3.atBottomCenterOf(portal.north().below()));
        TestPlayer left = context.player(overworld, Vec3.atBottomCenterOf(portal.west(2).below()));
        TestPlayer right = context.player(overworld, Vec3.atBottomCenterOf(portal.east(3).below()));
        TestPlayer top = context.player(overworld, Vec3.atBottomCenterOf(portal.above(4)));
        List<TestPlayer> players = List.of(observer, left, right, top);
        var bystander = context.spawn(EntityType.PIG, 13, 1, 11);
        bystander.setNoAi(true);
        BlockPos neighbor = portal.east(5);
        overworld.setBlockAndUpdate(neighbor, Blocks.GOLD_BLOCK.defaultBlockState());

        afterVictory(context, frame, encounter -> {
            context.at(encounter.tick() + 20, () -> context.expect(ArenaTravel.leave(encounter.visitor()),
                    "The last visitor must be able to leave before the deadline"));
            context.at(encounter.tick() + 21, () -> {
                var state = encounter.slots().encounter(encounter.reservation()).orElseThrow();
                context.expect(state.phase() == ArenaEncounter.Phase.COLLAPSING
                        && state.remainingTicks() == ArenaEncounter.COLLAPSE_TICKS,
                        "The five-second collapse must start on the first tick with no visitors");
                context.expect(particles(observer, ParticleTypes.EXPLOSION) == 1,
                        "The first warning must produce one small explosion particle");
                context.expect(observer.motionPackets.stream().anyMatch(packet -> packet.getZa() < 0),
                        "The first warning must push the observer away from the portal");
            });
            int[] pushesBeforeFinale = new int[players.size()];
            context.at(encounter.tick() + 120, () -> {
                for (int index = 0; index < players.size(); index++) {
                    pushesBeforeFinale[index] = players.get(index).ownMotion().size();
                }
                context.expect(encounter.slots().encounter(encounter.reservation()).orElseThrow().remainingTicks() == 1,
                        "The portal must survive until the full collapse time has elapsed");
                context.expect(portalBlocks(frame).stream().noneMatch(overworld::isEmptyBlock)
                        && !overworld.destroyBlock(frame.ringBlocks().get(1), true)
                        && !overworld.setBlockAndUpdate(frame.openingBlocks().get(1), Blocks.OBSIDIAN.defaultBlockState()),
                        "All opening and frame blocks must survive the warning blasts and attempted writes");
                context.expect(particles(observer, ParticleTypes.EXPLOSION) == 5
                        && particles(observer, ParticleTypes.EXPLOSION_EMITTER) == 0
                        && context.explosionSounds.size() == 5, "The portal must emit one small blast per second");
                context.expect(players.stream().allMatch(player -> player.getHealth() == player.getMaxHealth()),
                        "The warning blasts must not hurt anyone");
            });
            context.at(encounter.tick() + 121, () -> {
                context.expect(portalBlocks(frame).stream().allMatch(overworld::isEmptyBlock)
                        && encounter.slots().state(encounter.reservation()).orElseThrow() == ArenaSlots.State.RELEASING,
                        "The finale must remove the whole portal and queue cleanup immediately");
                int blocks = portalBlocks(frame).size();
                context.expect(particles(observer, ParticleTypes.EXPLOSION) == 5 + blocks
                        && particles(observer, ParticleTypes.EXPLOSION_EMITTER) == 0
                        && context.explosionSounds.size() == 5 + blocks
                        && context.explosionSounds.get(5).getNewVolume() > context.explosionSounds.get(0).getNewVolume(),
                        "The finale must let every portal block explode with a blast and a sound");
                List<ToIntFunction<ClientboundSetEntityMotionPacket>> away = List.of(
                        packet -> -packet.getZa(), packet -> -packet.getXa(), ClientboundSetEntityMotionPacket::getXa,
                        ClientboundSetEntityMotionPacket::getYa);
                for (int index = 0; index < players.size(); index++) {
                    TestPlayer player = players.get(index);
                    var own = player.ownMotion();
                    var pushes = own.subList(pushesBeforeFinale[index], own.size());
                    // Damage may add a later velocity sync, so only the first push after the finale counts.
                    context.expect(player.getHealth() < player.getMaxHealth() && !pushes.isEmpty()
                            && away.get(index).applyAsInt(pushes.get(0)) > 0,
                            "The finale must hurt player " + index + " and push it away from the portal, got "
                                    + player.getHealth() + " health and " + pushes.size() + " pushes");
                }
                context.expect(bystander.getHealth() < bystander.getMaxHealth(),
                        "The finale must hurt the bystander like unsafely mined wool");
                context.expect(context.explosions.isEmpty(), "The finale must not run a real explosion");
                context.expect(overworld.getBlockState(neighbor).is(Blocks.GOLD_BLOCK),
                        "The finale must preserve nearby blocks");
                context.expect(context.entities(ItemEntity.class).isEmpty(), "The frame must leave no item drops");
                context.expect(context.collapsedPortals.size() == 1
                        && context.collapsedPortals.get(0).reservation().portal().equals(portal),
                        "Completion must expose the original anchor for a later reward");
            });
            context.awaitCondition(encounter.tick() + 122, CLEANUP_DEADLINE, "cleanup to release the slot",
                    () -> encounter.slots().state(encounter.reservation()).isEmpty(),
                    () -> ArenaPortalStates.reservation(overworld, portal), () -> {
                        context.expect(encounter.slots().reservationForPortal(portal).isEmpty(),
                                "Cleanup must release the portal binding");
                        context.expect(particles(observer, ParticleTypes.EXPLOSION) == 5 + portalBlocks(frame).size(),
                                "Cleanup must not replay the finale");
                        context.pass();
                    });
        });
    }

    private static void deadline(GameTestContext context) {
        context.fixedArea(ArenaPortalBlock.Type.LAVA, 2500);
        PortalFrame frame = TestPortals.activate(context, 11, 12, null);
        BlockPos portal = frame.anchor();
        ServerLevel arenas = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        afterVictory(context, frame, encounter -> {
            // Resume the won encounter from its saved form with a short remaining window instead of
            // waiting for the full 90 seconds, which the encounter test checks.
            ArenaSlots resumed = SavedArenaSlots.reload(arenas, checkpoint -> {
                CompoundTag saved = SavedArenaSlots.slot(checkpoint, encounter.reservation()).getCompound("Encounter");
                context.expect(saved.getInt("ReturnTicks") == ArenaEncounter.RETURN_TICKS,
                        "The victory must persist the full return window");
                saved.putInt("ReturnTicks", SHORT_RETURN_TICKS);
            });
            var loaded = resumed.encounter(encounter.reservation()).orElseThrow();
            context.expect(loaded.phase() == ArenaEncounter.Phase.VICTORY && loaded.remainingReturnTicks() == SHORT_RETURN_TICKS,
                    "Loading must resume the saved return window");
            int deadline = encounter.tick() + SHORT_RETURN_TICKS;
            for (int tick = encounter.tick() + 1; tick < deadline; tick++) {
                context.at(tick, () -> context.expect(encounter.visitor().getLevel() == arenas,
                        "A visitor must not be returned before the deadline"));
            }
            context.at(deadline - 1, () -> context.expect(
                    resumed.encounter(encounter.reservation()).orElseThrow().remainingReturnTicks() == 1,
                    "The resumed window must count down once per tick"));
            context.at(deadline, () -> {
                context.expect(encounter.visitor().getLevel() == context.level
                        && encounter.visitor().position().distanceToSqr(Vec3.atBottomCenterOf(portal)) <= 16,
                        "The visitor must be returned safely at the deadline");
                var state = resumed.encounter(encounter.reservation()).orElseThrow();
                context.expect(state.phase() == ArenaEncounter.Phase.COLLAPSING
                        && state.remainingTicks() == ArenaEncounter.COLLAPSE_TICKS,
                        "A successful forced return must start the collapse in the same tick");
            });
            context.at(deadline + ArenaEncounter.COLLAPSE_TICKS + 1, () -> {
                context.expect(portalBlocks(frame).stream().allMatch(context.level::isEmptyBlock),
                        "The portal must be gone after the forced return and collapse");
                context.pass();
            });
        });
    }

    private static void afterVictory(GameTestContext context, PortalFrame frame, Consumer<WonEncounter> assertions) {
        BlockPos portal = frame.anchor();
        ServerLevel arenas = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(arenas);
        TestPlayer visitor = context.player(context.level, TestPortals.opening(frame));
        visitor.move(MoverType.SELF, Vec3.ZERO);
        // A boss can only be tracked once the arrival chunk ticks entities, a few ticks after the arrival.
        context.awaitCondition(1, ARRIVAL_DEADLINE, "the visitor to reach the arena",
                () -> visitor.getLevel() == arenas && arenas.isPositionEntityTicking(
                        visitor.blockPosition().east(ArenaEncounterGameTests.bossOffset(visitor))),
                () -> ArenaPortalStates.player("visitor", visitor) + "; " + ArenaPortalStates.reservation(context.level, portal),
                () -> {
            var reservation = slots.reservationForPortal(portal).orElseThrow();
            var boss = EntityType.PIG.create(arenas);
            boss.setNoAi(true);
            boss.setPos(visitor.position().add(ArenaEncounterGameTests.bossOffset(visitor), 0, 0));
            context.expect(arenas.addFreshEntity(boss), "The vanilla test boss must enter the arena");
            context.expect(slots.startEncounter(arenas, reservation, boss), "The vanilla test boss must be registered: "
                    + ArenaPortalStates.reservation(context.level, portal) + ", boss at " + boss.blockPosition());
            context.expect(boss.hurt(DamageSource.OUT_OF_WORLD, 100), "The vanilla test boss must be defeated");
            assertions.accept(new WonEncounter(slots, reservation, visitor, context.tick()));
        });
    }

    private static List<BlockPos> portalBlocks(PortalFrame frame) {
        return Stream.concat(frame.ringBlocks().stream(), frame.openingBlocks().stream()).toList();
    }

    private static long particles(TestPlayer player, ParticleOptions type) {
        return player.particlePackets.stream().filter(packet -> packet.getParticle() == type).count();
    }

    /** A won encounter whose boss was defeated in scene tick {@code tick}. */
    private record WonEncounter(ArenaSlots slots, ArenaSlots.Reservation reservation, TestPlayer visitor, int tick) {
    }
}
