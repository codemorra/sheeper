package de.codemorra.sheeper.event;

import java.util.Optional;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.config.ArenaConfig;
import de.codemorra.sheeper.item.ElementalCoreItem;
import de.codemorra.sheeper.world.arena.ArenaCode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Turns the anvil name field into the arena code of an elemental core instead of renaming it.
 * A valid text is stored as code, an empty field removes the code, and every change costs one level.
 */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ElementalCoreAnvilEvents {
    private static final int RESULT_SLOT = 2;
    private static final int LEVEL_COST = 1;

    private ElementalCoreAnvilEvents() {
    }

    @SubscribeEvent
    public static void onAnvilUpdate(AnvilUpdateEvent event) {
        ItemStack core = event.getLeft();
        if (!(core.getItem() instanceof ElementalCoreItem) || !event.getRight().isEmpty()) {
            return;
        }
        String name = event.getName() == null ? "" : event.getName();
        String code = null;
        if (!name.isBlank()) {
            var parsed = ArenaCode.parse(name);
            boolean waterCore = ((ElementalCoreItem) core.getItem()).portalType() == ArenaPortalBlock.Type.WATER;
            if (!parsed.isValid() || !ArenaConfig.allows(parsed.code()) || !parsed.code().fitsCore(waterCore)) {
                rejectResult(event);
                return;
            }
            code = parsed.code().canonical();
        }
        if (ElementalCoreItem.arenaCode(core).equals(Optional.ofNullable(code))) {
            rejectResult(event);
            return;
        }
        ItemStack result = core.copy();
        ElementalCoreItem.setArenaCode(result, code);
        event.setOutput(result);
        event.setCost(LEVEL_COST);
        event.setMaterialCost(0);
    }

    /**
     * Cancels the vanilla rename and removes a result left over from the previous name,
     * because Forge keeps the result slot untouched when the event is canceled.
     */
    private static void rejectResult(AnvilUpdateEvent event) {
        event.setCanceled(true);
        Player player = event.getPlayer();
        if (player != null && player.containerMenu instanceof AnvilMenu menu) {
            menu.getSlot(RESULT_SLOT).set(ItemStack.EMPTY);
        }
    }
}
