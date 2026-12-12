package de.codemorra.sheeper.world.arena;

import java.util.List;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import de.codemorra.sheeper.gametest.TestPlayer;
import de.codemorra.sheeper.network.LavaArenaBoundaryPacket;
import de.codemorra.sheeper.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.Vec3;

/** Checks the invisible planes of lava arenas against real movement in a built arena (D61). */
public final class LavaArenaBoundaryGameTests {
    private static final int BUILD_DEADLINE = 200;
    /** Discriminator of {@link LavaArenaBoundaryPacket} in the mod's network channel. */
    private static final int BOUNDARY_PACKET = 11;
    private static final Vec3 UP = new Vec3(0, 2, 0);

    private LavaArenaBoundaryGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("lava_arena_ceiling_stops_players_and_mobs",
                LavaArenaBoundaryGameTests::stops));
        tests.add(new SheeperGameTests.Scenario("lava_island_side_bound_stops_players",
                LavaArenaBoundaryGameTests::sideBound));
    }

    private static void stops(GameTestContext context) {
        ServerLevel level = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(level);
        var reservation = slots.reserveLava(level, context.pos(5, 1, 5), LavaArenaVariant.MOUNTAINS, ArenaSizeLimits.MIN_AREA, LavaTerrain.craterOnly(20), 53, "")
                .orElseThrow();
        context.awaitCondition(1, BUILD_DEADLINE, "the arena to be built",
                () -> slots.state(reservation).orElseThrow() == ArenaSlots.State.READY,
                () -> "state " + slots.state(reservation), () -> {
            ArenaPlacement placement = ArenaProtection.placementAt(level, ArenaSlotGameTests.arrival(reservation));
            // Above the crater lake, half a block below the ceiling with nothing around.
            BlockPos lake = placement.origin().offset(new LavaArenaTemplate(LavaArenaVariant.MOUNTAINS, reservation.targetArea(),
                    reservation.terrain(), reservation.seed()).center());
            var player = context.player(8, 1, 8);
            Vec3 below = new Vec3(lake.getX() + 0.5, placement.boundary().ceiling() - player.getBbHeight() - 0.5,
                    lake.getZ() + 0.5);
            player.teleportTo(level, below.x, below.y, below.z, 0, 0);
            context.awaitCondition(context.tick() + 1, context.tick() + 20, "the boundary to reach the player's client",
                    () -> receivedBoundary(player, placement.boundary()), () -> player.payloadPackets.size() + " payloads",
                    () -> confines(context, level, placement.boundary(), player, below));
        });
    }

    private static void confines(GameTestContext context, ServerLevel level, LavaArenaBoundary boundary,
            TestPlayer player, Vec3 below) {
        player.standAt(below);
        player.move(MoverType.SELF, UP);
        context.near(player.getBoundingBox().maxY, boundary.ceiling(), "Players must stop at the ceiling");
        player.standAt(below);
        player.move(MoverType.SELF, new Vec3(2, 0, 0));
        context.near(player.getX(), below.x + 2, "Players must move sideways freely below the ceiling");

        var lava = ModEntities.LAVA_SHEEPER.get().create(level);
        lava.setPos(below.add(0, player.getBbHeight() - lava.getBbHeight(), 0));
        lava.move(MoverType.SELF, UP);
        context.near(lava.getBoundingBox().maxY, boundary.ceiling(), "Sheeper mobs must stop at the ceiling");

        Arrow arrow = new Arrow(EntityType.ARROW, level);
        arrow.setPos(below);
        arrow.move(MoverType.SELF, UP);
        context.expect(arrow.getY() > below.y + 1.9, "Projectiles must pass the ceiling unhindered");

        // Vanilla ignores vertical deviations in client-reported positions, so the server must undo them itself.
        player.standAt(below);
        LavaArenaConfinement.enforce(player);
        player.setPos(below.add(0, 1, 0));
        LavaArenaConfinement.enforce(player);
        context.expect(player.position().distanceToSqr(below) < 1.0E-6,
                "The server must return a player whose head crossed the ceiling");
        player.setPos(below.add(0, 20, 0));
        LavaArenaConfinement.enforce(player);
        context.expect(player.getY() > below.y + 19, "Command teleports above the ceiling must stay");
        Vec3 above = below.add(0, 1, 0);
        player.setPos(above);
        LavaArenaConfinement.enforce(player);
        context.expect(player.position().distanceToSqr(above) < 1.0E-6,
                "A player who comes from above, for example after flying in creative mode, must stay free");
        context.pass();
    }

    private static void sideBound(GameTestContext context) {
        ServerLevel level = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(level);
        BlockPos portal = context.pos(5, 1, 5);
        var reservation = slots.reserveLava(level, portal, LavaArenaVariant.ISLAND, ArenaSizeLimits.MIN_AREA,
                LavaTerrain.craterOnly(20), 61, "").orElseThrow();
        context.expect(reservation.template().equals(LavaArenaVariant.ISLAND.templateId()),
                "The reservation must store the island layout, not " + reservation.template());
        ArenaSlots resumed = SavedArenaSlots.reload(level, checkpoint -> {
        });
        context.expect(resumed.reserveLava(level, portal, LavaArenaVariant.MOUNTAINS, ArenaSizeLimits.MIN_AREA,
                LavaTerrain.craterOnly(20), 62, "").orElseThrow().equals(reservation),
                "Reloading must keep the portal's island layout");
        context.awaitCondition(1, BUILD_DEADLINE, "the island to be built",
                () -> resumed.state(reservation).orElseThrow() == ArenaSlots.State.READY,
                () -> "state " + resumed.state(reservation), () -> {
            BlockPos arrival = ArenaSlotGameTests.arrival(reservation);
            LavaArenaBoundary boundary = ArenaProtection.placementAt(level, arrival).boundary();
            ArenaEdge edge = boundary.edge();
            context.expect(edge != null, "The island must have a side bound");
            context.expect(boundary.withinSide(arrival.getX() + 0.5, arrival.getZ() + 0.5),
                    "The arrival must lie within the side bound");
            // Out over the open sea on the side away from the cave, two blocks short of the bound.
            Vec3 away = new Vec3(edge.centerX() - arrival.getX() - 0.5, 0, edge.centerZ() - arrival.getZ() - 0.5)
                    .normalize();
            double reach = edge.radiusAt(Math.atan2(away.z, away.x)) + ArenaEdge.BOUND_BEYOND_FOG - 2;
            var player = context.player(8, 1, 8);
            Vec3 inside = new Vec3(edge.centerX() + away.x * reach,
                    boundary.ceiling() - player.getBbHeight() - 3, edge.centerZ() + away.z * reach);
            player.teleportTo(level, inside.x, inside.y, inside.z, 0, 0);
            context.awaitCondition(context.tick() + 1, context.tick() + 20,
                    "the boundary with its edge to reach the player's client",
                    () -> receivedBoundary(player, boundary), () -> player.payloadPackets.size() + " payloads",
                    () -> confinesSide(context, boundary, player, inside, away));
        });
    }

    private static void confinesSide(GameTestContext context, LavaArenaBoundary boundary, TestPlayer player,
            Vec3 inside, Vec3 away) {
        player.standAt(inside);
        player.move(MoverType.SELF, away.scale(4));
        double moved = player.position().subtract(inside).horizontalDistance();
        context.expect(boundary.containsSide(player.getBoundingBox()) && moved > 0.5 && moved < 3.5,
                "Players must move freely up to the side bound and stop there, moved " + moved);

        // A position reported beyond the bound is undone by the server.
        player.standAt(inside);
        LavaArenaConfinement.enforce(player);
        player.setPos(inside.add(away.scale(4)));
        LavaArenaConfinement.enforce(player);
        context.expect(player.position().distanceToSqr(inside) < 1.0E-6,
                "The server must return a player who crossed the side bound");
        context.pass();
    }

    /** Decodes the mod channel packets the player received and looks for this arena's planes. */
    private static boolean receivedBoundary(TestPlayer player, LavaArenaBoundary boundary) {
        for (var payload : player.payloadPackets) {
            FriendlyByteBuf data = new FriendlyByteBuf(payload.getData().copy());
            if (payload.getIdentifier().getNamespace().equals(SheeperMod.MODID)
                    && data.readUnsignedByte() == BOUNDARY_PACKET
                    && boundary.equals(LavaArenaBoundaryPacket.decode(data).boundary())) {
                return true;
            }
        }
        return false;
    }
}
