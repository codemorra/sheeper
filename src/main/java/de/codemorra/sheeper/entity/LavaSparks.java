package de.codemorra.sheeper.entity;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.config.SheeperConfig;
import de.codemorra.sheeper.world.arena.ArenaPortals;
import de.codemorra.sheeper.world.arena.ArenaProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;

/**
 * Spark emissions of one Lava Sheeper. Every emission is either a visual ember burst or a hazardous spark.
 * A hazardous spark is a short server-simulated arc rather than an entity: the packets that draw its trail
 * use the same positions as the collision checks, and it is dropped when its owner dies or unloads.
 */
final class LavaSparks {
    /** Upper bound for simultaneously simulated sparks; the minimum interval and range stay below it. */
    static final int MAX_ACTIVE = 8;
    private static final double SPEED_BLOCKS_PER_TICK = 0.3D;
    private static final double GRAVITY_BLOCKS_PER_TICK_SQUARED = 0.03D;
    private static final double HIT_MARGIN = 0.1D;
    private static final int MAX_AGE_TICKS = 60;
    private static final double MIN_PITCH_DEGREES = -5.0D;
    private static final double MAX_PITCH_DEGREES = 35.0D;
    /** Distance from the body center, which keeps the emission point inside the mob's own hitbox. */
    private static final double EMISSION_OFFSET = 0.3D;

    private final LavaSheeperEntity owner;
    private final List<Spark> active = new ArrayList<>();
    private int ticksUntilEmission;

    LavaSparks(LavaSheeperEntity owner) {
        this.owner = owner;
    }

    int activeCount() {
        return active.size();
    }

    /** Advances sparks in flight and starts the next emission when due. Call on the server only. */
    void tick() {
        if (!(owner.level instanceof ServerLevel level)) {
            return;
        }
        if (!owner.isAlive()) {
            active.clear();
            return;
        }
        for (Iterator<Spark> iterator = active.iterator(); iterator.hasNext();) {
            if (advance(level, iterator.next())) {
                iterator.remove();
            }
        }
        // Mobs without AI stay inert so test scenes can control emissions explicitly.
        if (owner.isNoAi()) {
            return;
        }
        if (ticksUntilEmission <= 0) {
            // The first emission is randomized so mobs spawned together do not spark in unison.
            ticksUntilEmission = 1 + owner.getRandom().nextInt(intervalTicks());
        }
        if (--ticksUntilEmission <= 0) {
            emit(level);
            ticksUntilEmission = intervalTicks();
        }
    }

    private void emit(ServerLevel level) {
        RandomSource random = owner.getRandom();
        double yaw = random.nextDouble() * Math.PI * 2.0D;
        double pitch = Math.toRadians(MIN_PITCH_DEGREES + (MAX_PITCH_DEGREES - MIN_PITCH_DEGREES) * random.nextDouble());
        Vec3 direction = new Vec3(Math.cos(pitch) * Math.cos(yaw), Math.sin(pitch), Math.cos(pitch) * Math.sin(yaw));
        Vec3 origin = new Vec3(owner.getX(), owner.getY(0.6D), owner.getZ()).add(direction.scale(EMISSION_OFFSET));
        boolean hazardous = random.nextDouble() * 100.0D < LavaSheeperConfig.SPARK_HAZARD_CHANCE_PERCENT.get();
        if (hazardous && active.size() < MAX_ACTIVE) {
            launch(origin, direction);
        } else {
            level.sendParticles(ParticleTypes.LAVA, origin.x, origin.y, origin.z, 3, 0.15D, 0.1D, 0.15D, 0.0D);
        }
    }

