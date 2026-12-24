package de.codemorra.sheeper.event;

import de.codemorra.sheeper.entity.ElementalBossCore;
import de.codemorra.sheeper.entity.WaterSheeperEntity;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.world.arena.ArenaBosses;
import de.codemorra.sheeper.world.arena.ArenaSlots;
import de.codemorra.sheeper.world.arena.ArenaConfinement;
import de.codemorra.sheeper.world.arena.ArenaRescue;
import de.codemorra.sheeper.world.arena.WaterArenaAir;
import de.codemorra.sheeper.world.arena.ArenaTravel;
import de.codemorra.sheeper.world.arena.SheeperArenas;

import java.util.List;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Handles the arena dimension's weather, pending terrain builds, arena boundaries and the rescue of players. */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SheeperArenaEvents {
    private SheeperArenaEvents() {
    }

    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof Level level && SheeperArenas.DIMENSION.equals(level.dimension())) {
            // Vanilla prepares the initial weather from the overworld even without skylight.
            level.setRainLevel(0);
            level.setThunderLevel(0);
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level) {
            ElementalBossCore.updateBossBars(level);
            if (SheeperArenas.DIMENSION.equals(level.dimension())) {
                ArenaSlots.get(level).tick(level);
            } else if (Level.OVERWORLD.equals(level.dimension())) {
                ArenaTravel.tick(level);
            }
        }
    }

    /** Runs after the player's movement packets of this tick, so a correction follows the reported position. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player) {
            ArenaRescue.catchVoidFall(player);
            ArenaRescue.completePending(player);
            ArenaConfinement.enforce(player);
            ArenaConfinement.returnShutOut(player);
            ArenaConfinement.warnBeforeLeaving(player);
            ArenaConfinement.synchronize(player);
            WaterArenaAir.drown(player);
        }
    }

    /** Cancels every hit on a player within the protection after a rescue. */
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ArenaRescue.isProtected(player, event.getSource())) {
            event.setCanceled(true);
        }
    }

    /** Runs last, on the damage left after armour, absorption and other mods' changes. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && ArenaRescue.onLethalDamage(player, event.getSource(), event.getAmount())) {
            event.setCanceled(true);
        }
    }

    /** Runs first, before grave and inventory mods can act on a death the damage check missed. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ArenaRescue.onDeath(player, event.getSource())) {
            event.setCanceled(true);
        }
    }

    /** Marks the targets of a {@code /kill} about to run, for the rescue's kill switch. */
    @SubscribeEvent
    public static void onCommand(CommandEvent event) {
        var parsed = event.getParseResults();
        var context = parsed.getContext();
        if (event.getException() != null || context.getNodes().isEmpty()
                || !"kill".equals(context.getNodes().get(0).getNode().getName())) {
            return;
        }
        CommandSourceStack source = context.getSource();
        if (!context.getArguments().containsKey("targets")) {
            if (source.getEntity() != null) {
                ArenaRescue.markKillCommandTargets(List.of(source.getEntity()));
            }
            return;
        }
        try {
            ArenaRescue.markKillCommandTargets(
                    EntityArgument.getEntities(context.build(parsed.getReader().getString()), "targets"));
        } catch (CommandSyntaxException failure) {
            // The command resolves its targets again and reports this failure to its source itself.
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onArenaMobDeath(LivingDeathEvent event) {
        var entity = event.getEntity();
        if (entity.level instanceof ServerLevel level && SheeperArenas.DIMENSION.equals(level.dimension())) {
            ArenaSlots slots = ArenaSlots.get(level);
            slots.recordVictory(level, entity.getUUID());
            slots.recordPreRoundDeath(entity.getUUID());
        }
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (event.loadedFromDisk() && SheeperArenas.DIMENSION.equals(level.dimension())
                && isOutlived(ArenaSlots.get(level), event.getEntity())
                || !ArenaBosses.admits(level, event.getEntity(), event.loadedFromDisk())) {
            event.setCanceled(true);
            // Forge still calls onAddedToWorld for a refused chunk entity; marking it removed keeps it out of the
            // loaded bosses.
            event.getEntity().discard();
        }
    }

    /**
     * Returns whether an entity from a saved chunk has already died or been removed: the chunk may be older than the
     * arena data, for example after a crash, or was not loaded when the round of regular mobs ended.
     */
    private static boolean isOutlived(ArenaSlots slots, Entity entity) {
        return slots.isDefeatedBoss(entity.getUUID())
                || entity instanceof WaterSheeperEntity mob && mob.isOfPreRound() && !slots.isInPreRound(mob.getUUID());
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ArenaTravel.onLogin(player);
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (event.isWasDeath() && event.getOriginal() instanceof ServerPlayer original
                && event.getEntity() instanceof ServerPlayer replacement) {
            ArenaTravel.copyVisitOnDeath(original, replacement);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ArenaTravel.onRespawn(player);
        }
    }
}
