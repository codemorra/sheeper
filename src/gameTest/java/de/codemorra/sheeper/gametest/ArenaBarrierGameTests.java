package de.codemorra.sheeper.gametest;

import java.util.List;

import de.codemorra.sheeper.block.ArenaBarrierBlock;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Contracts of the shared arena barrier: players pass slowed, other entities and projectiles stop at it, and only
 * creative players can target it.
 */
final class ArenaBarrierGameTests {
    /** Relative x of the barrier wall; it spans the scene's z = 10..14 and three blocks of height. */
    private static final int WALL = 12;
    /** Expected share of a requested move inside the barrier, from {@code ArenaBarrierBlock}. */
    private static final double SLOWDOWN = 0.72D;

    private ArenaBarrierGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("arena_barrier_lets_players_pass_slowed",
                ArenaBarrierGameTests::playerPasses));
        tests.add(new SheeperGameTests.Scenario("arena_barrier_stops_mobs", ArenaBarrierGameTests::mobStops));
        tests.add(new SheeperGameTests.Scenario("arena_barrier_stops_projectiles",
                ArenaBarrierGameTests::projectileStops));
        tests.add(new SheeperGameTests.Scenario("arena_barrier_outline_only_for_creative",
                ArenaBarrierGameTests::outline));
    }

    private static void wall(GameTestContext context) {
        BlockState barrier = ModBlocks.ARENA_BARRIER.get().defaultBlockState().setValue(ArenaBarrierBlock.ELEMENT,
                ArenaBarrierBlock.Element.LAVA);
        for (int z = 10; z <= 14; z++) {
            for (int y = 1; y <= 3; y++) {
                context.setBlock(WALL, y, z, barrier);
            }
        }
    }

    /** Returns the absolute x of the wall's near face. */
    private static double face(GameTestContext context) {
        return context.pos(WALL, 1, 12).getX();
    }

    private static void playerPasses(GameTestContext context) {
        wall(context);
        TestPlayer player = context.player(WALL - 1, 1, 12);
        context.at(1, () -> {
            double start = player.getX();
            player.setDeltaMovement(Vec3.ZERO);
            player.move(MoverType.SELF, new Vec3(0.5D, 0.0D, 0.0D));
            context.near(player.getX() - start, 0.5D, "The first step into the barrier must not be blocked");
            double inside = player.getX();
            player.move(MoverType.SELF, new Vec3(0.5D, 0.0D, 0.0D));
            context.near(player.getX() - inside, 0.5D * SLOWDOWN,
                    "A step inside the barrier must be slowed to the barrier's movement factor");
            context.pass();
        });
    }

    private static void mobStops(GameTestContext context) {
        wall(context);
        Zombie zombie = context.spawn(EntityType.ZOMBIE, WALL - 2, 1, 12);
        zombie.setNoAi(true);
        context.at(1, () -> {
            zombie.setDeltaMovement(Vec3.ZERO);
            zombie.move(MoverType.SELF, new Vec3(2.0D, 0.0D, 0.0D));
            double front = zombie.getBoundingBox().maxX;
            context.expect(Math.abs(front - face(context)) < 1.0E-3D,
                    "The mob must stop at the barrier's face " + face(context) + ", but its front is at " + front);
            context.pass();
        });
    }

    private static void projectileStops(GameTestContext context) {
        wall(context);
        Arrow arrow = context.spawn(EntityType.ARROW, WALL - 4, 1, 12);
        Vec3 start = context.point(WALL - 4, 1, 12).add(0.0D, 0.5D, 0.0D);
        arrow.setPos(start.x, start.y, start.z);
        arrow.setNoGravity(true);
        arrow.setDeltaMovement(1.5D, 0.0D, 0.0D);
        context.awaitCondition(1, 20, "the arrow sticks in the barrier", () -> arrow.shakeTime > 0,
                () -> "arrow at x " + arrow.getX() + ", barrier face at " + face(context), () -> {
            context.expect(arrow.getX() <= face(context) + 1.0E-3D,
                    "The arrow must stop at the barrier's face " + face(context) + ", but is at " + arrow.getX());
            context.pass();
        });
    }

    private static void outline(GameTestContext context) {
        wall(context);
        TestPlayer player = context.player(WALL - 2, 1, 12);
        context.at(1, () -> {
            BlockPos pos = context.pos(WALL, 1, 12);
            BlockState state = player.getLevel().getBlockState(pos);
            context.expect(state.getShape(player.getLevel(), pos, CollisionContext.of(player)).isEmpty(),
                    "A survival player must not target the barrier");
            player.setGameMode(GameType.CREATIVE);
            context.expect(!state.getShape(player.getLevel(), pos, CollisionContext.of(player)).isEmpty(),
                    "A creative player must be able to target the barrier");
            context.pass();
        });
    }
}
