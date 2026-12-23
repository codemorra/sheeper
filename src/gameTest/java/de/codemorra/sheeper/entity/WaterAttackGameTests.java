package de.codemorra.sheeper.entity;

import java.util.ArrayList;
import java.util.List;

import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests.Scenario;
import de.codemorra.sheeper.gametest.TestPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Attack scheduling on the controllers alone, with a boss outside any arena: nothing here depends on the arena's
 * geometry; attacks that do need an arena scene.
 */
public final class WaterAttackGameTests {
    private static final int PAUSE_TICKS = 4;
    private static final int SHOT_PAUSE_TICKS = 15;
    private static final int SEARCH_TICKS = 20;
    private static final int MINES_RECOVERY_TICKS = 7;

    private WaterAttackGameTests() {
    }

    public static void add(List<Scenario> tests) {
        tests.add(new Scenario("water_rounds_choose_visible_targets_and_yield_to_specials",
                WaterAttackGameTests::rounds));
    }

    private static void rounds(GameTestContext c) {
        var boss = WaterTestScene.boss(c);
        c.set(WaterSheeperConfig.WATER_COMBAT_ENTRY_DELAY, 0.1D);
        c.set(WaterSheeperConfig.WATER_ROUNDS_MIN, 2);
        c.set(WaterSheeperConfig.WATER_ROUNDS_MAX, 2);
        // A maximum below its minimum must use the minimum.
        c.set(WaterSheeperConfig.WATER_PROJECTILE_SHOTS_MIN, 2);
        c.set(WaterSheeperConfig.WATER_PROJECTILE_SHOTS_MAX, 1);
        c.set(WaterSheeperConfig.WATER_PROJECTILE_INTERVAL, 0.5D);
        c.set(WaterSheeperConfig.WATER_PROJECTILE_RECOVERY, SHOT_PAUSE_TICKS / 20.0D);
        c.set(WaterSheeperConfig.WATER_TARGET_SEARCH, SEARCH_TICKS / 20.0D);
        c.set(WaterSheeperConfig.WATER_BEAM_PREPARATION, 0.1D);
        c.set(WaterSheeperConfig.WATER_BEAM_DURATION_MIN, 0.5D);
        c.set(WaterSheeperConfig.WATER_BEAM_DURATION_MAX, 0.5D);
        c.set(WaterSheeperConfig.WATER_BEAM_RECOVERY, PAUSE_TICKS / 20.0D);
        c.set(WaterSheeperConfig.WATER_MINES_RECOVERY, MINES_RECOVERY_TICKS / 20.0D);
        TestPlayer first = WaterTestScene.player(c, 15, 1, 10);
        TestPlayer second = WaterTestScene.player(c, 10, 1, 15);

        order(c, boss, first, second);
        switchedOffAttacks(c, boss, first);
        warning(c, boss, first);
        unreachableTargets(c, boss, first, second);
        specials(c, boss, first);
        c.pass();
    }

    /** Two full rounds and one added round, with a reload after a shot and one during a beam. */
    private static void order(GameTestContext c, LeviaramEntity boss, TestPlayer first, TestPlayer second) {
        Fight fight = new Fight(c, boss, first, second);
        fight.awaitEvents(1);
        fight.reload();
        fight.awaitEvents(2);
        fight.reload();
        int waited = fight.awaitEvents(3);
        c.expect(fight.attack.isBeamActive(), "The beam must follow the last shot: " + fight.events);
        c.expect(waited == SHOT_PAUSE_TICKS, "The beam must wait " + SHOT_PAUSE_TICKS
                + " ticks after the last shot, also across a reload, waited " + waited);
        fight.reload();
        c.expect(fight.attack.isBeamActive(), "Reload must keep a running beam");
        fight.awaitComplete();
        c.expect(fight.events.size() == 6, "Two rounds must have two shots and a beam each: " + fight.events);
        expectRound(c, fight.events.subList(0, 3));
        expectRound(c, fight.events.subList(3, 6));

        fight.events.clear();
        fight.attack.addRound();
        fight.awaitComplete();
        c.expect(fight.events.size() == 3, "An added round must stay the only one: " + fight.events);

        fight.attack.addRound();
        fight.awaitEvents(6);
        fight.players = List.of();
        fight.tick();
        c.expect(!fight.attack.isBeamActive() && boss.getTarget() == null, "An empty arena must end a running beam");
        CompoundTag paused = fight.attack.save();
        WaterTestScene.ticks(PAUSE_TICKS * 2, fight::tick);
        c.expect(fight.attack.save().equals(paused), "An empty arena must pause the rounds: " + fight.attack.save());
    }

    private static void expectRound(GameTestContext c, List<Event> round) {
        c.expect(!round.get(0).beam && !round.get(1).beam && round.get(2).beam,
                "A round must be its shots, then its beam: " + round);
        c.expect(round.get(0).target == round.get(1).target, "All shots of a round must aim at one player: " + round);
        c.expect(round.get(2).target != round.get(0).target, "The beam must take the other visible player: " + round);
    }

