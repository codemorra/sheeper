package de.codemorra.sheeper.entity;

import java.util.ArrayList;
import java.util.List;

import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.config.SheeperConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;

/**
 * Schedules one eligible special after the default attack's rounds, followed by
 * shared recovery before the next rounds.
 */
final class WaterSpecialAttacks {
    private enum Special {
        NONE, MINES, MAELSTROM, WATER_ORB
    }

    private final LeviaramEntity boss;
    private final WaterMaelstromAttack maelstrom;
    private final WaterMineAttack mines;
    private final WaterOrbAttack orb;
    private int recoveryTicks;
    private Special lastSpecial = Special.NONE;
    private int maelstromCooldown = -1;
    private int mineCooldown;
    private int orbCooldown;

    /**
     * @param boss owner whose default attack and movement are coordinated with
     *             specials
     */
    WaterSpecialAttacks(LeviaramEntity boss) {
        this.boss = boss;
        maelstrom = new WaterMaelstromAttack(boss);
        mines = new WaterMineAttack(boss);
        orb = new WaterOrbAttack(boss);
    }

    /**
     * Advances timers before default target selection. An empty arena aborts
     * active specials and freezes cooldowns until participants return or the fight
     * resets.
     *
     * @param participants  currently eligible arena players
     * @param defaultAttack controller to resume when quiet recovery ends
     */
    void tickTimers(List<ServerPlayer> participants, WaterDefaultAttack defaultAttack) {
        stopDisabledAttacks();
        if (participants.isEmpty()) {
            if (maelstrom.isActive()) {
                finishMaelstrom();
            }
            if (mines.isActive()) {
                finishMines();
            }
            if (orb.isActive()) {
                finishOrb();
            }
            return;
        }
        if (maelstromCooldown < 0) {
            // Unlike other specials, Maelstrom must first earn its cooldown at
            // encounter entry. Brief arena exits pause, rather than restart, it.
            maelstromCooldown = SheeperConfig.secondsToTicks(WaterSheeperConfig.WATER_MAELSTROM_COOLDOWN.get());
        } else if (maelstromCooldown > 0) {
            maelstromCooldown--;
        }
        if (mineCooldown > 0) {
            mineCooldown--;
        }
        if (orbCooldown > 0) {
            orbCooldown--;
        }
        if (recoveryTicks > 0 && --recoveryTicks == 0) {
            defaultAttack.resumeAfterSpecial();
        }
    }

    /** Releases active attacks and their hazards if their config switches are turned off. */
    private void stopDisabledAttacks() {
        if (!WaterSheeperConfig.WATER_MINES_ENABLED.get() && mines.isActive()) {
            finishMines();
        }
        if (!WaterSheeperConfig.WATER_ORB_ENABLED.get() && orb.isActive()) {
            finishOrb();
        }
        if (!WaterSheeperConfig.WATER_MAELSTROM_ENABLED.get()) {
            if (maelstrom.isActive()) {
                finishMaelstrom();
            }
            if (maelstrom.hasExpandingWave()) {
                maelstrom.stop();
            }
        }
    }

    /**
     * Selects uniformly among eligible specials, avoiding repeats if multiple specials are enabled.
     *
     * @param defaultAttack default attack that must have completed its rounds
     */
    void tryStart(WaterDefaultAttack defaultAttack) {
        if (suppressesDefault() || maelstrom.hasExpandingWave() || !defaultAttack.isComplete()) {
            return;
        }
        boolean minesEnabled = WaterSheeperConfig.WATER_MINES_ENABLED.get();
        boolean maelstromEnabled = WaterSheeperConfig.WATER_MAELSTROM_ENABLED.get();
        boolean orbEnabled = WaterSheeperConfig.WATER_ORB_ENABLED.get();
        // Isolating one special for playtesting must still allow later casts after cooldown.
        int enabledCount = (minesEnabled ? 1 : 0) + (maelstromEnabled ? 1 : 0) + (orbEnabled ? 1 : 0);
        Special excluded = enabledCount > 1 ? lastSpecial : Special.NONE;
        boolean minesReady = minesEnabled && excluded != Special.MINES && mineCooldown == 0;
        boolean maelstromReady = maelstromEnabled && excluded != Special.MAELSTROM && maelstromCooldown == 0
                && (!defaultAttack.isClosingOnTarget()
                || defaultAttack.getMeleeTicks() >= SheeperConfig
                        .secondsToTicks(WaterSheeperConfig.WATER_MAELSTROM_MELEE_DELAY.get()));
        var choices = new ArrayList<Special>(3);
        if (minesReady) {
            choices.add(Special.MINES);
        }
        if (maelstromReady) {
            choices.add(Special.MAELSTROM);
        }
        if (orbEnabled && excluded != Special.WATER_ORB && orbCooldown == 0) {
            choices.add(Special.WATER_ORB);
        }
        while (!choices.isEmpty()) {
            switch (choices.remove(boss.getRandom().nextInt(choices.size()))) {
                case MINES -> {
                    mines.start();
                    return;
                }
                case MAELSTROM -> {
                    if (maelstrom.start()) {
                        return;
                    }
                    // A blocked center leaves the other specials eligible this tick.
                    maelstromCooldown = SheeperConfig.secondsToTicks(WaterSheeperConfig.WATER_MAELSTROM_COOLDOWN.get());
                }
                case WATER_ORB -> {
                    // Without room for the orb the other specials stay eligible this tick.
                    if (orb.start()) {
                        return;
                    }
                }
                case NONE -> throw new IllegalStateException("No special attack selected");
            }
        }
    }

