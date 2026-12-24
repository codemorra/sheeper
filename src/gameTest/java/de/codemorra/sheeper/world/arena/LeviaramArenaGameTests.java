package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import de.codemorra.sheeper.config.ArenaConfig;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.entity.ElementalBossCore;
import de.codemorra.sheeper.entity.LeviaramEntity;
import de.codemorra.sheeper.entity.LeviaramPart;
import de.codemorra.sheeper.entity.WaterProjectile;
import de.codemorra.sheeper.entity.WaterSheeperEntity;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import de.codemorra.sheeper.gametest.TestPlayer;
import de.codemorra.sheeper.registry.ModBlocks;
import de.codemorra.sheeper.registry.ModEntities;
import de.codemorra.sheeper.world.ArenaLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Leviaram in a built reef, one arena for the whole flow because each arena scene costs its build and
 * cleanup: where a summon is admitted and that it ends a running round of Water Sheepers, who fights and may hurt the
 * boss through its body and tail, the entry rules with window, lock, recovery and fight start, severing the tail and
 * its regrowth on the return to its home zone, health scaling, its bar, swimming, the rescue of players from lethal
 * hits, reload, victory, the dead body's way to the ground and the next encounter summoned after the victory. The
 * arena's entry rules advance by explicit arena ticks, so the flow runs within one game tick.
 * {@link LeviaramCombatGameTests} covers its defense.
 */
public final class LeviaramArenaGameTests {
    private static final int BUILD_DEADLINE = 200;
    /** Ticks the boss swims toward its target; the old flat-world scene needed 45 for the same progress. */
    private static final int SWIM_TICKS = 60;
    private static final double BAR_DISTANCE = 2.5D;
    /** Farthest a boss three blocks below the deepest water may have to move to fit above the reef's floor. */
    private static final double PLACEMENT_REACH = 8.0D;
    /** Ticks after which a dead boss must be gone, and how long it at least lies visibly on the ground before. */
    private static final int DEATH_DEADLINE = 200;
    private static final int MIN_LYING_TICKS = 40;
    /** Reach in blocks of the lying body at size 1. */
    private static final double BODY_LENGTH = 1.5D;
    /** Ticks the boss may take to heal and swim back to its clearing from a few blocks outside it. */
    private static final int RETURN_TICKS = 400;
    /** Ticks the waiting boss roams and must stay in its clearing. */
    private static final int HOME_TICKS = 100;
    private static final double SEVER_THRESHOLD_PERCENT = 10.0D;
    private static final double SPEED_LOSS_PERCENT = 10.0D;
    private static final double DODGE_COOLDOWN = 2.0D;
    private static final double DODGE_COOLDOWN_PER_SEGMENT = 0.5D;

