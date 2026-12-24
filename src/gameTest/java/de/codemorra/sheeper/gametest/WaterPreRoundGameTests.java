package de.codemorra.sheeper.gametest;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.block.PortalInscriptionBlock;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.entity.LeviaramEntity;
import de.codemorra.sheeper.entity.WaterSheeperEntity;
import de.codemorra.sheeper.registry.ModBlocks;
import de.codemorra.sheeper.registry.ModEntities;
import de.codemorra.sheeper.registry.ModItems;
import de.codemorra.sheeper.registry.ModSounds;
import de.codemorra.sheeper.world.arena.ArenaBosses;
import de.codemorra.sheeper.world.arena.ArenaEncounter;
import de.codemorra.sheeper.world.arena.ArenaEntry;
import de.codemorra.sheeper.world.arena.ArenaPreRound;
import de.codemorra.sheeper.world.arena.ArenaSlots;
import de.codemorra.sheeper.world.arena.ArenaTestState;
import de.codemorra.sheeper.world.arena.ArenaTravel;
import de.codemorra.sheeper.world.arena.ArenaWaterBody;
import de.codemorra.sheeper.world.arena.LavaArenaBoundaryGameTests;
import de.codemorra.sheeper.world.arena.PortalFrame;
import de.codemorra.sheeper.world.arena.SavedArenaSlots;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Covers the round of Water Sheepers that a fresh water arena starts with, from the first arrival to its boss. */
final class WaterPreRoundGameTests {
    private static final int MOBS = 3;
    /** Latest scene tick by which the visitor must be in the built arena and every mob must have appeared. */
    private static final int ARRIVAL_DEADLINE = 240;
    /** Time in which a mob that vanished without dying must have been counted. */
    private static final int VANISHED_TICKS = 100;
    /** Time with players in the portal cave only in which the boss must not come. */
    private static final int EMPTY_TICKS = 20;
    /** Time a portal cooldown, a transfer or the boss's arrival may take. */
    private static final int TRANSFER_TICKS = 60;
    /** Smallest distance of a new mob from the arrival: that from the portal cave, less what it may have swum. */
    private static final double ARRIVAL_DISTANCE = 12;
    /** Time in which every mob must appear once the arena's chunks are loaded. */
    private static final int LOAD_TICKS = 100;
    /**
     * Keeps the whole arena active, since the test server only simulates a player's own chunk; expires by itself if the
     * scene fails.
     */
    private static final TicketType<ChunkPos> ARENA_TICKET = TicketType.create("sheeper_test_arena",
            Comparator.comparingLong(ChunkPos::toLong), 500);
    private static final int ARENA_TICKET_RADIUS = 8;
    /** Time in which a scream must follow a kill, its layers, and its largest distance from a player. */
    private static final int CALL_TICKS = 30;
    private static final int CALL_LAYERS = 2;
    private static final double CALL_DISTANCE = 8;
    private static final float FIRST_CALL_VOLUME = 0.2F;
    /** A way in blocks that leads out of the arena. */
    private static final double NEXT_ARENA = 400;
    /** Longest way from the arrival to the barrier in blocks. */
    private static final int CAVE_LENGTH = 32;
    /** Farthest place of the inscription beside and above the arrival in blocks. */
    private static final int INSCRIPTION_REACH = 4;
    /** Latest end of the appearance, and the time in which the players circle around the boss, from its start. */
    private static final int APPEARANCE_TICKS = 170;
    private static final int CIRCLING_TICKS = 100;
    /** Time after which the air must be filled; the vortex does not move anyone yet until twice that time. */
    private static final int AIR_TICKS = 9;
    /** Largest distance from the axis while circling and smallest one after the pushback, in blocks. */
    private static final double CIRCLE_DISTANCE = 6.5;
    private static final double PUSHED_DISTANCE = 8;
    /** Motion packets carry blocks per tick in these units. */
    private static final double MOTION_UNITS = 8000;

