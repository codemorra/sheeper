package de.codemorra.sheeper.world.arena;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.GameTestGroup;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Compares every arena layout with its checked-in fingerprints, so any change to a layout's generated arena shows up,
 * including one caused by code that another layout shares. A fingerprint covers the template's gameplay data, its
 * biomes and its blocks in regions, so a failure names the layout, the sample and where the arena differs.
 * <p>
 * References live in {@code src/gameTest/resources/arena_fingerprints/<element>.txt}. Each run writes the actual
 * fingerprints to {@code arena-fingerprints/<element>.txt} in the GameTest report directory; a deliberate change to a
 * layout is accepted by copying only that layout's lines over the reference.
 */
public final class ArenaFingerprintGameTests {
    private static final int AREA_SMALL = ArenaSizeLimits.MIN_AREA;
    private static final int AREA_MIDDLE = 10000;
    private static final int AREA_LARGE = ArenaSizeLimits.MAX_AREA;
    private static final long SEED_SMALL = 23;
    private static final long SEED_MIDDLE = 4242;
    private static final long SEED_LARGE = -8675309123456789L;
    /** Explicit settings, never the config defaults, so a changed default does not move the references. */
    private static final LavaTerrain LAVA_TERRAIN = new LavaTerrain(15, 10, true, true, true, 400);
    private static final int LIGHTNING_WATER_PERCENT = 15;
    private static final int WATER_DEPTH = 26;
    private static final int WATER_VENT_PERCENT = 50;
    /** Height bands per quadrant: the blocks are hashed in 4 quadrants times this many bands. */
    private static final int BANDS = 4;

