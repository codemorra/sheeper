package de.codemorra.sheeper.gametest;

import static de.codemorra.sheeper.gametest.GameTestGroup.ARENA;
import static de.codemorra.sheeper.gametest.GameTestGroup.GENERAL;
import static de.codemorra.sheeper.gametest.GameTestGroup.ITEMS;
import static de.codemorra.sheeper.gametest.GameTestGroup.LAVA;
import static de.codemorra.sheeper.gametest.GameTestGroup.LIGHTNING;
import static de.codemorra.sheeper.gametest.GameTestGroup.PORTAL;
import static de.codemorra.sheeper.gametest.GameTestGroup.WATER;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import de.codemorra.sheeper.block.QuicksandGameTests;
import de.codemorra.sheeper.entity.LavaContactGameTests;
import de.codemorra.sheeper.entity.LavaProjectileGameTests;
import de.codemorra.sheeper.entity.LavaSparkGameTests;
import de.codemorra.sheeper.entity.LightningGameTests;
import de.codemorra.sheeper.entity.WaterArenaGameTests;
import de.codemorra.sheeper.entity.WaterAttackGameTests;
import de.codemorra.sheeper.entity.WaterEnvironmentGameTests;
import de.codemorra.sheeper.entity.WaterLifecycleGameTests;
import de.codemorra.sheeper.gametest.SheeperGameTests.Scenario;
import de.codemorra.sheeper.menu.ArenaAltarGameTests;
import de.codemorra.sheeper.world.arena.ArenaFingerprintGameTests;
import de.codemorra.sheeper.world.arena.ArenaLayoutUnlockGameTests;
import de.codemorra.sheeper.world.arena.ArenaSeedGameTests;
import de.codemorra.sheeper.world.arena.LightningArenaWeatherGameTests;
import de.codemorra.sheeper.world.arena.ArenaRainbowGameTests;
import de.codemorra.sheeper.world.arena.ArenaSlotGameTests;
import de.codemorra.sheeper.world.arena.LavaArenaBiomeGameTests;
import de.codemorra.sheeper.world.arena.LavaArenaBoundaryGameTests;
import de.codemorra.sheeper.world.arena.ArenaTemplateGameTests;
import de.codemorra.sheeper.world.arena.WaterArenaAirGameTests;
import de.codemorra.sheeper.world.arena.WaterArenaSettingsGameTests;
import de.codemorra.sheeper.world.arena.WaterArenaTemplateGameTests;
import de.codemorra.sheeper.world.arena.WaterVoidGameTests;

/**
 * The single list of required Sheeper GameTests and their groups. Tests are
 * added by their test classes; groups are assigned here per class and may be
 * extended per scenario with {@link Scenario#in}.
 * <p>
 * Running {@link #main} prints the catalog without starting Minecraft.
 */
public final class GameTestCatalog {
    private GameTestCatalog() {
    }

