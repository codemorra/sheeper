package de.codemorra.sheeper.world.arena;

import java.util.List;

import de.codemorra.sheeper.config.ArenaConfig;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.entity.LeviaramEntity;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import de.codemorra.sheeper.gametest.TestPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.Vec3;

/**
 * Leviaram's defense in a built reef, one arena for the whole flow because each arena scene costs its build and
 * cleanup: evading a shot, the tail spin by remaining segments, below the tail and during a beam, and the trident
 * strike once the tail is gone. The boss is ticked explicitly and held in open water, so the flow runs within one game
 * tick.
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

    private LeviaramCombatGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("leviaram_tail_spin_trident_strike_and_evasion_in_the_reef", 300,
                LeviaramCombatGameTests::defense));
    }

    private static void defense(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.set(WaterSheeperConfig.WATER_SIZE, 1.0D);
        context.set(WaterSheeperConfig.WATER_MAX_HEALTH, 100.0D);
        context.set(WaterSheeperConfig.WATER_SEVER_THRESHOLD, 10.0D);
        // Beams are started from saved state; nothing else but the tested action may move or hurt a player.
        context.set(WaterSheeperConfig.WATER_PROJECTILE_ENABLED, false);
        context.set(WaterSheeperConfig.WATER_BEAM_COOLDOWN, 120.0D);
        context.set(WaterSheeperConfig.WATER_BEAM_DAMAGE_PER_SECOND, 0.0D);
        context.set(WaterSheeperConfig.WATER_MINES_ENABLED, false);
        context.set(WaterSheeperConfig.WATER_MAELSTROM_ENABLED, false);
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
                Scene scene = new Scene(context, level, boss, anchor);
                evasion(scene, swimmer);
                tailSpin(scene, swimmer);
                tridentStrike(scene, swimmer);
                context.pass();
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
        Arrow arrow = new Arrow(scene.level, swimmer);
        arrow.setNoGravity(true);
        arrow.setPos(scene.anchor.add(6, 0.65, 0));
        arrow.setDeltaMovement(-1, 0, 0);
        context.expect(scene.level.addFreshEntity(arrow), "The test's arrow must be in the arena");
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

        scene.startBeam(60);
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
     * Without a tail only the player who has stayed longest must be struck, the next one after the shared cooldown,
     * and a strike must wait for the beam, which needs the trident.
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
        scene.startBeam(HIT_LIMIT);
        swimmer.setDeltaMovement(Vec3.ZERO);
        scene.awaitBeamEnd();
        context.expect(swimmer.getDeltaMovement().equals(Vec3.ZERO), "A strike must wait for the beam's end");
        scene.expectLaunch(swimmer, STRIKE_HORIZONTAL, STRIKE_UPWARD, "The strike after the beam");

        context.set(WaterSheeperConfig.WATER_TAIL_SPIN_ENABLED, false);
        context.expect(scene.ticksUntilLaunch(swimmer) < 0, "Switching the tail spin off must stop strikes too");
    }

    /** The boss held at its anchor, so distances to players stay exact while its AI runs. */
    private record Scene(GameTestContext context, ServerLevel level, LeviaramEntity boss, Vec3 anchor) {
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

        /** Resumes the fight from a saved state in which a beam has just begun its warning. */
        void startBeam(int ticks) {
            CompoundTag saved = boss.saveWithoutId(new CompoundTag());
            CompoundTag specials = saved.getCompound("WaterSpecialAttacks");
            specials.putBoolean("BeamActive", true);
            CompoundTag beam = specials.getCompound("Beam");
            beam.putInt("PreparationDuration", ticks / 2);
            beam.putInt("PreparationTicks", ticks / 2);
            beam.putInt("RemainingAttackTicks", ticks / 2);
            boss.readAdditionalSaveData(saved);
            ticks(1);
            context.expect(boss.isPerformingBeam(), "The beam must run");
        }

        void awaitBeamEnd() {
            for (int tick = 0; tick < 100 && boss.isPerformingBeam(); tick++) {
                ticks(1);
            }
            context.expect(!boss.isPerformingBeam(), "The beam must end");
        }
    }
}
