package de.codemorra.sheeper.gametest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.registry.ModBlocks;
import de.codemorra.sheeper.registry.ModCreativeTabs;
import de.codemorra.sheeper.registry.ModItems;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.registries.ForgeRegistries;

/** One loaded dye recipe, the creative tab of all items and the world-local config registration. */
final class DataGameTests {
    private DataGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        // Checks one loaded dye recipe and keeps its result outside the ordinary wool
        // ingredient tag.
        tests.add(new SheeperGameTests.Scenario("dye_recipe_preserves_explosive_wool", DataGameTests::dyeRecipes)
                .in(GameTestGroup.ITEMS));
        // Checks that every Sheeper item is listed in the Sheeper creative tab and nowhere else.
        tests.add(new SheeperGameTests.Scenario("items_are_in_the_sheeper_tab", DataGameTests::creativeTab)
                .in(GameTestGroup.ITEMS));
        // Checks that every Sheeper server config is registered as a world-local file.
        tests.add(new SheeperGameTests.Scenario("configs_are_world_local", DataGameTests::worldLocalConfigs)
                .in(GameTestGroup.GENERAL));
    }

    private static void creativeTab(GameTestContext context) {
        List<Item> items = ForgeRegistries.ITEMS.getValues().stream()
                .filter(item -> SheeperMod.MODID.equals(ForgeRegistries.ITEMS.getKey(item).getNamespace()))
                .toList();
        context.expect(!items.isEmpty(), "Sheeper must register items");
        for (Item item : items) {
            context.expect(List.copyOf(item.getCreativeTabs()).equals(List.of(ModCreativeTabs.SHEEPER)),
                    ForgeRegistries.ITEMS.getKey(item) + " must be only in the Sheeper tab, got " + item.getCreativeTabs());
        }
        context.expect(ModCreativeTabs.SHEEPER.getIconItem().is(ModItems.SHEEPER_SPAWN_EGG.get()),
                "The Sheeper tab must show the Sheeper spawn egg");
        context.pass();
    }

    private static void worldLocalConfigs(GameTestContext context) {
        var configs = ConfigTracker.INSTANCE.fileMap().values().stream()
                .filter(config -> config.getModId().equals(SheeperMod.MODID))
                .collect(Collectors.toMap(ModConfig::getFileName, ModConfig::getType));
        context.expect(configs.equals(Map.of(
                "sheeper/general.toml", ModConfig.Type.SERVER,
                "sheeper/arenas.toml", ModConfig.Type.SERVER,
                "sheeper/lava.toml", ModConfig.Type.SERVER,
                "sheeper/water.toml", ModConfig.Type.SERVER,
                "sheeper/lightning.toml", ModConfig.Type.SERVER,
                "sheeper-client.toml", ModConfig.Type.CLIENT)), "Unexpected Sheeper config registrations: " + configs);

        Path serverConfig = context.level.getServer().getWorldPath(LevelResource.ROOT)
                .resolve("serverconfig").toAbsolutePath().normalize();
        for (ModConfig config : ConfigTracker.INSTANCE.configSets().get(ModConfig.Type.SERVER)) {
            if (config.getModId().equals(SheeperMod.MODID)) {
                Path file = config.getFullPath().toAbsolutePath().normalize();
                context.expect(file.equals(serverConfig.resolve(config.getFileName())) && Files.isRegularFile(file),
                        "Expected a world-local config file, got " + file);
            }
        }
        context.pass();
    }

    private static CraftingContainer grid() {
        return new CraftingContainer(new AbstractContainerMenu(MenuType.CRAFTING, -1) {
            @Override
            public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player player, int slot) {
                return ItemStack.EMPTY;
            }

            @Override
            public boolean stillValid(net.minecraft.world.entity.player.Player player) {
                return true;
            }
        }, 3, 3);
    }

    private static ItemStack craft(GameTestContext context, CraftingContainer grid) {
        return context.level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, context.level)
                .map(recipe -> recipe.assemble(grid)).orElse(ItemStack.EMPTY);
    }

    private static void dyeRecipes(GameTestContext context) {
        CraftingContainer grid = grid();
        grid.setItem(0, new ItemStack(ModBlocks.WHITE_SHEEPER_WOOL.get()));
        grid.setItem(1, new ItemStack(Items.BLUE_DYE));
        ItemStack result = craft(context, grid);
        context.expect(result.is(ModBlocks.BLUE_SHEEPER_WOOL.get().asItem()) && result.getCount() == 1,
                "Loaded dye recipe must produce one matching explosive wool block");
        context.expect(!result.is(ItemTags.WOOL),
                "Explosive wool must remain outside the ordinary wool ingredient tag");
        context.pass();
    }
}
