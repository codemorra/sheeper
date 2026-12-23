package de.codemorra.sheeper.world.arena;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.entity.LeviaramEntity;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.TestPlayer;
import de.codemorra.sheeper.world.arena.LeviaramCombatGameTests.Scene;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The parts of {@link LeviaramCombatGameTests}' reef scene about maelstrom, mines and bubble travel. */
final class LeviaramSpecialScenes {
    /** Saved phases of the maelstrom. */
    private static final int APPROACH = 1;
    private static final int ROTATION = 2;
    private static final int ASCENT = 3;
    private static final int STRONG_PULL = 5;
    private static final int TIP_OVER = 6;
    private static final int RECOVERY = 8;
    private static final int APPROACH_LIMIT = 200;
    private static final int RECOVERY_TICKS = 20;
    /** Ticks at the recovery's end in which the boss pulls its trident out. */
    private static final int PULL_OUT_TICKS = 5;
    private static final double ASCENT_HEIGHT = 4;
    /** Distances of the players the wave reaches; it covers one block per tick. */
    private static final int NEAR = 4;
    private static final int FAR = 9;
    private static final double SAFE_WIDTH = 4;
    private static final double PULSE_DAMAGE = 2;
    private static final int TAIL = 5;
    private static final int CAGE_LIMIT = 220;

    private LeviaramSpecialScenes() {
    }

    /** Runs all parts that need no real game ticks; leaves the boss at the scene's anchor. */
    static void run(Scene scene, TestPlayer swimmer, ArenaWaterBody water, Vec3 outside) {
        GameTestContext context = scene.context();
        context.set(WaterSheeperConfig.WATER_MAELSTROM_ROTATION_DURATION, 0.5D);
        context.set(WaterSheeperConfig.WATER_MAELSTROM_ASCENT_DURATION, 0.5D);
        context.set(WaterSheeperConfig.WATER_MAELSTROM_ASCENT_HEIGHT, ASCENT_HEIGHT);
        context.set(WaterSheeperConfig.WATER_MAELSTROM_MEDIUM_DURATION, 0.25D);
        context.set(WaterSheeperConfig.WATER_MAELSTROM_STRONG_DURATION, 0.25D);
        context.set(WaterSheeperConfig.WATER_MAELSTROM_RECOVERY, RECOVERY_TICKS / 20.0D);
        context.set(WaterSheeperConfig.WATER_MAELSTROM_WAVE_SPEED, 20.0D);
        context.set(WaterSheeperConfig.WATER_MAELSTROM_TRANSPORT_SPEED, 10.0D);
        context.set(WaterSheeperConfig.WATER_MAELSTROM_SAFE_OUTER_WIDTH, SAFE_WIDTH);
        context.set(WaterSheeperConfig.WATER_MAELSTROM_DAMAGE, 2 * PULSE_DAMAGE);

        maelstromApproach(scene, swimmer);
        maelstrom(scene, swimmer, water);
        abandonedMaelstrom(scene, swimmer, outside);
        narrowOpening(scene, swimmer);
        context.set(WaterSheeperConfig.WATER_MAELSTROM_ENABLED, false);
        scene.boss().setPos(scene.anchor());
        scene.ticks(1);
        mines(scene, swimmer);
    }

    /** The way to the center must take no longer without a tail, and lead around an obstacle without stops. */
    private static void maelstromApproach(Scene scene, TestPlayer swimmer) {
        GameTestContext context = scene.context();
        swimmer.standAt(scene.anchor().add(10, 0, 0));
        approachTicks(scene, swimmer, scene.anchor(), 0);
        // Beside the area in which the maelstrom may start, so an obstacle on the way cannot become its ground.
        BlockPos center = scene.boss().blockPosition();
        BlockPos side = center.offset(11, 4, 0);
        Map<BlockPos, BlockState> replaced = scene.fill(center.offset(0, 1, -4), side.offset(2, 5, 4),
                Blocks.WATER.defaultBlockState());
        Vec3 start = Vec3.atBottomCenterOf(side);
        int whole = approachTicks(scene, swimmer, start, 0);
        int severed = approachTicks(scene, swimmer, start, TAIL);
        context.expect(Math.abs(whole - severed) <= 1, "The approach must not depend on the tail: " + whole
                + " ticks with it, " + severed + " without");
        scene.replace(side.offset(-3, -3, -2), side.offset(-3, 2, 2));
        int around = approachTicks(scene, swimmer, start, TAIL);
        context.expect(around > whole && around < 2 * whole + 20, "The way around a wall must take " + whole
                + " ticks and a detour, took " + around);
        replaced.forEach(scene::setBlock);
    }

