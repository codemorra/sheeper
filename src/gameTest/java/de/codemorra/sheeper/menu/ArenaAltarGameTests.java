package de.codemorra.sheeper.menu;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.block.ArenaAltarBlockEntity;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.config.ArenaConfig;
import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import de.codemorra.sheeper.gametest.TestPlayer;
import de.codemorra.sheeper.item.ElementalCoreItem;
import de.codemorra.sheeper.registry.ModBlocks;
import de.codemorra.sheeper.registry.ModItems;
import de.codemorra.sheeper.util.ResourceLocations;
import de.codemorra.sheeper.world.arena.ArenaCode;
import de.codemorra.sheeper.world.arena.ArenaCodes;
import de.codemorra.sheeper.world.arena.ArenaLayoutUnlocks;
import de.codemorra.sheeper.world.arena.WaterArenaLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.GameType;

/** Covers the arena altar: its display order, its recipe and configuring cores in its menu on the server. */
public final class ArenaAltarGameTests {
    private ArenaAltarGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("arena_altar_shows_the_oldest_core",
                ArenaAltarGameTests::showsTheOldestCore));
        tests.add(new SheeperGameTests.Scenario("arena_altar_recipe_takes_any_core_and_wool",
                ArenaAltarGameTests::recipeTakesAnyCoreAndWool));
        tests.add(new SheeperGameTests.Scenario("arena_altar_charges_one_level_per_changed_option",
                ArenaAltarGameTests::chargesOneLevelPerChangedOption));
        tests.add(new SheeperGameTests.Scenario("arena_altar_is_free_in_creative",
                ArenaAltarGameTests::isFreeInCreative));
        tests.add(new SheeperGameTests.Scenario("arena_altar_refuses_locked_and_disabled_layouts",
                ArenaAltarGameTests::refusesLockedAndDisabledLayouts));
        tests.add(new SheeperGameTests.Scenario("arena_altar_keeps_the_layout_of_a_given_core",
                ArenaAltarGameTests::keepsTheLayoutOfAGivenCore));
        tests.add(new SheeperGameTests.Scenario("arena_altar_freezes_the_hidden_lava_values",
                ArenaAltarGameTests::freezesTheHiddenLavaValues));
        tests.add(new SheeperGameTests.Scenario("arena_altar_limits_areas_to_the_random_range",
                ArenaAltarGameTests::limitsAreasToTheRandomRange));
        tests.add(new SheeperGameTests.Scenario("arena_altar_returns_the_core_on_close",
                ArenaAltarGameTests::returnsTheCoreOnClose));
        tests.add(new SheeperGameTests.Scenario("arena_altar_removes_disabled_extras_for_free",
                ArenaAltarGameTests::removesDisabledExtrasForFree));
        tests.add(new SheeperGameTests.Scenario("arena_altar_offers_every_allowed_lava_form",
                ArenaAltarGameTests::offersEveryAllowedLavaForm));
        tests.add(new SheeperGameTests.Scenario("arena_altar_refuses_a_water_void_below_its_vent_minimum",
                ArenaAltarGameTests::refusesAWaterVoidBelowItsVentMinimum));
    }

    /** Onlookers see the core that has lain on the altar longest; when it is taken, the next oldest follows. */
    private static void showsTheOldestCore(GameTestContext context) {
        ArenaAltarBlockEntity altar = altar(context);
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        altar.setCore(first, new ItemStack(ModItems.LAVA_CORE.get()));
        altar.setCore(second, new ItemStack(ModItems.WATER_CORE.get()));
        context.expect(altar.shownCore().is(ModItems.LAVA_CORE.get()),
                "The first core laid down must be shown, not " + altar.shownCore());
        altar.setCore(first, ItemStack.EMPTY);
        context.expect(altar.shownCore().is(ModItems.WATER_CORE.get()),
                "The next oldest core must follow when the first is taken, not " + altar.shownCore());
        altar.setCore(second, ItemStack.EMPTY);
        context.expect(altar.shownCore().isEmpty(), "An altar without cores must show none: " + altar.shownCore());
        context.pass();
    }

    /** Any elemental core, any mix of Sheeper wool colours and obsidian craft the altar; other items do not. */
    private static void recipeTakesAnyCoreAndWool(GameTestContext context) {
        Optional<? extends Recipe<?>> found = context.level.getRecipeManager()
                .byKey(ResourceLocations.create(SheeperMod.MODID, "arena_altar"));
        context.expect(found.isPresent() && found.get() instanceof CraftingRecipe,
                "The arena altar must have a crafting recipe: " + found);
        CraftingRecipe recipe = (CraftingRecipe) found.get();
        context.expect(recipe.getResultItem().is(ModItems.ARENA_ALTAR.get()),
                "The recipe must give the altar, not " + recipe.getResultItem());
        context.expect(recipe.matches(grid(ModItems.WATER_CORE.get(), ModItems.WHITE_SHEEPER_WOOL.get(),
                ModItems.YELLOW_SHEEPER_WOOL.get()), context.level),
                "A water core with mixed Sheeper wool colours must craft the altar");
        context.expect(recipe.matches(grid(ModItems.LIGHTNING_CORE.get(), ModItems.ORANGE_SHEEPER_WOOL.get(),
                ModItems.ORANGE_SHEEPER_WOOL.get()), context.level),
                "A lightning core must craft the altar");
        context.expect(!recipe.matches(grid(Items.DIAMOND, ModItems.WHITE_SHEEPER_WOOL.get(),
                ModItems.WHITE_SHEEPER_WOOL.get()), context.level),
                "Another item than a core must not craft the altar");
        context.expect(!recipe.matches(grid(ModItems.LAVA_CORE.get(), Items.WHITE_WOOL, Items.WHITE_WOOL),
                context.level), "Vanilla wool must not craft the altar");
        context.pass();
    }

    /** Lays out the recipe's shape with the given core and wool; the third wool repeats the first. */
    private static CraftingContainer grid(Item core, Item wool, Item otherWool) {
        CraftingContainer grid = new CraftingContainer(new AbstractContainerMenu(null, 0) {
            @Override
            public ItemStack quickMoveStack(Player player, int index) {
                return ItemStack.EMPTY;
            }

            @Override
            public boolean stillValid(Player player) {
                return true;
            }
        }, 3, 3);
        grid.setItem(1, new ItemStack(core));
        grid.setItem(3, new ItemStack(wool));
        grid.setItem(4, new ItemStack(otherWool));
        grid.setItem(5, new ItemStack(wool));
        for (int slot = 6; slot < 9; slot++) {
            grid.setItem(slot, new ItemStack(Items.OBSIDIAN));
        }
        return grid;
    }

    /**
     * Applying costs one level per changed option and is refused, the core unchanged, without enough levels;
     * applying the core's own values again costs nothing and changes nothing.
     */
    private static void chargesOneLevelPerChangedOption(GameTestContext context) {
        TestPlayer player = context.player(4, 1, 4);
        ArenaAltarMenu menu = open(context, player, new ItemStack(ModItems.LAVA_CORE.get()));
        ArenaCode code = changedLava("Vulkan");
        menu.apply(player, code.text());
        context.expect(ElementalCoreItem.arenaCode(menu.core()).isEmpty(),
                "Without levels the core must stay unmodified: " + menu.core().getTag());

        player.giveExperienceLevels(5);
        menu.apply(player, code.text());
        context.expect(code.equals(stored(menu)), "The core must hold the applied code, not " + stored(menu));
        context.expect(player.experienceLevel == 3,
                "Changing seed and area must cost 2 levels, left " + player.experienceLevel + " of 5");

        menu.apply(player, code.text());
        context.expect(player.experienceLevel == 3,
                "Applying unchanged values must cost nothing, left " + player.experienceLevel + " of 3");
        context.pass();
    }

    private static void isFreeInCreative(GameTestContext context) {
        TestPlayer player = context.player(4, 1, 4);
        player.setGameMode(GameType.CREATIVE);
        ArenaAltarMenu menu = open(context, player, new ItemStack(ModItems.LAVA_CORE.get()));
        ArenaCode code = changedLava("Vulkan");
        menu.apply(player, code.text());
        context.expect(code.equals(stored(menu)),
                "A creative player without levels must configure the core: " + menu.core().getTag());
        context.expect(player.experienceLevel == 0, "Creative must take no levels: " + player.experienceLevel);
        context.pass();
    }

    /** A layout the player has not unlocked or the server disabled is refused; an unlocked one is applied. */
    private static void refusesLockedAndDisabledLayouts(GameTestContext context) {
        context.set(ArenaConfig.UNLOCK_REQUIRED, true);
        // Scenes enable only the mountains layout.
        context.set(LavaSheeperConfig.ISLAND_LAYOUT_ENABLED, true);
        TestPlayer player = context.player(4, 1, 4);
        player.setGameMode(GameType.CREATIVE);
        ArenaAltarMenu menu = open(context, player, new ItemStack(ModItems.LAVA_CORE.get()));
        ArenaCode island = changedLava("Vulkan").withLayout(Optional.of("island"));
        menu.apply(player, island.text());
        context.expect(ElementalCoreItem.arenaCode(menu.core()).isEmpty(),
                "A locked layout must be refused: " + menu.core().getTag());

        unlock(player, "island");
        context.set(LavaSheeperConfig.ISLAND_LAYOUT_ENABLED, false);
        menu.apply(player, island.text());
        context.expect(ElementalCoreItem.arenaCode(menu.core()).isEmpty(),
                "A disabled layout must be refused even when unlocked: " + menu.core().getTag());

        context.set(LavaSheeperConfig.ISLAND_LAYOUT_ENABLED, true);
        menu.apply(player, island.text());
        context.expect(island.equals(stored(menu)), "An unlocked, enabled layout must be applied: " + stored(menu));
        context.pass();
    }

    /** A configured core given to a player without its layout's unlock stays adjustable in its other values. */
    private static void keepsTheLayoutOfAGivenCore(GameTestContext context) {
        context.set(ArenaConfig.UNLOCK_REQUIRED, true);
        // Scenes enable only the mountains layout.
        context.set(LavaSheeperConfig.ISLAND_LAYOUT_ENABLED, true);
        TestPlayer player = context.player(4, 1, 4);
        player.setGameMode(GameType.CREATIVE);
        ItemStack given = new ItemStack(ModItems.LAVA_CORE.get());
        ArenaCode island = changedLava("Vulkan").withLayout(Optional.of("island"));
        ElementalCoreItem.setArenaCode(given, island);
        ArenaAltarMenu menu = open(context, player, given);
        ArenaCode reseeded = new ArenaCode(island.element(), "Krater", island.area(), island.layout(),
                island.values());
        menu.apply(player, reseeded.text());
        context.expect(reseeded.equals(stored(menu)),
                "A layout the core already has must need no unlock: " + stored(menu));
        context.pass();
    }

    /** The lava values the altar does not expose are stored as they were and keep when the config changes. */
    private static void freezesTheHiddenLavaValues(GameTestContext context) {
        context.set(LavaSheeperConfig.GEYSER_DENSITY, 70);
        TestPlayer player = context.player(4, 1, 4);
        player.setGameMode(GameType.CREATIVE);
        ArenaAltarMenu menu = open(context, player, new ItemStack(ModItems.LAVA_CORE.get()));
        menu.apply(player, changedLava("Vulkan").text());
        context.set(LavaSheeperConfig.GEYSER_DENSITY, 20);
        context.expect(stored(menu) != null, "The core must be configured: " + menu.core().getTag());
        int geysers = ((ArenaCode.LavaValues) stored(menu).values()).geyserPercent();
        context.expect(geysers == 70, "The core must keep the geyser density of 70 it was applied with, not "
                + geysers);
        context.pass();
    }

    private static void limitsAreasToTheRandomRange(GameTestContext context) {
        context.set(LavaSheeperConfig.LAVA_RANDOM_MIN_AREA, 8000);
        context.set(LavaSheeperConfig.LAVA_RANDOM_MAX_AREA, 14000);
        context.set(ArenaConfig.LIMIT_TO_RANDOM_RANGES, true);
        TestPlayer player = context.player(4, 1, 4);
        player.setGameMode(GameType.CREATIVE);
        ArenaAltarMenu menu = open(context, player, new ItemStack(ModItems.LAVA_CORE.get()));
        ArenaCode defaults = ArenaCodes.defaults(ArenaPortalBlock.Type.LAVA, "Vulkan");
        ArenaCode large = new ArenaCode(defaults.element(), "Vulkan", 20000, Optional.empty(), defaults.values());
        menu.apply(player, large.text());
        context.expect(ElementalCoreItem.arenaCode(menu.core()).isEmpty(),
                "An area beyond the random range must be refused while limited: " + menu.core().getTag());
        context.set(ArenaConfig.LIMIT_TO_RANDOM_RANGES, false);
        menu.apply(player, large.text());
        context.expect(large.equals(stored(menu)), "The technical bounds must allow it otherwise: " + stored(menu));
        context.pass();
    }

    /** Closing the menu returns the core to the inventory and takes it off the altar's display. */
    private static void returnsTheCoreOnClose(GameTestContext context) {
        TestPlayer player = context.player(4, 1, 4);
        ArenaAltarMenu menu = open(context, player, new ItemStack(ModItems.WATER_CORE.get()));
        ArenaAltarBlockEntity altar = (ArenaAltarBlockEntity) context.level.getBlockEntity(menu.altar());
        context.expect(altar.shownCore().is(ModItems.WATER_CORE.get()),
                "The altar must show the core in the slot, not " + altar.shownCore());
        menu.removed(player);
        context.expect(player.getInventory().countItem(ModItems.WATER_CORE.get()) == 1,
                "Closing must return the core to the inventory");
        context.expect(altar.shownCore().isEmpty(), "Closing must take the core off the display: "
                + altar.shownCore());
        context.pass();
    }

    /**
     * A core using extras the server has switched off becomes usable again by applying it without them, which costs
     * nothing; other changes still cost levels.
     */
    private static void removesDisabledExtrasForFree(GameTestContext context) {
        TestPlayer player = context.player(4, 1, 4);
        ArenaCode defaults = ArenaCodes.defaults(ArenaPortalBlock.Type.LAVA, "Vulkan");
        ArenaCode full = new ArenaCode(defaults.element(), "Vulkan", defaults.area(), Optional.empty(),
                new ArenaCode.LavaValues(15, 5, true, true, true, 40));
        ItemStack given = new ItemStack(ModItems.LAVA_CORE.get());
        ElementalCoreItem.setArenaCode(given, full);
        context.set(LavaSheeperConfig.RIVERS_ENABLED, false);
        context.set(LavaSheeperConfig.GEYSERS_ENABLED, false);
        ArenaAltarMenu menu = open(context, player, given);
        ArenaCode stripped = ArenaCodes.allowance(ArenaPortalBlock.Type.LAVA).withoutForbiddenExtras(full);
        ArenaCode.LavaValues lava = (ArenaCode.LavaValues) stripped.values();
        context.expect(lava.lakes() && !lava.rivers() && lava.puddles() && lava.geyserPercent() == 0,
                "Removing must drop exactly the rivers and the geysers: " + stripped);

        ArenaCode reseeded = new ArenaCode(stripped.element(), "Krater", stripped.area(), stripped.layout(),
                stripped.values());
        menu.apply(player, reseeded.text());
        context.expect(full.equals(stored(menu)),
                "A further change must still cost a level the player lacks: " + stored(menu));
        menu.apply(player, stripped.text());
        context.expect(stripped.equals(stored(menu)),
                "Removing disabled extras must be applied without levels: " + stored(menu));
        context.expect(ArenaCodes.refusal(stored(menu)).isEmpty(),
                "The core must open a portal again: " + ArenaCodes.refusal(stored(menu)));
        context.pass();
    }

    /** New cores start with every lava form the server allows and its geyser density, nothing forbidden. */
    private static void offersEveryAllowedLavaForm(GameTestContext context) {
        context.set(LavaSheeperConfig.GEYSER_DENSITY, 60);
        ArenaCode.LavaValues all = (ArenaCode.LavaValues) ArenaCodes.defaults(ArenaPortalBlock.Type.LAVA, "0")
                .values();
        context.expect(all.lakes() && all.rivers() && all.puddles() && all.geyserPercent() == 60,
                "A new core must offer every form and the configured geyser density: " + all);
        context.set(LavaSheeperConfig.PUDDLES_ENABLED, false);
        context.set(LavaSheeperConfig.GEYSERS_ENABLED, false);
        ArenaCode.LavaValues allowed = (ArenaCode.LavaValues) ArenaCodes.defaults(ArenaPortalBlock.Type.LAVA, "0")
                .values();
        context.expect(allowed.lakes() && allowed.rivers() && !allowed.puddles() && allowed.geyserPercent() == 0,
                "A new core must leave out forbidden forms and geysers: " + allowed);
        context.pass();
    }

    /** The menu refuses a water void code below the vent minimum the screen keeps to, and applies it at the minimum. */
    private static void refusesAWaterVoidBelowItsVentMinimum(GameTestContext context) {
        context.set(ArenaConfig.UNLOCK_REQUIRED, false);
        context.set(WaterSheeperConfig.VOID_LAYOUT_ENABLED, true);
        TestPlayer player = context.player(4, 1, 4);
        player.setGameMode(GameType.CREATIVE);
        ArenaAltarMenu menu = open(context, player, new ItemStack(ModItems.WATER_CORE.get()));
        ArenaCode defaults = ArenaCodes.defaults(ArenaPortalBlock.Type.WATER, "Tiefe");
        int depth = ((ArenaCode.WaterValues) defaults.values()).depth();
        int minimum = WaterArenaLimits.MIN_VOID_VENT_PERCENT;
        ArenaCode below = new ArenaCode(defaults.element(), "Tiefe", defaults.area(), Optional.of("void"),
                new ArenaCode.WaterValues(depth, minimum - 1));
        menu.apply(player, below.text());
        context.expect(ElementalCoreItem.arenaCode(menu.core()).isEmpty(),
                "A water void below the vent minimum must be refused: " + menu.core().getTag());
        ArenaCode atMinimum = new ArenaCode(defaults.element(), "Tiefe", defaults.area(), Optional.of("void"),
                new ArenaCode.WaterValues(depth, minimum));
        menu.apply(player, atMinimum.text());
        context.expect(atMinimum.equals(stored(menu)), "The vent minimum itself must be applied: " + stored(menu));
        context.pass();
    }

    private static ArenaAltarBlockEntity altar(GameTestContext context) {
        context.setBlock(2, 1, 2, ModBlocks.ARENA_ALTAR.get());
        return (ArenaAltarBlockEntity) context.level.getBlockEntity(context.pos(2, 1, 2));
    }

    /** Opens an altar menu for the player, as right-clicking would, and lays the core into its slot. */
    private static ArenaAltarMenu open(GameTestContext context, TestPlayer player, ItemStack core) {
        altar(context);
        BlockPos pos = context.pos(2, 1, 2);
        ArenaAltarMenu menu = new ArenaAltarMenu(1, player.getInventory(),
                ContainerLevelAccess.create(context.level, pos), pos);
        menu.getSlot(ArenaAltarMenu.CORE_SLOT).set(core);
        return menu;
    }

    /** Returns a lava code with the given seed and an area other than the default: two changed options. */
    private static ArenaCode changedLava(String seed) {
        ArenaCode defaults = ArenaCodes.defaults(ArenaPortalBlock.Type.LAVA, seed);
        ArenaCodes.Bounds allowed = ArenaCodes.allowedArea(ArenaPortalBlock.Type.LAVA);
        int area = defaults.area() + ArenaCodes.AREA_STEP <= allowed.max() ? defaults.area() + ArenaCodes.AREA_STEP
                : defaults.area() - ArenaCodes.AREA_STEP;
        return new ArenaCode(defaults.element(), seed, area, Optional.empty(), defaults.values());
    }

    private static ArenaCode stored(ArenaAltarMenu menu) {
        return ElementalCoreItem.arenaCode(menu.core()).map(ArenaCode.Result::code).orElse(null);
    }

    private static void unlock(TestPlayer player, String layout) {
        player.getAdvancements().award(player.getServer().getAdvancements().getAdvancement(
                ArenaLayoutUnlocks.advancement(ArenaPortalBlock.Type.LAVA, layout)), "entered");
    }
}