    private static void switchedOffAttacks(GameTestContext c, LeviaramEntity boss, TestPlayer player) {
        Fight fight = new Fight(c, boss, player);
        c.set(WaterSheeperConfig.WATER_PROJECTILE_ENABLED, false);
        fight.awaitComplete();
        c.expect(fight.events.size() == 2 && fight.events.stream().allMatch(Event::beam),
                "Rounds without projectiles must keep their beams: " + fight.events);
        c.set(WaterSheeperConfig.WATER_BEAM_ENABLED, false);
        fight = new Fight(c, boss, player);
        fight.awaitComplete();
        c.expect(fight.events.isEmpty(), "Rounds without attacks must pass as pauses: " + fight.events);
        c.set(WaterSheeperConfig.WATER_PROJECTILE_ENABLED, true);
        fight = new Fight(c, boss, player);
        fight.awaitComplete();
        c.expect(fight.events.size() == 4 && fight.events.stream().noneMatch(Event::beam),
                "Rounds without beams must keep their projectiles: " + fight.events);
        c.set(WaterSheeperConfig.WATER_BEAM_ENABLED, true);
    }

    /** A throw must follow its full warning, and cover or an evasion during the warning must break it off. */
    private static void warning(GameTestContext c, LeviaramEntity boss, TestPlayer player) {
        Fight fight = new Fight(c, boss, player);
        fight.awaitDraw();
        WaterTestScene.ticks(LeviaramPosture.DRAW_TICKS - 1, fight::tick);
        c.expect(fight.events.isEmpty() && boss.getStance() == LeviaramPosture.Stance.DRAW,
                "No shot may leave during its warning: " + fight.events);
        wall(c, Blocks.GLASS);
        fight.tick();
        c.expect(fight.events.isEmpty() && boss.getStance() != LeviaramPosture.Stance.DRAW,
                "Glass cover must break the throw off, stance " + boss.getStance());
        c.expect(fight.attack.isSeekingSight(), "The boss must look for a clear line while its shot waits");
        wall(c, Blocks.AIR);
        fight.awaitDraw();
        fight.attack.tickTarget(fight.players, false);
        c.expect(boss.getStance() == LeviaramPosture.Stance.NONE, "An evasion must break the throw off, stance "
                + boss.getStance());
        int ticks = fight.awaitEvents(1);
        c.expect(ticks > LeviaramPosture.DRAW_TICKS, "A broken off throw must warn again in full, thrown after "
                + ticks + " ticks");
    }

    /** Players behind cover or in close range must not be attacked, and must not hold the rounds up either. */
    private static void unreachableTargets(GameTestContext c, LeviaramEntity boss, TestPlayer first,
            TestPlayer second) {
        wall(c, Blocks.GLASS);
        Fight fight = new Fight(c, boss, first, second);
        fight.awaitComplete();
        c.expect(fight.events.size() == 6 && fight.events.stream().allMatch(event -> event.target == second),
                "Only the visible player may be attacked, twice in a row if need be: " + fight.events);

        fight = new Fight(c, boss, first);
        fight.tick();
        fight.tick();
        c.expect(fight.attack.isSeekingSight() && !fight.attack.isClosingOnTarget(),
                "Without a visible player the boss must look for a clear line");
        expectGivenUp(c, fight, "a hidden player");

        first.standAt(c.point(12, 1, 10));
        wall(c, Blocks.AIR);
        fight = new Fight(c, boss, first);
        fight.tick();
        fight.tick();
        c.expect(fight.attack.isClosingOnTarget() && !fight.attack.isSeekingSight(),
                "A player in close range must be approached");
        expectGivenUp(c, fight, "a close player");

        c.set(WaterSheeperConfig.WATER_TARGET_SEARCH, 0.0D);
        fight = new Fight(c, boss, first);
        int ticks = fight.awaitComplete();
        c.expect(ticks <= 3 * (PAUSE_TICKS + 1), "A search of 0 must give rounds up at once, took " + ticks);
        c.set(WaterSheeperConfig.WATER_TARGET_SEARCH, SEARCH_TICKS / 20.0D);
        first.standAt(c.point(15, 1, 10));
    }

    private static void expectGivenUp(GameTestContext c, Fight fight, String target) {
        int ticks = fight.awaitComplete();
        int expected = 2 * (SEARCH_TICKS + PAUSE_TICKS);
        c.expect(fight.events.isEmpty() && Math.abs(ticks - expected) <= 6, "Two rounds against " + target
                + " must be given up after about " + expected + " ticks, took " + ticks + ": " + fight.events);
    }