    /** Returns the ticks a boss needs from a place to the maelstrom's start, and checks that it never stops. */
    private static int approachTicks(Scene scene, TestPlayer swimmer, Vec3 start, int severedSegments) {
        LeviaramEntity boss = scene.boss();
        boss.setPos(start);
        boss.setDeltaMovement(Vec3.ZERO);
        scene.reload(saved -> saved.putInt("SeveredSegments", severedSegments));
        startMaelstrom(scene, swimmer);
        int ticks = 0;
        Vec3 last = boss.position();
        for (; ticks < APPROACH_LIMIT && phase(scene) == APPROACH; ticks++) {
            boss.tick();
            if (ticks % 10 == 9 && phase(scene) == APPROACH) {
                scene.context().expect(boss.position().distanceTo(last) > 0.5, "The boss must not stop on its way, "
                        + "moved from " + last + " to " + boss.position() + " until tick " + ticks);
                last = boss.position();
            }
        }
        scene.context().expect(phase(scene) == ROTATION, "The boss must reach the maelstrom's start within "
                + APPROACH_LIMIT + " ticks, is at " + boss.position() + ": " + savedMaelstrom(scene));
        return ticks;
    }

    /**
     * Suction must only act from the ascent to the end of the strong pull, immunity end with the impact on the ground,
     * and the wave then hit everyone outside the safe ring once it reaches them, but not after it has passed.
     */
    private static void maelstrom(Scene scene, TestPlayer swimmer, ArenaWaterBody water) {
        GameTestContext context = scene.context();
        LeviaramEntity boss = scene.boss();
        scene.reload(saved -> saved.putInt("SeveredSegments", 0));
        // A loaded boss joins the fight again with its next tick.
        boss.tick();
        Vec3 start = boss.position();
        BlockPos middle = boss.blockPosition().above(6);
        Vec3 level = Vec3.atBottomCenterOf(middle);
        Map<BlockPos, BlockState> replaced = scene.fill(middle.offset(-NEAR - 1, -1, -1),
                middle.offset(NEAR + 3, 3, FAR + 1), Blocks.WATER.defaultBlockState());
        TestPlayer walled = swimmer;
        walled.standAt(level.add(-NEAR, 0, 0));
        TestPlayer stepping = context.player(scene.level(), level.add(NEAR, 0, 0));
        TestPlayer far = context.player(scene.level(), level.add(0, 0, FAR));
        TestPlayer safe = context.player(scene.level(), safePoint(context, water));
        List<TestPlayer> players = List.of(walled, stepping, far, safe);
        context.expect(boss.getCombatParticipants().containsAll(players), "All players must take part: "
                + boss.getCombatParticipants());

        double highest = start.y;
        double tailWest = Double.MAX_VALUE;
        double tailEast = -Double.MAX_VALUE;
        for (int tick = 0; tick < APPROACH_LIMIT && phase(scene) < RECOVERY; tick++) {
            int before = phase(scene);
            boss.invulnerableTime = 0;
            context.expect(!boss.hurt(DamageSource.playerAttack(swimmer), 1.0F),
                    "The boss must be immune until its impact, was hit in phase " + before);
            stepping.setDeltaMovement(Vec3.ZERO);
            boss.tick();
            int after = phase(scene);
            double pull = -stepping.getDeltaMovement().x;
            if (before == after) {
                boolean pulls = before >= ASCENT && before <= STRONG_PULL;
                context.expect(pulls ? pull > 0 : pull == 0, "Only the suction phases may pull players inward, pull "
                        + pull + " in phase " + before);
            } else if (after == ASCENT || after == TIP_OVER) {
                scene.reload(saved -> { });
                context.expect(phase(scene) == after, "Reload must keep phase " + after + ", is " + phase(scene));
            }
            if (before == ROTATION) {
                context.near(boss.getY(), start.y, "The boss must not rise before the ascent");
            }
            if (after < TIP_OVER) {
                double tail = boss.getTailSegments()[TAIL - 1].getX();
                tailWest = Math.min(tailWest, tail);
                tailEast = Math.max(tailEast, tail);
                context.near(boss.getX(), start.x, "The boss's main hitbox must stay in the center");
            }
            highest = Math.max(highest, boss.getY());
        }
        context.expect(tailEast - tailWest > 1, "The tail's hitboxes must circle with the drawn body, moved between "
                + (tailWest - start.x) + " and " + (tailEast - start.x) + " from the center");
        context.expect(phase(scene) == RECOVERY, "The boss must dive down to its impact: " + savedMaelstrom(scene));
        context.near(highest - start.y, ASCENT_HEIGHT, "The boss must rise by the configured height");
        context.expect(scene.level().getBlockCollisions(boss, boss.getBoundingBox().move(0, -0.1, 0)).iterator()
                .hasNext(), "The dive must end on the ground, ended at " + boss.position());
        boss.invulnerableTime = 0;
        context.expect(boss.hurt(DamageSource.playerAttack(swimmer), 1.0F),
                "The boss must be vulnerable right after its impact");
        wave(scene, water, walled, stepping, far, safe);
        replaced.forEach(scene::setBlock);
    }

