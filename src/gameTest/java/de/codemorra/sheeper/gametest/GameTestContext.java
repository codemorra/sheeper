package de.codemorra.sheeper.gametest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import com.electronwill.nightconfig.core.CommentedConfig;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.config.ArenaConfig;
import de.codemorra.sheeper.config.LightningSheeperConfig;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.config.SheeperConfig;
import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.entity.SheeperEntity;
import de.codemorra.sheeper.entity.WaterSheeperEntity;
import de.codemorra.sheeper.event.ArenaPortalCollapsedEvent;
import de.codemorra.sheeper.world.WaterArenaData;
import de.codemorra.sheeper.registry.ModEntities;
import de.codemorra.sheeper.world.arena.ArenaTestState;
import de.codemorra.sheeper.world.arena.LavaArenaVariant;
import de.codemorra.sheeper.world.arena.LightningArenaVariant;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Owns one sequential GameTest scene and restores its settings on success,
 * assertion failure, or timeout. Only test-world entities and settings are
 * touched. Scheduled actions run in a fixed order, see {@link TickScheduler}.
 * Scene coordinates use floor y=0; Minecraft loads that floor one block above
 * the structure block used as GameTestHelper's origin.
 */
public final class GameTestContext implements AutoCloseable {
    private static GameTestContext active;

    final GameTestHelper helper;
    public final ServerLevel level;
    final List<Explosion> explosions = new ArrayList<>();
    final List<PlayLevelSoundEvent.AtPosition> explosionSounds = new ArrayList<>();
    final List<ArenaPortalCollapsedEvent> collapsedPortals = new ArrayList<>();
    private final List<TestPlayer> players = new ArrayList<>();
    private final Map<ForgeConfigSpec, CommentedConfig> originalConfigs = new LinkedHashMap<>();
    private final List<Runnable> ruleRestorers = new ArrayList<>();
    private final AABB bounds;
    private final long startTick;
    private final TickScheduler scheduler;
    private boolean closed;

    /**
     * @param helper   the helper of the running test
     * @param lastTick last tick of the scene, counted from its start, that actions may be scheduled for
     */
    GameTestContext(GameTestHelper helper, int lastTick) {
        closeActive();
        this.helper = helper;
        level = helper.getLevel();
        startTick = helper.getTick();
        scheduler = new TickScheduler(lastTick, this::guarded);
        // The scheduler is driven by one callback per tick. All of them are registered here, outside of
        // Minecraft's own tick loop, because registering from inside a callback changes the map that
        // Minecraft is iterating. Callbacks that fall due in the same tick are equivalent: whichever
        // runs first runs everything that is due, in order.
        for (int tick = 0; tick <= lastTick; tick++) {
            helper.runAtTickTime(startTick + tick, this::runScheduledActions);
        }
        bounds = new AABB(pos(0, 0, 0), pos(24, 9, 24)).inflate(3);
        clearEntities();
        restoreWeatherOnClose();
        for (ForgeConfigSpec spec : List.of(SheeperConfig.SPEC, ArenaConfig.SPEC, LavaSheeperConfig.SPEC,
                LightningSheeperConfig.SPEC, WaterSheeperConfig.SPEC)) {
            CommentedConfig original = ConfigTracker.INSTANCE.configSets().get(ModConfig.Type.SERVER).stream()
                    .filter(config -> config.getSpec() == spec)
                    .findFirst().map(ModConfig::getConfigData)
                    .orElseThrow(() -> new IllegalStateException("Sheeper server config is not loaded"));
            originalConfigs.put(spec, original);
        }
        // ConfigValue.set() on a file-backed spec autosaves. Isolate each server
        // spec in memory so scenes never modify the test world's config files.
        originalConfigs.keySet().forEach(spec -> {
            CommentedConfig sceneConfig = CommentedConfig.inMemory();
            spec.correct(sceneConfig);
            spec.setConfig(sceneConfig);
        });
        active = this;
        MinecraftForge.EVENT_BUS.register(this);
        set(SheeperConfig.NATURAL_SPAWN_CHANCE_PERCENT, 0.0);
        // Disable local storm weather in shared test scenes.
        set(LightningSheeperConfig.LIGHTNING_STORM_ENABLED, false);
        // Portals choose the smallest, quickest to clean up layout, so a scene's arenas are released in time for the
        // next one and the layout never depends on a random seed; scenes about another layout choose it.
        onlyLayout(LavaArenaVariant.MOUNTAINS);
        rule(GameRules.RULE_MOBGRIEFING, false);
        rule(GameRules.RULE_DOMOBLOOT, true);
        rule(GameRules.RULE_DOBLOCKDROPS, true);
        rule(GameRules.RULE_DOMOBSPAWNING, false);
        rule(GameRules.RULE_DOFIRETICK, false);
        rule(GameRules.RULE_NATURAL_REGENERATION, false);
        int oldRandomTicks = level.getGameRules().getInt(GameRules.RULE_RANDOMTICKING);
        level.getGameRules().getRule(GameRules.RULE_RANDOMTICKING).set(0, level.getServer());
        ruleRestorers.add(() -> level.getGameRules().getRule(GameRules.RULE_RANDOMTICKING)
                .set(oldRandomTicks, level.getServer()));
    }

