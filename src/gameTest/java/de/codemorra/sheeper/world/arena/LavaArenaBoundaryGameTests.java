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
    }

    private static void stops(GameTestContext context) {
        ServerLevel level = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(level);
        var reservation = slots.reserveLava(level, context.pos(5, 1, 5), ArenaSizeLimits.MIN_AREA, LavaTerrain.craterOnly(20), 53, "")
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
