package de.codemorra.sheeper.block;

import java.util.List;

import de.codemorra.sheeper.config.LightningSheeperConfig;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests.Scenario;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

/**
 * Quicksand as the desert lays it around its shore: a slab on top at {@link #SURFACE}, the first row's bed one block
 * below, the second row's two and every further row's three. Movement runs on the server only for mobs, so mobs of a
 * player's size stand in for visitors: husks move, villagers without AI keep still for the air checks.
 */
public final class QuicksandGameTests {
    /** The y of the quicksand's slab and of the land's top block beside it. */
    private static final int SURFACE = 4;
    /** Columns along x: land up to here, then the first and second row, then the deep pool up to {@link #POOL_END}. */
    private static final int LAND_END = 2;
    private static final int ROW_1 = 3;
    private static final int ROW_2 = 4;
    private static final int POOL_END = 13;
    private static final int SCENE_END = 16;
    /** The scene's depth along z and the column the mobs keep to, well away from its sides. */
    private static final int Z_FROM = 3;
    private static final int Z_TO = 13;
    private static final int LANE = 8;
    private static final int POOL_MIDDLE = 9;

    private QuicksandGameTests() {
    }

    public static void add(List<Scenario> tests) {
        tests.add(new Scenario("quicksand_sinks_slowly_to_its_bed", QuicksandGameTests::sinks));
        tests.add(new Scenario("quicksand_slows_walking", QuicksandGameTests::slows));
        tests.add(new Scenario("quicksand_keeps_heads_free_in_the_first_two_rows", QuicksandGameTests::headsFree));
        tests.add(new Scenario("quicksand_takes_air_in_the_third_row", QuicksandGameTests::takesAir));
        tests.add(new Scenario("quicksand_needs_an_edge_to_climb", QuicksandGameTests::noEdge));
        tests.add(new Scenario("quicksand_lets_mobs_climb_out_over_shallower_rows", 260,
                QuicksandGameTests::climbsOut));
        tests.add(new Scenario("quicksand_turns_pathfinding_mobs_around", QuicksandGameTests::pathsAround));
    }

    /** Whoever falls in sinks at the configured speed, not freely, and comes to rest on the deep bed. */
    private static void sinks(GameTestContext c) {
        c.set(LightningSheeperConfig.QUICKSAND_SINK_SPEED, 1.0);
        shore(c);
        Husk husk = husk(c, POOL_MIDDLE, SURFACE + 1, LANE);
        double bed = feet(c, 3);
        // A free fall reaches the bed three blocks down within about 14 ticks; one block per second sinks a block.
        c.at(15, () -> c.expect(husk.getY() > bed + 1,
                "The husk must still sink slowly after 15 ticks: " + (husk.getY() - bed) + " blocks above the bed"));
        c.awaitCondition(16, 100, "the husk to rest on the deep bed", () -> husk.getY() < bed + 0.01,
                () -> (husk.getY() - bed) + " blocks above the bed", c::pass);
    }

    /** Walking through the first row is much slower than on the sand beside it. */
    private static void slows(GameTestContext c) {
        c.set(LightningSheeperConfig.QUICKSAND_WALK_SPEED_PERCENT, 25);
        for (int x = 0; x <= 22; x++) {
            for (int z = Z_FROM; z <= Z_TO; z++) {
                boolean row = z >= LANE - 1 && z <= LANE + 1;
                for (int y = 1; y < SURFACE; y++) {
                    c.setBlock(x, y, z, Blocks.SAND);
                }
                c.setBlock(x, SURFACE, z, row ? slab() : Blocks.SAND.defaultBlockState());
            }
        }
        int landLane = Z_FROM + 1;
        Husk onSand = husk(c, 1, SURFACE + 1, landLane);
        Husk inQuicksand = husk(c, 1, SURFACE, LANE);
        double startSand = onSand.getX();
        double startQuicksand = inQuicksand.getX();
        for (int tick = 1; tick <= 40; tick++) {
            c.at(tick, () -> {
                walkTowards(c, onSand, 22, SURFACE + 1, landLane);
                walkTowards(c, inQuicksand, 22, SURFACE, LANE);
            });
        }
        c.at(41, () -> {
            double sand = onSand.getX() - startSand;
            double quicksand = inQuicksand.getX() - startQuicksand;
            c.expect(sand > 1, "The husk on the sand must walk: " + sand + " blocks in 40 ticks");
            c.expect(quicksand < sand * 0.5, "The husk in the quicksand must walk at most half as far as on the sand: "
                    + quicksand + " against " + sand + " blocks");
            c.pass();
        });
    }

    /** On the first and second row's beds the eyes stay above the quicksand, so the air never runs low. */
    private static void headsFree(GameTestContext c) {
        shore(c);
        Villager first = still(c, ROW_1, SURFACE, LANE);
        Villager second = still(c, ROW_2, SURFACE - 1, LANE);
        c.at(40, () -> {
            c.expect(first.getAirSupply() == first.getMaxAirSupply(),
                    "The first row must keep the head free: air " + first.getAirSupply());
            c.expect(second.getAirSupply() == second.getMaxAirSupply(),
                    "The second row must keep the head free: air " + second.getAirSupply());
            c.pass();
        });
    }

    /** On the third row's bed the eyes lie in quicksand and the air runs out as under water. */
    private static void takesAir(GameTestContext c) {
        shore(c);
        Villager villager = still(c, POOL_MIDDLE, SURFACE - 2, LANE);
        int max = villager.getMaxAirSupply();
        c.awaitCondition(1, 40, "the villager to lose air", () -> villager.getAirSupply() <= max - 20,
                () -> "air " + villager.getAirSupply() + " of " + max, c::pass);
    }