    /** Closes the scene that is still open, if any. A cleanup failure is logged since the caller cannot act on it. */
    static void closeActive() {
        if (active != null) {
            try {
                active.close();
            } catch (RuntimeException failure) {
                SheeperMod.LOGGER.error("Could not clean up the previous GameTest scene", failure);
            }
        }
    }

    /**
     * Waits for every arena chunk to expose and tick its entities before actions
     * begin. Scenes that use arena reservations also wait for the arenas of earlier
     * tests to be released and start with an empty registry, see {@link ArenaTestState}.
     *
     * @param helper     the helper of the starting test
     * @param usesArenas whether the scene reserves arenas in the arena dimension
     */
    static void requireReady(GameTestHelper helper, boolean usesArenas) {
        ServerLevel level = helper.getLevel();
        BlockPos min = helper.absolutePos(BlockPos.ZERO);
        BlockPos max = helper.absolutePos(new BlockPos(23, 0, 23));
        for (int chunkX = min.getX() >> 4; chunkX <= max.getX() >> 4; chunkX++) {
            for (int chunkZ = min.getZ() >> 4; chunkZ <= max.getZ() >> 4; chunkZ++) {
                long chunk = net.minecraft.world.level.ChunkPos.asLong(chunkX, chunkZ);
                BlockPos position = new BlockPos(chunkX * 16, min.getY(), chunkZ * 16);
                if (!level.areEntitiesLoaded(chunk) || !level.isPositionEntityTicking(position)) {
                    helper.fail("Waiting for arena chunks and entity tracking to become ready");
                }
            }
        }
        ServerLevel arenas = level.getServer().getLevel(SheeperArenas.DIMENSION);
        if (usesArenas && arenas != null) {
            ArenaTestState.awaitIdleAndReset(arenas).ifPresent(pending -> helper
                    .fail("Waiting for the arenas of earlier tests to be released: " + pending));
            SheeperMod.LOGGER.info("Arena registry is empty {} ticks after the test was prepared", helper.getTick());
        }
    }

    /**
     * Captures explosions at this scene, including real Forge detonation events.
     */
    @SubscribeEvent
    public void onExplosion(ExplosionEvent.Detonate event) {
        if (event.getLevel() == level && bounds.contains(event.getExplosion().getPosition())) {
            explosions.add(event.getExplosion());
        }
    }

    @SubscribeEvent
    public void onExplosionSound(PlayLevelSoundEvent.AtPosition event) {
        if (event.getLevel() == level && event.getSound() == SoundEvents.GENERIC_EXPLODE
                && bounds.contains(event.getPosition())) {
            explosionSounds.add(event);
        }
    }

