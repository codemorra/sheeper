package de.codemorra.sheeper.entity;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.config.SheeperConfig;
import de.codemorra.sheeper.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Runs the default phase between two specials: rounds of several projectiles at one target, a short pause, a beam at
 * another one if possible, and a pause. Each attack starts only at a player it can see outside close range; without one
 * the boss looks for a clear line for a limited time, after which the round counts as done. The boss keeps swimming
 * throughout.
 */
final class WaterDefaultAttack {
    private static final int CHARGE_FADE_TICKS = 10;
    /** How much nearer another player must be to replace the one the boss approaches while nobody can be attacked. */
    private static final double APPROACH_SWITCH_MARGIN = 2;
    private static final int MAX_MELEE_TICKS = 600;

    private enum Phase {
        ENTRY, SEEK_SHOT, SHOTS, SHOT_PAUSE, SEEK_BEAM, BEAM, PAUSE, COMPLETE
    }

    private final LeviaramEntity boss;
    private final WaterBeamAttack beam;
    /** The player the boss moves around, looks at and, during an attack, aims at. */
    @Nullable
    private UUID targetId;
    /** The player the last attack was started at, whom the beam avoids if it has a choice. */
    @Nullable
    private UUID attackedId;
    private Phase phase = Phase.ENTRY;
    private boolean closingOnTarget;
    private int meleeTicks;
    /** Ticks left of the entry delay, the pause after the projectiles or the pause after a round. */
    private int phaseTicks = entryDelayTicks();
    private int roundsLeft;
    private int shotsLeft;
    private int shotTicks;
    /** Whether the arm draws back for the next shot; not saved, a loaded boss draws back again. */
    private boolean drawing;
    /** Whether the last movement of the arm was a throw. */
    private boolean thrown;
    /** Ticks for which no attack or due shot has found a target it can hit. */
    private int searchTicks;

    /** @param boss owner whose navigation and default attacks share a target */
    WaterDefaultAttack(LeviaramEntity boss) {
        this.boss = boss;
        beam = new WaterBeamAttack(boss);
    }

    /**
     * Advances the rounds before navigation and chooses the target of an attack that is about to start. An empty arena
     * ends a running beam and freezes the rounds.
     *
     * @param participants currently eligible arena players
     * @param advanceCycle whether specials, their recovery and relocations let the rounds advance
     * @return shared movement and attack target, or {@code null} for an empty arena
     */
    @Nullable
    ServerPlayer tickTarget(List<ServerPlayer> participants, boolean advanceCycle) {
        if (!isBeamActive()) {
            boss.setBeamCharge(Mth.approach(boss.getBeamCharge(1), 0, 1.0F / CHARGE_FADE_TICKS));
        }
        if (participants.isEmpty()) {
            if (isBeamActive()) {
                finishRound();
            }
            stopThrowing();
            boss.clearStance();
            closingOnTarget = false;
            meleeTicks = 0;
            return null;
        }
        if (advanceCycle) {
            advance(participants);
        } else {
            // An evasion breaks the throw off.
            stopThrowing();
        }
        if (!advanceCycle || phase != Phase.SHOTS && !isBeamActive()) {
            boss.clearStance();
        }
        ServerPlayer target = findTarget(participants);
        if (target == null) {
            target = random(participants);
            targetId = target.getUUID();
        }
        updateCloseRange(target);
        if (closingOnTarget) {
            meleeTicks = Math.min(MAX_MELEE_TICKS, meleeTicks + 1);
        }
        return target;
    }

    private void advance(List<ServerPlayer> participants) {
        switch (phase) {
            case ENTRY -> {
                if (--phaseTicks <= 0) {
                    startRounds();
                }
            }
            case PAUSE -> {
                if (--phaseTicks <= 0) {
                    if (roundsLeft > 0) {
                        beginRound();
                    } else {
                        phase = Phase.COMPLETE;
                    }
                }
            }
            case SHOT_PAUSE -> {
                if (--phaseTicks <= 0) {
                    phase = Phase.SEEK_BEAM;
                }
            }
            case SHOTS -> {
                if (findTarget(participants) == null) {
                    // The remaining shots go to another player.
                    phase = Phase.SEEK_SHOT;
                }
            }
            case BEAM -> {
                if (findTarget(participants) == null) {
                    // The beam turns gradually to another player, preferably one it can hit.
                    List<ServerPlayer> attackable = attackable(participants);
                    targetId = random(attackable.isEmpty() ? participants : attackable).getUUID();
                    attackedId = targetId;
                }
            }
            case SEEK_SHOT, SEEK_BEAM, COMPLETE -> {
                // The search runs below; the scheduler chooses a special or adds a round.
            }
        }
        // Switched-off attacks are left out of the round.
        if ((phase == Phase.SEEK_SHOT || phase == Phase.SHOTS)
                && !WaterSheeperConfig.WATER_PROJECTILE_ENABLED.get()) {
            phase = Phase.SEEK_BEAM;
        }
        if ((phase == Phase.SHOT_PAUSE || phase == Phase.SEEK_BEAM || phase == Phase.BEAM)
                && !WaterSheeperConfig.WATER_BEAM_ENABLED.get()) {
            // The round's own pause follows, so the projectiles need none.
            finishRound();
        }
        if (isSeekingTarget()) {
            seekTarget(participants);
        }
    }