    private LeviaramArenaGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("leviaram_encounter_entry_rescue_and_victory_in_the_reef", 300,
                LeviaramArenaGameTests::encounter));
    }

    private static void encounter(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.set(WaterSheeperConfig.WATER_SIZE, 1.0D);
        context.set(WaterSheeperConfig.WATER_MAX_HEALTH, 100.0D);
        context.set(WaterSheeperConfig.WATER_BOSS_BAR_DISTANCE, BAR_DISTANCE);
        context.set(WaterSheeperConfig.WATER_PROJECTILE_DAMAGE, 4.0D);
        // Only navigation runs while the boss swims, so attacks cannot move the target or the boss.
        context.set(WaterSheeperConfig.WATER_PROJECTILE_ENABLED, false);
        context.set(WaterSheeperConfig.WATER_BEAM_ENABLED, false);
        context.set(WaterSheeperConfig.WATER_MINES_ENABLED, false);
        context.set(WaterSheeperConfig.WATER_MAELSTROM_ENABLED, false);
        context.set(WaterSheeperConfig.WATER_ORB_ENABLED, false);
        context.set(WaterSheeperConfig.WATER_DODGE_ENABLED, false);
        context.set(WaterSheeperConfig.WATER_DODGE_COOLDOWN, DODGE_COOLDOWN);
        context.set(WaterSheeperConfig.WATER_DODGE_COOLDOWN_PER_SEGMENT, DODGE_COOLDOWN_PER_SEGMENT);
        context.set(WaterSheeperConfig.WATER_SEVER_THRESHOLD, SEVER_THRESHOLD_PERCENT);
        context.set(WaterSheeperConfig.WATER_SPEED_LOSS_PER_SEGMENT, SPEED_LOSS_PERCENT);
        context.set(WaterSheeperConfig.WATER_TAIL_SPIN_RADIUS, 0.0D);
        context.set(WaterSheeperConfig.WATER_MOVEMENT_SPEED, 1.0D);
        context.set(WaterSheeperConfig.WATER_MOVEMENT_ORBIT_DISTANCE, 3.0D);
        context.set(WaterSheeperConfig.WATER_MOVEMENT_HEIGHT_OFFSET, 0.0D);
        context.set(WaterSheeperConfig.WATER_MOVEMENT_INTERVAL_MIN, 0.1D);
        context.set(WaterSheeperConfig.WATER_MOVEMENT_INTERVAL_MAX, 0.1D);
        context.set(WaterSheeperConfig.WATER_MOVEMENT_SPRINT_CHANCE_PERCENT, 0.0D);
        context.set(WaterSheeperConfig.WATER_CLOSE_RANGE_DISTANCE, 1.0D);
        context.set(WaterSheeperConfig.WATER_EMPTY_ARENA_RECOVERY_ENABLED, true);
        context.set(WaterSheeperConfig.WATER_EMPTY_ARENA_REGENERATION, 25.0D);
        context.set(WaterSheeperConfig.WATER_IDLE_SPEED, 1.0D);
        context.set(WaterSheeperConfig.WATER_IDLE_INTERVAL_MIN, 0.1D);
        context.set(WaterSheeperConfig.WATER_IDLE_INTERVAL_MAX, 0.1D);
        context.set(WaterSheeperConfig.WATER_HEALTH_PER_ADDITIONAL_PLAYER, 50.0D);
        context.set(WaterSheeperConfig.WATER_EXCEED_HEALTH_LIMIT, true);
        context.set(ArenaConfig.ENTRY_WINDOW_ENABLED, true);
        // The shortest window, so the scene runs it out with few arena ticks.
        context.set(ArenaConfig.ENTRY_WINDOW_SECONDS, 5.0D);

        context.expect(!context.level.addFreshEntity(leviaram(context.level, context.point(5, 1, 5))),
                "A summon outside the arena dimension must be refused");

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
            context.expect(water != null, "The reef's arrival must lie in its water arena");
            // The arrival faces out of the hall, so the barrier's hall side lies against that direction.
            List<BlockPos> behindBarrier = cellsBesideBarrier(level, reservation,
                    placement.arrivalFacing().getOpposite());
            context.expect(!behindBarrier.isEmpty(), "The reef's portal hall must be sealed by a barrier");
            String where = "cave " + placement.portalCave() + ", arrival " + placement.arrival();
            for (BlockPos cell : behindBarrier) {
                context.expect(!water.isInFightArea(Vec3.atBottomCenterOf(cell)),
                        "A player directly behind the barrier at " + cell + " must stand outside the fight area; "
                                + where);
            }
            for (BlockPos cell : cellsBesideBarrier(level, reservation, placement.arrivalFacing())) {
                context.expect(water.isInFightArea(Vec3.atBottomCenterOf(cell)),
                        "A player in the tunnel in front of the barrier at " + cell + " must still be in the fight; "
                                + where);
            }
            context.expect(!water.isInFightArea(Vec3.atBottomCenterOf(placement.arrival())),
                    "A player at the arrival must stand outside the fight area; " + where);

            Vec3 sheltered = Vec3.atBottomCenterOf(behindBarrier.get(0));
            LeviaramEntity caveBoss = leviaram(level, sheltered);
            if (level.addFreshEntity(caveBoss)) {
                caveBoss.tick();
            }
            context.expect(!caveBoss.isAddedToWorld() || caveBoss.isRemoved(),
                    "A summon in the portal hall at " + sheltered + " must be removed, boss at "
                            + caveBoss.position());
            context.expect(slots.encounter(reservation).isEmpty(),
                    "A refused summon must not start the encounter: " + slots.encounter(reservation));

            // In the ground below the clearing; never added, so the scene keeps its boss below the surface.
            LeviaramEntity buried = leviaram(level,
                    new Vec3(water.center().x, water.bottomY() - 3, water.center().z));
            Vec3 nearest = water.nearestFit(buried);
            context.expect(nearest != null && nearest.distanceTo(buried.position()) <= PLACEMENT_REACH
                    && water.fits(buried, buried.getBoundingBox().move(nearest.subtract(buried.position()))),
                    "A boss in the ground at " + buried.position() + " must find the water above it, found " + nearest);

            // A round of Water Sheepers runs, with one still to appear.
            context.set(WaterSheeperConfig.WATER_PRE_ROUND_MOB_COUNT, 2);
            slots.startPreRound(level, reservation);
            ArenaPreRound round = slots.preRound(reservation).orElseThrow();
            WaterSheeperEntity regular = ModEntities.WATER_SHEEPER.get().create(level);
            regular.setPos(water.center());
            regular.joinPreRound();
            context.expect(level.addFreshEntity(regular), "A Water Sheeper must join the arena");
            round.appeared(round.pending().get(0), regular.getUUID(), regular.blockPosition());

            // Just above the surface: the boss must move into the water.
            LeviaramEntity boss = leviaram(level, water.center().add(0, 1, 0));
            context.expect(level.addFreshEntity(boss), "A summon above the reef's water must be admitted");
            boss.tick();
            context.expect(boss.isAlive() && boss.isCombatReady() && slots.encounter(reservation)
                    .filter(e -> e.bossId().equals(boss.getUUID()) && e.phase() == ArenaEncounter.Phase.ACTIVE)
                    .isPresent(), "The summoned boss must start the encounter: " + slots.encounter(reservation));
            context.expect(slots.preRound(reservation).isEmpty() && regular.isRemoved(),
                    "A summon must end the running round and remove its Water Sheepers");
            context.expect(water.fits(boss, boss.getBoundingBox().deflate(0.01D)),
                    "The admitted boss must lie in the water at " + boss.position());
            context.expect(!level.addFreshEntity(leviaram(level, water.center().add(0, 1, 0))),
                    "A second summon in an arena with an encounter must be refused");

            TestPlayer swimmer = context.player(level, swimTarget(context, water, boss));
            swim(context, water, boss, swimmer);
            participants(context, level, water, boss, swimmer, sheltered);
            entryRules(context, level, slots, placement, water, boss, swimmer, behindBarrier.get(0));
            home(context, level, slots, water, boss, swimmer, sheltered);
            healthScaling(context, level, slots, boss, swimmer, sheltered);
            projectileAboveWater(context, level, water, boss);
            rescue(context, level, slots, placement, boss, swimmer);
            LeviaramEntity loaded = reload(context, level, slots, reservation, boss, swimmer);
            loaded.setPos(water.center().add(0, 1, 0));
            context.expect(loaded.hurt(DamageSource.playerAttack(swimmer), 1000.0F),
                    "A participant must deal the lethal hit");
            var victory = slots.encounter(reservation).orElseThrow();
            context.expect(victory.phase() == ArenaEncounter.Phase.VICTORY
                    && slots.isDefeatedBoss(loaded.getUUID()), "The boss's death must win the arena: " + victory);
            nextEncounter(context, level, slots, reservation, loaded, swimmer);
            context.pass();
        });
    }

    /**
     * Summons a second boss into the return window beside the first one's dissolving body: the arena belongs to the new
     * boss alone and its countdown ends. Its defeat wins the arena again, and once the empty arena collapses, a summon
     * is refused.
     */
    private static void nextEncounter(GameTestContext context, ServerLevel level, ArenaSlots slots,
            ArenaSlots.Reservation reservation, LeviaramEntity defeated, TestPlayer swimmer) {
        LeviaramEntity boss = leviaram(level, defeated.position());
        context.expect(level.addFreshEntity(boss), "A summon in the return window must be admitted");
        boss.tick();
        slots.tick(level);
        dissolve(context, level, defeated);
        context.expect(slots.encounter(reservation).filter(e -> e.bossId().equals(boss.getUUID())
                && e.phase() == ArenaEncounter.Phase.ACTIVE).isPresent(),
                "The new boss's encounter must replace the victory: " + slots.encounter(reservation));
        context.expect(!slots.isActiveBoss(defeated.getUUID()) && !slots.isDefeatedBoss(defeated.getUUID()),
                "The defeated boss must no longer belong to the arena");
        ArenaEntry entry = slots.entry(boss.getUUID()).orElseThrow();
        context.expect(entry.isParticipant(swimmer.getUUID()) && entry.isWindowOpen(),
                "The last fight's player must join the new one with a fresh window: " + entry.save());

        context.expect(boss.hurt(DamageSource.playerAttack(swimmer), 1000.0F) && slots.isDefeatedBoss(boss.getUUID()),
                "The new boss's death must win the arena again: " + slots.encounter(reservation));
        for (ServerPlayer player : List.copyOf(level.players())) {
            if (player instanceof TestPlayer visitor) {
                visitor.standAt(visitor.position().add(2000, 0, 0));
            }
        }
        Vec3 inWater = boss.position();
        slots.tick(level);
        context.expect(slots.encounter(reservation).filter(e -> e.phase() == ArenaEncounter.Phase.COLLAPSING)
                .isPresent(), "The won arena must collapse without players: " + slots.encounter(reservation));
        context.expect(!level.addFreshEntity(leviaram(level, inWater)),
                "A summon in a collapsing arena must be refused");
    }

    /** Runs the dead boss's ticks: it sinks to the ground, lies there for a while and is only then removed. */
    private static void dissolve(GameTestContext context, ServerLevel level, LeviaramEntity boss) {
        double startY = boss.getY();
        int ticks = 0;
        int lying = 0;
        while (!boss.isRemoved() && ticks < DEATH_DEADLINE) {
            double before = boss.getY();
            boss.tick();
            ticks++;
            context.expect(boss.getY() <= before, "A dead boss must not rise: from " + before + " to " + boss.getY());
            lying = boss.getY() == before && before < startY ? lying + 1 : 0;
        }
        context.expect(boss.getRemovalReason() == Entity.RemovalReason.KILLED,
                "The dead boss must be gone within " + DEATH_DEADLINE + " ticks: " + boss.getRemovalReason());
        // The body lies forward from its feet, so the ground may be found anywhere within its length.
        Vec3 feet = boss.position();
        AABB below = new AABB(feet, feet.subtract(0, 0.1D, 0)).inflate(BODY_LENGTH, 0, BODY_LENGTH);
        context.expect(feet.y < startY && !level.noCollision(below),
                "The dead boss must sink from " + startY + " to the ground, ended at " + feet);
        context.expect(lying >= MIN_LYING_TICKS,
                "The dead boss must stay on the ground until it has dissolved, lay " + lying + " ticks");
    }

    static LeviaramEntity leviaram(ServerLevel level, Vec3 position) {
        LeviaramEntity boss = ModEntities.LEVIARAM.get().create(level);
        boss.setNoAi(true);
        boss.setPos(position);
        return boss;
    }

    /** Returns the open cells next to the barrier on one side of it. */
    private static List<BlockPos> cellsBesideBarrier(ServerLevel level, ArenaSlots.Reservation reservation,
            Direction in) {
        List<BlockPos> cells = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(reservation.min(), reservation.max())) {
            if (level.getBlockState(pos).is(ModBlocks.ARENA_BARRIER.get())
                    && !level.getBlockState(pos.relative(in)).is(ModBlocks.ARENA_BARRIER.get())
                    && !level.getBlockState(pos.relative(in)).getMaterial().isSolid()) {
                cells.add(pos.relative(in).immutable());
            }
        }
        return cells;
    }

    /** Picks a point in open water eight blocks beside the boss, so the result does not depend on the reef's coral. */
    private static Vec3 swimTarget(GameTestContext context, ArenaWaterBody water, LeviaramEntity boss) {
        BlockPos from = boss.blockPosition();
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos cell = from.relative(direction, 8);
            if (water.isSwimCell(cell) && water.isSwimCell(cell.above())) {
                return Vec3.atBottomCenterOf(cell);
            }
        }
        context.expect(false, "The reef's water must be open eight blocks beside " + from);
        return null;
    }

    private static void swim(GameTestContext context, ArenaWaterBody water, LeviaramEntity boss,
            TestPlayer swimmer) {
        Vec3 start = boss.position();
        double distance = start.distanceTo(swimmer.position());
        boss.setNoAi(false);
        for (int tick = 0; tick < SWIM_TICKS; tick++) {
            boss.tick();
            context.expect(water.fits(boss, boss.getBoundingBox().deflate(0.01D)),
                    "The boss must stay in the water while it swims, left it at tick " + tick + " at "
                            + boss.position());
        }
        boss.setNoAi(true);
        context.expect(boss.position().distanceTo(swimmer.position()) < distance - 1,
                "Swimming must make progress toward the target: from " + start + " to " + boss.position()
                        + ", target " + swimmer.position());
    }

    private static void participants(GameTestContext context, ServerLevel level, ArenaWaterBody water,
            LeviaramEntity boss, TestPlayer swimmer, Vec3 sheltered) {
        TestPlayer hiding = context.player(level, sheltered);
        TestPlayer outsider = context.player(level, water.center().add(2000, 0, 0));
        context.expect(boss.getCombatParticipants().equals(List.of(swimmer)),
                "Only the swimmer must fight, not players behind the barrier or outside the arena: "
                        + boss.getCombatParticipants());
        context.expect(!boss.isInvulnerableTo(DamageSource.playerAttack(swimmer)),
                "A participant's attacks must hurt the boss");
        context.expect(boss.isInvulnerableTo(DamageSource.playerAttack(hiding))
                && boss.isInvulnerableTo(DamageSource.playerAttack(outsider)),
                "Players behind the barrier or outside the arena must not hurt the boss");
        LeviaramPart segment = segment(context, boss, 0);
        float health = boss.getHealth();
        context.expect(!segment.hurt(DamageSource.playerAttack(hiding), 2.0F) && boss.getHealth() == health,
                "A player behind the barrier must not hurt the boss through its tail, health " + boss.getHealth());
        hit(context, boss, segment, swimmer, 0.02F);
        boss.setHealth(boss.getMaxHealth());
        Arrow arrow = new Arrow(level, swimmer);
        context.expect(!boss.isInvulnerableTo(DamageSource.arrow(arrow, null)),
                "Indirect damage must resolve its player through the projectile");
        Vec3 swimming = swimmer.position();
        swimmer.standAt(sheltered);
        context.expect(boss.isInvulnerableTo(DamageSource.arrow(arrow, swimmer)),
                "An arrow must lose its permission once its owner is behind the barrier");
        swimmer.standAt(swimming);
        context.expect(boss.isInvulnerableTo(DamageSource.GENERIC) && boss.isInvulnerableTo(DamageSource.DROWN),
                "Environmental damage must not hurt the boss");
        outsider.standAt(swimming);
        outsider.setGameMode(GameType.CREATIVE);
        context.expect(!boss.isInvulnerableTo(DamageSource.playerAttack(outsider))
                && !boss.getCombatParticipants().contains(outsider),
                "A creative player in the arena must hurt the boss without taking part");
        outsider.setGameMode(GameType.SPECTATOR);
        context.expect(boss.isInvulnerableTo(DamageSource.playerAttack(outsider)),
                "A spectator must never hurt the boss");
    }

    /**
     * Runs the entry window out with two fighters and a latecomer in the portal hall, then lets the fighters leave one
     * after the other: the barrier closes to whoever is out, a shut-out player in the fight area returns to the hall,
     * everyone leaving locks entry until full recovery, and the waiting boss starts its fight on an approach and on a
     * hit. Ends with a running fight, its window open.
     */
    private static void entryRules(GameTestContext context, ServerLevel level, ArenaSlots slots,
            ArenaPlacement placement, ArenaWaterBody water, LeviaramEntity boss, TestPlayer swimmer,
            BlockPos shelter) {
        ArenaEntry entry = slots.entry(boss.getUUID()).orElseThrow();
        Vec3 sheltered = Vec3.atBottomCenterOf(shelter);
        Vec3 fighting = swimmer.position();
        BlockPos barrier = shelter.relative(placement.arrivalFacing());
        TestPlayer partner = context.player(level, fighting);
        TestPlayer late = context.player(level, sheltered);
        for (int tick = 0; tick < ArenaConfig.entryWindowTicks(); tick++) {
            slots.tick(level);
        }
        context.expect(entry.stage() == ArenaEntry.Stage.FIGHT && !entry.isWindowOpen(),
                "The window must end after its ticks: " + entry.save());
        context.expect(Set.copyOf(boss.getCombatParticipants()).equals(Set.of(swimmer, partner)),
                "The players fighting at the window's end must stay in: " + boss.getCombatParticipants());
        Stream.of(swimmer, partner, late).forEach(ArenaConfinement::synchronize);
        context.expect(!passes(level, barrier, late) && passes(level, barrier, swimmer),
                "The barrier must close to the latecomer and stay open to fighters at " + barrier);
        late.standAt(fighting);
        context.expect(boss.isInvulnerableTo(DamageSource.playerAttack(late)),
                "A shut-out player in the fight area must not hurt the boss");
        ArenaConfinement.returnShutOut(late);
        context.expect(!water.isInFightArea(late.position()),
                "A shut-out player in the fight area must return to the portal hall, stays at " + late.position());
        Vec3 inBarrier = Vec3.atBottomCenterOf(barrier);
        late.standAt(inBarrier);
        ArenaConfinement.synchronize(late);
        context.expect(passes(level, barrier, late), "A shut-out player already in the barrier must not be trapped");
        late.standAt(sheltered);

        Vec3 beforeBarrier = Vec3.atBottomCenterOf(barrier.relative(placement.arrivalFacing()));
        partner.standAt(beforeBarrier);
        context.expect("arena.sheeper.leave.locked_out".equals(leaveWarning(partner))
                && leaveWarning(swimmer) == null && leaveWarning(late) == null,
                "Only a fighter near the barrier must be warned that leaving locks them out, at " + beforeBarrier);
        partner.standAt(inBarrier);
        slots.tick(level);
        context.expect(entry.admits(partner.getUUID()), "A fighter still in the barrier must stay in the fight");
        partner.standAt(sheltered);
        slots.tick(level);
        context.expect(entry.stage() == ArenaEntry.Stage.FIGHT && boss.getCombatParticipants().equals(List.of(swimmer)),
                "The fight must go on with the remaining fighter: " + boss.getCombatParticipants());
        partner.standAt(fighting);
        ArenaConfinement.returnShutOut(partner);
        context.expect(!water.isInFightArea(partner.position()), "A fighter who left must stay out");
        swimmer.standAt(beforeBarrier);
        context.expect("arena.sheeper.leave.boss_recovers".equals(leaveWarning(swimmer)),
                "The last fighter near the barrier must be warned that the boss then recovers");

        swimmer.standAt(sheltered);
        slots.tick(level);
        context.expect(entry.stage() == ArenaEntry.Stage.RECOVERING && entry.isClosedTo(late.getUUID()),
                "Everyone leaving must lock entry: " + entry.save());
        boss.setHealth(boss.getMaxHealth() - 1);
        recoverAtHome(context, level, slots, water, boss, entry);

        swimmer.standAt(fighting);
        context.expect(boss.getCombatParticipants().isEmpty() && !entry.isClosedTo(swimmer.getUUID()),
                "A waiting boss must let players in without fighting them");
        slots.tick(level);
        context.expect(entry.stage() == ArenaEntry.Stage.FIGHT && boss.getCombatParticipants().equals(List.of(swimmer)),
                "An approach to " + boss.distanceTo(swimmer) + " blocks must start the fight");

        swimmer.standAt(sheltered);
        slots.tick(level);
        // An unharmed boss at home still keeps entry locked for the minimum time.
        recoverAtHome(context, level, slots, water, boss, entry);
        swimmer.standAt(fighting);
        float health = boss.getHealth();
        context.expect(boss.hurt(DamageSource.playerAttack(swimmer), 1.0F) && boss.getHealth() < health
                && entry.stage() == ArenaEntry.Stage.FIGHT, "A hit must count and start the waiting boss's fight");
        boss.setHealth(boss.getMaxHealth());
        // Players join a started fight with the arena's next tick.
        slots.tick(level);
    }

    /**
     * Scales the fresh fight's health per joining player, a replacement for a player who left included, beyond
     * Minecraft's limit with damage and healing shrunk in proportion; the switch caps it again. The fight goes on
     * with the swimmer and the scaled health.
     */
    private static void healthScaling(GameTestContext context, ServerLevel level, ArenaSlots slots,
            LeviaramEntity boss, TestPlayer swimmer, Vec3 sheltered) {
        ArenaEntry entry = slots.entry(boss.getUUID()).orElseThrow();
        Vec3 fighting = swimmer.position();
        context.set(WaterSheeperConfig.WATER_MAX_HEALTH, 800.0D);
        slots.tick(level);
        boss.tick();
        context.near(boss.getMaxHealth(), 800.0D, "One fighter must face the base health");
        boss.setHealth(400.0F);
        TestPlayer second = context.player(level, fighting);
        slots.tick(level);
        boss.tick();
        context.near(boss.getMaxHealth(), ArenaLimits.MAX_BOSS_HEALTH, "Real health must stop at Minecraft's limit");
        context.near(boss.getHealth() / boss.getMaxHealth(), 0.5D, "A joining player must keep the health percentage");
        // 1200 health points: a tenth of them moves the percentage by a tenth.
        boss.invulnerableTime = 0;
        context.expect(boss.hurt(DamageSource.playerAttack(swimmer), 120.0F), "A fighter's hit must count");
        context.near(boss.getHealth() / boss.getMaxHealth(), 0.4D, "Damage must shrink beyond the limit");
        boss.heal(120.0F);
        context.near(boss.getHealth() / boss.getMaxHealth(), 0.5D, "Healing must shrink beyond the limit");

        second.standAt(sheltered);
        TestPlayer third = context.player(level, fighting);
        slots.tick(level);
        slots.tick(level);
        context.expect(entry.joinedCount() == 3, "A replacement must count as a further player: " + entry.save());
        context.set(WaterSheeperConfig.WATER_EXCEED_HEALTH_LIMIT, false);
        boss.tick();
        boss.invulnerableTime = 0;
        context.expect(boss.hurt(DamageSource.playerAttack(third), 102.4F), "The replacement's hit must count");
        context.near(boss.getHealth() / boss.getMaxHealth(), 0.4D, "Capped health must take damage unscaled");

        third.standAt(sheltered);
        context.set(WaterSheeperConfig.WATER_EXCEED_HEALTH_LIMIT, true);
        context.set(WaterSheeperConfig.WATER_MAX_HEALTH, 100.0D);
        slots.tick(level);
        boss.tick();
        context.near(boss.getMaxHealth(), 200.0D, "Three joined players must keep scaling the fight");
        boss.setHealth(boss.getMaxHealth());
    }

    /**
     * Rescues a fighter from a lethal hit: carried to the arrival with half health and its harms cleared, out of the
     * running fight, protected for a moment, and named in the chat of the arena's players only; fire caught before the
     * move is put out on arrival. A held totem saves a fighter instead, who stays in; {@code /kill} is rescued by
     * default and kills with its rescue switched off, also during the protection. The fight goes on with the swimmer.
     */
    private static void rescue(GameTestContext context, ServerLevel level, ArenaSlots slots, ArenaPlacement placement,
            LeviaramEntity boss, TestPlayer swimmer) {
        ArenaEntry entry = slots.entry(boss.getUUID()).orElseThrow();
        Vec3 fighting = swimmer.position();
        Vec3 arrival = Vec3.atBottomCenterOf(placement.arrival());
        TestPlayer victim = context.player(level, fighting);
        TestPlayer elsewhere = context.player(context.level, context.point(1, 1, 1));
        slots.tick(level);
        context.expect(entry.isWindowOpen() && entry.isParticipant(victim.getUUID()),
                "The victim must join the running fight: " + entry.save());
        victim.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
        victim.setSecondsOnFire(5);
        victim.setAirSupply(0);
        victim.getFoodData().setFoodLevel(0);
        swimmer.messages.clear();
        victim.hurt(DamageSource.GENERIC, 1000.0F);
        context.expect(victim.isAlive(), "A lethal hit in an arena must not kill");
        context.near(victim.getHealth(), victim.getMaxHealth() / 2, "A rescued player must have half health");
        context.expect(!victim.hasEffect(MobEffects.POISON) && !victim.isOnFire()
                && victim.getAirSupply() == victim.getMaxAirSupply()
                && victim.getFoodData().getFoodLevel() >= ArenaRescue.MIN_FOOD_LEVEL,
                "A rescue must clear poison, fire, lack of air and hunger: poison " + victim.hasEffect(MobEffects.POISON)
                        + ", fire " + victim.isOnFire() + ", air " + victim.getAirSupply() + ", food "
                        + victim.getFoodData().getFoodLevel());
        context.expect(messageKeys(victim).containsAll(List.of("arena.sheeper.rescue.fight_over",
                "arena.sheeper.rescue.chat.fight_over")) && messageKeys(swimmer).equals(List.of(
                "arena.sheeper.rescue.chat.fight_over")) && elsewhere.messages.isEmpty(),
                "The rescue must tell the victim and the arena's players only: victim " + messageKeys(victim)
                        + ", arena " + messageKeys(swimmer) + ", elsewhere " + elsewhere.messages);
        // Until the move the victim stays where the hit came; lava there sets it on fire anew.
        victim.setSecondsOnFire(15);
        ArenaRescue.completePending(victim);
        context.expect(victim.position().equals(arrival),
                "A rescued player must be carried to the arrival " + arrival + ", is at " + victim.position());
        context.expect(!victim.isOnFire(), "A rescued player set on fire before the move must arrive put out");
        slots.tick(level);
        context.expect(entry.isClosedTo(victim.getUUID()), "A rescued fighter must be out of the running fight");
        victim.invulnerableTime = 0;
        float health = victim.getHealth();
        victim.hurt(DamageSource.GENERIC, 2.0F);
        context.near(victim.getHealth(), health, "A rescued player must take no damage for a moment");

        TestPlayer keeper = context.player(level, fighting);
        slots.tick(level);
        keeper.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        keeper.hurt(DamageSource.GENERIC, 1000.0F);
        ArenaRescue.completePending(keeper);
        slots.tick(level);
        context.expect(keeper.isAlive() && keeper.getOffhandItem().isEmpty() && entry.isParticipant(keeper.getUUID()),
                "A held totem must save a fighter, who stays in the fight: alive " + keeper.isAlive() + ", off hand "
                        + keeper.getOffhandItem() + ", " + entry.save());

        kill(level, keeper);
        ArenaRescue.completePending(keeper);
        context.expect(keeper.isAlive() && keeper.position().equals(arrival),
                "/kill must be rescued by default, player at " + keeper.position());
        context.set(ArenaConfig.RESCUE_KILL_COMMAND_ENABLED, false);
        kill(level, victim);
        context.expect(!victim.isAlive(), "/kill must kill with its rescue switched off, also during the protection");
    }

    private static void kill(ServerLevel level, TestPlayer player) {
        level.getServer().getCommands().performPrefixedCommand(
                level.getServer().createCommandSourceStack().withSuppressedOutput(), "kill " + player.getStringUUID());
    }

    /** Returns the translation keys of the messages the player has received, in order. */
    private static List<String> messageKeys(TestPlayer player) {
        return player.messages.stream().map(Component::getContents).filter(TranslatableContents.class::isInstance)
                .map(contents -> ((TranslatableContents) contents).getKey()).toList();
    }

    /** Returns the key of the warning the player gets before leaving the fight now, or null without one. */
    private static String leaveWarning(TestPlayer player) {
        player.messages.clear();
        // The warning repeats each second; start at a repetition.
        player.tickCount = 0;
        ArenaConfinement.warnBeforeLeaving(player);
        return messageKeys(player).stream().findFirst().orElse(null);
    }

    /**
     * Severs a tail segment, moves the boss a few blocks out of its home zone and lets every fighter leave: it swims
     * back while it recovers, regrows its tail on full recovery and then roams only inside the zone while it
     * waits, where it also recovers from a creative player's hits. Starts the next fight afterwards, so the scene goes on with a running fight.
     */
    private static void home(GameTestContext context, ServerLevel level, ArenaSlots slots, ArenaWaterBody water,
            LeviaramEntity boss, TestPlayer swimmer, Vec3 sheltered) {
        ArenaEntry entry = slots.entry(boss.getUUID()).orElseThrow();
        Vec3 fighting = swimmer.position();
        sever(context, boss, swimmer);
        hit(context, boss, segment(context, boss, boss.getLastAttachedSegment()), swimmer, 0.04F);
        boss.setPos(outsideHome(context, water, boss));
        swimmer.standAt(sheltered);
        slots.tick(level);
        context.expect(entry.stage() == ArenaEntry.Stage.RECOVERING, "Everyone leaving must lock entry again");
        recoverAtHome(context, level, slots, water, boss, entry);
        context.expect(boss.getSeveredSegments() == 0 && boss.getSeverProgress() == 0,
                "Full recovery must regrow the tail and forget the progress on it: " + boss.getSeveredSegments()
                        + " severed, progress " + boss.getSeverProgress());
        TestPlayer creative = context.player(level, fighting);
        creative.setGameMode(GameType.CREATIVE);
        sever(context, boss, creative);
        boss.setNoAi(false);
        for (int tick = 0; tick < HOME_TICKS; tick++) {
            slots.tick(level);
            boss.tick();
            context.expect(boss.isWithinHome(boss.getX(), boss.getZ()), "The waiting boss must stay in its clearing, "
                    + "left it at tick " + tick + " at " + boss.position());
        }
        boss.setNoAi(true);
        context.expect(entry.stage() == ArenaEntry.Stage.WAITING, "The boss must wait without players");
        context.expect(boss.getSeveredSegments() == 0 && boss.getHealth() >= boss.getMaxHealth(),
                "A waiting boss hurt in creative mode must heal and regrow its tail: " + boss.getSeveredSegments()
                        + " severed, health " + boss.getHealth());
        swimmer.standAt(fighting);
        context.expect(slots.startFight(boss.getUUID()), "The waiting boss's fight must start again");
    }

    /**
     * Severs the tail's last segment with a participant's hits: a hit on a front segment hurts without severing, and
     * the hit that reaches the threshold severs without carrying its excess over to the next segment. Every severed
     * segment slows the boss and lengthens its dodge cooldown.
     */
    private static void sever(GameTestContext context, LeviaramEntity boss, TestPlayer swimmer) {
        LeviaramPart last = segment(context, boss, 4);
        hit(context, boss, segment(context, boss, 1), swimmer, 0.08F);
        context.near(boss.getSeverProgress(), 0, "A hit on a front segment must not count toward severing");
        hit(context, boss, last, swimmer, 0.06F);
        context.expect(boss.getSeveredSegments() == 0, "A hit below the threshold must not sever");
        context.near(boss.getSeverProgress(), 0.06D, "A hit on the last segment must count the share it removed");
        hit(context, boss, last, swimmer, 0.06F);
        context.expect(boss.getSeveredSegments() == 1 && boss.getLastAttachedSegment() == 3,
                "Reaching the threshold must sever the last segment: " + boss.getSeveredSegments() + " severed");
        context.near(boss.getSeverProgress(), 0, "The severing hit's excess must not carry over to the next segment");
        boss.tick();
        context.expect(!last.isPickable(), "A severed segment must take no more hits");
        context.near(boss.getSpeedFactor(), 1 - SPEED_LOSS_PERCENT / 100, "A severed segment must slow the boss");
        context.near(boss.getDodgeCooldownSeconds(), DODGE_COOLDOWN + DODGE_COOLDOWN_PER_SEGMENT,
                "A severed segment must lengthen the dodge cooldown");
    }

    /** Returns the tail segment at the index, which must be shown and take hits. */
    static LeviaramPart segment(GameTestContext context, LeviaramEntity boss, int index) {
        LeviaramPart segment = boss.getTailSegments()[index];
        context.expect(segment.isPickable(), "Tail segment " + index + " must take hits, boss at " + boss.position()
                + ", segment at " + segment.position());
        return segment;
    }

    /** Lets the player hit the tail segment for the share of the boss's maximum health; the hit must hurt the boss. */
    static void hit(GameTestContext context, LeviaramEntity boss, LeviaramPart segment, TestPlayer player,
            float share) {
        boss.invulnerableTime = 0;
        float health = boss.getHealth();
        context.expect(segment.hurt(DamageSource.playerAttack(player), share * boss.getMaxHealth())
                && boss.getHealth() < health, "A participant's hit on tail segment " + segment.index()
                        + " must hurt the boss: health " + health + " to " + boss.getHealth());
    }

    /** Finds a water position a few blocks outside the home zone where the boss fits, at its current height. */
    private static Vec3 outsideHome(GameTestContext context, ArenaWaterBody water, LeviaramEntity boss) {
        for (double extra = 4; extra <= 10; extra++) {
            for (int step = 0; step < 16; step++) {
                double angle = step * Math.PI / 8;
                double distance = water.homeRadius() + extra;
                Vec3 position = new Vec3(water.center().x + Math.cos(angle) * distance, boss.getY(),
                        water.center().z + Math.sin(angle) * distance);
                if (water.fits(boss, boss.getBoundingBox().move(position.subtract(boss.position())).deflate(0.01D))) {
                    return position;
                }
            }
        }
        context.expect(false, "The reef must have room for the boss a few blocks outside its clearing");
        return null;
    }

    private static double horizontalDistance(ArenaWaterBody water, Vec3 position) {
        return Math.hypot(position.x - water.center().x, position.z - water.center().z);
    }

    /**
     * Runs arena and boss together while entry is locked: the lock must end only once the boss has healed, is back in
     * its clearing and the lock's minimum time has passed. The boss keeps no AI otherwise, so it stays in place.
     */
    private static void recoverAtHome(GameTestContext context, ServerLevel level, ArenaSlots slots,
            ArenaWaterBody water, LeviaramEntity boss, ArenaEntry entry) {
        boss.setNoAi(false);
        int ticks = 0;
        for (; ticks < RETURN_TICKS && entry.stage() == ArenaEntry.Stage.RECOVERING; ticks++) {
            slots.tick(level);
            boss.tick();
        }
        boss.setNoAi(true);
        context.expect(entry.stage() == ArenaEntry.Stage.WAITING, "The lock must end within " + RETURN_TICKS
                + " ticks; boss at " + horizontalDistance(water, boss.position()) + " blocks from its clearing's "
                + "middle (radius " + water.homeRadius() + "), health " + boss.getHealth() + ": " + entry.save());
        context.expect(boss.getHealth() >= boss.getMaxHealth() && boss.isWithinHome(boss.getX(), boss.getZ())
                && ticks >= ArenaEntry.MIN_LOCK_TICKS, "The lock must end only for a healed boss at home after "
                + ArenaEntry.MIN_LOCK_TICKS + " ticks, ended after " + ticks + " at " + boss.position());
    }

    /** Returns whether the barrier block lets the player through. */
    private static boolean passes(ServerLevel level, BlockPos barrier, TestPlayer player) {
        return level.getBlockState(barrier).getCollisionShape(level, barrier, CollisionContext.of(player)).isEmpty();
    }

    /** The boss stays submerged, so it must reach players at the surface with its shots and keep its bar on them. */
    private static void projectileAboveWater(GameTestContext context, ServerLevel level, ArenaWaterBody water,
            LeviaramEntity boss) {
        Vec3 surface = new Vec3(water.center().x, water.surfaceY() + 1, water.center().z);
        TestPlayer viewer = context.player(level, surface);
        context.expect(boss.getCombatParticipants().contains(viewer), "A player above the water must take part");
        // Disabled shots are retired in flight; the boss itself stays without AI here.
        context.set(WaterSheeperConfig.WATER_PROJECTILE_ENABLED, true);
        WaterProjectile shot = new WaterProjectile(ModEntities.WATER_PROJECTILE.get(), level);
        shot.setOwner(boss);
        shot.setPos(surface.add(0, -2, 0));
        shot.setDeltaMovement(new Vec3(0, 1.5D, 0));
        level.addFreshEntity(shot);
        for (int tick = 0; tick < 5 && !shot.isRemoved(); tick++) {
            shot.tick();
        }
        context.near(viewer.getHealth(), viewer.getMaxHealth() - 4,
                "A shot from the water must hit a player above it, shot at " + shot.position() + ", removed "
                        + shot.isRemoved() + ", player at " + viewer.position() + ", surface " + water.surfaceY());

        viewer.bossPackets.clear();
        ElementalBossCore.updateBossBars(level);
        context.expect(barChanges(viewer).equals(List.of("add BLUE")),
                "A player over the water must see the boss's blue bar");
        // The bar follows the configured distance from the water's edge without the boss ticking.
        Vec3 edge = Vec3.atBottomCenterOf(boss.getArenaCenter()).add(boss.getCombatRadius(), 0, 0);
        viewer.standAt(new Vec3(edge.x + BAR_DISTANCE - 0.5D, water.surfaceY(), edge.z));
        ElementalBossCore.updateBossBars(level);
        context.expect(barChanges(viewer).isEmpty(), "A player within the bar distance must keep the bar");
        viewer.standAt(new Vec3(edge.x + BAR_DISTANCE + 0.5D, water.surfaceY(), edge.z));
        ElementalBossCore.updateBossBars(level);
        context.expect(barChanges(viewer).equals(List.of("remove")),
                "A player beyond the bar distance must lose the bar while the boss does not tick");
    }

    /**
     * Unloads the boss with a severed segment and progress on the next one and loads it again as from its chunk; only
     * the encounter boss may come back, with its tail as it was, and a refused one must leave no bar behind.
     */
    private static LeviaramEntity reload(GameTestContext context, ServerLevel level, ArenaSlots slots,
            ArenaSlots.Reservation reservation, LeviaramEntity boss, TestPlayer swimmer) {
        hit(context, boss, segment(context, boss, 4), swimmer, 0.12F);
        hit(context, boss, segment(context, boss, 3), swimmer, 0.04F);
        boss.setHealth(boss.getMaxHealth() * 0.75F);
        CompoundTag saved = boss.saveWithoutId(new CompoundTag());
        boss.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        LeviaramEntity stranger = ModEntities.LEVIARAM.get().create(level);
        stranger.load(saved);
        stranger.setUUID(UUID.randomUUID());
        level.addLegacyChunkEntities(Stream.of(stranger));
        // Forge calls onAddedToWorld even for a refused chunk entity, so only the level's index tells.
        context.expect(level.getEntity(stranger.getUUID()) == null,
                "A saved boss that is not the arena's encounter boss must be refused");
        barChanges(swimmer);
        ElementalBossCore.updateBossBars(level);
        context.expect(barChanges(swimmer).isEmpty(),
                "A refused boss must not show its bar to players in the arena");
        LeviaramEntity loaded = ModEntities.LEVIARAM.get().create(level);
        loaded.load(saved);
        level.addLegacyChunkEntities(Stream.of(loaded));
        loaded.tick();
        context.expect(level.getEntity(loaded.getUUID()) == loaded && !loaded.isRemoved() && loaded.isCombatReady(),
                "The encounter boss must come back from its chunk: " + slots.encounter(reservation));
        context.near(loaded.getHealth() / loaded.getMaxHealth(), 0.75D, "Reload must keep the boss's health");
        context.expect(loaded.getSeveredSegments() == 1, "Reload must keep the severed segments: "
                + loaded.getSeveredSegments());
        context.near(loaded.getSeverProgress(), 0.04D, "Reload must keep the progress on the last segment");
        return loaded;
    }

    /** Returns which bar packets reached a player since the last call: "add COLOR" or "remove" each. */
    private static List<String> barChanges(TestPlayer player) {
        List<String> changes = new ArrayList<>();
        ClientboundBossEventPacket.Handler handler = new ClientboundBossEventPacket.Handler() {
            @Override
            public void add(UUID id, Component name, float progress, BossEvent.BossBarColor color,
                    BossEvent.BossBarOverlay overlay, boolean darken, boolean music, boolean fog) {
                changes.add("add " + color);
            }

            @Override
            public void remove(UUID id) {
                changes.add("remove");
            }
        };
        player.bossPackets.forEach(packet -> packet.dispatch(handler));
        player.bossPackets.clear();
        return changes;
    }
}
