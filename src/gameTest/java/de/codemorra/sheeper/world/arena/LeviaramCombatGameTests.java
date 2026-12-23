package de.codemorra.sheeper.world.arena;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import de.codemorra.sheeper.config.ArenaConfig;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.entity.LeviaramEntity;
import de.codemorra.sheeper.entity.WaterProjectile;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import de.codemorra.sheeper.gametest.TestPlayer;
import net.minecraft.core.BlockPos;
import de.codemorra.sheeper.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Leviaram's fight in a built reef, one arena for the whole flow because each arena scene costs its build and
 * cleanup: evading a shot, the tail spin by remaining segments, below the tail and during a beam, the beam from the
 * trident, the throw from the left hand, the water orb, the trident strike once the tail is gone, and maelstrom, mines
 * and bubble travel from {@link LeviaramSpecialScenes}. The boss is ticked explicitly, so the flow runs within one game
 * tick; only its escape from a cage needs real ones.
 */
public final class LeviaramCombatGameTests {
    private static final int BUILD_DEADLINE = 200;
    private static final int ACTIVATION_DEADLINE = 80;
    private static final double RADIUS = 3;
    private static final int DELAY_TICKS = 5;
    private static final int COOLDOWN_TICKS = 20;
    /** Longest wait for a hit: cooldown, timer and the half second from its start to the hit, with some margin. */
    private static final int HIT_LIMIT = 50;
    private static final int EVASION_LIMIT = 40;
    /** Ticks a tail needs to hang down again after the boss was moved. */
    private static final int SETTLE_TICKS = 30;
    private static final double DAMAGE = 2;
    private static final double SPIN_HORIZONTAL = 1;
    private static final double SPIN_UPWARD = 0.5;
    private static final double STRIKE_HORIZONTAL = 0.8;
    private static final double STRIKE_UPWARD = 0.4;
    /** Feet of a player beside the boss, relative to the boss's feet. */
    private static final Vec3 BESIDE = new Vec3(2, 0, 0);
    /** Feet of a player in reach of the hanging tail's end, but of neither the main body nor the first segment. */
    private static final Vec3 BELOW = new Vec3(0, -4.4, 0);
    private static final Vec3 AWAY = new Vec3(10, 0, 0);
    /** Feet of a player whom only beam and projectiles reach, still in the reef's clearing. */
    private static final Vec3 IN_FRONT = new Vec3(5, 0, 0);
    /** Length of the tested beam's warning and of its firing, long enough for three hits. */
    private static final int BEAM_TICKS = 50;

    /** Lengths of the tested orb's warning and of its firing, long enough for all checks on its beams. */
    private static final int ORB_WARNING_TICKS = 10;
    private static final int ORB_FIRING_TICKS = 200;
    /** Water the orb needs above the feet of a boss of size 1: raised trident and an orb of three blocks. */
    private static final double ORB_HEIGHT = 5;