    /** Starts the pending attack at a player it can hit, or approaches one until the search limit ends the round. */
    private void seekTarget(List<ServerPlayer> participants) {
        if (phase == Phase.SEEK_BEAM && boss.getStrikeTargetId() != LeviaramEntity.NO_STRIKE) {
            // The strike's end frees the trident.
            return;
        }
        List<ServerPlayer> attackable = attackable(participants);
        if (attackable.isEmpty()) {
            if (searchTicks++ >= searchLimitTicks()) {
                finishRound();
            } else {
                approachNearest(participants);
            }
            return;
        }
        if (phase == Phase.SEEK_BEAM) {
            List<ServerPlayer> others = attackable.stream()
                    .filter(player -> !player.getUUID().equals(attackedId)).toList();
            if (!others.isEmpty()) {
                attackable = others;
            }
        }
        targetId = random(attackable).getUUID();
        attackedId = targetId;
        searchTicks = 0;
        if (phase == Phase.SEEK_SHOT) {
            phase = Phase.SHOTS;
            stopThrowing();
        } else {
            phase = Phase.BEAM;
            beam.start();
        }
    }

    /** Follows the nearest player, but does not swap between players at about the same distance. */
    private void approachNearest(List<ServerPlayer> participants) {
        ServerPlayer nearest = participants.stream().min(Comparator.comparingDouble(this::distanceTo)).orElseThrow();
        ServerPlayer current = findTarget(participants);
        if (current == null || isInCloseRange(nearest) && !isInCloseRange(current)
                || distanceTo(nearest) + APPROACH_SWITCH_MARGIN < distanceTo(current)) {
            targetId = nearest.getUUID();
        }
    }

    /** Returns the players the pending or running attack can hit: visible from its origin and not in close range. */
    private List<ServerPlayer> attackable(List<ServerPlayer> participants) {
        return participants.stream()
                .filter(player -> !isInCloseRange(player) && boss.hasAttackSightFrom(boss.position(), player))
                .toList();
    }

    private void stopThrowing() {
        drawing = false;
        thrown = false;
    }

    private void startRounds() {
        roundsLeft = sample(WaterSheeperConfig.WATER_ROUNDS_MIN, WaterSheeperConfig.WATER_ROUNDS_MAX);
        beginRound();
    }

    private void beginRound() {
        phase = Phase.SEEK_SHOT;
        shotsLeft = sample(WaterSheeperConfig.WATER_PROJECTILE_SHOTS_MIN,
                WaterSheeperConfig.WATER_PROJECTILE_SHOTS_MAX);
        searchTicks = 0;
    }

    /** Ends the round at any point, a running beam included, and begins the pause after it. */
    private void finishRound() {
        beam.stop();
        roundsLeft = Math.max(0, roundsLeft - 1);
        searchTicks = 0;
        phase = Phase.PAUSE;
        phaseTicks = SheeperConfig.secondsToTicks(WaterSheeperConfig.WATER_BEAM_RECOVERY.get());
    }

    /** @return whether all rounds are done and the next special may start */
    boolean isComplete() {
        return phase == Phase.COMPLETE;
    }

    /** Adds one round before the next special check, for when no special is ready. */
    void addRound() {
        roundsLeft = 1;
        beginRound();
    }

    /** Starts fresh rounds without the entry delay once a special and its recovery are over. */
    void resumeAfterSpecial() {
        startRounds();
    }

    /** @return whether the beam warns or fires, which slows the boss and occupies its trident */
    boolean isBeamActive() {
        return phase == Phase.BEAM;
    }

    /** @return whether the pending or running attack is the beam rather than projectiles */
    boolean usesBeamOrigin() {
        return phase == Phase.SEEK_BEAM || phase == Phase.BEAM;
    }

