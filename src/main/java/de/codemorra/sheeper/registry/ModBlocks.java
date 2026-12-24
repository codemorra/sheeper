package de.codemorra.sheeper.registry;

import java.util.EnumMap;
import java.util.Map;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.block.AirVentBlock;
import de.codemorra.sheeper.block.ArenaAltarBlock;
import de.codemorra.sheeper.block.ArenaBarrierBlock;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.block.ArenaWoolBlock;
import de.codemorra.sheeper.block.ArenaWoolSlabBlock;
import de.codemorra.sheeper.block.ArenaWoolStairBlock;
import de.codemorra.sheeper.block.ArenaWoolWallBlock;
import de.codemorra.sheeper.block.GeyserBlock;
import de.codemorra.sheeper.block.PortalInscriptionBlock;
import de.codemorra.sheeper.block.QuicksandBlock;
import de.codemorra.sheeper.block.RainbowGeyserBlock;
import de.codemorra.sheeper.block.QuicksandSlabBlock;
import de.codemorra.sheeper.block.SheeperWoolBlock;
import de.codemorra.sheeper.block.SheeperCarpetBlock;
import de.codemorra.sheeper.block.WaterBarrierBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Material;
import net.minecraft.world.item.DyeColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Registers blocks for the Sheeper mod.
 */
