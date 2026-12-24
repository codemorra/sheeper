package de.codemorra.sheeper.gametest;

import java.util.List;
import java.util.UUID;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.event.SheeperArenaEvents;
import de.codemorra.sheeper.world.arena.ArenaEncounter;
import de.codemorra.sheeper.world.arena.ArenaSlots;
import de.codemorra.sheeper.world.arena.ArenaTravel;
import de.codemorra.sheeper.world.arena.PortalFrame;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerEvent;

final class ArenaEncounterGameTests {
    /** Latest scene tick by which both visitors must have entered the freshly built arena. */
    private static final int ARRIVAL_DEADLINE = 140;
    /** Time a portal transfer or the end of a portal cooldown may take. */
    private static final int TRANSFER_TICKS = 20;
    /** Time the boss's chunk may take to load its entities again after re-entry. */
    private static final int BOSS_LOAD_TICKS = 40;

    private ArenaEncounterGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("arena_encounter_flight_victory_and_offline_return", ArenaEncounterGameTests::transitions));
    }

    private static void transitions(GameTestContext context) {
        context.fixedArea(ArenaPortalBlock.Type.LAVA, 2500);
        ServerLevel overworld = context.level;
        ServerLevel arenas = overworld.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(arenas);
        PortalFrame frame = TestPortals.activate(context, 11, 12, null);
        BlockPos portal = frame.anchor();
        Vec3 opening = TestPortals.opening(frame);
        TestPlayer fighter = context.player(overworld, opening);
        TestPlayer offline = context.player(overworld, opening);
        touch(fighter, opening);
        touch(offline, opening);

        // A boss can only be tracked once the arrival chunk ticks entities, a few ticks after the arrival.
        context.awaitCondition(1, ARRIVAL_DEADLINE, "both visitors to enter the reserved arena",
                () -> fighter.getLevel() == arenas && offline.getLevel() == arenas
                        && arenas.isPositionEntityTicking(fighter.blockPosition().east(bossOffset(fighter))),
                () -> ArenaPortalStates.player("fighter", fighter) + ", " + ArenaPortalStates.player("offline", offline)
                        + "; " + ArenaPortalStates.reservation(overworld, portal), () -> {
            var reservation = slots.reservationForPortal(portal).orElseThrow();
            Vec3 arrival = fighter.position();
            var boss = EntityType.PIG.create(arenas);
            boss.setNoAi(true);
            boss.setPos(arrival.add(bossOffset(fighter), 0, 0));
            context.expect(arenas.addFreshEntity(boss) && slots.startEncounter(arenas, reservation, boss),
                    "The tracked vanilla test mob must be accepted as the boss");
            var bossId = boss.getUUID();
            context.expect(!slots.mayRegenerate(arenas, bossId), "An occupied arena must keep the boss in combat");
            CompoundTag visitorData = offline.saveWithoutId(new CompoundTag());
            context.disconnectPlayer(offline);
            context.expect(!slots.mayRegenerate(arenas, bossId) && ArenaTravel.leave(fighter),
                    "One visitor still blocks regeneration and can flee");
            context.expect(slots.mayRegenerate(arenas, bossId), "An empty arena may let the boss regenerate");
            context.expect(slots.encounter(reservation).orElseThrow().phase() == ArenaEncounter.Phase.ACTIVE
                    && slots.reservationForPortal(portal).orElseThrow().equals(reservation),
                    "Regeneration must not reset the encounter or portal binding: "
                            + ArenaPortalStates.reservation(overworld, portal));

            context.awaitCondition(context.tick(), context.tick() + TRANSFER_TICKS, "the fighter's portal cooldown to expire",
                    () -> !fighter.isOnPortalCooldown(), () -> {
                        touch(fighter, opening);
                        context.awaitCondition(context.tick() + 1, context.tick() + TRANSFER_TICKS,
                                "the fighter to re-enter the arena", () -> fighter.getLevel() == arenas,
                                () -> ArenaPortalStates.player("fighter", fighter),
                                () -> resume(context, slots, reservation, fighter, arrival, bossId, offline, visitorData,
                                        opening, frame));
                    });
        });
    }

    /**
     * Places the boss beside the arrival within the same chunk, which is the one that certainly ticks entities: the
     * neighbouring chunk may stay without entity ticking, and the arrival's x varies with the arena's seed.
     *
     * @param fighter the player at the arrival
     * @return the x offset from the player, 2 or -2
     */
    static int bossOffset(TestPlayer fighter) {
        int x = fighter.blockPosition().getX();
        return (x + 2) >> 4 == x >> 4 ? 2 : -2;
    }

    private static void resume(GameTestContext context, ArenaSlots slots, ArenaSlots.Reservation reservation,
            TestPlayer fighter, Vec3 arrival, UUID bossId, TestPlayer offline, CompoundTag visitorData, Vec3 opening,
            PortalFrame frame) {
        BlockPos portal = frame.anchor();
        ServerLevel overworld = context.level;
        ServerLevel arenas = fighter.getLevel();
        context.expect(fighter.position().equals(arrival) && slots.encounter(reservation).orElseThrow().bossId().equals(bossId)
                && !slots.mayRegenerate(arenas, bossId), "Re-entry must resume the same encounter: "
                        + ArenaPortalStates.player("fighter", fighter) + "; " + ArenaPortalStates.reservation(overworld, portal));
        var bystander = EntityType.PIG.create(arenas);
        bystander.setPos(arrival);
        arenas.addFreshEntity(bystander);
        bystander.hurt(DamageSource.OUT_OF_WORLD, 100);
        context.expect(slots.encounter(reservation).orElseThrow().phase() == ArenaEncounter.Phase.ACTIVE,
                "Only the registered boss's death may end the encounter");

        // The boss may have been unloaded while no players were in the arena; entities load asynchronously.
        context.awaitCondition(context.tick(), context.tick() + BOSS_LOAD_TICKS, "the resumed boss to be loaded",
                () -> arenas.getEntity(bossId) instanceof LivingEntity, () -> "boss entity " + arenas.getEntity(bossId), () -> {
            context.expect(((LivingEntity) arenas.getEntity(bossId)).hurt(DamageSource.OUT_OF_WORLD, 100),
                    "The resumed boss must receive the lethal hit");
            var victory = slots.encounter(reservation).orElseThrow();
            context.expect(victory.phase() == ArenaEncounter.Phase.VICTORY && !slots.mayRegenerate(arenas, bossId),
                    "Victory must persist the end of combat: " + victory);
            context.expect(victory.remainingReturnTicks() == 1800,
                    "Victory must start a 90-second return window: " + victory);
            var newcomer = context.player(overworld, opening);
            touch(newcomer, opening);
            // A fixed period: a newcomer must not be let in at any time after the victory.
            context.at(context.tick() + TRANSFER_TICKS, () -> {
                context.expect(newcomer.getLevel() == overworld,
                        "Victory must close entries: " + ArenaPortalStates.player("newcomer", newcomer));
                context.expect(fighter.getLevel() == arenas,
                        "Victory must allow current visitors time to leave: " + ArenaPortalStates.player("fighter", fighter));
                int remaining = slots.encounter(reservation).orElseThrow().remainingReturnTicks();
                context.expect(remaining < 1800 && remaining > 0, "The return window must count down: " + remaining);
                context.expect(!slots.recordVictory(arenas, bossId)
                        && slots.encounter(reservation).orElseThrow().remainingReturnTicks() == remaining,
                        "A duplicate victory must leave the running countdown intact");
                TestPlayer rejoined = new TestPlayer(arenas, arrival, offline.getGameProfile());
                rejoined.load(visitorData);
                context.attachPlayer(rejoined);
                ArenaEncounterGameTests.login(rejoined);
                context.expect(rejoined.getLevel() == overworld && rejoined.position().distanceToSqr(opening) <= 16,
                        "An offline visitor must return safely on login after victory: "
                                + ArenaPortalStates.player("rejoined", rejoined));
                context.expect(ArenaTravel.leave(fighter) && !overworld.destroyBlock(frame.ringBlocks().get(2), false)
                        && slots.state(reservation).orElseThrow() == ArenaSlots.State.READY,
                        "The won reservation and its portal must remain available for the closing transition: "
                                + ArenaPortalStates.portal(overworld, portal));
                context.pass();
            });
        });
    }

    /** Lets a player step into a portal surface. */
    static void touch(TestPlayer player, Vec3 point) {
        player.standAt(point);
        player.move(MoverType.SELF, Vec3.ZERO);
    }

    private static void login(TestPlayer player) {
        SheeperArenaEvents.onLogin(new PlayerEvent.PlayerLoggedInEvent(player));
    }
}
