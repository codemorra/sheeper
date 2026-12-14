package de.codemorra.sheeper.world.arena;

import java.util.List;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.GameTestGroup;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import de.codemorra.sheeper.gametest.TestPlayer;
import de.codemorra.sheeper.network.ArenaBoundaryPacket;
import de.codemorra.sheeper.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Checks the invisible planes of lava and lightning arenas against real movement in a built arena (D61). */
public final class LavaArenaBoundaryGameTests {
    private static final int BUILD_DEADLINE = 200;
    /** Discriminator of {@link ArenaBoundaryPacket} in the mod's network channel. */
    private static final int BOUNDARY_PACKET = 11;
    private static final Vec3 UP = new Vec3(0, 2, 0);

    private LavaArenaBoundaryGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("lava_arena_ceiling_stops_players_and_mobs",
                context -> stops(context, new LavaArenaSettings(LavaArenaVariant.MOUNTAINS, LavaTerrain.craterOnly(20)))));
        tests.add(new SheeperGameTests.Scenario("lightning_arena_ceiling_stops_players_and_mobs",
                context -> stops(context, new LightningArenaSettings(LightningArenaVariant.FOREST, 15)))
                .in(GameTestGroup.LIGHTNING));
        tests.add(new SheeperGameTests.Scenario("lightning_island_ceiling_stops_players_and_mobs",
                context -> stops(context, new LightningArenaSettings(LightningArenaVariant.ISLAND, 15)))
                .in(GameTestGroup.LIGHTNING));
        tests.add(new SheeperGameTests.Scenario("lava_island_side_bound_stops_players",
                context -> sideBound(context, new LavaArenaSettings(LavaArenaVariant.ISLAND, LavaTerrain.craterOnly(20)),
                        new LavaArenaSettings(LavaArenaVariant.MOUNTAINS, LavaTerrain.craterOnly(20)))));
        tests.add(new SheeperGameTests.Scenario("lightning_island_side_bound_stops_players",
                context -> sideBound(context, new LightningArenaSettings(LightningArenaVariant.ISLAND, 15),
                        new LightningArenaSettings(LightningArenaVariant.FOREST, 15))).in(GameTestGroup.LIGHTNING));
        tests.add(new SheeperGameTests.Scenario("lava_void_edge_holds_mobs_and_lets_players_fall",
                context -> voidEdge(context, new LavaArenaSettings(LavaArenaVariant.VOID, LavaTerrain.craterOnly(20)),
                        LavaArenaVariant.VOID.templateId(), ModEntities.LAVA_SHEEPER.get())));
        tests.add(new SheeperGameTests.Scenario("lightning_void_edge_holds_mobs_and_lets_players_fall",
                context -> voidEdge(context, new LightningArenaSettings(LightningArenaVariant.VOID, 15),
                        LightningArenaVariant.VOID.templateId(), ModEntities.LIGHTNING_SHEEPER.get()))
                .in(GameTestGroup.LIGHTNING));
        tests.add(new SheeperGameTests.Scenario("lava_cave_ceiling_holds_players_below_its_lowest_layer",
                LavaArenaBoundaryGameTests::caveCeiling));
    }

    private static void stops(GameTestContext context, ArenaSettings settings) {
        ServerLevel level = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(level);
        var reservation = slots.reserve(level, context.pos(5, 1, 5), settings, ArenaSizeLimits.MIN_AREA, 53, "")
                .orElseThrow();
        context.awaitCondition(1, BUILD_DEADLINE, "the arena to be built",
                () -> slots.state(reservation).orElseThrow() == ArenaSlots.State.READY,
                () -> "state " + slots.state(reservation), () -> {
            ArenaPlacement placement = ArenaProtection.placementAt(level, ArenaSlotGameTests.arrival(reservation));
            // Above the arena's center, half a block below the ceiling with nothing around.
            BlockPos lake = placement.origin().offset(reservation.settings().template(reservation.targetArea(),
                    reservation.seed()).center());
            var player = context.player(8, 1, 8);
            Vec3 below = new Vec3(lake.getX() + 0.5, placement.boundary().ceiling() - player.getBbHeight() - 0.5,
                    lake.getZ() + 0.5);
            player.teleportTo(level, below.x, below.y, below.z, 0, 0);
            context.awaitCondition(context.tick() + 1, context.tick() + 20, "the boundary to reach the player's client",
                    () -> receivedBoundary(player, placement.boundary()), () -> player.payloadPackets.size() + " payloads",
                    () -> confines(context, level, placement.boundary(), player, below));
        });
    }

    private static void confines(GameTestContext context, ServerLevel level, ArenaBoundary boundary,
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
        ArenaConfinement.enforce(player);
        player.setPos(below.add(0, 1, 0));
        ArenaConfinement.enforce(player);
        context.expect(player.position().distanceToSqr(below) < 1.0E-6,
                "The server must return a player whose head crossed the ceiling");
        player.setPos(below.add(0, 20, 0));
        ArenaConfinement.enforce(player);
        context.expect(player.getY() > below.y + 19, "Command teleports above the ceiling must stay");
        Vec3 above = below.add(0, 1, 0);
        player.setPos(above);
        ArenaConfinement.enforce(player);
        context.expect(player.position().distanceToSqr(above) < 1.0E-6,
                "A player who comes from above, for example after flying in creative mode, must stay free");
        context.pass();
    }

    /**
     * @param island the settings of an island layout
     * @param other the settings of another layout of the same element, which a reloaded portal must not switch to
     */
    private static void sideBound(GameTestContext context, ArenaSettings island, ArenaSettings other) {
        ServerLevel level = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(level);
        BlockPos portal = context.pos(5, 1, 5);
        var reservation = slots.reserve(level, portal, island, ArenaSizeLimits.MIN_AREA, 61, "").orElseThrow();
        context.expect(reservation.template().equals(island.templateId()),
                "The reservation must store the island layout, not " + reservation.template());
        ArenaSlots resumed = SavedArenaSlots.reload(level, checkpoint -> {
        });
        context.expect(resumed.reserve(level, portal, other, ArenaSizeLimits.MIN_AREA, 62, "").orElseThrow()
                .equals(reservation),
                "Reloading must keep the portal's island layout");
        context.awaitCondition(1, BUILD_DEADLINE, "the island to be built",
                () -> resumed.state(reservation).orElseThrow() == ArenaSlots.State.READY,
                () -> "state " + resumed.state(reservation), () -> {
            BlockPos arrival = ArenaSlotGameTests.arrival(reservation);
            ArenaBoundary boundary = ArenaProtection.placementAt(level, arrival).boundary();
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

    private static void confinesSide(GameTestContext context, ArenaBoundary boundary, TestPlayer player,
            Vec3 inside, Vec3 away) {
        player.standAt(inside);
        player.move(MoverType.SELF, away.scale(4));
        double moved = player.position().subtract(inside).horizontalDistance();
        context.expect(boundary.containsSide(player.getBoundingBox()) && moved > 0.5 && moved < 3.5,
                "Players must move freely up to the side bound and stop there, moved " + moved);

        // A position reported beyond the bound is undone by the server.
        player.standAt(inside);
        ArenaConfinement.enforce(player);
        player.setPos(inside.add(away.scale(4)));
        ArenaConfinement.enforce(player);
        context.expect(player.position().distanceToSqr(inside) < 1.0E-6,
                "The server must return a player who crossed the side bound");
        context.pass();
    }

    /**
     * A plateau above the void holds the element's Sheeper at its edge, lets players walk off and fall, and keeps its
     * darkness around them.
     *
     * @param template the void layout's template ID, which the reservation must store
     * @param mob the element's Sheeper, which must stop at the edge
     */
    private static void voidEdge(GameTestContext context, ArenaSettings settings, ResourceLocation template,
            EntityType<? extends Mob> mob) {
        ServerLevel level = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(level);
        var reservation = slots.reserve(level, context.pos(5, 1, 5), settings, ArenaSizeLimits.MIN_AREA, 63, "")
                .orElseThrow();
        context.expect(reservation.template().equals(template),
                "The reservation must store the void layout, not " + reservation.template());
        context.awaitCondition(1, BUILD_DEADLINE, "the plateau to be built",
                () -> slots.state(reservation).orElseThrow() == ArenaSlots.State.READY,
                () -> "state " + slots.state(reservation), () -> {
            BlockPos arrival = ArenaSlotGameTests.arrival(reservation);
            ArenaPlacement placement = ArenaProtection.placementAt(level, arrival);
            ArenaBoundary boundary = placement.boundary();
            context.expect(boundary.voidEdge() && !boundary.hasSideBound(),
                    "The plateau must border the void without a side bound");
            BlockPos origin = placement.origin();
            BlockPos center = origin.offset(reservation.settings().template(reservation.targetArea(),
                    reservation.seed()).center());
            // Across the plateau, away from the floating rock, out to the cliff edge.
            Vec3 middle = new Vec3(center.getX() + 0.5, 0, center.getZ() + 0.5);
            Vec3 away = middle.subtract(arrival.getX() + 0.5, 0, arrival.getZ() + 0.5).normalize();
            double cliff = 0;
            while (cliff < ArenaShape.MAX_HALF_SPAN && placement.holdsMobs(middle.x + away.x * cliff,
                    middle.z + away.z * cliff)) {
                cliff += 0.25;
            }
            // Anywhere within the arena's columns, beyond its ring or beside the rock arch.
            BlockPos open = null;
            for (int x = reservation.min().getX(); open == null && x <= reservation.max().getX(); x++) {
                for (int z = reservation.min().getZ(); open == null && z <= reservation.max().getZ(); z++) {
                    BlockPos candidate = new BlockPos(x, origin.getY() + 5, z);
                    if (placement.contains(candidate)
                            && emptyColumn(level, new BlockPos(x, origin.getY(), z), boundary.ceiling())) {
                        open = candidate;
                    }
                }
            }
            context.expect(open != null, "The plateau must end in open void beyond its edge");
            Vec3 overVoid = new Vec3(open.getX() + 0.5, open.getY(), open.getZ() + 0.5);
            var player = context.player(8, 1, 8);
            double high = boundary.ceiling() - player.getBbHeight() - 0.5;
            Vec3 inside = middle.add(away.scale(cliff - 2)).add(0, high, 0);
            player.teleportTo(level, inside.x, inside.y, inside.z, 0, 0);
            context.awaitCondition(context.tick() + 1, context.tick() + 20,
                    "the void boundary to reach the player's client",
                    () -> receivedBoundary(player, boundary), () -> player.payloadPackets.size() + " payloads",
                    () -> holdsMobsAndLetsPlayersFall(context, level, placement, reservation, player, inside, away,
                            overVoid, mob));
        });
    }

    private static void holdsMobsAndLetsPlayersFall(GameTestContext context, ServerLevel level,
            ArenaPlacement placement, ArenaSlots.Reservation reservation, TestPlayer player, Vec3 inside, Vec3 away,
            Vec3 overVoid, EntityType<? extends Mob> mob) {
        var sheeper = mob.create(level);
        sheeper.setPos(inside);
        sheeper.move(MoverType.SELF, away.scale(4));
        double held = sheeper.position().subtract(inside).horizontalDistance();
        context.expect(placement.holdsMobs(sheeper.getX(), sheeper.getZ()) && held < 2.5,
                "Sheeper mobs must stop at the cliff edge, moved " + held);

        player.standAt(inside);
        player.move(MoverType.SELF, away.scale(4));
        double moved = player.position().subtract(inside).horizontalDistance();
        context.expect(moved > 3.9, "Players must walk over the cliff edge freely, moved " + moved);

        player.standAt(overVoid);
        player.move(MoverType.SELF, new Vec3(0, -10, 0));
        context.near(player.getY(), overVoid.y - 10, "Players must fall below the plateau into the void");
        ArenaConfinement.enforce(player);
        context.near(player.getY(), overVoid.y - 10, "The server must not return a player falling into the void");

        // The darkness keeps surrounding a player who fell, but ends well away from the arena.
        BlockPos origin = placement.origin();
        player.teleportTo(level, overVoid.x + away.x * 30, origin.getY() - 40, overVoid.z + away.z * 30, 0, 0);
        var below = ArenaBoundaryPacket.capture(player).boundary();
        context.expect(placement.boundary().equals(below), "Players below and beside the plateau must keep its void");
        player.teleportTo(level, reservation.max().getX() + ArenaSlots.VOID_SURROUNDINGS + 8, origin.getY(),
                reservation.min().getZ(), 0, 0);
        context.expect(ArenaBoundaryPacket.capture(player).boundary() == null,
                "The void's darkness must end away from the arena");

        // Placed chunks are marked invisibly: nothing hides bedrock below a plateau above the void.
        int markers = 0;
        for (int x = reservation.min().getX(); x <= reservation.max().getX(); x++) {
            for (int z = reservation.min().getZ(); z <= reservation.max().getZ(); z++) {
                for (int y = origin.getY() - 1; y <= origin.getY(); y++) {
                    var state = level.getBlockState(new BlockPos(x, y, z));
                    context.expect(!state.is(Blocks.BEDROCK), "Bedrock below the plateau at " + x + "," + y + "," + z);
                    markers += state.is(Blocks.STRUCTURE_VOID) ? 1 : 0;
                }
            }
        }
        context.expect(markers > 0, "The placed chunks must be marked");
        context.pass();
    }

    private static void caveCeiling(GameTestContext context) {
        ServerLevel level = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(level);
        var reservation = slots.reserve(level, context.pos(5, 1, 5),
                new LavaArenaSettings(LavaArenaVariant.CAVE, LavaTerrain.craterOnly(20)), 
                ArenaSizeLimits.MIN_AREA, 67, "").orElseThrow();
        context.expect(reservation.template().equals(LavaArenaVariant.CAVE.templateId()),
                "The reservation must store the cave layout, not " + reservation.template());
        context.awaitCondition(1, BUILD_DEADLINE, "the cave to be built",
                () -> slots.state(reservation).orElseThrow() == ArenaSlots.State.READY,
                () -> "state " + slots.state(reservation), () -> {
            ArenaPlacement placement = ArenaProtection.placementAt(level, ArenaSlotGameTests.arrival(reservation));
            ArenaBoundary boundary = placement.boundary();
            context.expect(boundary.roofed() && boundary.hasSideBound(),
                    "The cave must be roofed and bounded at its bays");
            LavaArenaLayout layout = new LavaArenaLayout(LavaArenaVariant.CAVE, reservation.targetArea(),
                    ((LavaArenaSettings) reservation.settings()).terrain(), reservation.seed());
            LavaArenaCeiling ceiling = layout.ceiling();
            // Walkable ground below an opening, and walkable ground below the closed lowest layer.
            int[] opening = null;
            int[] closed = null;
            for (int x = 0; x < layout.width(); x++) {
                for (int z = 0; z < layout.width(); z++) {
                    if (!layout.isWalkableZone(x, z) || layout.groundAt(x, z) >= ArenaBoundary.CEILING - 4) {
                        continue;
                    }
                    if (ceiling.isOpening(x, z)) {
                        opening = opening == null ? new int[] { x, z } : opening;
                    } else if (!ceiling.isMerged(x, z)) {
                        closed = closed == null ? new int[] { x, z } : closed;
                    }
                }
            }
            context.expect(opening != null && closed != null, "The cave must have open and closed ceiling");
            BlockPos origin = placement.origin();
            int plane = boundary.ceiling();
            context.expect(!level.getBlockState(origin.offset(closed[0], ArenaBoundary.CEILING, closed[1])).isAir(),
                    "The lowest layer must reach the ceiling plane outside its openings");
            context.expect(level.getBlockState(new BlockPos(origin.getX() + opening[0], plane, origin.getZ() + opening[1]))
                    .isAir(), "An opening must leave the ceiling plane open");
            var player = context.player(8, 1, 8);
            Vec3 below = new Vec3(origin.getX() + opening[0] + 0.5, plane - player.getBbHeight() - 0.5,
                    origin.getZ() + opening[1] + 0.5);
            player.teleportTo(level, below.x, below.y, below.z, 0, 0);
            context.awaitCondition(context.tick() + 1, context.tick() + 20,
                    "the roofed boundary to reach the player's client",
                    () -> receivedBoundary(player, boundary), () -> player.payloadPackets.size() + " payloads",
                    () -> {
                        player.standAt(below);
                        player.move(MoverType.SELF, UP);
                        context.near(player.getBoundingBox().maxY, plane,
                                "Players must stop at the lowest layer's plane below an opening");
                        context.pass();
                    });
        });
    }

    /** Returns whether a column and its neighbours hold nothing from the origin up to the ceiling. */
    private static boolean emptyColumn(ServerLevel level, BlockPos bottom, int top) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (BlockPos pos = bottom.offset(dx, 0, dz); pos.getY() <= top; pos = pos.above()) {
                    if (!level.getBlockState(pos).isAir()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Decodes the mod channel packets the player received and looks for this arena's planes. */
    private static boolean receivedBoundary(TestPlayer player, ArenaBoundary boundary) {
        for (var payload : player.payloadPackets) {
            FriendlyByteBuf data = new FriendlyByteBuf(payload.getData().copy());
            if (payload.getIdentifier().getNamespace().equals(SheeperMod.MODID)
                    && data.readUnsignedByte() == BOUNDARY_PACKET
                    && boundary.equals(ArenaBoundaryPacket.decode(data).boundary())) {
                return true;
            }
        }
        return false;
    }
}
