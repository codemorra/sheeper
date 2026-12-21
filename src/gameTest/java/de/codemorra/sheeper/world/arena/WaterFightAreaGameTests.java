package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.List;

import de.codemorra.sheeper.entity.AbyssSheeperEntity;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import de.codemorra.sheeper.gametest.TestPlayer;
import de.codemorra.sheeper.registry.ModBlocks;
import de.codemorra.sheeper.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Covers the Abyss Sheeper's fight area in a built reef: players behind the barrier take no part in the fight. */
public final class WaterFightAreaGameTests {
    private static final int BUILD_DEADLINE = 200;

    private WaterFightAreaGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("abyss_portal_cave_players_do_not_fight", 300,
                WaterFightAreaGameTests::portalCave));
    }

    private static void portalCave(GameTestContext context) {
        ServerLevel level = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(level);
        var reservation = slots.reserve(level, context.pos(5, 1, 5),
                new WaterArenaSettings(WaterArenaVariant.REEF, 26, 100), ArenaSizeLimits.MIN_AREA, 61, "")
                .orElseThrow();
        context.awaitCondition(1, BUILD_DEADLINE, "the arena to be built",
                () -> slots.state(reservation).orElseThrow() == ArenaSlots.State.READY,
                () -> "state " + slots.state(reservation), () -> {
            ArenaPlacement placement = slots.readyPlacement(reservation).orElseThrow();
            ArenaWaterBody water = ArenaWaterBody.at(level, placement.arrival());
            context.expect(water != null, "The reef's arrival must lie in its water arena");
            ArenaCave cave = placement.portalCave();
            // The arrival faces out of the cave, so the barrier's cave side lies against that direction.
            Direction out = placement.arrivalFacing();
            List<BlockPos> behindBarrier = new ArrayList<>();
            for (BlockPos pos : BlockPos.betweenClosed(reservation.min(), reservation.max())) {
                if (level.getBlockState(pos).is(ModBlocks.ARENA_BARRIER.get())
                        && !level.getBlockState(pos.relative(out.getOpposite())).is(ModBlocks.ARENA_BARRIER.get())
                        && !level.getBlockState(pos.relative(out.getOpposite())).getMaterial().isSolid()) {
                    behindBarrier.add(pos.relative(out.getOpposite()).immutable());
                }
            }
            context.expect(!behindBarrier.isEmpty(), "The reef's cave must be sealed by a barrier");
            String where = "cave " + cave + ", arrival " + placement.arrival() + ", facing " + out;
            for (BlockPos cell : behindBarrier) {
                Vec3 feet = Vec3.atBottomCenterOf(cell);
                context.expect(!water.isInFightArea(feet),
                        "A player directly behind the barrier at " + cell + " must stand outside the fight area; "
                                + where);
            }
            context.expect(!water.isInFightArea(Vec3.atBottomCenterOf(placement.arrival())),
                    "A player at the arrival must stand outside the fight area; " + where);

            var boss = ModEntities.ABYSS_SHEEPER.get().create(level);
            boss.setNoAi(true);
            boss.setPos(water.center().add(0, 1, 0));
            context.expect(level.addFreshEntity(boss), "A summon in the reef's water must be admitted");
            boss.tick();
            context.expect(boss.isAlive() && boss.isCombatReady(), "The summoned boss must start the encounter");
            TestPlayer sheltered = context.player(level, Vec3.atBottomCenterOf(behindBarrier.get(0)));
            context.expect(!boss.getCombatParticipants().contains(sheltered),
                    "A player behind the barrier at " + sheltered.position() + " must not fight; " + where);
            boss.discard();
            context.pass();
        });
    }
}
