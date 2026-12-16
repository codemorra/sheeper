package de.codemorra.sheeper.world.arena;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import de.codemorra.sheeper.block.ArenaBarrierBlock;
import de.codemorra.sheeper.block.ArenaWoolBlock;
import de.codemorra.sheeper.block.ArenaWoolSlabBlock;
import de.codemorra.sheeper.block.ArenaWoolStairBlock;
import de.codemorra.sheeper.block.ArenaWoolWallBlock;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.GameTestGroup;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * The rainbow layouts: their shared colours from positions alone and biomes that select the rainbow atmosphere, and
 * what the lava rainbow builds. {@link ArenaColors} needs Minecraft's bootstrap for its dye colours, hence GameTests.
 */
public final class ArenaRainbowGameTests {
    private static final long SEED = 0x2f6c9a3b1e5d7084L;
    private static final int SPAN = 96;

    private ArenaRainbowGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("rainbow_bands_stack_from_red_upwards", ArenaRainbowGameTests::bands));
        tests.add(new SheeperGameTests.Scenario("rainbow_patches_are_stable_large_and_complete",
                ArenaRainbowGameTests::patches));
        tests.add(new SheeperGameTests.Scenario("rainbow_biomes_select_the_rainbow_atmosphere",
                ArenaRainbowGameTests::biomes));
        tests.add(new SheeperGameTests.Scenario("lava_rainbow_builds_with_wool_and_its_fixtures",
                ArenaRainbowGameTests::lavaRainbowBlocks).in(GameTestGroup.LAVA));
        tests.add(new SheeperGameTests.Scenario("water_rainbow_builds_with_wool_and_its_fixtures",
                ArenaRainbowGameTests::waterRainbowBlocks).in(GameTestGroup.WATER));
        tests.add(new SheeperGameTests.Scenario("lightning_rainbow_builds_with_wool_and_its_fixtures",
                ArenaRainbowGameTests::lightningRainbowBlocks).in(GameTestGroup.LIGHTNING));
    }

    private static void bands(GameTestContext context) {
        List<DyeColor> rainbow = List.of(ArenaColors.RAINBOW);
        for (int height = 0; height < 2 * rainbow.size(); height++) {
            context.expect(ArenaColors.band(height, 1) == rainbow.get(height % rainbow.size()),
                    "One-block band at height " + height + " was " + ArenaColors.band(height, 1));
        }
        context.expect(ArenaColors.band(0, 3) == DyeColor.RED && ArenaColors.band(2, 3) == DyeColor.RED
                && ArenaColors.band(3, 3) == DyeColor.ORANGE, "Three-block bands must group three heights");
        // Below the base the rainbow continues downwards instead of breaking off.
        context.expect(ArenaColors.band(-1, 1) == DyeColor.PINK, "The band below red must be pink");
        context.pass();
    }

    private static void patches(GameTestContext context) {
        Set<DyeColor> seen = EnumSet.noneOf(DyeColor.class);
        int same = 0;
        int pairs = 0;
        int otherSeed = 0;
        int otherHeight = 0;
        for (int x = 0; x < SPAN; x++) {
            for (int z = 0; z < SPAN; z++) {
                DyeColor color = ArenaColors.patch(SEED, x, 64, z);
                context.expect(color == ArenaColors.patch(SEED, x, 64, z), "Patch colour must be stable");
                seen.add(color);
                if (x > 0) {
                    pairs++;
                    same += color == ArenaColors.patch(SEED, x - 1, 64, z) ? 1 : 0;
                }
                otherSeed += color != ArenaColors.patch(SEED + 1, x, 64, z) ? 1 : 0;
                otherHeight += color != ArenaColors.patch(SEED, x, 84, z) ? 1 : 0;
            }
        }
        context.expect(seen.equals(EnumSet.copyOf(List.of(ArenaColors.RAINBOW))),
                "Patches must use every rainbow colour, used " + seen);
        // Large patches: most neighbours share their colour.
        context.expect(same > pairs * 3 / 4, same + " of " + pairs + " neighbours share their colour");
        context.expect(otherSeed > SPAN * SPAN / 2, "Only " + otherSeed + " blocks differ for another seed");
        context.expect(otherHeight > SPAN * SPAN / 2, "Only " + otherHeight + " blocks differ 20 blocks higher");
        context.pass();
    }

    /**
     * The lava rainbow places nothing but arena wool and its shapes, the lava, its magma and the fixtures that keep their
     * look: rainbow geysers, the portal, the white barrier, torches, lanterns and chains, and bedrock. Its portal hall
     * and frame show several colours, and every block lies in the rainbow biome.
     */
    private static void lavaRainbowBlocks(GameTestContext context) {
        for (long seed : new long[] { 23, 42 }) {
            LavaArenaTemplate template = new LavaArenaSettings(LavaArenaVariant.RAINBOW,
                    new LavaTerrain(20, 15, true, true, true, 250)).template(ArenaSizeLimits.MIN_AREA, seed);
            // Besides its wool; looked up here, once the blocks are registered.
            Set<Block> fixtures = Set.of(Blocks.AIR, Blocks.LAVA, Blocks.MAGMA_BLOCK, Blocks.BEDROCK, Blocks.TORCH,
                    Blocks.WALL_TORCH, Blocks.LANTERN, Blocks.CHAIN, ModBlocks.ARENA_PORTAL.get());
            Set<String> foreign = new TreeSet<>();
            Set<Block> hall = new HashSet<>();
            Set<Block> frame = new HashSet<>();
            int geysers = 0;
            int width = template.size().getX();
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    if (!template.containsColumn(x, z)) {
                        continue;
                    }
                    byte kind = template.layout.entranceAt(x, z);
                    for (int y = 0; y < template.size().getY(); y++) {
                        BlockState state = template.blockAt(x, y, z);
                        if (state.is(ModBlocks.RAINBOW_GEYSER.get())) {
                            geysers++;
                        } else if (state.is(ModBlocks.ARENA_BARRIER.get())) {
                            context.expect(state.getValue(ArenaBarrierBlock.ELEMENT) == ArenaBarrierBlock.Element.RAINBOW,
                                    "The rainbow's barrier must be its white one");
                        } else if (!isWool(state.getBlock()) && !fixtures.contains(state.getBlock())) {
                            foreign.add(ForgeRegistries.BLOCKS.getKey(state.getBlock()).toString());
                        }
                        if (template.layout.entrance().portalAt(x, y, z) == LavaArenaEntrance.PORTAL_FRAME) {
                            frame.add(state.getBlock());
                        } else if ((kind == LavaArenaEntrance.CAVE || kind == LavaArenaEntrance.CAVE_ROCK)
                                && template.touchesCaveAir(x, y, z) && isWool(state.getBlock())) {
                            hall.add(state.getBlock());
                        }
                        context.expect(template.biomeAt(x, y, z).equals(ArenaBiomes.LAVA_RAINBOW),
                                "The rainbow must lie in its biome");
                    }
                }
            }
            context.expect(foreign.isEmpty(), "The lava rainbow (seed " + seed + ") must not place " + foreign);
            context.expect(geysers > 0, "The lava rainbow (seed " + seed + ") must hold geysers to check");
            context.expect(hall.size() >= 3, "The portal hall must be colourful, held " + hall.size() + " wool blocks");
            context.expect(frame.size() >= 2 && frame.stream().allMatch(ArenaRainbowGameTests::isWool),
                    "The portal frame must be wool of several colours, was " + frame);
        }
        context.pass();
    }

    /**
     * The water rainbow builds the grotto of wool alone besides its water, its glowing blocks and the portal's
     * fixtures: no seagrass, kelp or pointed dripstone; its dripping forms end in wool walls, its portal hall is
     * colourful, its frame lies in the colour patches, its barrier is the white one and the whole arena lies in its
     * biome.
     */
    private static void waterRainbowBlocks(GameTestContext context) {
        for (long seed : new long[] { 23, 42 }) {
            WaterArenaTemplate template = new WaterArenaSettings(WaterArenaVariant.RAINBOW, 26, 50)
                    .template(ArenaSizeLimits.MIN_AREA, seed);
            // Besides its wool; looked up here, once the blocks are registered.
            Set<Block> fixtures = Set.of(Blocks.AIR, Blocks.WATER, Blocks.BEDROCK, Blocks.SEA_LANTERN,
                    Blocks.GLOW_LICHEN, Blocks.CAVE_VINES, Blocks.CAVE_VINES_PLANT, Blocks.SEA_PICKLE, Blocks.TORCH,
                    Blocks.WALL_TORCH, Blocks.LANTERN, Blocks.CHAIN, ModBlocks.AIR_VENT.get(),
                    ModBlocks.ARENA_PORTAL.get());
            Set<String> foreign = new TreeSet<>();
            Set<Block> hall = new HashSet<>();
            int frame = 0;
            int walls = 0;
            int lichen = 0;
            int width = template.size().getX();
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    if (!template.containsColumn(x, z)) {
                        continue;
                    }
                    byte kind = template.layout.entranceAt(x, z);
                    for (int y = 0; y < template.size().getY(); y++) {
                        BlockState state = template.blockAt(x, y, z);
                        if (state.is(ModBlocks.ARENA_BARRIER.get())) {
                            context.expect(state.getValue(ArenaBarrierBlock.ELEMENT) == ArenaBarrierBlock.Element.RAINBOW,
                                    "The rainbow's barrier must be its white one");
                        } else if (!isWool(state.getBlock()) && !fixtures.contains(state.getBlock())) {
                            foreign.add(ForgeRegistries.BLOCKS.getKey(state.getBlock()).toString());
                        }
                        walls += state.getBlock() instanceof ArenaWoolWallBlock ? 1 : 0;
                        lichen += state.is(Blocks.GLOW_LICHEN) ? 1 : 0;
                        int layoutY = y - template.depth();
                        if (template.layout.entrance().portalAt(x, layoutY, z) == LavaArenaEntrance.PORTAL_FRAME) {
                            frame++;
                            // A frame may lie within a single patch, so its colour is checked block by block.
                            context.expect(state.is(template.rainbowWool(x, layoutY, z)),
                                    "The portal frame must be the wool of its colour patch, was " + state);
                        } else if ((kind == LavaArenaEntrance.CAVE || kind == LavaArenaEntrance.CAVE_ROCK)
                                && template.touchesCaveAir(x, layoutY, z) && isWool(state.getBlock())) {
                            hall.add(state.getBlock());
                        }
                        context.expect(template.biomeAt(x, y, z).equals(ArenaBiomes.WATER_RAINBOW),
                                "The water rainbow must lie in its biome");
                    }
                }
            }
            String name = "The water rainbow (seed " + seed + ")";
            context.expect(foreign.isEmpty(), name + " must not place " + foreign);
            context.expect(walls > 0, name + " must end its dripping forms in wool walls");
            context.expect(lichen > 0, name + " must keep its glow lichen");
            context.expect(hall.size() >= 3, "The portal hall must be colourful, held " + hall.size() + " wool blocks");
            context.expect(frame > 0, name + " must hold a portal frame to check");
        }
        context.pass();
    }

    /**
     * The lightning rainbow builds of wool alone besides its water, flowers, the carpet on its logs, the concrete of
     * its monoliths, the vanilla barrier above its plateaus' edge and the portal's fixtures: its portal hall is
     * colourful, its frame lies in the colour patches, its arena barrier is the white one and the whole arena lies in
     * its biome.
     */
    private static void lightningRainbowBlocks(GameTestContext context) {
        // The smallest arenas hold few logs, so the carpet on them is counted over both seeds.
        int carpets = 0;
        for (long seed : new long[] { 23, 42 }) {
            BasinArenaTemplate template = new LightningArenaSettings(LightningArenaVariant.RAINBOW, 15)
                    .template(ArenaSizeLimits.MIN_AREA, seed);
            // Besides its wool; looked up here, once the blocks are registered.
            Set<Block> fixtures = Set.of(Blocks.AIR, Blocks.WATER, Blocks.BEDROCK, Blocks.BARRIER, Blocks.TORCH,
                    Blocks.WALL_TORCH, Blocks.LANTERN, Blocks.CHAIN, ModBlocks.ARENA_PORTAL.get());
            Set<String> foreign = new TreeSet<>();
            Set<Block> hall = new HashSet<>();
            int frame = 0;
            int barrier = 0;
            int flowers = 0;
            int concrete = 0;
            int width = template.size().getX();
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    if (!template.containsColumn(x, z)) {
                        continue;
                    }
                    byte kind = template.layout.entranceAt(x, z);
                    for (int y = 0; y < template.size().getY(); y++) {
                        BlockState state = template.blockAt(x, y, z);
                        String id = ForgeRegistries.BLOCKS.getKey(state.getBlock()).getPath();
                        if (state.is(ModBlocks.ARENA_BARRIER.get())) {
                            context.expect(state.getValue(ArenaBarrierBlock.ELEMENT) == ArenaBarrierBlock.Element.RAINBOW,
                                    "The rainbow's barrier must be its white one");
                        } else if (state.is(BlockTags.FLOWERS)) {
                            flowers++;
                        } else if (state.is(BlockTags.WOOL_CARPETS)) {
                            carpets++;
                        } else if (id.endsWith("_concrete")) {
                            concrete++;
                        } else if (!isWool(state.getBlock()) && !fixtures.contains(state.getBlock())) {
                            foreign.add(ForgeRegistries.BLOCKS.getKey(state.getBlock()).toString());
                        }
                        barrier += state.is(Blocks.BARRIER) ? 1 : 0;
                        if (template.layout.entrance().portalAt(x, y, z) == LavaArenaEntrance.PORTAL_FRAME) {
                            frame++;
                            // A frame may lie within a single patch, so its colour is checked block by block.
                            context.expect(state.is(template.rainbowWool(x, y, z)),
                                    "The portal frame must be the wool of its colour patch, was " + state);
                        } else if ((kind == LavaArenaEntrance.CAVE || kind == LavaArenaEntrance.CAVE_ROCK)
                                && template.touchesCaveAir(x, y, z) && isWool(state.getBlock())) {
                            hall.add(state.getBlock());
                        }
                        context.expect(template.biomeAt(x, y, z).equals(ArenaBiomes.LIGHTNING_RAINBOW),
                                "The lightning rainbow must lie in its biome");
                    }
                }
            }
            String name = "The lightning rainbow (seed " + seed + ")";
            context.expect(foreign.isEmpty(), name + " must not place " + foreign);
            context.expect(barrier > 0, name + " must keep visitors off its plateaus with barrier blocks");
            context.expect(flowers > 0, name + " must grow flowers");
            context.expect(concrete > 0, name + " must build its monoliths of concrete");
            context.expect(hall.size() >= 3, "The portal hall must be colourful, held " + hall.size() + " wool blocks");
            context.expect(frame > 0, name + " must hold a portal frame to check");
        }
        context.expect(carpets > 0, "The lightning rainbow must lay carpet on its logs");
        context.pass();
    }

    private static boolean isWool(Block block) {
        return block instanceof ArenaWoolBlock || block instanceof ArenaWoolSlabBlock
                || block instanceof ArenaWoolStairBlock || block instanceof ArenaWoolWallBlock;
    }

    private static void biomes(GameTestContext context) {
        var registry = context.level.registryAccess().registryOrThrow(Registry.BIOME_REGISTRY);
        for (ResourceKey<Biome> key : List.of(ArenaBiomes.LAVA_RAINBOW, ArenaBiomes.LIGHTNING_RAINBOW,
                ArenaBiomes.WATER_RAINBOW)) {
            Holder<Biome> biome = registry.getHolderOrThrow(key);
            context.expect(ArenaBiomes.isRainbow(biome), key.location() + " must count as a rainbow biome");
            context.expect(ArenaAtmosphere.of(biome) == ArenaAtmosphere.RAINBOW,
                    key.location() + " must select the rainbow atmosphere, was " + ArenaAtmosphere.of(biome));
            context.expect(ArenaBiomes.isWater(biome) == (key == ArenaBiomes.WATER_RAINBOW),
                    key.location() + " must count as water only for the water arena");
        }
        context.expect(!ArenaBiomes.isRainbow(registry.getHolderOrThrow(ArenaBiomes.WATER_GROTTO)),
                "The grotto must not count as a rainbow biome");
        context.pass();
    }
}