    @SubscribeEvent
    public void onPortalCollapsed(ArenaPortalCollapsedEvent event) {
        if (event.overworld() == level && bounds.contains(Vec3.atCenterOf(event.reservation().portal()))) {
            collapsedPortals.add(event);
        }
    }

    public <T> void set(ForgeConfigSpec.ConfigValue<T> value, T replacement) {
        value.set(replacement);
    }

    /** Gives every new arena of an element the same area by narrowing its random range to one value. */
    public void fixedArea(ArenaPortalBlock.Type element, int area) {
        switch (element) {
            case LAVA -> {
                set(LavaSheeperConfig.LAVA_RANDOM_MIN_AREA, area);
                set(LavaSheeperConfig.LAVA_RANDOM_MAX_AREA, area);
            }
            case LIGHTNING -> {
                set(LightningSheeperConfig.RANDOM_MIN_AREA, area);
                set(LightningSheeperConfig.RANDOM_MAX_AREA, area);
            }
            case WATER -> {
                set(WaterSheeperConfig.RANDOM_MIN_AREA, area);
                set(WaterSheeperConfig.RANDOM_MAX_AREA, area);
            }
        }
    }

    /** Enables only one lava arena layout, so every new lava portal of the scene chooses it. */
    public void onlyLayout(LavaArenaVariant layout) {
        set(LavaSheeperConfig.MOUNTAINS_LAYOUT_ENABLED, layout == LavaArenaVariant.MOUNTAINS);
        set(LavaSheeperConfig.ISLAND_LAYOUT_ENABLED, layout == LavaArenaVariant.ISLAND);
        set(LavaSheeperConfig.VOID_LAYOUT_ENABLED, layout == LavaArenaVariant.VOID);
        set(LavaSheeperConfig.CAVE_LAYOUT_ENABLED, layout == LavaArenaVariant.CAVE);
        set(LavaSheeperConfig.RAINBOW_LAYOUT_ENABLED, layout == LavaArenaVariant.RAINBOW);
    }

    /** Enables only one lightning arena layout, so every new lightning portal of the scene chooses it. */
    public void onlyLayout(LightningArenaVariant layout) {
        set(LightningSheeperConfig.FOREST_LAYOUT_ENABLED, layout == LightningArenaVariant.FOREST);
        set(LightningSheeperConfig.ISLAND_LAYOUT_ENABLED, layout == LightningArenaVariant.ISLAND);
        set(LightningSheeperConfig.DESERT_LAYOUT_ENABLED, layout == LightningArenaVariant.DESERT);
        set(LightningSheeperConfig.VOID_LAYOUT_ENABLED, layout == LightningArenaVariant.VOID);
        set(LightningSheeperConfig.RAINBOW_LAYOUT_ENABLED, layout == LightningArenaVariant.RAINBOW);
    }

    public void rule(GameRules.Key<GameRules.BooleanValue> key, boolean value) {
        boolean old = level.getGameRules().getBoolean(key);
        ruleRestorers.add(() -> level.getGameRules().getRule(key).set(old, level.getServer()));
        level.getGameRules().getRule(key).set(value, level.getServer());
    }

    /** Restores difficulty even when the scenario fails or times out. */
    public void difficulty(Difficulty difficulty) {
        Difficulty old = level.getDifficulty();
        ruleRestorers.add(() -> level.getServer().setDifficulty(old, true));
        level.getServer().setDifficulty(difficulty, true);
    }

    public BlockPos pos(int x, int y, int z) {
        return helper.absolutePos(new BlockPos(x, y + 1, z));
    }

    public void setBlock(int x, int y, int z, Block block) {
        setBlock(x, y, z, block.defaultBlockState());
    }

