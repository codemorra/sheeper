package de.codemorra.sheeper.world.arena;

import java.util.List;

import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import de.codemorra.sheeper.gametest.TestPlayer;
import de.codemorra.sheeper.registry.ModBlocks;
import de.codemorra.sheeper.world.ArenaWater;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.Vec3;

/** Covers breathing in a built water arena: air vents refill and lift, and the air bar lasts longer. */
public final class WaterArenaAirGameTests {
    private static final int BUILD_DEADLINE = 200;

    private WaterArenaAirGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("water_arena_air_vents_refill_and_lift_and_air_lasts_longer", 300,
                WaterArenaAirGameTests::vents));
    }

    private static void vents(GameTestContext context) {
        // 30 seconds for the bar of 300: one unit every other tick.
        context.set(WaterSheeperConfig.AIR_SUPPLY_SECONDS, 30.0);
        ServerLevel level = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(level);
        var reservation = slots.reserve(level, context.pos(5, 1, 5),
                new WaterArenaSettings(WaterArenaVariant.REEF, 26, 100), ArenaSizeLimits.MIN_AREA, 61, "")
                .orElseThrow();
        context.awaitCondition(1, BUILD_DEADLINE, "the arena to be built",
                () -> slots.state(reservation).orElseThrow() == ArenaSlots.State.READY,
                () -> "state " + slots.state(reservation), () -> {
            BlockPos vent = findVent(level, reservation);
            context.expect(vent != null, "A water arena with the full vent density must bury air vents");
            Vec3 above = Vec3.atBottomCenterOf(firstWaterAbove(level, vent));
            Vec3 beside = besideTheColumn(level, above);
            context.expect(beside != null, "A water column without a vent must lie near the vent at " + vent);
            TestPlayer inside = context.player(level, above);
            TestPlayer outside = context.player(level, beside);
            int start = context.tick() + 1;
            context.at(start, () -> {
                inside.setAirSupply(0);
                outside.setAirSupply(outside.getMaxAirSupply());
                Vec3 sinking = new Vec3(0.2, -0.005, 0.1);
                Vec3 lifted = ArenaWater.applyAirFountainLift(sinking, inside);
                context.expect(lifted.y > 0 && lifted.x == sinking.x && lifted.z == sinking.z,
                        "The vent's column must reverse a gentle sink without changing horizontal velocity: "
                                + lifted);
                context.expect(ArenaWater.applyAirFountainLift(sinking, outside).equals(sinking),
                        "A swimmer beside the vent's column must keep normal movement");
            });
            context.at(start + 10, () -> context.near(outside.getAirSupply(), outside.getMaxAirSupply() - 5,
                    "A 30 second air bar must lose only five air units across ten submerged ticks"));
            context.awaitCondition(start + 1, start + 40, "the vent's column to refill the air bar",
                    () -> inside.getAirSupply() == inside.getMaxAirSupply(),
                    () -> "air " + inside.getAirSupply(), context::pass);
        });
    }

    /** Returns a vent buried on the arena's bedrock, or null. */
    private static BlockPos findVent(ServerLevel level, ArenaSlots.Reservation reservation) {
        int y = reservation.origin().getY() + 1;
        for (int x = reservation.min().getX(); x <= reservation.max().getX(); x++) {
            for (int z = reservation.min().getZ(); z <= reservation.max().getZ(); z++) {
                BlockPos pos = new BlockPos(x, y, z);
                if (level.getBlockState(pos).is(ModBlocks.AIR_VENT.get())) {
                    return pos;
                }
            }
        }
        return null;
    }

    private static BlockPos firstWaterAbove(ServerLevel level, BlockPos vent) {
        BlockPos pos = vent.above();
        while (!level.getFluidState(pos).is(FluidTags.WATER)) {
            pos = pos.above();
        }
        return pos;
    }

    /** Returns a point at the same height a few columns away, in water up to the eyes and above no vent. */
    private static Vec3 besideTheColumn(ServerLevel level, Vec3 above) {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) < 3) {
                    continue;
                }
                Vec3 point = above.add(dx, 0, dz);
                BlockPos feet = new BlockPos(point);
                if (level.getFluidState(feet).is(FluidTags.WATER) && level.getFluidState(feet.above()).is(FluidTags.WATER)
                        && level.getFluidState(feet.above(2)).is(FluidTags.WATER)
                        && !WaterArenaAir.inVentColumn(level, point.add(0, 1.62, 0))) {
                    return point;
                }
            }
        }
        return null;
    }
}