    /** Holding jump in the middle of the deep pool lifts nobody off its bed: only an edge lets one climb. */
    private static void noEdge(GameTestContext c) {
        shore(c);
        Husk husk = husk(c, POOL_MIDDLE, SURFACE - 2, LANE);
        double bed = feet(c, 3);
        double[] highest = { Double.NEGATIVE_INFINITY };
        for (int tick = 1; tick <= 40; tick++) {
            c.at(tick, () -> {
                husk.getJumpControl().jump();
                highest[0] = Math.max(highest[0], husk.getY());
            });
        }
        c.at(41, () -> {
            c.expect(highest[0] < bed + 0.2, "Jumping without an edge must not rise: up to "
                    + (highest[0] - bed) + " blocks above the bed");
            c.pass();
        });
    }

    /** From the deep bed a mob pushing towards the shore with jump held climbs over the second and first row. */
    private static void climbsOut(GameTestContext c) {
        c.set(LightningSheeperConfig.QUICKSAND_CLIMB_SPEED, 2.0);
        c.set(LightningSheeperConfig.QUICKSAND_WALK_SPEED_PERCENT, 50);
        shore(c);
        Husk husk = husk(c, ROW_2 + 1, SURFACE - 2, LANE);
        double land = feet(c, 0);
        double shoreX = c.pos(LAND_END + 1, 0, 0).getX();
        for (int tick = 1; tick <= 220; tick++) {
            c.at(tick, () -> {
                walkTowards(c, husk, 0, SURFACE + 1, LANE);
                husk.getJumpControl().jump();
            });
        }
        c.awaitCondition(1, 220, "the husk to climb onto the land", () -> husk.getY() >= land - 0.01
                && husk.getX() < shoreX, () -> "at " + husk.position() + ", land at y " + land + " before x " + shoreX,
                c::pass);
    }

    /** Mobs find their way around quicksand rather than through it. */
    private static void pathsAround(GameTestContext c) {
        int stripFrom = 9;
        int stripTo = 11;
        int stripEnd = 9;
        for (int x = 0; x <= 20; x++) {
            for (int z = 0; z <= 20; z++) {
                boolean strip = x <= stripEnd && z >= stripFrom && z <= stripTo;
                for (int y = 1; y <= SURFACE; y++) {
                    c.setBlock(x, y, z, !strip || y == 1 ? Blocks.SAND.defaultBlockState()
                            : y == SURFACE ? slab() : ModBlocks.QUICKSAND.get().defaultBlockState());
                }
            }
        }
        Husk husk = husk(c, 4, SURFACE + 1, 3);
        BlockPos origin = c.pos(0, 0, 0);
        // A mob plans a way only while it stands on the ground.
        c.awaitCondition(1, 20, "the husk to stand on the ground", husk::isOnGround, () -> "at " + husk.position(),
                () -> {
            Path path = husk.getNavigation().createPath(c.pos(4, SURFACE + 1, 17), 0);
            c.expect(path != null && path.canReach(), "The husk must find a way around the quicksand: "
                    + (path == null ? "no path" : "ends at " + path.getEndNode() + " of " + path.getNodeCount()));
            for (int i = 0; i < path.getNodeCount(); i++) {
                Node node = path.getNode(i);
                int x = node.x - origin.getX();
                int z = node.z - origin.getZ();
                c.expect(!(x <= stripEnd && z >= stripFrom && z <= stripTo),
                        "The way must keep out of the quicksand, but leads through " + x + "," + z);
            }
            c.pass();
        });
    }

    /** Lays the shore: land, the first and second row, the deep pool, and land again beyond it. */
    private static void shore(GameTestContext c) {
        for (int x = 0; x <= SCENE_END; x++) {
            int depth = x <= LAND_END || x > POOL_END ? 0 : x == ROW_1 ? 1 : x == ROW_2 ? 2 : 3;
            for (int z = Z_FROM; z <= Z_TO; z++) {
                for (int y = 1; y <= SURFACE; y++) {
                    BlockState state = y <= SURFACE - depth ? Blocks.SAND.defaultBlockState()
                            : y == SURFACE ? slab() : ModBlocks.QUICKSAND.get().defaultBlockState();
                    c.setBlock(x, y, z, state);
                }
            }
        }
    }

    private static BlockState slab() {
        return ModBlocks.QUICKSAND_SLAB.get().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
    }

    /** Returns the absolute y of the feet of whoever stands on the bed of a row of the given depth. */
    private static double feet(GameTestContext c, int depth) {
        return c.pos(0, SURFACE + 1 - depth, 0).getY();
    }

    /** Spawns a husk that moves only as the test tells it, without goals of its own. */
    private static Husk husk(GameTestContext c, int x, int y, int z) {
        Husk husk = c.spawn(EntityType.HUSK, x, y, z);
        GoalSelector goals = ObfuscationReflectionHelper.getPrivateValue(Mob.class, husk, "f_21345_");
        GoalSelector targets = ObfuscationReflectionHelper.getPrivateValue(Mob.class, husk, "f_21346_");
        goals.removeAllGoals();
        targets.removeAllGoals();
        return husk;
    }

    /** Spawns a villager without AI, which keeps its place and the height of a player's eyes. */
    private static Villager still(GameTestContext c, int x, int y, int z) {
        Villager villager = c.spawn(EntityType.VILLAGER, x, y, z);
        villager.setNoAi(true);
        return villager;
    }

    private static void walkTowards(GameTestContext c, Mob mob, int x, int y, int z) {
        BlockPos target = c.pos(x, y, z);
        mob.getMoveControl().setWantedPosition(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.0);
    }
}
