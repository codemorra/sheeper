package de.codemorra.sheeper.client;

import org.lwjgl.glfw.GLFW;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.item.ElementalCoreItem;
import de.codemorra.sheeper.world.arena.ArenaCode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Copies the arena code of the configured core under the mouse in an inventory to the clipboard with Ctrl+C. */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class CoreCodeCopy {
    private CoreCodeCopy() {
    }

    @SubscribeEvent
    public static void onKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        // Shift may be held as well, since it shows the code in the tooltip.
        if (event.getKeyCode() != GLFW.GLFW_KEY_C || !Screen.hasControlDown() || Screen.hasAltDown()
                || !(event.getScreen() instanceof AbstractContainerScreen<?> screen)) {
            return;
        }
        Slot slot = screen.getSlotUnderMouse();
        ItemStack stack = slot == null ? ItemStack.EMPTY : slot.getItem();
        if (!(stack.getItem() instanceof ElementalCoreItem)) {
            return;
        }
        ArenaCode code = ElementalCoreItem.arenaCode(stack).map(ArenaCode.Result::code).orElse(null);
        if (code == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.keyboardHandler.setClipboard(code.text());
        SystemToast.addOrUpdate(minecraft.getToasts(), SystemToast.SystemToastIds.PERIODIC_NOTIFICATION,
                Component.translatable("item.sheeper.elemental_core.code_copied"), Component.literal(code.text()));
        event.setCanceled(true);
    }
}