    /** Ticks the boss through its recovery and the wave, which was released with the impact. */
    private static void wave(Scene scene, ArenaWaterBody water, TestPlayer walled, TestPlayer stepping, TestPlayer far,
            TestPlayer safe) {
        GameTestContext context = scene.context();
        LeviaramEntity boss = scene.boss();
        BlockPos wall = new BlockPos(walled.position()).west();
        BlockPos step = new BlockPos(stepping.position()).east();
        scene.replace(wall, wall.above(2));
        scene.replace(step, step);
        Vec3 blocked = walled.position();
        double height = stepping.getY();
        List<TestPlayer> players = List.of(walled, stepping, far, safe);
        Map<UUID, Integer> contacts = new HashMap<>();
        for (TestPlayer player : players) {
            player.setHealth(player.getMaxHealth());
            player.damageEvents.clear();
            player.setDeltaMovement(Vec3.ZERO);
        }
        // Until the front has passed the arena's edge, plus the time of two more pulses.
        int end = (int) water.radius() + 3;
        int hitsAtEnd = 0;
        int farHits = 0;
        double plantedTail = 0;
        for (int tick = 1; tick <= end + 20; tick++) {
            players.forEach(player -> player.invulnerableTime = 0);
            boss.tick();
            context.expect(boss.isPerformingMaelstrom() == tick < RECOVERY_TICKS, "The boss must recover for "
                    + RECOVERY_TICKS + " ticks, is recovering in tick " + tick + ": " + boss.isPerformingMaelstrom());
            double tip = boss.getTridentTip(1).y - boss.getY();
            if (tick == RECOVERY_TICKS - PULL_OUT_TICKS - 1) {
                context.expect(tip < 0, "The trident must stick in the ground, tip " + tip + " above the boss's feet");
                plantedTail = tailHeight(boss);
            } else if (tick == RECOVERY_TICKS + 10) {
                context.expect(tip > 0, "The trident must be out of the ground for the next attack, tip " + tip
                        + " above the boss's feet");
            }
            for (TestPlayer player : players) {
                if (!player.damageEvents.isEmpty() && contacts.putIfAbsent(player.getUUID(), tick) == null
                        && player == walled) {
                    // Later pulses knock the player back like any hit.
                    context.expect(walled.getDeltaMovement().equals(Vec3.ZERO),
                            "A wall must stop the wave's transport: " + walled.getDeltaMovement());
                }
            }
            if (tick == FAR + 3) {
                farHits = far.damageEvents.size();
                far.standAt(safe.position().add(0, -2, 0));
            }
            if (tick == end) {
                hitsAtEnd = walled.damageEvents.size();
            }
        }
        for (TestPlayer player : List.of(walled, far)) {
            int distance = player == far ? FAR : NEAR;
            int contact = contacts.getOrDefault(player.getUUID(), 0);
            context.expect(Math.abs(contact - distance) <= 1, "The front must reach a player " + distance
                    + " blocks away in about as many ticks, did in tick " + contact);
        }
        context.expect(safe.damageEvents.isEmpty(), "The outer ring must be safe: " + safe.damageEvents);
        context.expect(farHits == 1 && far.damageEvents.size() == 1, "Reaching the safe ring must end the damage: "
                + far.damageEvents);
        context.expect(hitsAtEnd > 1 && walled.damageEvents.size() == hitsAtEnd, "Damage must repeat while the wave "
                + "expands and end with it, " + hitsAtEnd + " hits then: " + walled.damageEvents);
        context.near(walled.getHealth(), walled.getMaxHealth() - hitsAtEnd * PULSE_DAMAGE,
                "Each pulse must deal half a second of damage");
        context.near(stepping.getY(), height + 1, "The wave must lift a player over a single block");
        context.expect(stepping.getDeltaMovement().x > 0, "The wave must carry a player outward over the step: "
                + stepping.getDeltaMovement());
        context.expect(walled.position().equals(blocked), "The wave must not lift a player over a wall: "
                + walled.position().subtract(blocked));
        context.expect(tailHeight(boss) < plantedTail, "The tail must sink back from " + plantedTail
                + " after the dive, is " + tailHeight(boss) + " above the boss's feet");
        List.of(stepping, far, safe).forEach(player -> player.discard());
    }