    /** Starts a hazardous spark with the configured range along a fixed direction. */
    Spark launch(Vec3 origin, Vec3 direction) {
        Spark spark = new Spark(origin, direction.normalize().scale(SPEED_BLOCKS_PER_TICK),
                LavaSheeperConfig.SPARK_RANGE_BLOCKS.get());
        active.add(spark);
        if (owner.level instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.LAVA, origin.x, origin.y, origin.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        return spark;
    }

    /** Moves one spark by one tick and resolves its hit; returns whether the spark has ended. */
    boolean advance(Spark spark) {
        return owner.level instanceof ServerLevel level && advance(level, spark);
    }

    private boolean advance(ServerLevel level, Spark spark) {
        if (spark.finished) {
            return true;
        }
        spark.age++;
        spark.velocity = spark.velocity.subtract(0.0D, GRAVITY_BLOCKS_PER_TICK_SQUARED, 0.0D);
        double speed = spark.velocity.length();
        double distance = Math.min(spark.remainingRange, speed);
        Vec3 start = spark.position;
        Vec3 end = start.add(spark.velocity.scale(distance / speed));
        if (!level.hasChunkAt(new BlockPos(end))) {
            spark.finished = true;
            return true;
        }

        BlockHitResult block = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, owner));
        // Only players in front of the first solid block can be hit.
        Vec3 limit = block.getLocation();
        Player player = firstPlayerHit(level, start, limit);
        if (player != null) {
            LavaSheeperEntity.ignite(player,
                    SheeperConfig.secondsToTicks(LavaSheeperConfig.SPARK_PLAYER_IGNITE_SECONDS.get()));
            showImpact(level, limit);
            spark.finished = true;
        } else if (block.getType() == HitResult.Type.BLOCK) {
            igniteBlock(level, block);
            showImpact(level, limit);
            spark.finished = true;
        } else {
            level.sendParticles(ParticleTypes.SMALL_FLAME, end.x, end.y, end.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            spark.position = end;
            spark.remainingRange -= distance;
            spark.finished = spark.remainingRange <= 1.0E-6D || spark.age >= MAX_AGE_TICKS;
        }
        return spark.finished;
    }

    private Player firstPlayerHit(ServerLevel level, Vec3 start, Vec3 end) {
        Player nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (Player player : level.getEntitiesOfClass(Player.class, new AABB(start, end).inflate(1.0D),
                candidate -> candidate.isAlive() && !candidate.isSpectator() && !candidate.isCreative())) {
            AABB box = player.getBoundingBox().inflate(HIT_MARGIN);
            Optional<Vec3> hit = box.contains(start) ? Optional.of(start) : box.clip(start, end);
            if (hit.isPresent() && hit.get().distanceToSqr(start) < nearestDistance) {
                nearest = player;
                nearestDistance = hit.get().distanceToSqr(start);
            }
        }
        return nearest;
    }

    private void igniteBlock(ServerLevel level, BlockHitResult hit) {
        double chance = LavaSheeperConfig.SPARK_BLOCK_IGNITE_CHANCE_PERCENT.get();
        if (chance <= 0.0D || owner.getRandom().nextDouble() * 100.0D >= chance
                || !ForgeEventFactory.getMobGriefingEvent(level, owner)) {
            return;
        }
        BlockPos target = hit.getBlockPos();
        BlockPos firePos = target.relative(hit.getDirection());
        if (protectsTerrain(level, target) || protectsTerrain(level, firePos) || !level.isEmptyBlock(firePos)) {
            return;
        }
        BlockState fire = BaseFireBlock.getState(level, firePos);
        if (fire.canSurvive(level, firePos)) {
            level.setBlockAndUpdate(firePos, fire);
        }
    }

    /** Fire next to protected terrain could burn it, so both the hit block and the fire position must be free. */
    private static boolean protectsTerrain(ServerLevel level, BlockPos pos) {
        return ArenaProtection.protects(level, pos) || ArenaPortals.protects(level, pos);
    }

    private static void showImpact(ServerLevel level, Vec3 position) {
        level.sendParticles(ParticleTypes.FLAME, position.x, position.y, position.z, 4, 0.05D, 0.05D, 0.05D, 0.02D);
    }

    private static int intervalTicks() {
        return Math.max(1, SheeperConfig.secondsToTicks(LavaSheeperConfig.SPARK_INTERVAL_SECONDS.get()));
    }

    /** Mutable flight state of a hazardous spark; it is only ever touched by its owner's server thread. */
    static final class Spark {
        private Vec3 position;
        private Vec3 velocity;
        private double remainingRange;
        private int age;
        private boolean finished;

        private Spark(Vec3 position, Vec3 velocity, double range) {
            this.position = position;
            this.velocity = velocity;
            this.remainingRange = range;
        }

        Vec3 position() {
            return position;
        }

        boolean finished() {
            return finished;
        }
    }
}