    private ArenaFingerprintGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(scenario("lava_layouts_match_their_fingerprints", "lava", 4, ArenaFingerprintGameTests::lavaSamples)
                .in(GameTestGroup.LAVA));
        tests.add(scenario("lightning_layouts_match_their_fingerprints", "lightning", 4, ArenaFingerprintGameTests::lightningSamples)
                .in(GameTestGroup.LIGHTNING));
        tests.add(scenario("water_layouts_match_their_fingerprints", "water", 3, ArenaFingerprintGameTests::waterSamples)
                .in(GameTestGroup.WATER));
        tests.add(new SheeperGameTests.Scenario("arena_layouts_have_distinct_salts", ArenaFingerprintGameTests::salts)
                .in(GameTestGroup.LAVA, GameTestGroup.LIGHTNING, GameTestGroup.WATER));
    }

    /**
     * Every layout of every element salts the arena seed differently; two equal salts would give two layouts the same
     * generation seed. The water layouts' biomes need the registries, so this runs here rather than in JUnit.
     */
    private static void salts(GameTestContext context) {
        Map<Long, String> seen = new HashMap<>();
        List<String> clashes = new ArrayList<>();
        for (LavaArenaVariant variant : LavaArenaVariant.values()) {
            claim(seen, clashes, variant.generationSeed(0), variant.templateId().getPath());
        }
        for (LightningArenaVariant variant : LightningArenaVariant.values()) {
            claim(seen, clashes, variant.generationSeed(0), variant.templateId().getPath());
        }
        for (WaterArenaVariant variant : WaterArenaVariant.values()) {
            claim(seen, clashes, variant.generationSeed(0), variant.templateId().getPath());
        }
        context.expect(clashes.isEmpty(), "Layouts sharing a salt: " + String.join(", ", clashes));
        context.pass();
    }

    private static void claim(Map<Long, String> seen, List<String> clashes, long salt, String layout) {
        String other = seen.putIfAbsent(salt, layout);
        if (other != null) {
            clashes.add(other + " and " + layout);
        }
    }

    /**
     * One arena to fingerprint.
     *
     * @param key identifies the sample in the reference: layout, area, seed and settings
     * @param template builds the sample's template
     */
    private record Sample(String key, Supplier<ArenaTemplate> template) {
    }

    private static List<Sample> lavaSamples() {
        List<Sample> samples = new ArrayList<>();
        for (LavaArenaVariant variant : LavaArenaVariant.values()) {
            var settings = new LavaArenaSettings(variant, LAVA_TERRAIN);
            String terrain = "crater=" + LAVA_TERRAIN.craterLakePercent() + " lava=" + LAVA_TERRAIN.lavaPercent()
                    + " lakes=" + LAVA_TERRAIN.lakes() + " rivers=" + LAVA_TERRAIN.rivers()
                    + " puddles=" + LAVA_TERRAIN.puddles() + " areaPerGeyser=" + LAVA_TERRAIN.areaPerGeyser();
            addSizes(samples, settings.templateId().getPath(), terrain, settings::template);
        }
        return samples;
    }

    private static List<Sample> lightningSamples() {
        List<Sample> samples = new ArrayList<>();
        for (LightningArenaVariant variant : LightningArenaVariant.values()) {
            var settings = new LightningArenaSettings(variant, LIGHTNING_WATER_PERCENT);
            addSizes(samples, settings.templateId().getPath(), "water=" + LIGHTNING_WATER_PERCENT, settings::template);
        }
        return samples;
    }

    private static List<Sample> waterSamples() {
        List<Sample> samples = new ArrayList<>();
        for (WaterArenaVariant variant : WaterArenaVariant.values()) {
            var settings = new WaterArenaSettings(variant, WATER_DEPTH, WATER_VENT_PERCENT);
            addSizes(samples, settings.templateId().getPath(), "depth=" + WATER_DEPTH + " vents=" + WATER_VENT_PERCENT,
                    settings::template);
        }
        return samples;
    }

    private interface TemplateFactory {
        ArenaTemplate template(int area, long seed);
    }

    private static void addSizes(List<Sample> samples, String layout, String settings, TemplateFactory factory) {
        long[][] sizes = { { AREA_SMALL, SEED_SMALL }, { AREA_MIDDLE, SEED_MIDDLE }, { AREA_LARGE, SEED_LARGE } };
        for (long[] size : sizes) {
            int area = (int) size[0];
            long seed = size[1];
            samples.add(new Sample(layout + " area=" + area + " seed=" + seed + " " + settings,
                    () -> factory.template(area, seed)));
        }
    }

    /**
     * Generates one sample per tick, because the largest arenas take seconds each and the server's watchdog limits a
     * single tick, then compares all of them with the reference and writes the actual fingerprints.
     */
    /**
     * @param layouts the element's layout count, which bounds the scene's duration; the samples themselves are built
     *        only when the scene runs, because the test catalog is also read without a bootstrapped game
     */
    private static SheeperGameTests.Scenario scenario(String name, String element, int layouts,
            Supplier<List<Sample>> sampling) {
        return new SheeperGameTests.Scenario(name, layouts * 3 + 20, context -> {
            List<Sample> samples = sampling.get();
            Map<String, String> actual = new LinkedHashMap<>();
            for (int i = 0; i < samples.size(); i++) {
                Sample sample = samples.get(i);
                context.at(i + 1, () -> actual.put(sample.key(), fingerprint(sample.template().get())));
            }
            context.at(samples.size() + 1, () -> compare(context, element, actual));
        });
    }

    private static void compare(GameTestContext context, String element, Map<String, String> actual) {
        Path written = write(element, actual);
        Map<String, String> reference = read(element);
        List<String> problems = new ArrayList<>();
        for (Map.Entry<String, String> sample : actual.entrySet()) {
            String expected = reference.get(sample.getKey());
            if (expected == null) {
                problems.add(sample.getKey() + ": no reference");
            } else if (!expected.equals(sample.getValue())) {
                problems.add(sample.getKey() + ": differs in " + differences(expected, sample.getValue()));
            }
        }
        reference.keySet().stream().filter(key -> !actual.containsKey(key))
                .forEach(key -> problems.add(key + ": in the reference but no longer generated"));
        context.expect(problems.isEmpty(), "Arena layouts differ from their fingerprints (actual fingerprints in "
                + written.toAbsolutePath() + "):\n" + String.join("\n", problems));
        context.pass();
    }

    /** Names the parts of a fingerprint that differ: gameplay data, biomes, or block regions. */
    private static String differences(String expected, String actual) {
        String[] expectedParts = expected.split(" ");
        String[] actualParts = actual.split(" ");
        if (expectedParts.length != actualParts.length) {
            return "its format";
        }
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < expectedParts.length; i++) {
            if (!expectedParts[i].equals(actualParts[i])) {
                parts.add(actualParts[i].substring(0, actualParts[i].indexOf('=')));
            }
        }
        return String.join(", ", parts);
    }

    private static Map<String, String> read(String element) {
        Map<String, String> reference = new LinkedHashMap<>();
        try (InputStream input = ArenaFingerprintGameTests.class
                .getResourceAsStream("/arena_fingerprints/" + element + ".txt")) {
            if (input == null) {
                return reference;
            }
            for (String line : new String(input.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                int separator = line.indexOf(" | ");
                if (!line.isBlank() && !line.startsWith("#") && separator > 0) {
                    reference.put(line.substring(0, separator), line.substring(separator + 3).strip());
                }
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
        return reference;
    }

    private static Path write(String element, Map<String, String> actual) {
        Path file = Path.of(System.getProperty("sheeper.gameTestReportDirectory"), "arena-fingerprints",
                element + ".txt");
        StringBuilder text = new StringBuilder("# <layout> area=<blocks²> seed=<seed> <settings> | <fingerprint>\n");
        actual.forEach((key, value) -> text.append(key).append(" | ").append(value).append('\n'));
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, text, StandardCharsets.UTF_8);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
        return file;
    }

    /**
     * Returns the fingerprint of a template: its gameplay data, its biomes at the placement's sampling points, and its
     * blocks with their entrance protection per quadrant and height band. Every value is hashed from registry names,
     * property names and exact numbers, so it stays the same across runs, machines and Java versions.
     */
    static String fingerprint(ArenaTemplate template) {
        Map<BlockState, Long> stateIds = new IdentityHashMap<>();
        int sizeX = template.size().getX();
        int sizeY = template.size().getY();
        int sizeZ = template.size().getZ();
        int band = (sizeY + BANDS - 1) / BANDS;
        long[] regions = new long[4 * BANDS];
        for (int x = 0; x < sizeX; x++) {
            for (int z = 0; z < sizeZ; z++) {
                int quadrant = (x < sizeX / 2 ? 0 : 1) + (z < sizeZ / 2 ? 0 : 2);
                for (int y = 0; y < sizeY; y++) {
                    long state = stateIds.computeIfAbsent(template.blockAt(x, y, z), ArenaFingerprintGameTests::stateId);
                    if (template.protectsEntrance(x, y, z)) {
                        state = Hasher.mix(state ^ 0x5bd1e9955bd1e995L);
                    }
                    int region = quadrant * BANDS + y / band;
                    regions[region] = Hasher.mix(regions[region] + state);
                }
            }
        }

        Hasher biomes = new Hasher();
        for (int x = 2; x < sizeX + 2; x += 4) {
            for (int z = 2; z < sizeZ + 2; z += 4) {
                for (int y = 2; y < sizeY + 2; y += 4) {
                    biomes.add(template.biomeAt(x, y, z).location().toString());
                }
            }
        }

        StringBuilder fingerprint = new StringBuilder();
        fingerprint.append("data=").append(hex(data(template))).append(" biomes=").append(hex(biomes.value));
        for (int quadrant = 0; quadrant < 4; quadrant++) {
            for (int b = 0; b < BANDS; b++) {
                // Quadrants: x low or high half, z low or high half; bands from the bottom.
                fingerprint.append(" q").append(quadrant).append('y').append(b).append('=')
                        .append(hex(regions[quadrant * BANDS + b]));
            }
        }
        return fingerprint.toString();
    }

    /** Hashes what the template tells the game beyond its blocks: size, anchors, bounds, cave, light and mob ground. */
    private static long data(ArenaTemplate template) {
        Hasher data = new Hasher();
        data.add(template.size().getX()).add(template.size().getY()).add(template.size().getZ());
        data.add(template.center()).add(template.arrival()).add(template.arrivalFacing().get3DDataValue());
        data.add(template.area());
        ArenaBoundary boundary = template.boundary(BlockPos.ZERO);
        data.add(boundary.minX()).add(boundary.minZ()).add(boundary.maxX()).add(boundary.maxZ())
                .add(boundary.bottom()).add(boundary.ceiling()).add(boundary.voidEdge() ? 1 : 0)
                .add(boundary.roofed() ? 1 : 0);
        ArenaEdge edge = boundary.edge();
        if (edge == null) {
            data.add(-1);
        } else {
            data.add(edge.centerX()).add(edge.centerZ());
            for (double coefficient : edge.coefficients()) {
                data.add(coefficient);
            }
        }
        ArenaCave cave = template.portalCave(BlockPos.ZERO);
        if (cave == null) {
            data.add(-1);
        } else {
            data.add(cave.minX()).add(cave.minY()).add(cave.minZ()).add(cave.maxX()).add(cave.maxY()).add(cave.maxZ());
        }
        for (ArenaLightShaft shaft : template.lightShafts(BlockPos.ZERO)) {
            data.add(shaft.x()).add(shaft.z()).add(shaft.radius()).add(shaft.top()).add(shaft.surface())
                    .add(shaft.bottom());
        }
        for (int x = 0; x < template.size().getX(); x++) {
            for (int z = 0; z < template.size().getZ(); z++) {
                data.add(template.holdsMobs(x, z) ? 1 : 0);
            }
        }
        return data.value;
    }

    /** Identifies a block state by its block's registry name and its properties sorted by name. */
    private static long stateId(BlockState state) {
        StringBuilder text = new StringBuilder(String.valueOf(ForgeRegistries.BLOCKS.getKey(state.getBlock())));
        state.getProperties().stream().sorted(Comparator.comparing(Property::getName))
                .forEach(property -> text.append(';').append(property.getName()).append('=')
                        .append(valueName(state, property)));
        return new Hasher().add(text.toString()).value;
    }

    private static <T extends Comparable<T>> String valueName(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    private static String hex(long value) {
        return String.format("%016x", value);
    }

    /** A 64-bit hash over a sequence of exact values; doubles count by their bits, text by its UTF-16 units. */
    private static final class Hasher {
        private long value = 0x6a09e667f3bcc908L;

        Hasher add(long next) {
            value = mix(value + next + 0x9e3779b97f4a7c15L);
            return this;
        }

        Hasher add(double next) {
            return add(Double.doubleToLongBits(next));
        }

        Hasher add(BlockPos pos) {
            return add(pos.getX()).add(pos.getY()).add(pos.getZ());
        }

        Hasher add(String text) {
            add(text.length());
            for (int i = 0; i < text.length(); i++) {
                add(text.charAt(i));
            }
            return this;
        }

        static long mix(long value) {
            value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
            value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
            return value ^ (value >>> 31);
        }
    }
}