    public void setBlock(int x, int y, int z, BlockState state) {
        helper.setBlock(x, y + 1, z, state);
    }

    void assertBlockPresent(Block block, int x, int y, int z) {
        helper.assertBlockPresent(block, x, y + 1, z);
    }

    public Vec3 point(int x, int y, int z) {
        return Vec3.atBottomCenterOf(pos(x, y, z));
    }

    /**
     * Combat-only scenes bypass startup; preparation scenarios use the real
     * lifecycle.
     */
    public WaterSheeperEntity readyForCombat(WaterSheeperEntity boss) {
        WaterArenaData.get(level).finishStartup(boss.getUUID());
        return boss;
    }

    public TestPlayer player(int x, int y, int z) {
        return player(level, point(x, y, z));
    }

    public TestPlayer player(ServerLevel playerLevel, Vec3 position) {
        return attachPlayer(new TestPlayer(playerLevel, position));
    }

    TestPlayer attachPlayer(TestPlayer player) {
        players.add(player);
        player.registerServerPlayer();
        ServerLevel playerLevel = player.getLevel();
        playerLevel.addNewPlayer(player);
        expect(playerLevel.players().contains(player)
                && playerLevel.getServer().getPlayerList().getPlayer(player.getUUID()) == player,
                "Test player must participate in both world ticks and server UUID lookups");
        return player;
    }

    void disconnectPlayer(TestPlayer player) {
        players.remove(player);
        removePlayer(player);
    }