    private WaterPreRoundGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("water_pre_round_leads_to_leviaram_in_the_reef", 700,
                WaterPreRoundGameTests::preRound));
    }

    private static void preRound(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.fixedArea(ArenaPortalBlock.Type.WATER, 2500);
        context.set(WaterSheeperConfig.WATER_PRE_ROUND_MOB_COUNT, MOBS);
        context.set(WaterSheeperConfig.MOB_PROJECTILE_DAMAGE, 0.0D);
        PortalFrame frame = TestPortals.activateWith(context, 11, 12,
                LavaPortalActivationGameTests.core(ModItems.WATER_CORE.get(), "61@2500@reef@26"));
        Vec3 opening = TestPortals.opening(frame);
        TestPlayer visitor = context.player(context.level, opening);
        ServerLevel arenas = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(arenas);
        var reservation = slots.reservationForPortal(frame.anchor()).orElseThrow();
        ArenaEncounterGameTests.touch(visitor, opening);
        context.awaitCondition(1, ARRIVAL_DEADLINE, "the visitor to enter the arena",
                () -> visitor.getLevel() == arenas, () -> ArenaPortalStates.player("visitor", visitor), () -> {
            context.expect(round(slots, reservation).pending().size() == MOBS,
                    "Water Sheepers must wait for their chunks: " + state(slots, reservation));
            ChunkPos middle = middle(arenas, visitor);
            arenas.getChunkSource().addRegionTicket(ARENA_TICKET, middle, ARENA_TICKET_RADIUS, middle);
            context.awaitCondition(context.tick(), context.tick() + LOAD_TICKS, "every Water Sheeper to appear",
                    () -> round(slots, reservation).alive().size() == MOBS, () -> state(slots, reservation),
                    () -> count(context, arenas, slots, reservation, visitor, opening));
        });
    }

    private static ChunkPos middle(ServerLevel arenas, TestPlayer visitor) {
        return new ChunkPos(new BlockPos(ArenaWaterBody.at(arenas, visitor.blockPosition()).center()));
    }

    /** Lets a second visitor arrive and a Sheeper from outside die, which change nothing, and then one of the round. */
    private static void count(GameTestContext context, ServerLevel arenas, ArenaSlots slots,
            ArenaSlots.Reservation reservation, TestPlayer visitor, Vec3 opening) {
        List<WaterSheeperEntity> mobs = round(slots, reservation).alive().keySet().stream()
                .map(id -> (WaterSheeperEntity) arenas.getEntity(id)).toList();
        ArenaWaterBody water = ArenaWaterBody.at(arenas, visitor.blockPosition());
        for (WaterSheeperEntity mob : mobs) {
            // Stay where they are, so that only the test removes them.
            mob.setNoAi(true);
            context.expect(water.fits(mob, mob.getBoundingBox().deflate(0.01D))
                            && mob.distanceTo(visitor) >= ARRIVAL_DISTANCE,
                    "A Water Sheeper must appear in open water away from the portal cave, was at " + mob.position()
                            + " with the arrival at " + visitor.position());
        }

        Map<BlockPos, BlockState> inscription = inscription(arenas, visitor);
        expectReadable(context, arenas, visitor, inscription);
        ArenaTestState.removeBlock(arenas, inscription.keySet().iterator().next());

        TestPlayer second = context.player(context.level, opening);
        ArenaEncounterGameTests.touch(second, opening);
        context.awaitCondition(context.tick(), context.tick() + TRANSFER_TICKS, "a second visitor to arrive",
                () -> second.getLevel() == arenas, () -> ArenaPortalStates.player("second", second), () -> {
            expectRound(context, slots, reservation, MOBS, 0, "A second arrival must not start the round again");
            context.expect(inscription(arenas, visitor).equals(inscription), "An arrival must put up what is missing of"
                    + " the inscription " + inscription + ", found " + inscription(arenas, visitor));
            WaterSheeperEntity stranger = ModEntities.WATER_SHEEPER.get().create(arenas);
            stranger.setPos(mobs.get(0).position());
            context.expect(arenas.addFreshEntity(stranger) && stranger.hurt(DamageSource.OUT_OF_WORLD, 1000),
                    "A Water Sheeper from outside the round must appear and die");
            expectRound(context, slots, reservation, MOBS, 0, "A Water Sheeper from outside must not count");

            CompoundTag killed = mobs.get(0).saveWithoutId(new CompoundTag());
            mobs.get(0).hurt(DamageSource.OUT_OF_WORLD, 1000);
            expectRound(context, slots, reservation, MOBS - 1, 1, "A kill without a player must count");
            context.awaitCondition(context.tick() + 1, context.tick() + CALL_TICKS, "Leviaram to scream",
                    () -> !calls(visitor).isEmpty(), () -> {
                expectCall(context, visitor, FIRST_CALL_VOLUME);
                expectCall(context, second, FIRST_CALL_VOLUME);
                restart(context, arenas, reservation, mobs, killed, visitor, second, opening);
            });
        });
    }

    /** Returns the parts of the inscription in the portal temple, straight ahead of the arrived player. */
    private static Map<BlockPos, BlockState> inscription(ServerLevel arenas, TestPlayer arrived) {
        Direction ahead = Direction.fromYRot(arrived.getYRot());
        Direction right = ahead.getClockWise();
        BlockPos feet = arrived.blockPosition();
        return BlockPos.betweenClosedStream(feet.relative(right, -INSCRIPTION_REACH),
                        feet.relative(ahead, CAVE_LENGTH).relative(right, INSCRIPTION_REACH).above(INSCRIPTION_REACH))
                .filter(pos -> arenas.getBlockState(pos).is(ModBlocks.PORTAL_INSCRIPTION.get()))
                .map(BlockPos::immutable).collect(Collectors.toMap(pos -> pos, arenas::getBlockState));
    }

    /** Without it nobody would learn what to do in the arena. */
    private static void expectReadable(GameTestContext context, ServerLevel arenas, TestPlayer arrived,
            Map<BlockPos, BlockState> inscription) {
        Direction ahead = Direction.fromYRot(arrived.getYRot());
        context.expect(inscription.size() == PortalInscriptionBlock.Part.values().length
                        && inscription.entrySet().stream().allMatch(entry -> {
                            BlockPos pos = entry.getKey();
                            var part = PortalInscriptionBlock.Part.of(inscription.containsKey(pos.below()),
                                    inscription.containsKey(pos.relative(ahead.getCounterClockWise())));
                            return entry.getValue().getValue(PortalInscriptionBlock.PART) == part
                                    && entry.getValue().getValue(PortalInscriptionBlock.FACING) == ahead.getOpposite();
                        }), "The whole inscription must face the arrival at " + arrived.position() + ", found "
                + inscription);
        Vec3 behind = inscription.keySet().stream().map(Vec3::atCenterOf).reduce(Vec3.ZERO, Vec3::add)
                .scale(1.0 / inscription.size()).add(Vec3.atLowerCornerOf(ahead.getNormal()));
        BlockPos seen = arenas.clip(new ClipContext(arrived.getEyePosition(), behind, ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, arrived)).getBlockPos();
        context.expect(inscription.containsKey(seen), "The arrival must see the inscription " + inscription.keySet()
                + ", but sees " + seen + " " + arenas.getBlockState(seen));
    }

    /** Loads the registry and the mobs again as after a restart, whose chunks still hold the killed mob. */
    private static void restart(GameTestContext context, ServerLevel arenas, ArenaSlots.Reservation reservation,
            List<WaterSheeperEntity> mobs, CompoundTag killed, TestPlayer visitor, TestPlayer second, Vec3 opening) {
        ArenaSlots slots = SavedArenaSlots.reload(arenas, checkpoint -> {
        });
        expectRound(context, slots, reservation, MOBS - 1, 1, "A restart must keep the round");
        CompoundTag remaining = mobs.get(1).saveWithoutId(new CompoundTag());
        mobs.get(1).remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        // Its body would keep the saved one out by its ID alone.
        mobs.get(0).discard();
        load(arenas, killed);
        load(arenas, remaining);
        context.expect(arenas.getEntity(mobs.get(0).getUUID()) == null,
                "A killed Water Sheeper must not come back from an older chunk");
        Entity last = arenas.getEntity(mobs.get(1).getUUID());
        context.expect(last != null && last.isAlive(), "A remaining Water Sheeper must come back from its chunk");

        ChunkPos middle = middle(arenas, visitor);
        mobs.get(2).discard();
        context.awaitCondition(context.tick() + 1, context.tick() + VANISHED_TICKS,
                "a vanished Water Sheeper to be counted", () -> round(slots, reservation).gone() == 2,
                () -> state(slots, reservation), () -> {
            Vec3 cave = second.position();
            // In the same dimension, like a visitor of another arena.
            second.standAt(cave.add(NEXT_ARENA, 0, 0));
            visitor.soundPackets.clear();
            second.soundPackets.clear();
            last.hurt(DamageSource.OUT_OF_WORLD, 1000);
            context.expect(round(slots, reservation).isOver(), "The last kill must end the round");
            context.awaitCondition(context.tick() + 1, context.tick() + CALL_TICKS, "Leviaram to scream again",
                    () -> !calls(visitor).isEmpty(), () -> {
                // A scream for the vanished one would sound at the same time.
                expectCall(context, visitor, 1);
                context.expect(second.getLevel() == arenas && calls(second).isEmpty(),
                        "Nobody outside the arena may hear Leviaram");
                second.standAt(cave);
                context.expect(ArenaTravel.leave(visitor) && ArenaTravel.leave(second), "Both visitors must get out");
                // From here on the boss has to load the middle of the arena by itself.
                arenas.getChunkSource().removeRegionTicket(ARENA_TICKET, middle, ARENA_TICKET_RADIUS, middle);
                comeBack(context, arenas, slots, reservation, visitor, second, opening);
            });
        });
    }

    /** Lets both visitors return to the portal cave, where the boss does not come for them. */
    private static void comeBack(GameTestContext context, ServerLevel arenas, ArenaSlots slots,
            ArenaSlots.Reservation reservation, TestPlayer visitor, TestPlayer second, Vec3 opening) {
        context.awaitCondition(context.tick(), context.tick() + TRANSFER_TICKS, "the portal cooldowns to expire",
                () -> !visitor.isOnPortalCooldown() && !second.isOnPortalCooldown(), () -> {
            ArenaEncounterGameTests.touch(visitor, opening);
            ArenaEncounterGameTests.touch(second, opening);
            context.awaitCondition(context.tick() + 1, context.tick() + TRANSFER_TICKS, "both visitors to be back",
                    () -> visitor.getLevel() == arenas && second.getLevel() == arenas,
                    () -> ArenaPortalStates.player("visitor", visitor) + ", "
                            + ArenaPortalStates.player("second", second),
                    // A fixed period: the boss must not come at any time while nobody is in the fight area.
                    () -> context.at(context.tick() + EMPTY_TICKS, () -> {
                        context.expect(slots.encounter(reservation).isEmpty(),
                                "The boss must wait for a player outside the portal cave");
                        boss(context, arenas, slots, reservation, visitor, second);
                    }));
        });
    }

    /** Lets the visitor leave the portal cave, which brings the boss, and follows its appearance to the end. */
    private static void boss(GameTestContext context, ServerLevel arenas, ArenaSlots slots,
            ArenaSlots.Reservation reservation, TestPlayer visitor, TestPlayer second) {
        Vec3 outside = outside(context, arenas, visitor);
        visitor.standAt(outside);
        second.motionPackets.clear();
        Vec3 cave = second.position();
        int air = visitor.getMaxAirSupply();
        visitor.setAirSupply(air / 3);
        context.awaitCondition(context.tick() + 1, context.tick() + TRANSFER_TICKS,
                "Leviaram to come once a player is in the fight area",
                () -> slots.encounter(reservation).filter(e -> e.phase() == ArenaEncounter.Phase.ACTIVE).isPresent(),
                () -> ArenaPortalStates.player("visitor", visitor) + ", " + state(slots, reservation), () -> {
            UUID bossId = slots.encounter(reservation).orElseThrow().bossId();
            context.expect(arenas.getEntity(bossId) instanceof LeviaramEntity found && found.isAlive()
                            && ArenaWaterBody.at(arenas, found.blockPosition())
                                    .fits(found, found.getBoundingBox().deflate(0.01D)),
                    "The boss must be in the arena's water: " + arenas.getEntity(bossId));
            context.expect(slots.preRound(reservation).isEmpty(), "The boss must end the round for good");
            LeviaramEntity boss = (LeviaramEntity) arenas.getEntity(bossId);
            context.expect(ArenaBosses.entry(arenas, boss).filter(ArenaEntry::isWindowOpen).isPresent(),
                    "Others must be able to join from the beginning of the appearance");
            expectUntouchable(context, boss, visitor);
            ChunkPos middle = new ChunkPos(boss.blockPosition());
            arenas.getChunkSource().addRegionTicket(ARENA_TICKET, middle, ARENA_TICKET_RADIUS, middle);

            float health = visitor.getHealth();
            int start = context.tick();
            follow(context, visitor, visitor.motionPackets.size(), start + APPEARANCE_TICKS);
            context.at(start + AIR_TICKS, () -> {
                context.expect(visitor.getAirSupply() > air * 0.9, "The vortex must fill the air, was "
                        + visitor.getAirSupply() + " of " + air);
                visitor.setAirSupply(air / 3);
            });
            context.at(start + 2 * AIR_TICKS, () -> context.expect(visitor.getAirSupply() < air / 2,
                    "The vortex must fill the air only once, was " + visitor.getAirSupply() + " of " + air));
            context.at(start + CIRCLING_TICKS, () -> {
                context.expect(horizontalDistance(visitor, boss) <= CIRCLE_DISTANCE, "The vortex must have carried the"
                        + " visitor from " + outside + " to the boss at " + boss.position() + ", was at "
                        + visitor.position());
                context.expect(LavaArenaBoundaryGameTests.received(visitor,
                                packet -> packet.vortex() != null && packet.vortex().swollen()),
                        "The visitor's client must know the swollen vortex");
                LeviaramEntity loaded = reload(context, arenas, boss);
                expectUntouchable(context, loaded, visitor);
                context.awaitCondition(context.tick() + 1, start + APPEARANCE_TICKS, "the fight to begin",
                        loaded::isCombatReady, () -> {
                    context.expect(horizontalDistance(visitor, loaded) >= PUSHED_DISTANCE, "The visitor must be pushed"
                            + " away from the boss at " + loaded.position() + ", was at " + visitor.position());
                    context.expect(visitor.getHealth() == health && visitor.damageEvents.isEmpty(),
                            "The appearance must not hurt: " + visitor.damageEvents);
                    context.expect(second.ownMotion().isEmpty() && second.position().equals(cave),
                            "The vortex must not reach into the portal cave");
                    context.expect(loaded.hurt(DamageSource.playerAttack(visitor), 5),
                            "The boss must be vulnerable after its appearance");
                    arenas.getChunkSource().removeRegionTicket(ARENA_TICKET, middle, ARENA_TICKET_RADIUS, middle);
                    context.pass();
                });
            });
        });
    }

    /** Returns the first place of the fight area on the way out of the portal cave. */
    private static Vec3 outside(GameTestContext context, ServerLevel arenas, TestPlayer arrived) {
        Vec3 step = Vec3.atLowerCornerOf(Direction.fromYRot(arrived.getYRot()).getNormal());
        Vec3 place = arrived.position();
        for (int blocks = 0; blocks < CAVE_LENGTH && !ArenaWaterBody.isInFightArea(arenas, place); blocks++) {
            place = place.add(step);
        }
        context.expect(ArenaWaterBody.isInFightArea(arenas, place) && arenas.noCollision(arrived,
                        arrived.getBoundingBox().move(place.subtract(arrived.position()))),
                "The way out of the portal cave must be straight ahead of the arrival at " + arrived.position()
                        + ", facing " + arrived.getYRot());
        return place;
    }

    /** Moves the player in every tick as its client would on the motion that the server sent last. */
    private static void follow(GameTestContext context, TestPlayer player, int seen, int until) {
        if (context.tick() == until) {
            return;
        }
        context.at(context.tick() + 1, () -> {
            int sent = player.motionPackets.size();
            player.motionPackets.subList(seen, sent).stream().filter(packet -> packet.getId() == player.getId())
                    .reduce((first, last) -> last).ifPresent(packet -> {
                        player.move(MoverType.SELF, new Vec3(packet.getXa(), packet.getYa(), packet.getZa())
                                .scale(1 / MOTION_UNITS));
                        player.standAt(player.position());
                    });
            follow(context, player, sent, until);
        });
    }

    private static LeviaramEntity reload(GameTestContext context, ServerLevel arenas, LeviaramEntity boss) {
        CompoundTag saved = boss.saveWithoutId(new CompoundTag());
        boss.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        LeviaramEntity loaded = ModEntities.LEVIARAM.get().create(arenas);
        loaded.load(saved);
        arenas.addLegacyChunkEntities(Stream.of(loaded));
        context.expect(arenas.getEntity(boss.getUUID()) == loaded, "The appearing boss must come back from its chunk");
        return loaded;
    }

    private static void expectUntouchable(GameTestContext context, LeviaramEntity boss, TestPlayer attacker) {
        context.expect(!boss.isCombatReady() && !boss.hurt(DamageSource.playerAttack(attacker), 5)
                && boss.getHealth() == boss.getMaxHealth(), "The boss must be invulnerable while it appears");
    }

    private static double horizontalDistance(Entity first, Entity second) {
        return first.position().subtract(second.position()).horizontalDistance();
    }

    /** Checks the one scream that has just begun, in both its layers and played near the player however far away the middle is. */
    private static void expectCall(GameTestContext context, TestPlayer player, float volume) {
        List<ClientboundSoundPacket> calls = calls(player);
        context.expect(calls.size() == CALL_LAYERS && calls.stream().allMatch(call ->
                        Math.abs(call.getVolume() - volume) < 1.0E-3
                                && player.getEyePosition().distanceTo(new Vec3(call.getX(), call.getY(), call.getZ()))
                                        < CALL_DISTANCE),
                "One scream of volume " + volume + " must sound near the player, heard " + calls.stream()
                        .map(call -> call.getVolume() + " at " + call.getX() + ", " + call.getY() + ", " + call.getZ())
                        .toList() + " at " + player.getEyePosition());
    }

    private static List<ClientboundSoundPacket> calls(TestPlayer player) {
        return player.soundPackets.stream().filter(sound -> sound.getSound() == ModSounds.LEVIARAM_CALL.get())
                .toList();
    }

    private static void load(ServerLevel arenas, CompoundTag saved) {
        WaterSheeperEntity mob = ModEntities.WATER_SHEEPER.get().create(arenas);
        mob.load(saved);
        arenas.addLegacyChunkEntities(Stream.of(mob));
    }

    private static ArenaPreRound round(ArenaSlots slots, ArenaSlots.Reservation reservation) {
        return slots.preRound(reservation).orElseThrow();
    }

    private static void expectRound(GameTestContext context, ArenaSlots slots, ArenaSlots.Reservation reservation,
            int alive, int gone, String message) {
        ArenaPreRound round = round(slots, reservation);
        context.expect(round.total() == MOBS && round.alive().size() == alive && round.gone() == gone,
                message + ": " + state(slots, reservation));
    }

    private static String state(ArenaSlots slots, ArenaSlots.Reservation reservation) {
        return slots.preRound(reservation).map(round -> "round of " + round.total() + ", alive " + round.alive()
                + ", pending " + round.pending()).orElse("no round") + ", encounter " + slots.encounter(reservation);
    }
}