    private static double tailHeight(LeviaramEntity boss) {
        return boss.getTailSegments()[TAIL - 1].getY() - boss.getY();
    }

    /** Returns a place in the water of the safe outer ring. */
    private static Vec3 safePoint(GameTestContext context, ArenaWaterBody water) {
        for (int angle = 0; angle < 360; angle++) {
            Vec3 point = water.center().add(Vec3.directionFromRotation(0, angle).scale(water.radius() - 2));
            Vec3 feet = new Vec3(point.x, water.surfaceY() - 1.9, point.z);
            if (water.isSwimCell(new BlockPos(feet))) {
                return feet;
            }
        }
        context.expect(false, "The reef must have water " + (water.radius() - 2) + " blocks from its center");
        return null;
    }

    /** Without any player the maelstrom must end at once, and with it the immunity. */
    private static void abandonedMaelstrom(Scene scene, TestPlayer swimmer, Vec3 outside) {
        GameTestContext context = scene.context();
        LeviaramEntity boss = scene.boss();
        swimmer.standAt(scene.anchor().add(10, 0, 0));
        approachTicks(scene, swimmer, scene.anchor(), 0);
        swimmer.standAt(outside);
        context.expect(boss.getCombatParticipants().isEmpty(), "Nobody may be left in the fight: "
                + boss.getCombatParticipants());
        boss.tick();
        context.expect(!boss.isPerformingMaelstrom(), "An empty arena must end the maelstrom");
        swimmer.standAt(scene.anchor().add(10, 0, 0));
        boss.invulnerableTime = 0;
        context.expect(boss.hurt(DamageSource.playerAttack(swimmer), 1.0F),
                "The immunity must end with an abandoned maelstrom");
    }

