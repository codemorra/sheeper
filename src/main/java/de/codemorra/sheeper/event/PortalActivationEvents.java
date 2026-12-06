package de.codemorra.sheeper.event;

import java.util.Locale;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.block.SheeperWoolBlock;
import de.codemorra.sheeper.item.ElementalCoreItem;
import de.codemorra.sheeper.world.arena.PortalActivation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Activates portal frames when a player uses an elemental core on Sheeper wool. */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PortalActivationEvents {
    private PortalActivationEvents() {
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getItemStack().getItem() instanceof ElementalCoreItem)
                || !(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof SheeperWoolBlock)) {
            return;
        }
        // Both sides cancel so the client does not predict a normal use of the wool.
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (event.getEntity() instanceof ServerPlayer player) {
            PortalActivation.Status status = PortalActivation.activate(player, event.getPos(), event.getFace(),
                    event.getItemStack());
            if (status != PortalActivation.Status.ACTIVATED) {
                player.displayClientMessage(Component.translatable(
                        "portal.sheeper.activation." + status.name().toLowerCase(Locale.ROOT)), true);
            }
        }
    }
}