    /** @return the gradually tracked world position a running beam aims at */
    Vec3 getBeamAimPosition() {
        return beam.getAimPosition();
    }

    private boolean isSeekingTarget() {
        return phase == Phase.SEEK_SHOT || phase == Phase.SEEK_BEAM;
    }

    /** @return whether navigation should look for a position with a clear line to the target */
    boolean isSeekingSight() {
        return !closingOnTarget && (isSeekingTarget() || phase == Phase.SHOTS && !drawing && searchTicks > 0);
    }

    @Nullable
    private ServerPlayer findTarget(List<ServerPlayer> participants) {
        return participants.stream().filter(player -> player.getUUID().equals(targetId)).findFirst().orElse(null);
    }

    private ServerPlayer random(List<ServerPlayer> players) {
        return players.get(boss.getRandom().nextInt(players.size()));
    }

    /** Samples a count between two configured bounds; a maximum below the minimum uses the minimum. */
    private int sample(ForgeConfigSpec.IntValue minimum, ForgeConfigSpec.IntValue maximum) {
        return minimum.get() + boss.getRandom().nextInt(Math.max(0, maximum.get() - minimum.get()) + 1);
    }

    private double distanceTo(ServerPlayer player) {
        return boss.getBoundingBox().getCenter().distanceTo(player.getBoundingBox().getCenter());
    }

    private boolean isInCloseRange(ServerPlayer player) {
        return distanceTo(player) <= WaterSheeperConfig.WATER_CLOSE_RANGE_DISTANCE.get();
    }

    /**
     * Uses one body-center distance for entering and leaving melee mode. Only
     * the selected target triggers the approach; proximity defense still checks
     * every nearby participant independently.
     *
     * @param target current shared movement and attack target
     */
    private void updateCloseRange(ServerPlayer target) {
        closingOnTarget = isInCloseRange(target);
        if (!closingOnTarget) {
            meleeTicks = 0;
        }
    }

    /**
     * @return continuous melee-mode ticks; switching to another nearby target does
     *         not interrupt the mode
     */
    int getMeleeTicks() {
        return meleeTicks;
    }

    /**
     * @return whether projectiles are suppressed while the boss approaches its
     *         target
     */
    boolean isClosingOnTarget() {
        return closingOnTarget;
    }

    /** Winds up and throws due shots and advances a running beam, after movement. */
    void tickAttack() {
        if (!(boss.getTarget() instanceof ServerPlayer target)) {
            return;
        }
        // Recheck after movement so entering close range cannot produce one final shot.
        updateCloseRange(target);
        if (shotTicks > 0) {
            shotTicks--;
        }
        if (phase == Phase.SHOTS) {
            tickShots(target);
        } else if (phase == Phase.BEAM && !beam.tick(target)) {
            finishRound();
        }
    }

    /**
     * Warns of each shot by drawing the arm back within the shot interval, then throws. A target that hides or comes
     * close breaks the throw off; the shot then waits, but no longer than the search limit.
     */
    private void tickShots(ServerPlayer target) {
        int interval = Math.max(1, SheeperConfig.secondsToTicks(WaterSheeperConfig.WATER_PROJECTILE_INTERVAL.get()));
        int drawTicks = Math.min(LeviaramPosture.DRAW_TICKS, interval);
        boolean canHit = (drawing || shotTicks <= drawTicks) && !closingOnTarget
                && boss.hasAttackSightFrom(boss.position(), target);
        if (drawing) {
            searchTicks++;
            if (!canHit) {
                drawing = false;
            } else if (shotTicks == 0) {
                drawing = false;
                if (throwAt(target)) {
                    thrown = true;
                    shotTicks = interval;
                    searchTicks = 0;
                    if (--shotsLeft <= 0) {
                        phase = Phase.SHOT_PAUSE;
                        phaseTicks = SheeperConfig.secondsToTicks(
                                WaterSheeperConfig.WATER_PROJECTILE_RECOVERY.get());
                    }
                }
            }
        }
        if (phase == Phase.SHOTS && !drawing && shotTicks <= drawTicks) {
            if (canHit && searchTicks <= searchLimitTicks()) {
                drawing = true;
                thrown = false;
                shotTicks = drawTicks;
            } else if (searchTicks++ >= searchLimitTicks()) {
                // The time is used up, so the beam only starts if another player can be hit right away.
                phase = Phase.SEEK_BEAM;
            }
        }
        LeviaramPosture.Stance stance = drawing ? LeviaramPosture.Stance.DRAW
                : thrown ? LeviaramPosture.Stance.THROW : LeviaramPosture.Stance.READY;
        boss.setStance(stance, target.getEyePosition());
    }