public class ModBlocks {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS,
            SheeperMod.MODID);

    public static final RegistryObject<ArenaPortalBlock> ARENA_PORTAL = BLOCKS.register("arena_portal",
            () -> new ArenaPortalBlock(BlockBehaviour.Properties.copy(Blocks.NETHER_PORTAL)
                    // Unbreakable in Survival like bedrock; Creative mining deactivates the portal.
                    .strength(-1.0F, 3600000.0F).lightLevel(state -> 11)));

    // No item: only commands and arena templates place the barrier. Unbreakable in Survival like bedrock.
    public static final RegistryObject<ArenaBarrierBlock> ARENA_BARRIER = BLOCKS.register("arena_barrier",
            () -> new ArenaBarrierBlock(BlockBehaviour.Properties.of(Material.GLASS).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.WOOL).noOcclusion().noLootTable()
                    .isValidSpawn((state, level, pos, type) -> false)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)));

    // No item: only lava arena templates place geysers. Arena protection keeps them, like the floor around them.
    public static final RegistryObject<GeyserBlock> GEYSER = BLOCKS.register("geyser",
            () -> new GeyserBlock(BlockBehaviour.Properties.copy(Blocks.BASALT).noLootTable()));
    // The rainbow layout's geyser of arena wool: like it, never burning and without an item.
    public static final RegistryObject<RainbowGeyserBlock> RAINBOW_GEYSER = BLOCKS.register("rainbow_geyser",
            () -> new RainbowGeyserBlock(arenaWoolProperties(DyeColor.WHITE)));

    // Mined like the enchanting table it resembles; the cores on it stay with the players working there.
    public static final RegistryObject<ArenaAltarBlock> ARENA_ALTAR = BLOCKS.register("arena_altar",
            () -> new ArenaAltarBlock(BlockBehaviour.Properties.copy(Blocks.ENCHANTING_TABLE)));

    // No item: only the water void's template places it, as the wall of its ring. Unbreakable in Survival like
    // bedrock; water can neither flow into it nor wash it away.
    public static final RegistryObject<WaterBarrierBlock> WATER_BARRIER = BLOCKS.register("water_barrier",
            () -> new WaterBarrierBlock(BlockBehaviour.Properties.of(Material.BARRIER).strength(-1.0F, 3600000.0F)
                    .noOcclusion().noLootTable()
                    .isValidSpawn((state, level, pos, type) -> false)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)));

    // No item: only water arena templates place air vents, buried under the floor. Unlike sand it does not fall.
    public static final RegistryObject<AirVentBlock> AIR_VENT = BLOCKS.register("air_vent",
            () -> new AirVentBlock(BlockBehaviour.Properties.copy(Blocks.SAND).noLootTable()));

    // No item: arenas put it up in their portal temple once a player arrives. Unbreakable in Survival like bedrock.
    public static final RegistryObject<PortalInscriptionBlock> PORTAL_INSCRIPTION = BLOCKS.register(
            "portal_inscription", () -> new PortalInscriptionBlock(BlockBehaviour.Properties.of(Material.STONE)
                    .strength(-1.0F, 3600000.0F).noCollission().noOcclusion().noLootTable()));

    // Placed by lightning arena templates; the items exist only in the Creative tab, for testing. Quicksand never
    // suffocates; a sunken player's view is covered by QuicksandScreenOverlay, which also covers a slab's half.
    public static final RegistryObject<QuicksandBlock> QUICKSAND = BLOCKS.register("quicksand",
            () -> new QuicksandBlock(quicksandProperties()));

    // The top layer of quicksand.
    public static final RegistryObject<QuicksandSlabBlock> QUICKSAND_SLAB = BLOCKS.register("quicksand_slab",
            () -> new QuicksandSlabBlock(quicksandProperties()));

    // Half steps of sand for gentle slopes in arenas. Unlike sand it does not fall, like every other slab.
    public static final RegistryObject<SlabBlock> SAND_SLAB = BLOCKS.register("sand_slab",
            () -> new SlabBlock(BlockBehaviour.Properties.copy(Blocks.SAND).noLootTable()));

    public static final RegistryObject<SheeperWoolBlock> WHITE_SHEEPER_WOOL = registerWool("white_sheeper_wool",
            Blocks.WHITE_WOOL, DyeColor.WHITE);
    public static final RegistryObject<SheeperWoolBlock> ORANGE_SHEEPER_WOOL = registerWool("orange_sheeper_wool",
            Blocks.ORANGE_WOOL, DyeColor.ORANGE);
    public static final RegistryObject<SheeperWoolBlock> MAGENTA_SHEEPER_WOOL = registerWool("magenta_sheeper_wool",
            Blocks.MAGENTA_WOOL, DyeColor.MAGENTA);
    public static final RegistryObject<SheeperWoolBlock> LIGHT_BLUE_SHEEPER_WOOL = registerWool(
            "light_blue_sheeper_wool", Blocks.LIGHT_BLUE_WOOL, DyeColor.LIGHT_BLUE);
    public static final RegistryObject<SheeperWoolBlock> YELLOW_SHEEPER_WOOL = registerWool("yellow_sheeper_wool",
            Blocks.YELLOW_WOOL, DyeColor.YELLOW);
    public static final RegistryObject<SheeperWoolBlock> LIME_SHEEPER_WOOL = registerWool("lime_sheeper_wool",
            Blocks.LIME_WOOL, DyeColor.LIME);
    public static final RegistryObject<SheeperWoolBlock> PINK_SHEEPER_WOOL = registerWool("pink_sheeper_wool",
            Blocks.PINK_WOOL, DyeColor.PINK);
    public static final RegistryObject<SheeperWoolBlock> GRAY_SHEEPER_WOOL = registerWool("gray_sheeper_wool",
            Blocks.GRAY_WOOL, DyeColor.GRAY);
    public static final RegistryObject<SheeperWoolBlock> LIGHT_GRAY_SHEEPER_WOOL = registerWool(
            "light_gray_sheeper_wool", Blocks.LIGHT_GRAY_WOOL, DyeColor.LIGHT_GRAY);
    public static final RegistryObject<SheeperWoolBlock> CYAN_SHEEPER_WOOL = registerWool("cyan_sheeper_wool",
            Blocks.CYAN_WOOL, DyeColor.CYAN);
    public static final RegistryObject<SheeperWoolBlock> PURPLE_SHEEPER_WOOL = registerWool("purple_sheeper_wool",
            Blocks.PURPLE_WOOL, DyeColor.PURPLE);
    public static final RegistryObject<SheeperWoolBlock> BLUE_SHEEPER_WOOL = registerWool("blue_sheeper_wool",
            Blocks.BLUE_WOOL, DyeColor.BLUE);
    public static final RegistryObject<SheeperWoolBlock> BROWN_SHEEPER_WOOL = registerWool("brown_sheeper_wool",
            Blocks.BROWN_WOOL, DyeColor.BROWN);
    public static final RegistryObject<SheeperWoolBlock> GREEN_SHEEPER_WOOL = registerWool("green_sheeper_wool",
            Blocks.GREEN_WOOL, DyeColor.GREEN);
    public static final RegistryObject<SheeperWoolBlock> RED_SHEEPER_WOOL = registerWool("red_sheeper_wool",
            Blocks.RED_WOOL, DyeColor.RED);
    public static final RegistryObject<SheeperWoolBlock> BLACK_SHEEPER_WOOL = registerWool("black_sheeper_wool",
            Blocks.BLACK_WOOL, DyeColor.BLACK);

    // No item: only arena templates place arena wool. Clay rather than wool as material, which vanilla treats as
    // flammable; the sound and strength stay those of wool.
    public static final RegistryObject<ArenaWoolBlock> WHITE_ARENA_WOOL = registerArenaWool("white_arena_wool",
            DyeColor.WHITE);
    public static final RegistryObject<ArenaWoolBlock> ORANGE_ARENA_WOOL = registerArenaWool("orange_arena_wool",
            DyeColor.ORANGE);
    public static final RegistryObject<ArenaWoolBlock> MAGENTA_ARENA_WOOL = registerArenaWool("magenta_arena_wool",
            DyeColor.MAGENTA);
    public static final RegistryObject<ArenaWoolBlock> LIGHT_BLUE_ARENA_WOOL = registerArenaWool("light_blue_arena_wool",
            DyeColor.LIGHT_BLUE);
    public static final RegistryObject<ArenaWoolBlock> YELLOW_ARENA_WOOL = registerArenaWool("yellow_arena_wool",
            DyeColor.YELLOW);
    public static final RegistryObject<ArenaWoolBlock> LIME_ARENA_WOOL = registerArenaWool("lime_arena_wool",
            DyeColor.LIME);
    public static final RegistryObject<ArenaWoolBlock> PINK_ARENA_WOOL = registerArenaWool("pink_arena_wool",
            DyeColor.PINK);
    public static final RegistryObject<ArenaWoolBlock> GRAY_ARENA_WOOL = registerArenaWool("gray_arena_wool",
            DyeColor.GRAY);
    public static final RegistryObject<ArenaWoolBlock> LIGHT_GRAY_ARENA_WOOL = registerArenaWool("light_gray_arena_wool",
            DyeColor.LIGHT_GRAY);
    public static final RegistryObject<ArenaWoolBlock> CYAN_ARENA_WOOL = registerArenaWool("cyan_arena_wool",
            DyeColor.CYAN);
    public static final RegistryObject<ArenaWoolBlock> PURPLE_ARENA_WOOL = registerArenaWool("purple_arena_wool",
            DyeColor.PURPLE);
    public static final RegistryObject<ArenaWoolBlock> BLUE_ARENA_WOOL = registerArenaWool("blue_arena_wool",
            DyeColor.BLUE);
    public static final RegistryObject<ArenaWoolBlock> BROWN_ARENA_WOOL = registerArenaWool("brown_arena_wool",
            DyeColor.BROWN);
    public static final RegistryObject<ArenaWoolBlock> GREEN_ARENA_WOOL = registerArenaWool("green_arena_wool",
            DyeColor.GREEN);
    public static final RegistryObject<ArenaWoolBlock> RED_ARENA_WOOL = registerArenaWool("red_arena_wool",
            DyeColor.RED);
    public static final RegistryObject<ArenaWoolBlock> BLACK_ARENA_WOOL = registerArenaWool("black_arena_wool",
            DyeColor.BLACK);

    // Slabs, stairs and walls of arena wool, for the rainbow layouts' steps, stairways and railings; like the wool
    // itself without items and never burning.
    private static final Map<DyeColor, RegistryObject<ArenaWoolSlabBlock>> ARENA_WOOL_SLABS = new EnumMap<>(
            DyeColor.class);
    private static final Map<DyeColor, RegistryObject<ArenaWoolStairBlock>> ARENA_WOOL_STAIRS = new EnumMap<>(
            DyeColor.class);
    private static final Map<DyeColor, RegistryObject<ArenaWoolWallBlock>> ARENA_WOOL_WALLS = new EnumMap<>(
            DyeColor.class);

    static {
        for (DyeColor color : DyeColor.values()) {
            String name = color.getName() + "_arena_wool";
            ARENA_WOOL_SLABS.put(color, BLOCKS.register(name + "_slab",
                    () -> new ArenaWoolSlabBlock(arenaWoolProperties(color))));
            ARENA_WOOL_STAIRS.put(color, BLOCKS.register(name + "_stairs",
                    () -> new ArenaWoolStairBlock(() -> getArenaWool(color).defaultBlockState(),
                            arenaWoolProperties(color))));
            ARENA_WOOL_WALLS.put(color, BLOCKS.register(name + "_wall",
                    () -> new ArenaWoolWallBlock(arenaWoolProperties(color))));
        }
    }

    // Sheeper carpets use the physical properties of their vanilla color.
    public static final RegistryObject<SheeperCarpetBlock> WHITE_SHEEPER_CARPET = registerCarpet(
            "white_sheeper_carpet", Blocks.WHITE_CARPET, DyeColor.WHITE);
    public static final RegistryObject<SheeperCarpetBlock> ORANGE_SHEEPER_CARPET = registerCarpet(
            "orange_sheeper_carpet", Blocks.ORANGE_CARPET, DyeColor.ORANGE);
    public static final RegistryObject<SheeperCarpetBlock> MAGENTA_SHEEPER_CARPET = registerCarpet(
            "magenta_sheeper_carpet", Blocks.MAGENTA_CARPET, DyeColor.MAGENTA);
    public static final RegistryObject<SheeperCarpetBlock> LIGHT_BLUE_SHEEPER_CARPET = registerCarpet(
            "light_blue_sheeper_carpet", Blocks.LIGHT_BLUE_CARPET, DyeColor.LIGHT_BLUE);
    public static final RegistryObject<SheeperCarpetBlock> YELLOW_SHEEPER_CARPET = registerCarpet(
            "yellow_sheeper_carpet", Blocks.YELLOW_CARPET, DyeColor.YELLOW);
    public static final RegistryObject<SheeperCarpetBlock> LIME_SHEEPER_CARPET = registerCarpet(
            "lime_sheeper_carpet", Blocks.LIME_CARPET, DyeColor.LIME);
    public static final RegistryObject<SheeperCarpetBlock> PINK_SHEEPER_CARPET = registerCarpet(
            "pink_sheeper_carpet", Blocks.PINK_CARPET, DyeColor.PINK);
    public static final RegistryObject<SheeperCarpetBlock> GRAY_SHEEPER_CARPET = registerCarpet(
            "gray_sheeper_carpet", Blocks.GRAY_CARPET, DyeColor.GRAY);
    public static final RegistryObject<SheeperCarpetBlock> LIGHT_GRAY_SHEEPER_CARPET = registerCarpet(
            "light_gray_sheeper_carpet", Blocks.LIGHT_GRAY_CARPET, DyeColor.LIGHT_GRAY);
    public static final RegistryObject<SheeperCarpetBlock> CYAN_SHEEPER_CARPET = registerCarpet(
            "cyan_sheeper_carpet", Blocks.CYAN_CARPET, DyeColor.CYAN);
    public static final RegistryObject<SheeperCarpetBlock> PURPLE_SHEEPER_CARPET = registerCarpet(
            "purple_sheeper_carpet", Blocks.PURPLE_CARPET, DyeColor.PURPLE);
    public static final RegistryObject<SheeperCarpetBlock> BLUE_SHEEPER_CARPET = registerCarpet(
            "blue_sheeper_carpet", Blocks.BLUE_CARPET, DyeColor.BLUE);
    public static final RegistryObject<SheeperCarpetBlock> BROWN_SHEEPER_CARPET = registerCarpet(
            "brown_sheeper_carpet", Blocks.BROWN_CARPET, DyeColor.BROWN);
    public static final RegistryObject<SheeperCarpetBlock> GREEN_SHEEPER_CARPET = registerCarpet(
            "green_sheeper_carpet", Blocks.GREEN_CARPET, DyeColor.GREEN);
    public static final RegistryObject<SheeperCarpetBlock> RED_SHEEPER_CARPET = registerCarpet(
            "red_sheeper_carpet", Blocks.RED_CARPET, DyeColor.RED);
    public static final RegistryObject<SheeperCarpetBlock> BLACK_SHEEPER_CARPET = registerCarpet(
            "black_sheeper_carpet", Blocks.BLACK_CARPET, DyeColor.BLACK);

    private ModBlocks() {
    }

    /**
     * Resolves a fleece color to its registered Sheeper wool block.
     * Call only after block registration has completed.
     *
     * @param color the fleece color
     * @return the matching wool block
     */
    public static SheeperWoolBlock getWool(DyeColor color) {
        return switch (color) {
            case WHITE -> WHITE_SHEEPER_WOOL.get();
            case ORANGE -> ORANGE_SHEEPER_WOOL.get();
            case MAGENTA -> MAGENTA_SHEEPER_WOOL.get();
            case LIGHT_BLUE -> LIGHT_BLUE_SHEEPER_WOOL.get();
            case YELLOW -> YELLOW_SHEEPER_WOOL.get();
            case LIME -> LIME_SHEEPER_WOOL.get();
            case PINK -> PINK_SHEEPER_WOOL.get();
            case GRAY -> GRAY_SHEEPER_WOOL.get();
            case LIGHT_GRAY -> LIGHT_GRAY_SHEEPER_WOOL.get();
            case CYAN -> CYAN_SHEEPER_WOOL.get();
            case PURPLE -> PURPLE_SHEEPER_WOOL.get();
            case BLUE -> BLUE_SHEEPER_WOOL.get();
            case BROWN -> BROWN_SHEEPER_WOOL.get();
            case GREEN -> GREEN_SHEEPER_WOOL.get();
            case RED -> RED_SHEEPER_WOOL.get();
            case BLACK -> BLACK_SHEEPER_WOOL.get();
        };
    }

    /**
     * Resolves a colour to its arena wool block. Call only after block registration has completed.
     *
     * @param color the wool's colour
     * @return the matching arena wool block
     */
    /** Returns the arena wool slab of a colour; only once the blocks are registered. */
    public static ArenaWoolSlabBlock getArenaWoolSlab(DyeColor color) {
        return ARENA_WOOL_SLABS.get(color).get();
    }

    /** Returns the arena wool stairs of a colour; only once the blocks are registered. */
    public static ArenaWoolStairBlock getArenaWoolStairs(DyeColor color) {
        return ARENA_WOOL_STAIRS.get(color).get();
    }

    /** Returns the arena wool wall of a colour; only once the blocks are registered. */
    public static ArenaWoolWallBlock getArenaWoolWall(DyeColor color) {
        return ARENA_WOOL_WALLS.get(color).get();
    }

    public static ArenaWoolBlock getArenaWool(DyeColor color) {
        return switch (color) {
            case WHITE -> WHITE_ARENA_WOOL.get();
            case ORANGE -> ORANGE_ARENA_WOOL.get();
            case MAGENTA -> MAGENTA_ARENA_WOOL.get();
            case LIGHT_BLUE -> LIGHT_BLUE_ARENA_WOOL.get();
            case YELLOW -> YELLOW_ARENA_WOOL.get();
            case LIME -> LIME_ARENA_WOOL.get();
            case PINK -> PINK_ARENA_WOOL.get();
            case GRAY -> GRAY_ARENA_WOOL.get();
            case LIGHT_GRAY -> LIGHT_GRAY_ARENA_WOOL.get();
            case CYAN -> CYAN_ARENA_WOOL.get();
            case PURPLE -> PURPLE_ARENA_WOOL.get();
            case BLUE -> BLUE_ARENA_WOOL.get();
            case BROWN -> BROWN_ARENA_WOOL.get();
            case GREEN -> GREEN_ARENA_WOOL.get();
            case RED -> RED_ARENA_WOOL.get();
            case BLACK -> BLACK_ARENA_WOOL.get();
        };
    }

    /** Shared properties of quicksand blocks: sand to the touch, no drops, never a spawn spot, no suffocation. */
    private static BlockBehaviour.Properties quicksandProperties() {
        return BlockBehaviour.Properties.of(Material.SAND).strength(0.5F).sound(SoundType.SAND).noLootTable()
                .isValidSpawn((state, level, pos, type) -> false)
                .isSuffocating((state, level, pos) -> false);
    }

    /**
     * Registers a wool variant using the physical properties of its vanilla color.
     * Tags, models, recipes, and loot tables are defined separately as resources.
     *
     * @param name        the registry path within the Sheeper namespace
     * @param vanillaWool the vanilla wool block whose properties are copied
     * @param color       the fixed color of this wool variant
     * @return the deferred reference to the wool block
     */
    private static RegistryObject<SheeperWoolBlock> registerWool(
            String name, Block vanillaWool, DyeColor color) {
        return BLOCKS.register(name, () -> new SheeperWoolBlock(
                BlockBehaviour.Properties.copy(vanillaWool), color));
    }

    /**
     * Registers an arena wool variant: strength and sound of wool, a material that never burns, no drops.
     *
     * @param name the registry path within the Sheeper namespace
     * @param color the wool's colour
     * @return the deferred reference to the arena wool block
     */
    private static RegistryObject<ArenaWoolBlock> registerArenaWool(String name, DyeColor color) {
        return BLOCKS.register(name, () -> new ArenaWoolBlock(arenaWoolProperties(color), color));
    }

    /** Shared properties of arena wool and its shapes: strength and sound of wool, a material that never burns. */
    private static BlockBehaviour.Properties arenaWoolProperties(DyeColor color) {
        return BlockBehaviour.Properties.of(Material.CLAY, color.getMaterialColor()).strength(0.8F)
                .sound(SoundType.WOOL).noLootTable();
    }

    /**
     * Registers a carpet variant; assets, recipes, and drops are separate
     * resources.
     *
     * @param name          the registry path within the Sheeper namespace
     * @param vanillaCarpet the vanilla carpet whose properties are copied
     * @param color         the fixed color of this carpet variant
     * @return the deferred reference to the carpet block
     */
    private static RegistryObject<SheeperCarpetBlock> registerCarpet(
            String name, Block vanillaCarpet, DyeColor color) {
        return BLOCKS.register(name, () -> new SheeperCarpetBlock(
                BlockBehaviour.Properties.copy(vanillaCarpet), color));
    }

    /**
     * Connects block registration to the mod lifecycle event bus.
     *
     * @param eventBus the mod event bus
     */
    public static void register(IEventBus eventBus) {
        BLOCKS.register(eventBus);
    }
}
