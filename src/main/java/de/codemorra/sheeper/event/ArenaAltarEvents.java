package de.codemorra.sheeper.event;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.menu.ArenaAltarMenu;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Returns the core of a player who logs out at an arena altar to the inventory. */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ArenaAltarEvents {
    private ArenaAltarEvents() {
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        // Vanilla closes open menus only after saving the leaving player, and then drops their items; closing it here
        // first puts the core back into the inventory that is saved.
        if (event.getEntity() instanceof ServerPlayer player && player.containerMenu instanceof ArenaAltarMenu) {
            player.doCloseContainer();
        }
    }
}
