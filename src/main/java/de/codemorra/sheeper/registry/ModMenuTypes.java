package de.codemorra.sheeper.registry;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.menu.ArenaAltarMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Registers the menu types of the Sheeper mod.
 */
public final class ModMenuTypes {
    private static final DeferredRegister<MenuType<?>> MENU_TYPES = DeferredRegister
            .create(ForgeRegistries.MENU_TYPES, SheeperMod.MODID);

    public static final RegistryObject<MenuType<ArenaAltarMenu>> ARENA_ALTAR = MENU_TYPES.register("arena_altar",
            () -> IForgeMenuType.create(ArenaAltarMenu::new));

    private ModMenuTypes() {
    }

    /**
     * Connects menu type registration to the mod lifecycle event bus.
     *
     * @param eventBus the mod event bus
     */
    public static void register(IEventBus eventBus) {
        MENU_TYPES.register(eventBus);
    }
}