    /** A boss enclosed on its way to the center must leave through a gap that only its bubble form fits. */
    private static void narrowOpening(Scene scene, TestPlayer swimmer) {
        GameTestContext context = scene.context();
        LeviaramEntity boss = scene.boss();
        BlockPos center = boss.blockPosition();
        // Outside the area in which the maelstrom may start, with open water toward the center.
        BlockPos feet = center.offset(9, 4, 0);
        Map<BlockPos, BlockState> replaced = scene.fill(center.offset(0, 1, -3), feet.offset(3, 4, 3),
                Blocks.WATER.defaultBlockState());
        cage(scene, feet);
        boss.setPos(Vec3.atBottomCenterOf(feet));
        startMaelstrom(scene, swimmer);
        boolean travelled = false;
        for (int tick = 0; tick < 2 * APPROACH_LIMIT && phase(scene) == APPROACH; tick++) {
            boss.tick();
            travelled |= boss.isInBubbleForm();
        }
        context.expect(travelled && phase(scene) == ROTATION && !boss.isInBubbleForm()
                && boss.getX() < feet.getX() - 2, "The boss must pass the gap as bubbles and start the maelstrom at "
                + "full size: travelled " + travelled + ", at " + boss.position() + ", " + savedMaelstrom(scene));
        replaced.forEach(scene::setBlock);
    }

    /** Closes a boss at the given feet position in, but for a gap of one block in the west. */
    private static void cage(Scene scene, BlockPos feet) {
        scene.replace(feet.offset(-2, -1, -2), feet.offset(2, 3, 2));
        scene.fill(feet.offset(-1, 0, -1), feet.offset(1, 2, 1), Blocks.WATER.defaultBlockState());
        scene.setBlock(feet.west(2), Blocks.WATER.defaultBlockState());
    }

    /** A mine must hurt and push whom it touches; its pressure wave only pushes, and neither passes a wall. */
    private static void mines(Scene scene, TestPlayer direct) {
        GameTestContext context = scene.context();
        LeviaramEntity boss = scene.boss();
        context.set(WaterSheeperConfig.WATER_MINES_ENABLED, true);
        context.set(WaterSheeperConfig.WATER_MINES_HORIZONTAL_SPEED, 0.6D);
        context.set(WaterSheeperConfig.WATER_MINES_UPWARD_SPEED, 0.2D);
        Vec3 center = scene.anchor().add(5, 0, 0);
        BlockPos wall = new BlockPos(center).south(2);
        scene.fill(wall.offset(-2, -3, -3), wall.offset(5, 2, 3), Blocks.WATER.defaultBlockState());
        var cover = scene.replace(wall.offset(-1, -2, 0), wall.offset(1, 2, 0));
        direct.standAt(center.add(1.7, -0.9, 0));
        TestPlayer swept = context.player(scene.level(), center.add(4, -0.9, 0));
        TestPlayer sheltered = context.player(scene.level(), center.add(0, -0.9, 4));
        List<TestPlayer> players = List.of(direct, swept, sheltered);
        for (TestPlayer player : players) {
            player.setHealth(player.getMaxHealth());
            player.invulnerableTime = 0;
            player.setDeltaMovement(Vec3.ZERO);
        }
        scene.reload(saved -> {
            CompoundTag mine = new CompoundTag();
            mine.putDouble("X", center.x);
            mine.putDouble("Y", center.y);
            mine.putDouble("Z", center.z);
            mine.putDouble("Radius", 1.25);
            mine.putFloat("Damage", 3);
            mine.putInt("Fuse", 4);
            mine.putInt("Age", 2);
            ListTag mines = new ListTag();
            mines.add(mine);
            CompoundTag attack = new CompoundTag();
            attack.put("Mines", mines);
            saved.getCompound("WaterSpecialAttacks").put("Mines", attack);
        });
        scene.ticks(1);
        context.near(direct.getHealth(), direct.getMaxHealth(), "A mine must wait for its fuse");
        scene.ticks(1);
        context.near(direct.getHealth(), direct.getMaxHealth() - 3, "A mine must hurt a player it touches");
        context.near(direct.getDeltaMovement().x, 0.6, "A mine must push a player it touches away");
        context.expect(swept.getDeltaMovement().equals(Vec3.ZERO), "The pressure wave must take time to spread");
        direct.setDeltaMovement(Vec3.ZERO);
        scene.ticks(5);
        context.near(swept.getHealth(), swept.getMaxHealth(), "The pressure wave must not hurt");
        context.near(swept.getDeltaMovement().x, 0.6, "The pressure wave must push as hard as the mine");
        context.expect(direct.getDeltaMovement().equals(Vec3.ZERO), "The pressure wave must not push a hit "
                + "player again");
        context.expect(sheltered.getDeltaMovement().equals(Vec3.ZERO) && sheltered.getHealth()
                == sheltered.getMaxHealth(), "A wall must give cover from a mine: " + sheltered.getDeltaMovement());
        context.expect(!boss.isPerformingWaterMines(), "The attack must end with its last pressure wave");
        context.set(WaterSheeperConfig.WATER_MINES_ENABLED, false);
        cover.forEach(scene::setBlock);
        swept.discard();
        sheltered.discard();
    }

