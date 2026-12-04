package de.codemorra.sheeper.gametest;

import java.util.List;

import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.level.LevelEvent;

/** Covers lava arena preparation and protection with mob griefing disabled. */
final class LavaArenaGameTests {
    private LavaArenaGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("lava_arena_prepares_once_in_void", LavaArenaGameTests::prepareArena));
        tests.add(new SheeperGameTests.Scenario("lava_arena_protects_terrain", LavaArenaGameTests::protectTerrain));
        tests.add(new SheeperGameTests.Scenario("lava_arena_contains_item_teleports", LavaArenaGameTests::containTeleports));
        tests.add(new SheeperGameTests.Scenario("arena_dimension_stays_dry_during_overworld_storm",
                LavaArenaGameTests::neutralDimension));
    }

    private static ServerLevel preparedLevel(GameTestContext context) {
        ServerLevel level = context.level.getServer().getLevel(SheeperArenas.DIMENSION);
        context.expect(level != null, "The Sheeper datapack dimension must be available");
        context.expect(!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING),
                "The arena should be tested with mob griefing disabled");
        SheeperArenas.LAVA.prepare(level);
        return level;
    }

    private static void neutralDimension(GameTestContext context) {
        ServerLevel overworld = context.level;
        ServerLevel arena = overworld.getServer().getLevel(SheeperArenas.DIMENSION);
        context.expect(arena != null, "The arena dimension must be available");
        var type = arena.dimensionType();
        context.expect(type.effectsLocation().equals(SheeperArenas.DIMENSION.location())
                && !type.hasSkyLight() && type.hasFixedTime() && type.timeOfDay(0) == type.timeOfDay(12000),
                "The arena type must use its own effects and a fixed time without natural skylight");

        var data = overworld.getServer().getWorldData().overworldData();
        int previousClearTime = data.getClearWeatherTime();
        int previousRainTime = data.getRainTime();
        int previousThunderTime = data.getThunderTime();
        boolean previouslyRaining = data.isRaining();
        boolean previouslyThundering = data.isThundering();
        float previousRain = overworld.getRainLevel(1);
        float previousThunder = overworld.getThunderLevel(1);

        overworld.setWeatherParameters(0, 6000, true, true);
        overworld.setRainLevel(1);
        overworld.setThunderLevel(1);
        // Simulate the weather inherited by a level when vanilla constructs it in a rainy world.
        arena.setRainLevel(1);
        arena.setThunderLevel(1);
        MinecraftForge.EVENT_BUS.post(new LevelEvent.Load(arena));
        context.at(8, () -> {
            try {
                context.expect(overworld.isRaining() && overworld.isThundering(),
                        "Changing arena weather must leave the overworld storm active");
                context.expect(arena.getRainLevel(0) == 0 && arena.getRainLevel(1) == 0
                        && arena.getThunderLevel(0) == 0 && arena.getThunderLevel(1) == 0,
                        "The arena must stay dry after loading and ticking during an overworld storm");
            } finally {
                data.setClearWeatherTime(previousClearTime);
                data.setRainTime(previousRainTime);
                data.setThunderTime(previousThunderTime);
                data.setRaining(previouslyRaining);
                data.setThundering(previouslyThundering);
                overworld.setRainLevel(previousRain);
                overworld.setThunderLevel(previousThunder);
            }
            context.pass();
        });
    }

    private static void prepareArena(GameTestContext context) {
        ServerLevel level = preparedLevel(context);
        var arena = SheeperArenas.LAVA;
        BlockPos arrival = arena.arrival();
        context.expect(level.getBlockState(arrival.below()).is(Blocks.STONE)
                && level.isEmptyBlock(arrival) && level.isEmptyBlock(arrival.above()),
                "The arrival platform must have a safe floor and room to stand");
        context.expect(level.getFluidState(new BlockPos(12, 99, 15)).is(Fluids.LAVA)
                && level.getFluidState(new BlockPos(35, 99, 32)).is(Fluids.LAVA),
                "Both basins must contain vanilla lava");
        context.expect(level.getBlockState(new BlockPos(15, 100, 23)).is(Blocks.MAGMA_BLOCK)
                && level.getBlockState(new BlockPos(1, 105, 24)).is(Blocks.BASALT),
                "The floor must contain magma and the rim must rise above the basin");
        context.expect(level.getBlockState(new BlockPos(0, 105, 24)).is(Blocks.BARRIER)
                && level.getBlockState(new BlockPos(24, 119, 24)).is(Blocks.BARRIER)
                && level.getBlockState(new BlockPos(24, 96, 24)).is(Blocks.BEDROCK),
                "The sides, roof and foundation must enclose the arena");
        int minY = level.getMinBuildHeight();
        int maxY = level.getMaxBuildHeight() - 1;
        context.expect(level.getChunk(-1, 1).isYSpaceEmpty(minY, maxY)
                && level.getChunk(3, 1).isYSpaceEmpty(minY, maxY), "Chunks outside the arena must remain empty");

        BlockPos platform = arrival.below();
        level.setBlockAndUpdate(platform, Blocks.BASALT.defaultBlockState());
        try {
            arena.prepare(level);
            context.expect(level.getBlockState(platform).is(Blocks.BASALT),
                    "Repeated preparation must preserve a completed chunk");
        } finally {
            level.setBlockAndUpdate(platform, Blocks.STONE.defaultBlockState());
        }
        context.pass();
    }

    private static void protectTerrain(GameTestContext context) {
        ServerLevel level = preparedLevel(context);
        BlockPos arrival = SheeperArenas.LAVA.arrival();
        BlockPos floor = arrival.below();
        TestPlayer player = context.player(level, Vec3.atBottomCenterOf(arrival));
        context.expect(!player.gameMode.destroyBlock(floor) && level.getBlockState(floor).is(Blocks.STONE),
                "Survival mining must preserve the arena floor");
        player.setGameMode(GameType.CREATIVE);
        context.expect(!player.gameMode.destroyBlock(floor) && level.getBlockState(floor).is(Blocks.STONE),
                "Creative mining must preserve the arena floor");
        player.setGameMode(GameType.SURVIVAL);

        InteractionHand hand = InteractionHand.MAIN_HAND;
        BlockPos clicked = floor.east();
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(clicked).add(0, 0.5, 0), Direction.UP, clicked, false);
        ItemStack cobblestone = new ItemStack(Items.COBBLESTONE);
        player.setItemInHand(hand, cobblestone);
        context.expect(player.gameMode.useItemOn(player, level, cobblestone, hand, hit) == InteractionResult.FAIL
                && level.isEmptyBlock(clicked.above()) && cobblestone.getCount() == 1,
                "Block placement must preserve the arena and the player's stack");

        ItemStack snow = new ItemStack(Items.POWDER_SNOW_BUCKET);
        player.setItemInHand(hand, snow);
        context.expect(!player.gameMode.useItemOn(player, level, snow, hand, hit).consumesAction()
                && player.getItemInHand(hand).is(Items.POWDER_SNOW_BUCKET) && level.isEmptyBlock(clicked.above()),
                "A blocked powder snow placement must preserve the filled bucket");

        player.setXRot(90);
        ItemStack water = new ItemStack(Items.WATER_BUCKET);
        player.setItemInHand(hand, water);
        context.expect(player.gameMode.useItem(player, level, water, hand) == InteractionResult.FAIL
                && player.getItemInHand(hand).is(Items.WATER_BUCKET) && level.isEmptyBlock(arrival),
                "Emptying a bucket must leave the arena dry");
        BlockPos lava = new BlockPos(12, 99, 15);
        player.standAt(Vec3.atBottomCenterOf(lava.above(2)));
        ItemStack bucket = new ItemStack(Items.BUCKET);
        player.setItemInHand(hand, bucket);
        context.expect(player.gameMode.useItem(player, level, bucket, hand) == InteractionResult.FAIL
                && player.getItemInHand(hand).is(Items.BUCKET) && level.getFluidState(lava).is(Fluids.LAVA),
                "Filling a bucket must preserve the lava source");

        level.explode(null, arrival.getX() + 0.5, arrival.getY(), arrival.getZ() + 0.5, 4,
                Explosion.BlockInteraction.DESTROY);
        context.expect(level.getBlockState(floor).is(Blocks.STONE), "Explosions must preserve the arena floor");

        TestPlayer overworldPlayer = context.player(12, 1, 16);
        context.setBlock(12, 1, 12, Blocks.STONE);
        context.expect(overworldPlayer.gameMode.destroyBlock(context.pos(12, 1, 12)),
                "Mining in the overworld must still work");
        context.pass();
    }

    private static void containTeleports(GameTestContext context) {
        ServerLevel level = preparedLevel(context);
        BlockPos arrival = SheeperArenas.LAVA.arrival();
        TestPlayer player = context.player(level, Vec3.atBottomCenterOf(arrival));
        Vec3 inside = Vec3.atBottomCenterOf(arrival.east(2));
        Vec3 aboveRoof = inside.add(0, 24, 0);
        context.expect(!ForgeEventFactory.onChorusFruitTeleport(player, inside.x, inside.y, inside.z).isCanceled()
                && ForgeEventFactory.onChorusFruitTeleport(player, aboveRoof.x, aboveRoof.y, aboveRoof.z).isCanceled(),
                "Chorus fruit must only allow targets inside the shell");

        // Put the landing center just inside the wall so the player's body would overlap it.
        Vec3 wall = new Vec3(1.1, inside.y, inside.z);
        ThrownEnderpearl pearl = new ThrownEnderpearl(level, player);
        pearl.setPos(inside);
        context.expect(!ForgeEventFactory.onEnderPearlLand(player, inside.x, inside.y, inside.z, pearl, 5, null)
                .isCanceled(),
                "Ender pearls must allow landings inside the arena");
        context.expect(ForgeEventFactory.onEnderPearlLand(player, wall.x, wall.y, wall.z, pearl, 5, null).isCanceled(),
                "Ender pearl landings must keep the entire player inside the shell");
        pearl.setPos(wall);
        context.expect(ForgeEventFactory.onEnderPearlLand(player, inside.x, inside.y, inside.z, pearl, 5, null)
                .isCanceled(),
                "The pearl impact point must be inside even when a mod adjusts the final target");

        context.expect(!MinecraftForge.EVENT_BUS.post(
                new EntityTeleportEvent.TeleportCommand(player, aboveRoof.x, aboveRoof.y, aboveRoof.z)),
                "Operator teleport commands must remain available");
        context.pass();
    }
}
