package de.codemorra.sheeper.event;

import de.codemorra.sheeper.entity.ElementalSheeperEntity;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.world.arena.ArenaBosses;
import de.codemorra.sheeper.world.arena.ArenaSlots;
import de.codemorra.sheeper.world.arena.ArenaConfinement;
import de.codemorra.sheeper.world.arena.WaterArenaAir;
import de.codemorra.sheeper.world.arena.ArenaTravel;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Handles the arena dimension's weather, pending terrain builds and lava arena boundaries. */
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
            ElementalSheeperEntity.updateBossBars(level);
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
            ArenaConfinement.enforce(player);
            ArenaConfinement.returnShutOut(player);
            ArenaConfinement.warnBeforeLeaving(player);
            ArenaConfinement.synchronize(player);
            WaterArenaAir.drown(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBossDeath(LivingDeathEvent event) {
        var entity = event.getEntity();
        if (entity.level instanceof ServerLevel level && SheeperArenas.DIMENSION.equals(level.dimension())) {
            ArenaSlots.get(level).recordVictory(level, entity.getUUID());
        }
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (event.loadedFromDisk() && SheeperArenas.DIMENSION.equals(level.dimension())
                && ArenaSlots.get(level).isDefeatedBoss(event.getEntity().getUUID())
                || !ArenaBosses.admits(level, event.getEntity(), event.loadedFromDisk())) {
            event.setCanceled(true);
            // Forge still calls onAddedToWorld for a refused chunk entity; marking it removed keeps it out of the
            // loaded bosses.
            event.getEntity().discard();
        }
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
