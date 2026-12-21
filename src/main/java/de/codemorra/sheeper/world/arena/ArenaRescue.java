package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import de.codemorra.sheeper.config.ArenaConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.scores.Team;

/**
 * Rescue instead of death: a player in the arena dimension never dies there. A lethal hit is cancelled, the player is
 * restored and protected at once and moved to the arrival in front of the arena's return portal at the end of their
 * tick. Leaving the fight area that way shuts them out of a running fight through the entry rules ({@link ArenaEntry}).
 * A vanilla Totem of Undying that would save the player takes priority.
 */
public final class ArenaRescue {
    /** All damage to a rescued player is cancelled this long. */
    static final int PROTECTION_TICKS = 3 * 20;
    /** Starvation must not kill a rescued player again at once. */
    static final int MIN_FOOD_LEVEL = 6;
    /** The cause of a fall into the void below an arena, named in the rescue's death message. */
    public static final DamageSource VOID = new DamageSource("sheeper.void").bypassArmor().bypassInvul();

    // Server thread only: game time until which a rescued player takes no damage, and players still to be moved.
    private static final Map<ServerPlayer, Long> PROTECTED_UNTIL = new WeakHashMap<>();
    // A null reservation sends the player back to the Overworld.
    private static final Map<ServerPlayer, ArenaSlots.Reservation> PENDING = new WeakHashMap<>();
    // Server thread only: the server tick in which /kill named a player as its target.
    private static final Map<ServerPlayer, Integer> KILL_COMMAND_TARGETS = new WeakHashMap<>();

    private ArenaRescue() {
    }

    /**
     * Returns whether all damage to the player is cancelled: they were rescued within the last
     * {@link #PROTECTION_TICKS}.
     */
    public static boolean isProtected(ServerPlayer player, DamageSource source) {
        Long until = PROTECTED_UNTIL.get(player);
        return until != null && player.getLevel().getGameTime() < until && mayRescue(player, source);
    }

    /**
     * Marks the targets of a {@code /kill} that is about to run, so its hit can be told from other void damage. The
     * command deals it in the same server tick.
     */
    public static void markKillCommandTargets(Collection<? extends Entity> targets) {
        for (Entity target : targets) {
            if (target instanceof ServerPlayer player) {
                KILL_COMMAND_TARGETS.put(player, player.getServer().getTickCount());
            }
        }
    }

    /**
     * Rescues a player whose final damage, after armour and absorption, would kill them in the arena dimension.
     *
     * @param amount the damage about to be subtracted from health
     * @return whether the player has been rescued, so the damage must be cancelled
     */
    public static boolean onLethalDamage(ServerPlayer player, DamageSource source, float amount) {
        if (!inArenas(player) || amount < player.getHealth() || totemSaves(player, source)
                || !mayRescue(player, source)) {
            return false;
        }
        // Vanilla records a hit only once it lowers health; recorded here, the death message knows the final hit.
        player.getCombatTracker().recordDamage(source, player.getHealth(), amount);
        rescue(player);
        return true;
    }

    /**
     * Rescues a player whose feet have fallen below the arena dimension's bottom, long before vanilla's void damage.
     * Creative players are left to the damage check, so they may fly below an arena; spectators take no damage.
     */
    public static void catchVoidFall(ServerPlayer player) {
        if (!inArenas(player) || !player.isAlive() || player.isCreative() || player.isSpectator()
                || player.getY() >= player.getLevel().getMinBuildHeight() || PENDING.containsKey(player)
                || !mayRescue(player, VOID)) {
            return;
        }
        player.getCombatTracker().recordDamage(VOID, player.getHealth(), player.getHealth());
        rescue(player);
    }

    /**
     * Rescues a player dying in the arena dimension whose death bypassed the damage check.
     *
     * @return whether the player has been rescued, so the death must be cancelled
     */
    public static boolean onDeath(ServerPlayer player, DamageSource source) {
        if (!inArenas(player) || !mayRescue(player, source)) {
            return false;
        }
        rescue(player);
        return true;
    }

    /**
     * Moves a rescued player to the portal room. Called at the end of the player's tick, after vanilla has applied the
     * cancelled hit's knockback, so the move clears it instead of carrying the player on into the return portal. Clears
     * the harms again after the move: until then the player stayed where the hit came, and lava, for example, set
     * them on fire anew.
     */
    public static void completePending(ServerPlayer player) {
        if (!PENDING.containsKey(player)) {
            return;
        }
        ArenaSlots.Reservation reservation = PENDING.remove(player);
        if (!inArenas(player)) {
            return;
        }
        ArenaPlacement placement = reservation == null ? null
                : ArenaSlots.get(player.getLevel()).readyPlacement(reservation).orElse(null);
        if (placement == null || !ArenaTravel.toArrival(player, placement, reservation)) {
            ArenaTravel.leave(player);
        }
        clearHarms(player);
    }