    private LeviaramCombatGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("leviaram_attacks_close_defense_and_bubble_travel_in_the_reef", 550,
                LeviaramCombatGameTests::fight));
    }

    private static void fight(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.set(WaterSheeperConfig.WATER_SIZE, 1.0D);
        context.set(WaterSheeperConfig.WATER_MAX_HEALTH, 100.0D);
        context.set(WaterSheeperConfig.WATER_SEVER_THRESHOLD, 10.0D);
        // Attacks are started from saved state; nothing else but the tested action may move or hurt a player.
        context.set(WaterSheeperConfig.WATER_PROJECTILE_ENABLED, false);
        context.set(WaterSheeperConfig.WATER_BEAM_ENABLED, false);
        context.set(WaterSheeperConfig.WATER_BEAM_DAMAGE_PER_SECOND, 0.0D);
        context.set(WaterSheeperConfig.WATER_MINES_ENABLED, false);
        context.set(WaterSheeperConfig.WATER_MAELSTROM_ENABLED, false);
        context.set(WaterSheeperConfig.WATER_ORB_ENABLED, false);
        context.set(WaterSheeperConfig.WATER_DODGE_ENABLED, true);
        context.set(WaterSheeperConfig.WATER_TAIL_SPIN_ENABLED, false);
        context.set(WaterSheeperConfig.WATER_TAIL_SPIN_RADIUS, RADIUS);
        context.set(WaterSheeperConfig.WATER_TAIL_SPIN_DELAY, DELAY_TICKS / 20.0D);
        context.set(WaterSheeperConfig.WATER_TAIL_SPIN_COOLDOWN, COOLDOWN_TICKS / 20.0D);
        context.set(WaterSheeperConfig.WATER_TAIL_SPIN_DAMAGE, DAMAGE);
        context.set(WaterSheeperConfig.WATER_TAIL_SPIN_HORIZONTAL_SPEED, SPIN_HORIZONTAL);
        context.set(WaterSheeperConfig.WATER_TAIL_SPIN_UPWARD_SPEED, SPIN_UPWARD);
        context.set(WaterSheeperConfig.WATER_TRIDENT_STRIKE_HORIZONTAL_SPEED, STRIKE_HORIZONTAL);
        context.set(WaterSheeperConfig.WATER_TRIDENT_STRIKE_UPWARD_SPEED, STRIKE_UPWARD);
        context.set(ArenaConfig.ENTRY_WINDOW_ENABLED, false);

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
            // As in the game, a player's presence activates the chunks a boss needs to join its arena.
            TestPlayer swimmer = context.player(level, water.center());
            context.awaitCondition(context.tick() + 1, context.tick() + ACTIVATION_DEADLINE,
                    "the clearing's chunks to be active",
                    () -> level.isPositionEntityTicking(new BlockPos(water.center())), () -> {
                Vec3 anchor = openWater(context, water);
                LeviaramEntity boss = LeviaramArenaGameTests.leviaram(level, anchor);
                context.expect(level.addFreshEntity(boss), "A summon in the reef's water must be admitted");
                boss.tick();
                boss.setNoAi(false);
                swimmer.standAt(anchor.add(AWAY));
                context.expect(boss.getCombatParticipants().equals(List.of(swimmer)),
                        "The swimmer must take part: " + boss.getCombatParticipants() + ", boss removed "
                                + boss.isRemoved());
                Scene scene = new Scene(context, level, reservation, boss, anchor);
                evasion(scene, swimmer);
                tailSpin(scene, swimmer);
                beam(scene, swimmer);
                thrownProjectile(scene, swimmer, Vec3.atBottomCenterOf(placement.arrival()));
                waterOrb(scene, swimmer, water);
                tridentStrike(scene, swimmer);
                LeviaramSpecialScenes.run(scene, swimmer, water, Vec3.atBottomCenterOf(placement.arrival()));
                LeviaramSpecialScenes.escapeCage(scene, swimmer);
            });
        });
    }

    /** Finds the highest position in the clearing's middle with open water around the boss and below its tail. */
    private static Vec3 openWater(GameTestContext context, ArenaWaterBody water) {
        for (int y = (int) water.surfaceY() - 3; y >= water.bottomY() + 5; y--) {
            BlockPos feet = new BlockPos(water.center().x, y, water.center().z);
            if (BlockPos.betweenClosedStream(feet.offset(-2, -5, -2), feet.offset(2, 2, 2))
                    .allMatch(water::isSwimCell)) {
                return Vec3.atBottomCenterOf(feet);
            }
        }
        context.expect(false, "The reef's clearing must have open water around " + water.center() + ", surface "
                + water.surfaceY() + ", bottom " + water.bottomY() + ", clearing " + water.homeRadius());
        return null;
    }

    /** A predicted shot must send the boss aside, invulnerable until it arrives. */
    private static void evasion(Scene scene, TestPlayer swimmer) {
        GameTestContext context = scene.context;
        LeviaramEntity boss = scene.boss;
        Arrow arrow = scene.approachingArrow(swimmer, 6);
        boss.tick();
        context.expect(boss.isEvading(), "A predicted shot must start an evasion, boss at " + boss.position()
                + ", arrow at " + arrow.position());
        arrow.discard();
        float health = boss.getHealth();
        boss.invulnerableTime = 0;
        context.expect(!boss.hurt(DamageSource.playerAttack(swimmer), 5.0F) && boss.getHealth() == health,
                "An evading boss must take no damage, health " + boss.getHealth());
        for (int tick = 0; tick < EVASION_LIMIT && boss.isEvading(); tick++) {
            boss.tick();
        }
        double distance = boss.position().distanceTo(scene.anchor);
        context.expect(!boss.isEvading() && distance > 4 && Math.abs(boss.getX() - scene.anchor.x) < 1,
                "The evasion must end several blocks beside the shot's path: evading " + boss.isEvading() + ", at "
                        + boss.position() + ", from " + scene.anchor);
        boss.invulnerableTime = 0;
        context.expect(boss.hurt(DamageSource.playerAttack(swimmer), 5.0F),
                "A boss that has arrived must be vulnerable again");
        context.set(WaterSheeperConfig.WATER_DODGE_ENABLED, false);
        scene.ticks(SETTLE_TICKS);
    }

    /**
     * The spin's strength must follow the remaining segments, its reach the attached ones, and a timer that runs out
     * during a beam must not wait for the beam's end. Leaves one segment.
     */
    private static void tailSpin(Scene scene, TestPlayer swimmer) {
        GameTestContext context = scene.context;
        swimmer.standAt(scene.anchor.add(BESIDE));
        context.expect(scene.ticksUntilLaunch(swimmer) < 0, "A switched-off tail spin must not hit");
        context.set(WaterSheeperConfig.WATER_TAIL_SPIN_ENABLED, true);
        scene.expectLaunch(swimmer, SPIN_HORIZONTAL * 5 / 3, SPIN_UPWARD * 5 / 3, "A spin with five segments");
        context.near(swimmer.getHealth(), swimmer.getMaxHealth() - DAMAGE, "A spin must deal its damage");

        swimmer.standAt(scene.anchor.add(AWAY));
        scene.ticks(SETTLE_TICKS);
        swimmer.standAt(scene.anchor.add(BELOW));
        scene.expectLaunch(swimmer, SPIN_HORIZONTAL * 5 / 3, -SPIN_UPWARD * 5 / 3,
                "A spin over a player whom only the hanging tail's end reaches");

        swimmer.standAt(scene.anchor.add(BESIDE));
        scene.severDownTo(3, swimmer);
        scene.expectLaunch(swimmer, SPIN_HORIZONTAL, SPIN_UPWARD, "A spin with three segments");

        scene.startBeam(60, swimmer);
        scene.expectLaunch(swimmer, SPIN_HORIZONTAL, SPIN_UPWARD, "A spin during a beam");
        context.expect(scene.boss.isPerformingBeam(), "The beam must go on during a spin");
        scene.awaitBeamEnd();

        scene.severDownTo(1, swimmer);
        scene.expectLaunch(swimmer, SPIN_HORIZONTAL / 3, SPIN_UPWARD / 3, "A spin with one segment");
        swimmer.standAt(scene.anchor.add(BELOW));
        context.expect(scene.ticksUntilLaunch(swimmer) < 0,
                "A player whom only severed segments would reach must not be hit");
    }

    /**
     * The beam must start at the trident after its warning, extend, hit once per second also across a reload, and stop
     * at a wall, even one that only the trident reaches through.
     */
    private static void beam(Scene scene, TestPlayer swimmer) {
        GameTestContext context = scene.context;
        LeviaramEntity boss = scene.boss;
        context.set(WaterSheeperConfig.WATER_BEAM_DAMAGE_PER_SECOND, DAMAGE);
        context.set(WaterSheeperConfig.WATER_BEAM_RANGE, 20.0D);
        context.set(WaterSheeperConfig.WATER_BEAM_EXTENSION, 1.0D);
        swimmer.standAt(scene.anchor.add(IN_FRONT));
        scene.startBeam(2 * BEAM_TICKS, swimmer);
        swimmer.damageEvents.clear();
        for (int tick = 1; tick < BEAM_TICKS; tick++) {
            context.expect(!boss.isBeamVisible(), "The beam must not show in tick " + tick + " of its warning");
            scene.ticks(1);
        }
        context.expect(boss.getBeamCharge(1) > 0.5F && swimmer.damageEvents.isEmpty(),
                "The warning must grow harmlessly: charge " + boss.getBeamCharge(1) + ", " + swimmer.damageEvents);
        scene.ticks(1);
        Vec3 tip = boss.getTridentTip(1);
        context.expect(tip.x - scene.anchor.x > 1, "The trident must point at the player in the east, tip at "
                + tip.subtract(scene.anchor) + " from the boss");
        context.expect(boss.isBeamVisible(), "The beam must follow its warning");
        // The scene moves the boss back to its anchor after each tick, so the tip has shifted slightly since.
        double length = boss.getBeamEnd(1).distanceTo(tip);
        context.expect(Math.abs(length - 1) < 0.1, "The beam must first reach 1 block from the trident's tip, reached "
                + length);
        for (int tick = 1; tick < BEAM_TICKS; tick++) {
            if (tick == 10) {
                boss.readAdditionalSaveData(boss.saveWithoutId(new CompoundTag()));
                context.expect(boss.isPerformingBeam(), "Reload must keep the beam");
            }
            // Its own invulnerability must not hide hits that come too early.
            swimmer.invulnerableTime = 0;
            scene.ticks(1);
        }
        context.expect(swimmer.damageEvents.size() == 3, "A beam of " + BEAM_TICKS
                + " ticks must hit three times, once per second: " + swimmer.damageEvents);
        scene.awaitBeamEnd();

        // From the boss's middle, its trident reaches between 1.5 and 2 blocks, depending on its lean.
        for (int distance : new int[] {3, 1}) {
            var wall = scene.buildWall(distance);
            scene.startBeam(2 * BEAM_TICKS, swimmer);
            swimmer.damageEvents.clear();
            scene.ticks(2 * BEAM_TICKS - 5);
            double end = boss.getBeamEnd(1).x - scene.anchor.x;
            context.expect(boss.isPerformingBeam() && swimmer.damageEvents.isEmpty(), "A wall " + distance
                    + " blocks from the boss must stop the beam: " + swimmer.damageEvents);
            context.expect(distance == 1 ? !boss.isBeamVisible() : boss.isBeamVisible() && end < distance,
                    "The beam must end at a wall " + distance + " blocks away and not start behind it: visible "
                            + boss.isBeamVisible() + ", end " + end);
            scene.awaitBeamEnd();
            wall.forEach(scene::setBlock);
        }
        context.set(WaterSheeperConfig.WATER_BEAM_DAMAGE_PER_SECOND, 0.0D);
    }

    /** A projectile must leave from the left hand, hit, and end after its lifetime and at the fight area's edge. */
    private static void thrownProjectile(Scene scene, TestPlayer swimmer, Vec3 outside) {
        GameTestContext context = scene.context;
        LeviaramEntity boss = scene.boss;
        context.set(WaterSheeperConfig.WATER_CLOSE_RANGE_DISTANCE, 3.0D);
        context.set(WaterSheeperConfig.WATER_PROJECTILE_DAMAGE, DAMAGE);
        context.set(WaterSheeperConfig.WATER_PROJECTILE_ENABLED, true);
        scene.resumeAttack("SEEK_SHOT", swimmer, attack -> attack.putInt("ShotsLeft", 1));
        List<WaterProjectile> thrown = List.of();
        for (int tick = 0; tick < HIT_LIMIT && thrown.isEmpty(); tick++) {
            scene.ticks(1);
            thrown = scene.level.getEntitiesOfClass(WaterProjectile.class, boss.getBoundingBox().inflate(8));
        }
        context.expect(thrown.size() == 1, "The boss must throw one projectile within " + HIT_LIMIT + " ticks: "
                + thrown);
        WaterProjectile shot = thrown.get(0);
        Vec3 start = shot.position().subtract(scene.anchor);
        // Turned to the east, the left arm reaches north.
        context.expect(start.z < -0.6 && start.distanceTo(boss.getLeftHand(1).subtract(scene.anchor)) < 0.5,
                "The projectile must leave from the left hand at " + boss.getLeftHand(1).subtract(scene.anchor)
                        + ", started at " + start);
        swimmer.setHealth(swimmer.getMaxHealth());
        swimmer.invulnerableTime = 0;
        tickUntilRemoved(shot, HIT_LIMIT);
        context.near(swimmer.getHealth(), swimmer.getMaxHealth() - DAMAGE, "The projectile must hit its target");

        context.set(WaterSheeperConfig.WATER_PROJECTILE_LIFETIME, DELAY_TICKS / 20.0D);
        int flown = tickUntilRemoved(scene.projectile(scene.anchor.add(0, 1.8, 0)), HIT_LIMIT);
        context.expect(flown == DELAY_TICKS + 1, "A projectile must end after its " + DELAY_TICKS
                + " ticks of flight, ended in tick " + flown);
        flown = tickUntilRemoved(scene.projectile(outside), HIT_LIMIT);
        context.expect(flown == 1, "A projectile must end outside the fight area, ended in tick " + flown);
        context.set(WaterSheeperConfig.WATER_PROJECTILE_ENABLED, false);
    }

    /**
     * The orb must not start without room, let the boss sink until it has some, warn harmlessly, hit once per second
     * however many beams touch, also across a reload, and stop at cover. The boss stands still and vulnerable, does
     * not evade, and goes on spinning its tail.
     */
    private static void waterOrb(Scene scene, TestPlayer swimmer, ArenaWaterBody water) {
        GameTestContext context = scene.context;
        LeviaramEntity boss = scene.boss;
        context.set(WaterSheeperConfig.WATER_ORB_PREPARATION, ORB_WARNING_TICKS / 20.0D);
        context.set(WaterSheeperConfig.WATER_ORB_DURATION, ORB_FIRING_TICKS / 20.0D);
        context.set(WaterSheeperConfig.WATER_ORB_DAMAGE_PER_SECOND, DAMAGE);
        // Many thick beams at rest: the player is always within several of them.
        context.set(WaterSheeperConfig.WATER_ORB_BEAM_COUNT, 32);
        context.set(WaterSheeperConfig.WATER_ORB_BEAM_DIAMETER, 2.5D);
        context.set(WaterSheeperConfig.WATER_ORB_BEAM_SPEED, 0.0D);
        swimmer.standAt(scene.anchor.add(IN_FRONT));

        BlockPos feet = new BlockPos(scene.anchor);
        var floor = scene.replace(feet.offset(-1, -1, -1), feet.offset(1, -1, 1));
        scene.startOrb(swimmer);
        context.expect(!boss.isPerformingWaterOrb(), "The orb must not start below the surface without room to sink");
        floor.forEach(scene::setBlock);

        scene.startOrb(swimmer);
        context.expect(boss.isPerformingWaterOrb(), "The orb must start above open water");
        for (int tick = 0; tick < 100 && scene.savedOrb().getInt("Age") == 0; tick++) {
            boss.tick();
        }
        Vec3 held = boss.position();
        context.expect(scene.savedOrb().getInt("Age") == 1 && water.surfaceY() - held.y >= ORB_HEIGHT,
                "The boss must sink until the orb fits below the surface at " + water.surfaceY() + ", is at " + held
                        + ", orb " + scene.savedOrb());

        // Fixed paths make the hits repeatable.
        scene.reload(saved -> saved.getCompound("WaterSpecialAttacks").getCompound("Orb").getCompound("Settings")
                .putInt("Seed", 1));
        context.set(WaterSheeperConfig.WATER_DODGE_ENABLED, true);
        Arrow arrow = scene.approachingArrow(swimmer, 4);
        swimmer.standAt(held.add(5, 3, 0));
        swimmer.setHealth(swimmer.getMaxHealth());
        swimmer.damageEvents.clear();
        for (int tick = 1; tick < ORB_WARNING_TICKS; tick++) {
            boss.tick();
        }
        context.expect(!boss.isEvading(), "A boss holding the orb must not evade");
        arrow.discard();
        context.set(WaterSheeperConfig.WATER_DODGE_ENABLED, false);
        context.expect(swimmer.damageEvents.isEmpty(), "The warning must be harmless: " + swimmer.damageEvents);
        boss.invulnerableTime = 0;
        context.expect(boss.hurt(DamageSource.playerAttack(swimmer), 1.0F),
                "A boss holding the orb must be vulnerable");
        for (int tick = 0; tick < BEAM_TICKS; tick++) {
            if (tick == 10) {
                scene.reload(saved -> { });
            }
            // Its own invulnerability must not hide hits that come too early.
            swimmer.invulnerableTime = 0;
            boss.tick();
        }
        context.expect(swimmer.damageEvents.size() == 3, "The orb's beams must hit three times in " + BEAM_TICKS
                + " ticks, once per second: " + swimmer.damageEvents);
        context.expect(boss.position().equals(held), "The boss must stand still at " + held + ", is at "
                + boss.position());

        BlockPos base = new BlockPos(held);
        var wall = scene.replace(base.offset(3, 0, -3), base.offset(3, 7, 3));
        swimmer.damageEvents.clear();
        for (int tick = 0; tick < BEAM_TICKS; tick++) {
            boss.tick();
        }
        context.expect(swimmer.damageEvents.isEmpty(), "A wall must give cover from the beams: "
                + swimmer.damageEvents);
        wall.forEach(scene::setBlock);

        context.set(WaterSheeperConfig.WATER_ORB_DAMAGE_PER_SECOND, 0.0D);
        swimmer.standAt(held.add(BESIDE));
        new Scene(context, scene.level, scene.reservation, boss, held).expectLaunch(swimmer, SPIN_HORIZONTAL / 3,
                SPIN_UPWARD / 3, "A spin during the orb");
        context.expect(boss.isPerformingWaterOrb(), "The orb must go on during a spin");
        context.set(WaterSheeperConfig.WATER_ORB_ENABLED, false);
        boss.tick();
        context.expect(!boss.isPerformingWaterOrb(), "Switching the orb off must end it");
        swimmer.standAt(scene.anchor.add(AWAY));
        boss.setPos(scene.anchor);
        scene.ticks(SETTLE_TICKS);
    }

    /** Returns the tick in which the projectile was removed, or one more than the limit. */
    private static int tickUntilRemoved(WaterProjectile projectile, int limit) {
        int ticks = 0;
        while (ticks <= limit && !projectile.isRemoved()) {
            projectile.tick();
            ticks++;
        }
        return ticks;
    }

    /**
     * Without a tail only the player who has stayed longest must be struck, the next one after the shared cooldown,
     * and a strike must wait for beam and water orb, which need the trident, but not for the orb's recovery.
     */
    private static void tridentStrike(Scene scene, TestPlayer swimmer) {
        GameTestContext context = scene.context;
        swimmer.standAt(scene.anchor.add(BESIDE));
        scene.severDownTo(0, swimmer);
        TestPlayer partner = context.player(scene.level, scene.anchor.add(AWAY));
        scene.expectLaunch(swimmer, STRIKE_HORIZONTAL, STRIKE_UPWARD, "A trident strike");
        context.near(swimmer.getHealth(), swimmer.getMaxHealth() - DAMAGE, "A strike must deal the spin's damage");

        // The swimmer's timer expires first; the partner's follows before the strike lands.
        scene.ticks(3);
        partner.standAt(scene.anchor.subtract(BESIDE));
        partner.setDeltaMovement(Vec3.ZERO);
        scene.expectLaunch(swimmer, STRIKE_HORIZONTAL, STRIKE_UPWARD, "The strike at the first player");
        context.expect(partner.getDeltaMovement().equals(Vec3.ZERO) && partner.getHealth() == partner.getMaxHealth(),
                "A strike must spare other players in reach, partner moved by " + partner.getDeltaMovement());
        swimmer.setDeltaMovement(Vec3.ZERO);
        int waited = scene.ticksUntilLaunch(partner);
        context.expect(waited >= COOLDOWN_TICKS, "The other player's expired timer must wait for the cooldown of "
                + COOLDOWN_TICKS + " ticks and then strike, waited " + waited);
        context.expect(swimmer.getDeltaMovement().equals(Vec3.ZERO),
                "The player who has waited longer must be struck first, swimmer moved by "
                        + swimmer.getDeltaMovement());

        partner.standAt(scene.anchor.add(AWAY));
        scene.startBeam(HIT_LIMIT, swimmer);
        swimmer.setDeltaMovement(Vec3.ZERO);
        scene.awaitBeamEnd();
        context.expect(swimmer.getDeltaMovement().equals(Vec3.ZERO), "A strike must wait for the beam's end");
        scene.expectLaunch(swimmer, STRIKE_HORIZONTAL, STRIKE_UPWARD, "The strike after the beam");

        context.set(WaterSheeperConfig.WATER_ORB_DURATION, HIT_LIMIT / 20.0D);
        context.set(WaterSheeperConfig.WATER_ORB_RECOVERY, 5.0D);
        scene.startOrb(swimmer);
        for (int tick = 0; tick < 200 && scene.boss.isPerformingWaterOrb(); tick++) {
            // Out of reach until the strike that ran at the start is over; then the timer expires during the orb.
            swimmer.standAt(scene.boss.position().add(scene.savedOrb().getInt("Age") == 0 ? AWAY : BESIDE));
            swimmer.setDeltaMovement(Vec3.ZERO);
            scene.boss.tick();
            context.expect(swimmer.getDeltaMovement().equals(Vec3.ZERO) || !scene.boss.isPerformingWaterOrb(),
                    "A strike must wait for the orb's end");
        }
        context.expect(!scene.boss.isPerformingWaterOrb(), "The orb must end after its beams");
        new Scene(context, scene.level, scene.reservation, scene.boss, scene.boss.position()).expectLaunch(swimmer,
                STRIKE_HORIZONTAL, STRIKE_UPWARD, "The strike during the orb's recovery");
        context.set(WaterSheeperConfig.WATER_ORB_ENABLED, false);
        scene.boss.setPos(scene.anchor);
        swimmer.standAt(scene.anchor.add(BESIDE));

        context.set(WaterSheeperConfig.WATER_TAIL_SPIN_ENABLED, false);
        context.expect(scene.ticksUntilLaunch(swimmer) < 0, "Switching the tail spin off must stop strikes too");
        partner.discard();
    }

    /** The boss held at its anchor, so distances to players stay exact while its AI runs. */
    record Scene(GameTestContext context, ServerLevel level, ArenaSlots.Reservation reservation,
            LeviaramEntity boss, Vec3 anchor) {
        void ticks(int count) {
            for (int tick = 0; tick < count; tick++) {
                boss.tick();
                boss.setPos(anchor);
                boss.setDeltaMovement(Vec3.ZERO);
            }
        }

        /** Returns the ticks until the player is launched, or -1 if that does not happen in time. */
        int ticksUntilLaunch(TestPlayer player) {
            player.setHealth(player.getMaxHealth());
            player.invulnerableTime = 0;
            player.setDeltaMovement(Vec3.ZERO);
            for (int tick = 1; tick <= HIT_LIMIT; tick++) {
                ticks(1);
                if (!player.getDeltaMovement().equals(Vec3.ZERO)) {
                    return tick;
                }
            }
            return -1;
        }

        void expectLaunch(TestPlayer player, double horizontal, double vertical, String action) {
            context.expect(ticksUntilLaunch(player) > 0, action + " must launch the player at "
                    + player.position().subtract(anchor) + " from the boss within " + HIT_LIMIT + " ticks");
            context.near(player.getDeltaMovement().horizontalDistance(), horizontal, action + " sideways");
            context.near(player.getDeltaMovement().y, vertical, action + " upward");
        }

        void severDownTo(int segments, TestPlayer player) {
            while (boss.getLastAttachedSegment() >= segments) {
                LeviaramArenaGameTests.hit(context, boss,
                        LeviaramArenaGameTests.segment(context, boss, boss.getLastAttachedSegment()), player, 0.12F);
                boss.setHealth(boss.getMaxHealth());
                ticks(1);
            }
        }

        /** Resumes the fight from a saved state in which a beam has just begun its warning, half of its ticks. */
        void startBeam(int ticks, TestPlayer target) {
            context.set(WaterSheeperConfig.WATER_BEAM_ENABLED, true);
            resumeAttack("BEAM", target, attack -> {
                CompoundTag beam = attack.getCompound("Beam");
                beam.putInt("PreparationDuration", ticks / 2);
                beam.putInt("PreparationTicks", ticks / 2);
                beam.putInt("RemainingAttackTicks", ticks / 2);
                beam.putDouble("BeamLength", 0);
            });
            ticks(1);
            context.expect(boss.isPerformingBeam(), "The beam must run");
        }

        /** Resumes the fight from a saved state in the given phase of its last attack. */
        void resumeAttack(String phase, TestPlayer target, Consumer<CompoundTag> change) {
            reload(saved -> {
                CompoundTag attack = saved.getCompound("WaterDefaultAttack");
                attack.putString("Phase", phase);
                attack.putUUID("Target", target.getUUID());
                attack.putInt("AttacksLeft", 1);
                attack.putInt("ShotTicks", 0);
                attack.putInt("SearchTicks", 0);
                change.accept(attack);
            });
        }

        /** Lets the default attacks be over, so the next tick starts the water orb if it has room. */
        void startOrb(TestPlayer target) {
            context.set(WaterSheeperConfig.WATER_ORB_ENABLED, true);
            reload(saved -> {
                CompoundTag specials = saved.getCompound("WaterSpecialAttacks");
                specials.putInt("OrbCooldown", 0);
                specials.putInt("RecoveryTicks", 0);
            });
            resumeAttack("COMPLETE", target, attack -> { });
            boss.tick();
        }

        CompoundTag savedOrb() {
            return boss.saveWithoutId(new CompoundTag()).getCompound("WaterSpecialAttacks").getCompound("Orb");
        }

        /** Saves and loads the boss, with a change to its saved state in between. */
        void reload(Consumer<CompoundTag> change) {
            CompoundTag saved = boss.saveWithoutId(new CompoundTag());
            change.accept(saved);
            boss.readAdditionalSaveData(saved);
        }

        /** Builds a wall east of the boss and returns the blocks it replaced. */
        Map<BlockPos, BlockState> buildWall(int distance) {
            BlockPos feet = new BlockPos(anchor).east(distance);
            return replace(feet.offset(0, -2, -2), feet.offset(0, 3, 2));
        }

        /** Fills a box with stone and returns the blocks it replaced. */
        Map<BlockPos, BlockState> replace(BlockPos from, BlockPos to) {
            return fill(from, to, Blocks.STONE.defaultBlockState());
        }

        /** Fills a box with a block and returns the blocks it replaced. */
        Map<BlockPos, BlockState> fill(BlockPos from, BlockPos to, BlockState state) {
            Map<BlockPos, BlockState> replaced = new HashMap<>();
            for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
                replaced.put(pos.immutable(), level.getBlockState(pos));
                setBlock(pos, state);
            }
            return replaced;
        }

        /** Changes a block as the encounter may; the arena's protection refuses every other write. */
        void setBlock(BlockPos pos, BlockState state) {
            ArenaProtection.setBossBlock(level, reservation, pos, state);
            context.expect(level.getBlockState(pos) == state, "The scene must be able to place " + state + " at " + pos
                    + ", found " + level.getBlockState(pos));
        }

        /** Adds an arrow flying at the boss from the given distance in the east. */
        Arrow approachingArrow(TestPlayer shooter, double distance) {
            Arrow arrow = new Arrow(level, shooter);
            arrow.setNoGravity(true);
            arrow.setPos(boss.position().add(distance, 0.65, 0));
            arrow.setDeltaMovement(-1, 0, 0);
            context.expect(level.addFreshEntity(arrow), "The test's arrow must be in the arena");
            return arrow;
        }

        /** Adds a resting projectile of the boss. */
        WaterProjectile projectile(Vec3 position) {
            WaterProjectile projectile = new WaterProjectile(ModEntities.WATER_PROJECTILE.get(), level);
            projectile.setOwner(boss);
            projectile.setPos(position);
            context.expect(level.addFreshEntity(projectile), "The test's projectile must be added");
            return projectile;
        }

        void awaitBeamEnd() {
            for (int tick = 0; tick < 100 && boss.isPerformingBeam(); tick++) {
                ticks(1);
            }
            context.expect(!boss.isPerformingBeam(), "The beam must end");
            context.set(WaterSheeperConfig.WATER_BEAM_ENABLED, false);
        }
    }
}