    private void removePlayer(TestPlayer player) {
        MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(player));
        player.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        player.unregisterServerPlayer();
    }

    SheeperEntity sheeper(int x, int y, int z, boolean baby, boolean ai) {
        SheeperEntity sheeper = spawn(ModEntities.SHEEPER.get(), x, y, z);
        sheeper.setAge(baby ? -24000 : 0);
        sheeper.setNoAi(!ai);
        return sheeper;
    }

    public <E extends Entity> E spawn(EntityType<E> type, int x, int y, int z) {
        E entity = helper.spawn(type, x, y + 1, z);
        if (entity instanceof Mob mob) {
            mob.setPersistenceRequired();
        }
        return entity;
    }

    ItemEntity item(Item item, int count, int x, int y, int z) {
        Vec3 position = point(x, y, z);
        ItemEntity entity = new ItemEntity(level, position.x, position.y, position.z, new ItemStack(item, count));
        entity.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(entity);
        return entity;
    }

    int count(Item item) {
        return entities(ItemEntity.class).stream().filter(entity -> entity.getItem().is(item))
                .mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    /**
     * Restricts loot assertions to this mod's items rather than unrelated world
     * drops.
     */
    List<ItemEntity> sheeperDrops() {
        return entities(ItemEntity.class).stream().filter(entity -> {
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(entity.getItem().getItem());
            return id != null && id.getNamespace().equals(SheeperMod.MODID);
        }).toList();
    }

    public <T extends Entity> List<T> entities(Class<T> type) {
        return level.getEntitiesOfClass(type, bounds, entity -> !entity.isRemoved());
    }

    /**
     * Schedules an action relative to the prepared scene's first tick. Actions of the same tick run
     * in registration order; an action registered by a running action for its own tick runs after the
     * ones already registered. See {@link TickScheduler} for the complete rules.
     *
     * @param tick   scene tick, counted from the start of the scene
     * @param action the action to run
     * @throws IllegalArgumentException if the tick is outside the scene
     * @throws IllegalStateException    if the tick has already been passed
     */
    public void at(int tick, Runnable action) {
        scheduler.schedule(tick, action);
    }

    /**
     * @return the scene tick whose actions are running, so that later checks can be scheduled relative
     *         to a condition that has just been met
     */
    public int tick() {
        return scheduler.currentTick();
    }

    /**
     * Checks a condition in every tick of a window and runs {@code then} in the first tick in which
     * it holds. The test fails if it does not hold by {@code untilTick}.
     *
     * @param fromTick    first tick that is checked
     * @param untilTick   last tick that is checked, the upper bound of the wait
     * @param description what is waited for, used in the failure message
     * @param condition   the condition to wait for
     * @param state       describes the relevant state for the failure message, or {@code null}
     * @param then        runs in the tick in which the condition holds
     */
    public void awaitCondition(int fromTick, int untilTick, String description, BooleanSupplier condition,
            Supplier<String> state, Runnable then) {
        scheduler.await(fromTick, untilTick, description, condition, state, helper::fail, then);
    }

    /** Same as the full variant, without a description of the state. */
    public void awaitCondition(int fromTick, int untilTick, String description, BooleanSupplier condition,
            Runnable then) {
        awaitCondition(fromTick, untilTick, description, condition, null, then);
    }

    private void runScheduledActions() {
        if (!closed) {
            scheduler.runUntil((int) (helper.getTick() - startTick));
        }
    }

    private Runnable guarded(Runnable action) {
        return () -> {
            if (closed)
                return;
            try {
                action.run();
            } catch (RuntimeException failure) {
                closeAfterFailure(failure);
                throw failure;
            }
        };
    }

    public void expect(boolean condition, String message) {
        if (!condition) {
            helper.fail(message);
        }
    }

    public void near(double actual, double expected, String message) {
        expect(Math.abs(actual - expected) < 0.0001,
                message + ": expected " + expected + ", got " + actual);
    }

    public void pass() {
        close();
        helper.succeed();
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        MinecraftForge.EVENT_BUS.unregister(this);
        clearEntities();
        for (TestPlayer player : players) {
            removePlayer(player);
        }
        originalConfigs.forEach((spec, original) -> spec.setConfig(original));
        for (int index = ruleRestorers.size() - 1; index >= 0; index--) {
            ruleRestorers.get(index).run();
        }
        if (active == this) {
            active = null;
        }
        // Last, so that a failure here cannot keep the scene's own settings from being restored.
        // Test players are gone, which would otherwise delay the cleanup of their arena.
        ServerLevel arenas = level.getServer().getLevel(SheeperArenas.DIMENSION);
        if (arenas != null) {
            ArenaTestState.releaseAll(arenas);
        }
    }

    /** Closes the scene after the test has already failed, keeping a failure of the cleanup as a suppressed one. */
    void closeAfterFailure(RuntimeException failure) {
        try {
            close();
        } catch (RuntimeException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
    }

    /**
     * Restores the overworld's weather and every level's rain and thunder strength when the scene
     * ends, whatever the outcome, because a test may start a storm.
     */
    private void restoreWeatherOnClose() {
        var data = level.getServer().getWorldData().overworldData();
        int clearTime = data.getClearWeatherTime();
        int rainTime = data.getRainTime();
        int thunderTime = data.getThunderTime();
        boolean raining = data.isRaining();
        boolean thundering = data.isThundering();
        Map<ServerLevel, float[]> levels = new LinkedHashMap<>();
        level.getServer().getAllLevels()
                .forEach(each -> levels.put(each, new float[] { each.getRainLevel(1), each.getThunderLevel(1) }));
        ruleRestorers.add(() -> {
            data.setClearWeatherTime(clearTime);
            data.setRainTime(rainTime);
            data.setThunderTime(thunderTime);
            data.setRaining(raining);
            data.setThundering(thundering);
            levels.forEach((each, strength) -> {
                each.setRainLevel(strength[0]);
                each.setThunderLevel(strength[1]);
            });
        });
    }

    private void clearEntities() {
        // discard() avoids creating death bursts or loot while preparing/clearing a
        // scene.
        for (Entity entity : level.getEntitiesOfClass(Entity.class, bounds)) {
            if (!(entity instanceof net.minecraft.world.entity.player.Player)) {
                entity.discard();
            }
        }
    }
}