    /**
     * Collects every scenario in registration order.
     *
     * @return all required scenarios, each with at least one group
     * @throws IllegalStateException if a name is used twice or a scenario has no group
     */
    public static List<Scenario> scenarios() {
        List<Scenario> scenarios = new ArrayList<>();
        register(scenarios, AdultGameTests::add, GENERAL);
        register(scenarios, WoolGameTests::add, ITEMS);
        register(scenarios, CarpetGameTests::add, ITEMS);
        register(scenarios, ArenaBarrierGameTests::add, GENERAL);
        register(scenarios, ArenaWoolGameTests::add, GENERAL);
        register(scenarios, MuttonGameTests::add, ITEMS);
        register(scenarios, LifecycleGameTests::add, GENERAL);
        register(scenarios, ElementalGameTests::add, WATER, LIGHTNING);
        register(scenarios, LavaSheeperGameTests::add, LAVA);
        register(scenarios, LavaProjectileGameTests::add, LAVA);
        register(scenarios, LavaSparkGameTests::add, LAVA);
        register(scenarios, LavaContactGameTests::add, LAVA);
        register(scenarios, LavaGeyserGameTests::add, LAVA);
        register(scenarios, WaterArenaGameTests::add, WATER);
        register(scenarios, WaterAttackGameTests::add, WATER);
        register(scenarios, WaterEnvironmentGameTests::add, WATER);
        register(scenarios, WaterLifecycleGameTests::add, WATER);
        register(scenarios, LightningGameTests::add, LIGHTNING);
        register(scenarios, QuicksandGameTests::add, LIGHTNING);
        register(scenarios, DataGameTests::add);
        register(scenarios, TestWorldGameTests::add);
        register(scenarios, SchedulerGameTests::add);
        register(scenarios, TestIsolationGameTests::add);
        register(scenarios, ReportingGameTests::add);
        register(scenarios, ArenaDimensionGameTests::add, ARENA);
        register(scenarios, ArenaTemplateGameTests::add, LAVA, ARENA);
        register(scenarios, ArenaSlotGameTests::add, ARENA);
        register(scenarios, LavaArenaBoundaryGameTests::add, LAVA, ARENA);
        register(scenarios, LavaArenaBiomeGameTests::add, LAVA, ARENA);
        register(scenarios, ArenaSeedGameTests::add, LAVA, ARENA);
        register(scenarios, ArenaLayoutUnlockGameTests::add, ARENA);
        register(scenarios, ArenaAltarGameTests::add, ITEMS, ARENA);
        register(scenarios, LightningArenaWeatherGameTests::add, LIGHTNING, ARENA);
        register(scenarios, WaterArenaSettingsGameTests::add, WATER, ARENA);
        register(scenarios, WaterArenaTemplateGameTests::add, WATER);
        register(scenarios, ArenaFingerprintGameTests::add);
        register(scenarios, ArenaRainbowGameTests::add, GENERAL);
        register(scenarios, WaterArenaAirGameTests::add, WATER, ARENA);
        register(scenarios, WaterVoidGameTests::add, WATER);
        register(scenarios, WaterVoidGameTests::addArena, WATER, ARENA);
        register(scenarios, LavaPortalGameTests::add, LAVA, PORTAL);
        register(scenarios, LavaPortalActivationGameTests::add, LAVA, PORTAL);
        register(scenarios, WaterPortalActivationGameTests::add, WATER, PORTAL);
        register(scenarios, ActivePortalGameTests::add, LAVA, PORTAL);
        register(scenarios, ArenaEncounterGameTests::add, LAVA, ARENA, PORTAL);
        register(scenarios, PortalCollapseGameTests::add, LAVA, PORTAL);
        validate(scenarios);
        return List.copyOf(scenarios);
    }

    private static void register(List<Scenario> catalog, Consumer<List<Scenario>> source, GameTestGroup... groups) {
        List<Scenario> declared = new ArrayList<>();
        source.accept(declared);
        declared.forEach(scenario -> catalog.add(scenario.in(groups)));
    }

    private static void validate(List<Scenario> scenarios) {
        Set<String> names = new HashSet<>();
        for (Scenario scenario : scenarios) {
            if (!names.add(scenario.name())) {
                throw new IllegalStateException("Duplicate GameTest name: " + scenario.name());
            }
            if (scenario.groups().isEmpty()) {
                throw new IllegalStateException("GameTest without a group: " + scenario.name());
            }
        }
    }

    /** Prints every test with its groups, followed by a summary per group. */
    public static void main(String[] arguments) {
        List<Scenario> scenarios = scenarios();
        System.out.println("Sheeper GameTests (" + scenarios.size() + "):");
        for (Scenario scenario : scenarios) {
            System.out.printf("  %s  [%s]%n", scenario.id(),
                    scenario.groups().stream().map(GameTestGroup::id).collect(Collectors.joining(", ")));
        }
        Map<GameTestGroup, Integer> counts = new EnumMap<>(GameTestGroup.class);
        scenarios.forEach(scenario -> scenario.groups().forEach(group -> counts.merge(group, 1, Integer::sum)));
        System.out.println("Groups (a test may belong to several):");
        Arrays.stream(GameTestGroup.values())
                .forEach(group -> System.out.printf("  %-10s %d%n", group.id(), counts.getOrDefault(group, 0)));
    }
}