    /** Specials must wait for the rounds, start new ones after their recovery and not repeat while others exist. */
    private static void specials(GameTestContext c, LeviaramEntity boss, TestPlayer player) {
        List<ServerPlayer> players = List.of(player);
        Fight fight = new Fight(c, boss, player);
        fight.tick();
        CompoundTag state = new CompoundTag();
        state.putInt("MaelstromCooldown", 1000);
        WaterSpecialAttacks specials = new WaterSpecialAttacks(boss);
        specials.load(state);
        specials.tryStart(fight.attack);
        c.expect(!specials.isMineAttackActive(), "A ready special must wait for the end of the rounds");
        fight.awaitComplete();
        specials.tryStart(fight.attack);
        // The water orb is ready as well, but has no room outside the arena's water.
        c.expect(specials.isMineAttackActive() && specials.suppressesDefault() && !specials.locksMovement(),
                "The ready special must follow the rounds and pause them");

        specials.tickTimers(List.of(), fight.attack);
        c.expect(!specials.isMineAttackActive() && specials.suppressesDefault(),
                "An empty arena must end mines and leave their recovery");
        WaterTestScene.ticks(MINES_RECOVERY_TICKS - 1, () -> specials.tickTimers(players, fight.attack));
        c.expect(specials.suppressesDefault() && fight.attack.isComplete(),
                "The recovery must last its configured time");
        specials.tickTimers(players, fight.attack);
        c.expect(!specials.suppressesDefault() && !fight.attack.isComplete(),
                "New rounds must begin after the recovery");

        state = specials.save();
        CompoundTag orb = new CompoundTag();
        orb.put("Settings", WaterOrbSettings.create(boss.getRandom()).save());
        orb.putInt("Age", 1);
        state.put("Orb", orb);
        specials.load(state);
        c.expect(specials.isOrbActive() && specials.locksMovement(), "A saved orb must go on holding the boss");
        specials.tickTimers(List.of(), fight.attack);
        c.expect(!specials.isOrbActive() && !specials.locksMovement() && specials.suppressesDefault(),
                "An empty arena must end the orb and leave its recovery");

        c.set(WaterSheeperConfig.WATER_ORB_ENABLED, false);
        fight.awaitComplete();
        state = specials.save();
        state.putInt("RecoveryTicks", 0);
        state.putInt("LastSpecial", 1);
        state.putInt("MineCooldown", 0);
        WaterSpecialAttacks restored = new WaterSpecialAttacks(boss);
        restored.load(state);
        restored.tryStart(fight.attack);
        c.expect(!restored.suppressesDefault(), "A special must not repeat while another one is enabled");
        c.set(WaterSheeperConfig.WATER_MAELSTROM_ENABLED, false);
        restored.tryStart(fight.attack);
        c.expect(restored.isMineAttackActive(), "The only enabled special must be allowed to repeat");
        restored.reset();
    }

    /** Puts a wall between the boss and the player to its east. */
    private static void wall(GameTestContext c, Block block) {
        for (int y = 1; y <= 4; y++) {
            for (int z = 8; z <= 12; z++) {
                c.setBlock(13, y, z, block);
            }
        }
    }

    /** A shot that has left, or a beam that has begun its warning. */
    private record Event(boolean beam, Entity target) {
        @Override
        public String toString() {
            return (beam ? "beam at " : "shot at ") + target.blockPosition().toShortString();
        }
    }

    /** Runs a fresh default attack against players, as the boss does each tick, and records its attacks. */
    private static final class Fight {
        private static final int LIMIT = 400;

        final GameTestContext context;
        final LeviaramEntity boss;
        final List<Event> events = new ArrayList<>();
        WaterDefaultAttack attack;
        List<ServerPlayer> players;

        Fight(GameTestContext context, LeviaramEntity boss, ServerPlayer... players) {
            this.context = context;
            this.boss = boss;
            this.players = List.of(players);
            attack = new WaterDefaultAttack(boss);
            attack.reset();
        }

        void tick() {
            boolean beamBefore = attack.isBeamActive();
            boss.setTarget(attack.tickTarget(players, true));
            if (attack.isBeamActive() && !beamBefore) {
                events.add(new Event(true, boss.getTarget()));
            }
            attack.tickAttack();
            List<WaterProjectile> shots = context.entities(WaterProjectile.class);
            if (!shots.isEmpty()) {
                events.add(new Event(false, boss.getTarget()));
                shots.forEach(Entity::discard);
            }
        }

        /** Returns the ticks until the given number of attacks has been recorded. */
        int awaitEvents(int count) {
            int ticks = 0;
            for (; ticks < LIMIT && events.size() < count; ticks++) {
                tick();
            }
            context.expect(events.size() == count, "Expected " + count + " attacks within " + LIMIT + " ticks: "
                    + events + ", " + attack.save());
            return ticks;
        }

        /** Returns the ticks until all rounds are done. */
        int awaitComplete() {
            int ticks = 0;
            for (; ticks < LIMIT && !attack.isComplete(); ticks++) {
                tick();
            }
            context.expect(attack.isComplete(), "The rounds must end within " + LIMIT + " ticks: " + events + ", "
                    + attack.save());
            return ticks;
        }

        void awaitDraw() {
            for (int ticks = 0; ticks < LIMIT && boss.getStance() != LeviaramPosture.Stance.DRAW; ticks++) {
                tick();
            }
            context.expect(boss.getStance() == LeviaramPosture.Stance.DRAW, "The boss must warn of a shot: "
                    + attack.save());
        }

        void reload() {
            CompoundTag saved = attack.save();
            attack = new WaterDefaultAttack(boss);
            attack.load(saved);
        }
    }
}
