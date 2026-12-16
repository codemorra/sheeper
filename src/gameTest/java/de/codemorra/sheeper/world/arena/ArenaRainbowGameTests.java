package de.codemorra.sheeper.world.arena;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.biome.Biome;

/**
 * The rainbow layouts' shared parts: colours from positions alone, the shared portal hall and the biomes that select
 * the rainbow atmosphere. {@link ArenaColors} needs Minecraft's bootstrap for its dye colours, hence GameTests.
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
        tests.add(new SheeperGameTests.Scenario("rainbow_spots_lie_on_a_mostly_white_ground",
                ArenaRainbowGameTests::spots));
        tests.add(new SheeperGameTests.Scenario("rainbow_hall_builds_with_arena_wool", ArenaRainbowGameTests::hall));
        tests.add(new SheeperGameTests.Scenario("rainbow_biomes_select_the_rainbow_atmosphere",
                ArenaRainbowGameTests::biomes));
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

    private static void spots(GameTestContext context) {
        int white = 0;
        for (int x = 0; x < SPAN; x++) {
            for (int z = 0; z < SPAN; z++) {
                DyeColor color = ArenaColors.spotted(SEED, x, 64, z);
                if (color == DyeColor.WHITE) {
                    white++;
                } else {
                    context.expect(color == ArenaColors.patch(SEED, x, 64, z),
                            "A spot must take its patch's colour at " + x + ", " + z);
                }
            }
        }
        context.expect(white > SPAN * SPAN / 2 && white < SPAN * SPAN,
                white + " of " + SPAN * SPAN + " blocks white; the ground must be mostly white with spots");
        context.pass();
    }

    private static void hall(GameTestContext context) {
        PortalHallStyle style = PortalHallStyle.RAINBOW;
        for (int height = 1; height <= ArenaColors.RAINBOW.length; height++) {
            context.expect(style.wall(height, height * 31L) == ArenaColors.wool(ArenaColors.band(height - 1, 1)),
                    "The hall's wall at height " + height + " must be its rainbow band");
        }
        context.expect(style.wall(1, 0) == ArenaColors.wool(DyeColor.RED), "The lowest wall row must be red");
        boolean coloured = false;
        for (int x = 0; x < SPAN; x++) {
            for (int z = 0; z < SPAN; z++) {
                // Cracked or not, the rainbow floor is the spotted arena wool.
                var floor = style.floor(SEED, x, 64, z, (x + z) % 2 == 0);
                context.expect(floor == ArenaColors.wool(ArenaColors.spotted(SEED, x, 64, z)),
                        "The hall's floor must be spotted arena wool at " + x + ", " + z);
                coloured |= floor != ArenaColors.wool(DyeColor.WHITE);
            }
        }
        context.expect(coloured, "The hall's floor must have coloured spots");
        context.expect(PortalHallStyle.BLACKSTONE.wall(3, 7) == PortalHallStyle.BLACKSTONE.masonry()[7 % 4]
                && PortalHallStyle.BLACKSTONE.floor(SEED, 0, 64, 0, true) == PortalHallStyle.BLACKSTONE.crackedFloor(),
                "Other halls must keep their masonry and floor");
        context.pass();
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