    /**
     * Advances the active special and its visual effects after movement.
     */
    void tickAttack() {
        if (boss.isInBubbleForm()) {
            maelstrom.tickEffects();
            return;
        }
        if (maelstrom.isActive() && !maelstrom.tick()) {
            finishMaelstrom();
        }
        if (mines.isActive()) {
            if (boss.getTarget() instanceof ServerPlayer) {
                mines.tick(boss.getCombatParticipants());
                if (!mines.isActive()) {
                    finishMines();
                }
            } else {
                finishMines();
            }
        }
        if (orb.isActive() && !orb.tick(boss.getCombatParticipants())) {
            finishOrb();
        }
        maelstrom.tickEffects();
    }

    /** @return whether a dodge can run without interrupting Maelstrom or the water orb */
    boolean allowsProjectileDodge() {
        return !maelstrom.isActive() && !maelstrom.hasExpandingWave() && !orb.isActive();
    }

    /**
     * @return whether Maelstrom owns navigation, including its vulnerable recovery
     */
    boolean isMaelstromActive() {
        return maelstrom.isActive();
    }

    /** @return whether the boss is on its way to the center for Maelstrom */
    boolean isMaelstromApproaching() {
        return maelstrom.isApproaching();
    }

    /** Releases preparation and immunity when a blocked bubble route must be abandoned. */
    void cancelMaelstromApproach() {
        if (maelstrom.isApproaching()) {
            finishMaelstrom();
        }
    }

    /** Mines pause ordinary firing while allowing the boss to reorient and swim. */
    boolean isMineAttackActive() {
        return mines.isActive();
    }

    /** @return whether the boss sinks for the water orb or holds it, without its recovery */
    boolean isOrbActive() {
        return orb.isActive();
    }

    /** @return whether Maelstrom still grants immunity before its impact */
    boolean isMaelstromImmune() {
        return maelstrom.isImmune();
    }

    /**
     * @return whether ordinary movement must be suppressed during a stationary
     *         special
     */
    boolean locksMovement() {
        return maelstrom.isStationary() || orb.isStationary();
    }

    /** @return whether the default attack's rounds must pause */
    boolean suppressesDefault() {
        return maelstrom.isActive() || mines.isActive() || orb.isActive() || recoveryTicks > 0;
    }

    private void finishMaelstrom() {
        boolean impacted = maelstrom.hasImpacted();
        maelstrom.finish();
        maelstromCooldown = SheeperConfig.secondsToTicks(WaterSheeperConfig.WATER_MAELSTROM_COOLDOWN.get());
        lastSpecial = Special.MAELSTROM;
        // A successful impact already included recovery within the attack itself.
        recoveryTicks = impacted ? 1 : SheeperConfig.secondsToTicks(WaterSheeperConfig.WATER_MAELSTROM_RECOVERY.get());
    }

    private void beginRecovery(Special completed, double seconds) {
        lastSpecial = completed;
        recoveryTicks = SheeperConfig.secondsToTicks(seconds);
    }

    private void finishMines() {
        mines.clear();
        mineCooldown = mines.cooldown();
        beginRecovery(Special.MINES, WaterSheeperConfig.WATER_MINES_RECOVERY.get());
    }

    private void finishOrb() {
        orb.stop();
        orbCooldown = SheeperConfig.secondsToTicks(WaterSheeperConfig.WATER_ORB_COOLDOWN.get());
        beginRecovery(Special.WATER_ORB, WaterSheeperConfig.WATER_ORB_RECOVERY.get());
    }

    /**
     * Resets specials after full recovery, including Maelstrom's initial cooldown.
     */
    void reset() {
        recoveryTicks = 0;
        lastSpecial = Special.NONE;
        maelstrom.stop();
        maelstromCooldown = -1;
        mines.clear();
        mineCooldown = 0;
        orb.stop();
        orbCooldown = 0;
    }

    /** @return active specials and independent recovery/cooldown timers */
    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("RecoveryTicks", recoveryTicks);
        tag.putInt("LastSpecial", lastSpecial.ordinal());
        tag.putInt("MaelstromCooldown", maelstromCooldown);
        tag.put("Maelstrom", maelstrom.save());
        tag.putInt("MineCooldown", mineCooldown);
        tag.put("Mines", mines.save());
        tag.putInt("OrbCooldown", orbCooldown);
        tag.put("Orb", orb.save());
        return tag;
    }

    /**
     * @param tag saved special state; absent Maelstrom data retains its initial
     *            cooldown
     */
    void load(CompoundTag tag) {
        reset();
        recoveryTicks = Mth.clamp(tag.getInt("RecoveryTicks"), 0, 100);
        int savedSpecial = tag.getInt("LastSpecial");
        if (savedSpecial >= 0 && savedSpecial < Special.values().length) {
            lastSpecial = Special.values()[savedSpecial];
        }
        maelstromCooldown = tag.contains("MaelstromCooldown")
                ? Mth.clamp(tag.getInt("MaelstromCooldown"), -1, 6000)
                : -1;
        maelstrom.load(tag.getCompound("Maelstrom"));
        mineCooldown = Mth.clamp(tag.getInt("MineCooldown"), 0, 2400);
        orbCooldown = Mth.clamp(tag.getInt("OrbCooldown"), 0, 6000);
        // Malformed or old state must never resume two specials together.
        if (!maelstrom.isActive()) {
            mines.load(tag.getCompound("Mines"));
            if (!mines.isActive()) {
                orb.load(tag.getCompound("Orb"));
            }
        }
    }
}
