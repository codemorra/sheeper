package de.codemorra.sheeper.world.arena;

import java.util.SplittableRandom;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Shapes a volcanic basin before placing its lava lakes and surface materials. */
final class LavaArenaTemplate implements ArenaTemplate {
    static final ResourceLocation ID = ResourceLocations.create(SheeperMod.MODID, "lava");
    static final int HEIGHT = 24;
    private static final int FLOOR = 4;
    private static final byte LAKE = 1;
    private static final byte PLATFORM = 2;
    private static final byte MAGMA = 3;

    private final ArenaShape shape;
    private final Vec3i size;
    private final byte[][] surface;
    private final byte[][] features;

    LavaArenaTemplate(int area, long seed) {
        shape = new ArenaShape(area, seed);
        size = new Vec3i(shape.width(), HEIGHT, shape.width());
        surface = new byte[shape.width()][shape.width()];
        features = new byte[shape.width()][shape.width()];

        SplittableRandom details = new SplittableRandom(seed ^ 0x3845adec1cfabe31L);
        shapeTerrain(details.nextDouble() * 20);
        decorate(details, Math.sqrt(area / Math.PI));
    }

    private void shapeTerrain(double phase) {
        for (int x = 0; x < size.getX(); x++) {
            for (int z = 0; z < size.getZ(); z++) {
                float distance = shape.distanceToRim(x, z);
                double unevenness = Math.sin(x * 0.13 + phase) + Math.cos(z * 0.15 - phase);
                int platformDistance = Math.max(Math.abs(x - shape.center()), Math.abs(z - shape.center()));
                int floor = FLOOR + Math.min(Math.max(0, platformDistance - 3),
                        Mth.floor((unevenness + 2) * 0.7));
                double ridge = Math.max(0, 1 - Math.abs(distance + 4) / 7);
                surface[x][z] = (byte) (floor + Mth.floor(ridge * (10 + 3 * unevenness)));
            }
        }
    }

    private void decorate(SplittableRandom details, double radius) {
        double heading = details.nextDouble() * 2 * Math.PI;
        int center = shape.center();
        Lake first = new Lake(Math.cos(heading) * radius * 0.47, Math.sin(heading) * radius * 0.47,
                radius * (0.15 + details.nextDouble() * 0.07), details.nextDouble() * 30);
        Lake second = new Lake(-first.x, -first.z, radius * (0.15 + details.nextDouble() * 0.07), first.phase + 8);
        for (int x = 0; x < size.getX(); x++) {
            for (int z = 0; z < size.getZ(); z++) {
                int dx = x - center;
                int dz = z - center;
                if (Math.abs(dx) <= 3 && Math.abs(dz) <= 3) {
                    surface[x][z] = FLOOR;
                    features[x][z] = PLATFORM;
                } else if (shape.distanceToRim(x, z) > 5 && (first.covers(dx, dz) || second.covers(dx, dz))) {
                    features[x][z] = LAKE;
                } else if (Math.max(Math.abs(dx), Math.abs(dz)) > 4 && details.nextInt(18) == 0) {
                    features[x][z] = MAGMA;
                }
            }
        }
    }

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public Vec3i size() {
        return size;
    }

    @Override
    public BlockPos arrival() {
        return new BlockPos(shape.center(), FLOOR + 1, shape.center());
    }

    int area() {
        return shape.area();
    }

    @Override
    public boolean containsColumn(int x, int z) {
        return shape.contains(x, z);
    }

    @Override
    public boolean isInsideShell(int x, int z) {
        return shape.isInsideShell(x, z);
    }

    @Override
    public BlockState blockAt(int x, int y, int z) {
        if (!containsColumn(x, z)) {
            return Blocks.AIR.defaultBlockState();
        }
        if (y == 0) {
            return Blocks.BEDROCK.defaultBlockState();
        }
        if (y == HEIGHT - 1) {
            return Blocks.BARRIER.defaultBlockState();
        }
        byte feature = features[x][z];
        if (feature == LAKE) {
            if (y <= FLOOR - 3) {
                return Blocks.BLACKSTONE.defaultBlockState();
            }
            return y < FLOOR ? Blocks.LAVA.defaultBlockState() : Blocks.AIR.defaultBlockState();
        }
        int top = surface[x][z];
        if (y > top) {
            return (isInsideShell(x, z) ? Blocks.AIR : Blocks.BARRIER).defaultBlockState();
        }
        if (feature == PLATFORM) {
            return Blocks.STONE.defaultBlockState();
        }
        if (y == top && feature == MAGMA) {
            return Blocks.MAGMA_BLOCK.defaultBlockState();
        }
        return (shape.distanceToRim(x, z) < 0 ? Blocks.BASALT : Blocks.BLACKSTONE).defaultBlockState();
    }

    private record Lake(double x, double z, double radius, double phase) {
        boolean covers(int dx, int dz) {
            double px = (dx - x) / radius;
            double pz = (dz - z) / radius;
            return px * px + pz * pz < 1 + 0.18 * Math.sin(dx * 0.39 + dz * 0.28 + phase);
        }
    }
}