    /**
     * A caged boss must find the only gap, on the side away from its target, and leave as bubbles. Runs in real game
     * ticks, as the boss plans its movement by the game time; passes the test.
     */
    static void escapeCage(Scene scene, TestPlayer swimmer) {
        GameTestContext context = scene.context();
        LeviaramEntity boss = scene.boss();
        // The test server keeps only the player's chunk active, so cage, way out and player all lie in it.
        ChunkPos chunk = new ChunkPos(new BlockPos(scene.anchor()));
        BlockPos feet = chunk.getBlockAt(6, (int) scene.anchor().y - 2, 7);
        scene.fill(chunk.getBlockAt(0, feet.getY() - 3, 0), chunk.getBlockAt(15, feet.getY() + 3, 15),
                Blocks.WATER.defaultBlockState());
        cage(scene, feet);
        boss.setPos(Vec3.atBottomCenterOf(feet));
        boss.setDeltaMovement(Vec3.ZERO);
        scene.reload(saved -> saved.getCompound("WaterSpecialAttacks").putInt("RecoveryTicks", 0));
        swimmer.standAt(Vec3.atBottomCenterOf(feet).add(7, 0, 0));
        AABB cage = new AABB(feet.offset(-2, -1, -2), feet.offset(3, 4, 3));
        context.awaitCondition(context.tick() + 1, context.tick() + CAGE_LIMIT, "the boss to leave its cage",
                () -> !boss.isInBubbleForm() && !boss.getBoundingBox().intersects(cage),
                () -> "boss at " + boss.position().subtract(Vec3.atBottomCenterOf(feet)) + ", bubbles "
                        + boss.isInBubbleForm(),
                context::pass);
    }

    /** Lets the default attacks be over, so this tick starts the maelstrom. */
    private static void startMaelstrom(Scene scene, TestPlayer target) {
        scene.context().set(WaterSheeperConfig.WATER_MAELSTROM_ENABLED, true);
        scene.reload(saved -> {
            CompoundTag specials = saved.getCompound("WaterSpecialAttacks");
            specials.remove("Maelstrom");
            specials.putInt("MaelstromCooldown", 0);
            specials.putInt("RecoveryTicks", 0);
        });
        scene.resumeAttack("COMPLETE", target, attack -> { });
        scene.boss().tick();
        scene.context().expect(scene.boss().isPerformingMaelstrom(), "The maelstrom must start, boss at "
                + scene.boss().position());
    }

    private static CompoundTag savedMaelstrom(Scene scene) {
        return scene.boss().saveWithoutId(new CompoundTag()).getCompound("WaterSpecialAttacks")
                .getCompound("Maelstrom");
    }

    private static int phase(Scene scene) {
        return savedMaelstrom(scene).getInt("Phase");
    }
}
