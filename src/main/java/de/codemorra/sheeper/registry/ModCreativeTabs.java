package de.codemorra.sheeper.registry;

import de.codemorra.sheeper.SheeperMod;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

/** The creative tab that holds every Sheeper item. */
public final class ModCreativeTabs {
    /**
     * Lists all items of the mod in registration order. The constructor adds the tab to the creative
     * inventory; the icon is resolved only when it is first drawn, after item registration.
     */
    public static final CreativeModeTab SHEEPER = new CreativeModeTab(SheeperMod.MODID) {
        @Override
        public ItemStack makeIcon() {
            return new ItemStack(ModItems.SHEEPER_SPAWN_EGG.get());
        }
    };

    private ModCreativeTabs() {
    }
}
