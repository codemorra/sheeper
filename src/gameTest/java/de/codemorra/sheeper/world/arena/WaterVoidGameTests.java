package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import de.codemorra.sheeper.gametest.TestPlayer;
import de.codemorra.sheeper.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/** Covers the water void layout: its plateaus, its sealed water and ring, and drowning in the ring (D177, D178). */
public final class WaterVoidGameTests {
    private static final int BUILD_DEADLINE = 300;
    /** Ticks a swimmer spends in the ring: long enough for two drowning hits a second apart. */
    private static final int DROWNING_WINDOW = 45;
    /** The clearing in the middle keeps at least this radius free of plateaus (D140). */
    private static final double CLEARING = 9;
    private static final String DROWN = "drown";

    private WaterVoidGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("seeded_water_void_scales_and_changes_with_the_seed",
                WaterVoidGameTests::scalesAndChanges));
        tests.add(new SheeperGameTests.Scenario("water_void_plateaus_lie_in_the_lower_half_off_the_clearing",
                WaterVoidGameTests::plateaus));
        tests.add(new SheeperGameTests.Scenario("water_void_buries_a_vent_under_every_plateau",
                WaterVoidGameTests::ventPerPlateau));
        tests.add(new SheeperGameTests.Scenario("water_void_water_is_sealed_without_air_pockets",
                WaterVoidGameTests::sealed));
        tests.add(new SheeperGameTests.Scenario("water_void_holds_mobs_where_its_ring_begins",
                WaterVoidGameTests::holdsMobs));
    }

    /** Scenes that build an arena. */
    public static void addArena(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("water_void_ring_drowns_only_beyond_its_warning_part",
                BUILD_DEADLINE + DROWNING_WINDOW + 40, WaterVoidGameTests::drowning));
    }

    /** The smallest arena at the least depth, a middle one and the largest at the greatest depth. */
    private static List<WaterVoidTemplate> samples() {
        return List.of(template(ArenaSizeLimits.MIN_AREA, WaterDepthSettings.MIN_DEPTH, 23),
                template(10000, 26, Long.MIN_VALUE),
                template(ArenaSizeLimits.MAX_AREA, WaterDepthSettings.MAX_DEPTH, Long.MAX_VALUE));
    }

    private static WaterVoidTemplate template(int area, int depth, long seed) {
        return template(area, depth, 50, seed);
    }

    private static WaterVoidTemplate template(int area, int depth, int ventPercent, long seed) {
        return (WaterVoidTemplate) new WaterArenaSettings(WaterArenaVariant.VOID, depth, ventPercent)
                .template(area, seed);
    }

    private static String name(WaterVoidTemplate template) {
        return "water void of area " + template.area() + " and depth " + template.depth();
    }

    /**
     * A different seed changes the void; it meets its area, fits the generator's envelope, keeps its portal temple dry
     * and closed with a way into the water, and its middle clearing leaves the boss room to wait.
     */
    private static void scalesAndChanges(GameTestContext context) {
        WaterVoidTemplate first = template(ArenaSizeLimits.MIN_AREA, WaterDepthSettings.MIN_DEPTH, 23);
        long signature = ArenaTemplateGameTests.terrainSignature(first);
        context.expect(signature != ArenaTemplateGameTests.terrainSignature(
                template(ArenaSizeLimits.MIN_AREA, WaterDepthSettings.MIN_DEPTH, 23 + (1L << 48))),
                "A different seed must change the water void");
        int[] targets = { ArenaSizeLimits.MIN_AREA, 10000, ArenaSizeLimits.MAX_AREA };
        List<WaterVoidTemplate> samples = samples();
        for (int i = 0; i < targets.length; i++) {
            WaterVoidTemplate template = samples.get(i);
            String name = name(template);
            context.expect(Math.abs(template.area() - targets[i]) <= targets[i] / 10,
                    "The " + name + " must be within ten percent of its target area " + targets[i]);
            context.expect(template.size().getX() <= 2 * ArenaShape.MAX_HALF_SPAN + 1,
                    "The " + name + " must fit the generator envelope, width " + template.size().getX());
            WaterArenaTemplateGameTests.verifyWayIntoTheWater(context, name, template);
            WaterArenaTemplateGameTests.verifyDryCave(context, name, template);
            WaterArenaTemplateGameTests.verifyHome(context, name, template);
        }
        context.pass();
    }

    /**
     * Every plateau's top lies in the lower half of the water and its underside no deeper than the ring's warning part,
     * inside the circle and off the clearing in the middle, where the boss appears; there is at least one.
     */
    private static void plateaus(GameTestContext context) {
        for (WaterVoidTemplate template : samples()) {
            String name = name(template);
            int center = template.center().getX();
            int highest = template.bottom() + template.depth() / 2 - 1;
            context.expect(template.plateauCount() > 0, "The " + name + " must hold plateaus");
            for (int x = 0; x < template.size().getX(); x++) {
                for (int z = 0; z < template.size().getZ(); z++) {
                    int top = template.plateauTopAt(x, z);
                    if (top < 0) {
                        continue;
                    }
                    String column = "The " + name + "'s plateau column " + x + ", " + z;
                    int lowest = template.bottom() - ArenaBoundary.WARNING_RING;
                    context.expect(top <= highest && template.plateauBottomAt(x, z) >= lowest,
                            column + " must lie between the warning ring's end " + lowest + " and " + highest
                                    + ", lies from " + template.plateauBottomAt(x, z) + " to " + top);
                    context.expect(template.isInside(x, z), column + " must lie inside the circle");
                    context.expect(Math.hypot(x - center, z - center) > CLEARING,
                            column + " must keep off the clearing of radius " + CLEARING);
                }
            }
        }
        context.pass();
    }

    /**
     * Above zero density every plateau buries at least one vent right under its top, over rock to rest on: at the
     * lowest density and in the arena whose lowest plateau once was too thin for one (a copied arena code).
     */
    private static void ventPerPlateau(GameTestContext context) {
        List<WaterVoidTemplate> templates = List.of(
                template(ArenaSizeLimits.MIN_AREA, WaterDepthSettings.MIN_DEPTH, 1, 23),
                template(ArenaSizeLimits.MAX_AREA, WaterDepthSettings.MAX_DEPTH, 1, Long.MAX_VALUE),
                template(11000, 20, 50, -1497776566848439930L));
        for (WaterVoidTemplate template : templates) {
            String name = name(template);
            boolean[] vented = new boolean[template.plateauCount()];
            for (int x = 0; x < template.size().getX(); x++) {
                for (int z = 0; z < template.size().getZ(); z++) {
                    if (!template.hasVent(x, z)) {
                        continue;
                    }
                    int plateau = template.plateauAt(x, z);
                    int top = template.plateauTopAt(x, z);
                    context.expect(plateau >= 0 && template.plateauBottomAt(x, z) < top - 1,
                            "The " + name + "'s vent at " + x + ", " + z + " must lie on a plateau over its rock");
                    vented[plateau] = true;
                    BlockState vent = template.blockAt(x, top - 1, z);
                    context.expect(vent.is(ModBlocks.AIR_VENT.get()) && template.blockAt(x, top + 1, z)
                                    .getFluidState().is(FluidTags.WATER),
                            "The " + name + "'s vent at " + x + ", " + z + " must lie under the top, below water, is "
                                    + vent);
                }
            }
            for (int plateau = 0; plateau < vented.length; plateau++) {
                context.expect(vented[plateau], "The " + name + "'s plateau " + plateau + " must have a vent");
            }
        }
        context.pass();
    }

    /**
     * No water touches open air outside the portal temple, no air stands in the water's volume outside it, and every
     * block there that can hold water holds it. At the sides a wall of water barriers stands right behind the ring's
     * last water and the water runs on through it for {@link WaterVoidTemplate#BEYOND} blocks to vanilla barriers;
     * below the floor and above the ceiling the water ends the ring's width away with a vanilla barrier right behind.
     * The temple itself is checked by {@link WaterArenaTemplateGameTests#verifyDryCave}.
     */
    private static void sealed(GameTestContext context) {
        for (WaterVoidTemplate template : samples()) {
            String name = name(template);
            ArenaCave hall = template.portalCave(BlockPos.ZERO);
            int center = template.center().getX();
            int ring = ArenaBoundary.WATER_RING;
            int beyond = WaterVoidTemplate.BEYOND;
            int reach = (int) Math.ceil(template.radius()) + ring + beyond + 2;
            int low = template.bottom() - ring - 2;
            int high = template.surface() + ring + 2;
            String failure = null;
            for (int x = center - reach; x <= center + reach && failure == null; x++) {
                for (int z = center - reach; z <= center + reach && failure == null; z++) {
                    boolean inDisc = Math.hypot(x - center, z - center) <= template.radius() + ring + beyond;
                    for (int y = low; y <= high && failure == null; y++) {
                        failure = sealFailure(template, hall, x, y, z,
                                inDisc && y >= template.bottom() - ring && y <= template.surface() + ring);
                    }
                }
            }
            context.expect(failure == null, "The " + name + " must keep its water sealed: " + failure);

            Direction away = template.arrivalFacing();
            int middle = (template.bottom() + template.surface()) / 2;
            int last = (int) Math.floor(template.radius() + ring);
            BlockPos edge = new BlockPos(center + away.getStepX() * last, middle, center + away.getStepZ() * last);
            expectEnd(context, template, edge, edge.relative(away), ModBlocks.WATER_BARRIER.get(),
                    name + "'s ring beyond the circle");
            int end = (int) Math.floor(template.radius() + ring + beyond);
            BlockPos farthest = new BlockPos(center + away.getStepX() * end, middle, center + away.getStepZ() * end);
            expectEnd(context, template, farthest, farthest.relative(away), Blocks.BARRIER,
                    name + " beyond its water barriers");
            BlockPos lowest = new BlockPos(center, template.bottom() - ring, center);
            expectEnd(context, template, lowest, lowest.below(), Blocks.BARRIER, name + " below the floor");
            BlockPos highestWater = new BlockPos(center, template.surface() + ring, center);
            expectEnd(context, template, highestWater, highestWater.above(), Blocks.BARRIER, name + " above the ceiling");
        }
        context.pass();
    }

    /** Returns why a block breaks the seal, or null. */
    private static String sealFailure(WaterVoidTemplate template, ArenaCave hall, int x, int y, int z,
            boolean inVolume) {
        BlockState block = template.blockAt(x, y, z);
        boolean sheltered = inHall(hall, x, y, z);
        if (inVolume && !sheltered && block.isAir()) {
            return "air at " + x + ", " + y + ", " + z;
        }
        if (inVolume && !sheltered && block.hasProperty(BlockStateProperties.WATERLOGGED)
                && !block.getValue(BlockStateProperties.WATERLOGGED)) {
            return "a dry " + block + " at " + x + ", " + y + ", " + z;
        }
        if (!block.getFluidState().is(FluidTags.WATER)) {
            return null;
        }
        for (Direction side : Direction.values()) {
            int nx = x + side.getStepX();
            int ny = y + side.getStepY();
            int nz = z + side.getStepZ();
            if (!template.containsColumn(nx, nz) || ny < 0 || ny >= template.size().getY()) {
                return "water at the template's border at " + x + ", " + y + ", " + z;
            }
            if (template.blockAt(nx, ny, nz).isAir() && !inHall(hall, nx, ny, nz)) {
                return "water at " + x + ", " + y + ", " + z + " beside open air";
            }
        }
        return null;
    }

    private static boolean inHall(ArenaCave hall, int x, int y, int z) {
        return hall != null && x >= hall.minX() && x <= hall.maxX() && y >= hall.minY() && y <= hall.maxY()
                && z >= hall.minZ() && z <= hall.maxZ();
    }

    private static void expectEnd(GameTestContext context, WaterVoidTemplate template, BlockPos water, BlockPos barrier,
            Block expected, String where) {
        BlockState last = template.blockAt(water.getX(), water.getY(), water.getZ());
        BlockState behind = template.blockAt(barrier.getX(), barrier.getY(), barrier.getZ());
        context.expect(last.getFluidState().is(FluidTags.WATER) && behind.is(expected),
                "The " + where + " must end in water at " + water + " with " + expected + " behind it, found " + last
                        + " and " + behind);
    }

    /** Mobs stand exactly where the ring's fog and drowning have not begun: inside the boundary's circle. */
    private static void holdsMobs(GameTestContext context) {
        for (WaterVoidTemplate template : samples()) {
            ArenaEdge edge = template.boundary(BlockPos.ZERO).edge();
            String mismatch = null;
            for (int x = 0; x < template.size().getX() && mismatch == null; x++) {
                for (int z = 0; z < template.size().getZ() && mismatch == null; z++) {
                    double beyond = edge.distance(x + 0.5, z + 0.5);
                    if (Math.abs(beyond) > 1e-6 && template.holdsMobs(x, z) != beyond < 0) {
                        mismatch = x + ", " + z + " lies " + beyond + " beyond the circle and "
                                + (template.holdsMobs(x, z) ? "holds" : "does not hold") + " mobs";
                    }
                }
            }
            context.expect(mismatch == null, "The " + name(template) + " must hold mobs inside its circle only: "
                    + mismatch);
        }
        context.pass();
    }

    /**
     * In a built water void, a swimmer with Water Breathing deep in the ring loses the air bar and takes drowning
     * damage every second; nobody drowns in the warning part, in creative mode or in the portal temple.
     */
    private static void drowning(GameTestContext context) {
        ServerLevel level = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(level);
        var reservation = slots.reserve(level, context.pos(5, 1, 5),
                new WaterArenaSettings(WaterArenaVariant.VOID, WaterDepthSettings.MIN_DEPTH, 50),
                ArenaSizeLimits.MIN_AREA, 61, "").orElseThrow();
        context.awaitCondition(1, BUILD_DEADLINE, "the arena to be built",
                () -> slots.state(reservation).orElseThrow() == ArenaSlots.State.READY,
                () -> "state " + slots.state(reservation), () -> {
            BlockPos arrival = ArenaSlotGameTests.arrival(reservation);
            ArenaPlacement placement = ArenaProtection.placementAt(level, arrival);
            ArenaBoundary boundary = placement.boundary();
            double floor = boundary.bottom() + ArenaBoundary.WATER_RING;
            double x = boundary.edge().centerX();
            double z = boundary.edge().centerZ();
            // Eyes 1.62 above the feet: 12 and 6 blocks below the floor, deep in the ring and in its warning part.
            Vec3 deep = new Vec3(x, floor - 12 - 1.62, z);
            Vec3 warning = new Vec3(x + 2, floor - 6 - 1.62, z);
            TestPlayer breathing = context.player(level, deep);
            breathing.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 20 * 60));
            TestPlayer warned = context.player(level, warning);
            TestPlayer creative = context.player(level, deep.add(2, 0, 0));
            creative.setGameMode(GameType.CREATIVE);
            TestPlayer inHall = context.player(level, Vec3.atBottomCenterOf(arrival));
            int start = context.tick() + 1;
            context.at(start, () -> {
                context.expect(level.getFluidState(new BlockPos(breathing.getEyePosition())).is(FluidTags.WATER)
                        && level.getFluidState(new BlockPos(warned.getEyePosition())).is(FluidTags.WATER),
                        "The swimmers' eyes must lie in the ring's water");
                for (TestPlayer player : List.of(breathing, warned, creative, inHall)) {
                    player.setAirSupply(player.getMaxAirSupply());
                    player.damageEvents.clear();
                }
            });
            context.at(start + DROWNING_WINDOW, () -> {
                context.expect(breathing.getAirSupply() == 0,
                        "Deep in the ring the air bar must be empty despite Water Breathing, was "
                                + breathing.getAirSupply());
                long hits = breathing.damageEvents.stream().filter(event -> event.startsWith(DROWN)).count();
                context.expect(hits >= 2, "Deep in the ring a swimmer must drown every second despite Water "
                        + "Breathing, took " + breathing.damageEvents);
                expectNoDrowning(context, warned, "in the ring's warning part");
                context.expect(warned.getAirSupply() > 0, "In the warning part the air bar must last, was "
                        + warned.getAirSupply());
                expectNoDrowning(context, creative, "in creative mode");
                expectNoDrowning(context, inHall, "in the portal temple");
                context.pass();
            });
        });
    }

    private static void expectNoDrowning(GameTestContext context, TestPlayer player, String where) {
        context.expect(player.damageEvents.stream().noneMatch(event -> event.startsWith(DROWN)),
                "Nobody may drown " + where + ", took " + player.damageEvents);
    }
}