    /**
     * Releases the projectile from the left hand at the target's current position.
     *
     * @return whether it was thrown; not from a hand behind terrain
     */
    private boolean throwAt(ServerPlayer target) {
        Vec3 hand = boss.getLeftHand(1);
        Vec3 eyes = target.getEyePosition();
        if (!boss.isInFrontOfTerrain(hand) || !boss.hasClearLine(hand, eyes)) {
            return false;
        }
        WaterProjectile projectile = new WaterProjectile(ModEntities.WATER_PROJECTILE.get(), boss.level);
        projectile.setOwner(boss);
        projectile.setPos(hand.subtract(0, projectile.getBbHeight() / 2, 0));
        projectile.setDeltaMovement(eyes.subtract(projectile.position()).normalize()
                .scale(WaterSheeperConfig.WATER_PROJECTILE_SPEED_PER_SECOND.get() / 20.0D));
        if (!boss.level.addFreshEntity(projectile)) {
            return false;
        }
        boss.level.playSound(null, projectile.getX(), projectile.getY(), projectile.getZ(),
                SoundEvents.DOLPHIN_SPLASH, SoundSource.HOSTILE, 0.4F, 1.4F + boss.getRandom().nextFloat() * 0.2F);
        return true;
    }

    /** Restores the entry delay after the arena encounter has fully recovered. */
    void reset() {
        beam.stop();
        boss.setBeamCharge(0);
        boss.clearStance();
        stopThrowing();
        targetId = null;
        attackedId = null;
        phase = Phase.ENTRY;
        closingOnTarget = false;
        meleeTicks = 0;
        phaseTicks = entryDelayTicks();
        roundsLeft = 0;
        shotsLeft = 0;
        shotTicks = 0;
        searchTicks = 0;
    }

    /**
     * @return round progress, targets, remaining timers and the beam, independent of world time while unloaded
     */
    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        if (targetId != null) {
            tag.putUUID("Target", targetId);
        }
        if (attackedId != null) {
            tag.putUUID("AttackedTarget", attackedId);
        }
        tag.putString("Phase", phase.name());
        tag.putBoolean("ClosingOnTarget", closingOnTarget);
        tag.putInt("MeleeTicks", meleeTicks);
        tag.putInt("PhaseTicks", phaseTicks);
        tag.putInt("RoundsLeft", roundsLeft);
        tag.putInt("ShotsLeft", shotsLeft);
        tag.putInt("ShotTicks", shotTicks);
        tag.putInt("SearchTicks", searchTicks);
        tag.put("Beam", beam.save());
        return tag;
    }

    /**
     * Restores saved rounds; bosses without this data start with the entry delay.
     *
     * @param tag saved default attack state
     */
    void load(CompoundTag tag) {
        reset();
        Phase saved = null;
        for (Phase candidate : Phase.values()) {
            if (candidate.name().equals(tag.getString("Phase"))) {
                saved = candidate;
            }
        }
        if (saved == null) {
            return;
        }
        phase = saved;
        targetId = tag.hasUUID("Target") ? tag.getUUID("Target") : null;
        attackedId = tag.hasUUID("AttackedTarget") ? tag.getUUID("AttackedTarget") : null;
        closingOnTarget = tag.getBoolean("ClosingOnTarget");
        meleeTicks = closingOnTarget ? Mth.clamp(tag.getInt("MeleeTicks"), 0, MAX_MELEE_TICKS) : 0;
        phaseTicks = Mth.clamp(tag.getInt("PhaseTicks"), 0, 200);
        roundsLeft = Mth.clamp(tag.getInt("RoundsLeft"), 0, 10);
        shotsLeft = Mth.clamp(tag.getInt("ShotsLeft"), 0, 30);
        shotTicks = Mth.clamp(tag.getInt("ShotTicks"), 0, 200);
        searchTicks = Mth.clamp(tag.getInt("SearchTicks"), 0, 1200);
        beam.load(tag.getCompound("Beam"));
    }

    private static int searchLimitTicks() {
        return SheeperConfig.secondsToTicks(WaterSheeperConfig.WATER_TARGET_SEARCH.get());
    }

    private static int entryDelayTicks() {
        return SheeperConfig.secondsToTicks(WaterSheeperConfig.WATER_COMBAT_ENTRY_DELAY.get());
    }
}
