package de.codemorra.sheeper.gametest;

import java.util.List;

import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.event.SheeperArenaEvents;
import de.codemorra.sheeper.world.arena.ArenaEncounter;
import de.codemorra.sheeper.world.arena.ArenaSlots;
import de.codemorra.sheeper.world.arena.LavaArenaPortal;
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
    private ArenaEncounterGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("arena_encounter_flight_victory_and_offline_return", ArenaEncounterGameTests::transitions));
    }

    private static void transitions(GameTestContext context) {
        context.set(LavaSheeperConfig.LAVA_TARGET_AREA, 2500);
        ServerLevel overworld = context.level;
        ServerLevel arenas = overworld.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(arenas);
        BlockPos portal = context.pos(12, 1, 12);
        Vec3 opening = Vec3.atBottomCenterOf(portal);
        context.expect(LavaArenaPortal.placeEntrance(overworld, portal), "The encounter needs an Overworld portal");
        TestPlayer fighter = context.player(overworld, opening);
        TestPlayer offline = context.player(overworld, opening);
        touch(fighter, opening);
        touch(offline, opening);

        context.at(100, () -> {
            var reservation = slots.reservationForPortal(portal).orElseThrow();
            context.expect(fighter.getLevel() == arenas && offline.getLevel() == arenas,
                    "Both visitors must enter the reserved arena");
            Vec3 arrival = fighter.position();
            var boss = EntityType.PIG.create(arenas);
            boss.setNoAi(true);
            boss.setPos(arrival.add(2, 0, 0));
            context.expect(arenas.addFreshEntity(boss) && slots.startEncounter(arenas, reservation, boss),
                    "The tracked vanilla test mob must be accepted as the boss");
            var bossId = boss.getUUID();
            context.expect(!slots.mayRegenerate(arenas, bossId), "An occupied arena must keep the boss in combat");
            CompoundTag visitorData = offline.saveWithoutId(new CompoundTag());
            context.disconnectPlayer(offline);
            context.expect(!slots.mayRegenerate(arenas, bossId) && LavaArenaPortal.leave(fighter),
                    "One visitor still blocks regeneration and can flee");
            context.expect(slots.mayRegenerate(arenas, bossId)
                    && slots.encounter(reservation).orElseThrow().phase() == ArenaEncounter.Phase.ACTIVE
                    && slots.reservationForPortal(portal).orElseThrow().equals(reservation),
                    "An empty arena may regenerate without resetting the encounter or portal binding");

            context.at(135, () -> touch(fighter, opening));
            context.at(155, () -> {
                context.expect(fighter.getLevel() == arenas && fighter.position().equals(arrival)
                        && slots.encounter(reservation).orElseThrow().bossId().equals(bossId)
                        && !slots.mayRegenerate(arenas, bossId), "Re-entry must resume the same encounter");
                var bystander = EntityType.PIG.create(arenas);
                bystander.setPos(arrival);
                arenas.addFreshEntity(bystander);
                bystander.hurt(DamageSource.OUT_OF_WORLD, 100);
                context.expect(slots.encounter(reservation).orElseThrow().phase() == ArenaEncounter.Phase.ACTIVE,
                        "Only the registered boss's death may end the encounter");

                // The boss may have been unloaded while no players were in the arena.
                var resumedBoss = (LivingEntity) arenas.getEntity(bossId);
                context.expect(resumedBoss != null && resumedBoss.hurt(DamageSource.OUT_OF_WORLD, 100),
                        "The resumed boss must receive the lethal hit");
                var victory = slots.encounter(reservation).orElseThrow();
                context.expect(victory.phase() == ArenaEncounter.Phase.VICTORY
                        && victory.remainingReturnTicks() == 1800 && !slots.mayRegenerate(arenas, bossId),
                        "Victory must persist the end of combat and start a 90-second return window");
                var newcomer = context.player(overworld, opening);
                touch(newcomer, opening);
                context.at(175, () -> {
                    context.expect(newcomer.getLevel() == overworld && fighter.getLevel() == arenas,
                            "Victory must close entries while allowing current visitors time to leave");
                    int remaining = slots.encounter(reservation).orElseThrow().remainingReturnTicks();
                    context.expect(remaining < 1800 && remaining > 0 && !slots.recordVictory(arenas, bossId)
                            && slots.encounter(reservation).orElseThrow().remainingReturnTicks() == remaining,
                            "A duplicate victory must leave the running countdown intact");
                    TestPlayer rejoined = new TestPlayer(arenas, arrival, offline.getGameProfile());
                    rejoined.load(visitorData);
                    context.attachPlayer(rejoined);
                    ArenaEncounterGameTests.login(rejoined);
                    context.expect(rejoined.getLevel() == overworld && rejoined.position().distanceToSqr(opening) <= 16,
                            "An offline visitor must return safely on login after victory");
                    context.expect(LavaArenaPortal.leave(fighter) && !overworld.destroyBlock(portal.east(), false)
                            && slots.state(reservation).orElseThrow() == ArenaSlots.State.READY,
                            "The won reservation and its portal must remain available for the closing transition");
                    context.pass();
                });
            });
        });
    }

    private static void touch(TestPlayer player, Vec3 point) {
        player.standAt(point);
        player.move(MoverType.SELF, Vec3.ZERO);
    }

    private static void login(TestPlayer player) {
        SheeperArenaEvents.onLogin(new PlayerEvent.PlayerLoggedInEvent(player));
    }
}