    private static void rescue(ServerPlayer player) {
        ArenaSlots slots = ArenaSlots.get(player.getLevel());
        ArenaSlots.Reservation reservation = slots.reservationAround(player.blockPosition()).orElse(null);
        // Taken before the move: leaving the fight area ends a participant's part in the running fight.
        boolean fighting = reservation != null && slots.entry(reservation)
                .filter(entry -> entry.isParticipant(player.getUUID())).isPresent();
        announce(player, slots, reservation, fighting);
        player.setHealth(player.getMaxHealth() / 2);
        clearHarms(player);
        PROTECTED_UNTIL.put(player, player.getLevel().getGameTime() + PROTECTION_TICKS);
        PENDING.put(player, reservation);
        player.displayClientMessage(Component.translatable("arena.sheeper.rescue." + (fighting ? "fight_over" : "safe")),
                true);
    }

    /** Removes harmful effects, fire, frost, fall distance, lack of air and starvation. */
    private static void clearHarms(ServerPlayer player) {
        for (MobEffectInstance effect : new ArrayList<>(player.getActiveEffects())) {
            if (effect.getEffect().getCategory() == MobEffectCategory.HARMFUL) {
                player.removeEffect(effect.getEffect());
            }
        }
        player.clearFire();
        player.resetFallDistance();
        player.setTicksFrozen(0);
        player.setAirSupply(player.getMaxAirSupply());
        var food = player.getFoodData();
        food.setFoodLevel(Math.max(food.getFoodLevel(), MIN_FOOD_LEVEL));
    }

    /**
     * Tells the rescued player and everyone else in the same arena, portal room included, the vanilla death message
     * of the hit with the rescue added. Follows the {@code showDeathMessages} game rule and the death message
     * visibility of the player's team as vanilla does, but always tells the rescued player.
     */
    private static void announce(ServerPlayer player, ArenaSlots slots, @Nullable ArenaSlots.Reservation reservation,
            boolean fighting) {
        if (!player.getLevel().getGameRules().getBoolean(GameRules.RULE_SHOWDEATHMESSAGES)) {
            return;
        }
        Component message = Component.translatable("arena.sheeper.rescue.chat." + (fighting ? "fight_over" : "safe"),
                player.getCombatTracker().getDeathMessage());
        player.sendSystemMessage(message);
        if (reservation == null) {
            return;
        }
        Team team = player.getTeam();
        Team.Visibility visibility = team == null ? Team.Visibility.ALWAYS : team.getDeathMessageVisibility();
        for (ServerPlayer other : player.getLevel().players()) {
            boolean teammate = team != null && other.getTeam() == team;
            boolean visible = switch (visibility) {
                case ALWAYS -> true;
                case NEVER -> false;
                case HIDE_FOR_OTHER_TEAMS -> teammate;
                case HIDE_FOR_OWN_TEAM -> !teammate;
            };
            if (other != player && visible && slots.reservationAround(other.blockPosition())
                    .filter(reservation::equals).isPresent()) {
                other.sendSystemMessage(message);
            }
        }
    }

    /**
     * Returns whether the rescue switches allow rescuing the player from this source: hardcore worlds only with
     * {@code arena.rescue.hardcoreEnabled}, a {@code /kill} only with {@code arena.rescue.killCommandEnabled}.
     */
    private static boolean mayRescue(ServerPlayer player, DamageSource source) {
        if (player.getServer().isHardcore() && !ArenaConfig.RESCUE_HARDCORE_ENABLED.get()) {
            return false;
        }
        Integer marked = KILL_COMMAND_TARGETS.get(player);
        boolean killCommand = source == DamageSource.OUT_OF_WORLD && marked != null
                && marked == player.getServer().getTickCount();
        return !killCommand || ArenaConfig.RESCUE_KILL_COMMAND_ENABLED.get();
    }

    /** Vanilla uses a held totem unless the damage bypasses invulnerability, as the void and {@code /kill} do. */
    private static boolean totemSaves(ServerPlayer player, DamageSource source) {
        return !source.isBypassInvul() && (player.getMainHandItem().is(Items.TOTEM_OF_UNDYING)
                || player.getOffhandItem().is(Items.TOTEM_OF_UNDYING));
    }

    private static boolean inArenas(ServerPlayer player) {
        return SheeperArenas.DIMENSION.equals(player.getLevel().dimension());
    }
}
