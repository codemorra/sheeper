package de.codemorra.sheeper.block;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Runs a geyser's eruptions while its chunk ticks, so only while players are near: a rest of random length, a
 * warning of stronger steam, then a fountain that hurts every player in it once and launches them up. The rhythm
 * lives only in memory: after loading, each geyser starts with a random part of a rest, so geysers do not erupt in
 * step. Clients learn of each phase through block events and draw it from them.
 */
public final class GeyserBlockEntity extends BlockEntity {
    /** Not fire damage: Fire Resistance halves it rather than cancelling it, as vanilla fire damage would be. */
    public static final DamageSource DAMAGE = new DamageSource("sheeper.geyser");
    /** Height of the fountain above the vent, in blocks, in which players are hit. */
    public static final double FOUNTAIN_HEIGHT = 5;

    private static final int EVENT_WARNING = 1;
    private static final int EVENT_ERUPTION = 2;
    /** Vanilla's gravity and air drag on a player's vertical speed per tick. */
    private static final double GRAVITY = 0.08;
    private static final double DRAG = 0.98;

    private enum Phase {
        REST, WARNING, ERUPTION
    }

    /** Null until the first server tick, which starts with a random part of a rest. */
    private Phase phase;
    private int remaining;
    private final Set<UUID> hit = new HashSet<>();
    /** On the client: the phase a block event announced and the ticks it has left. */
    private Phase shown = Phase.REST;
    private int shownRemaining;

    public GeyserBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GEYSER.get(), pos, state);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, GeyserBlockEntity geyser) {
        geyser.tickServer(level, pos, state);
    }

    static void clientTick(Level level, BlockPos pos, BlockState state, GeyserBlockEntity geyser) {
        geyser.tickClient(level, pos);
    }

    private void tickServer(Level level, BlockPos pos, BlockState state) {
        RandomSource random = level.getRandom();
        if (phase == null) {
            phase = Phase.REST;
            remaining = random.nextInt(LavaSheeperConfig.geyserMaxIntervalTicks() + 1);
        }
        if (phase == Phase.ERUPTION) {
            hitPlayers(level, pos);
        }
        if (--remaining > 0) {
            return;
        }
        switch (phase) {
            case REST -> {
                if (!LavaSheeperConfig.GEYSERS_ENABLED.get()) {
                    rest(random);
                } else if (LavaSheeperConfig.geyserWarningTicks() > 0) {
                    phase = Phase.WARNING;
                    remaining = LavaSheeperConfig.geyserWarningTicks();
                    level.blockEvent(pos, state.getBlock(), EVENT_WARNING, remaining);
                } else {
                    erupt(level, pos, state);
                }
            }
            case WARNING -> erupt(level, pos, state);
            case ERUPTION -> rest(random);
        }
    }

    private void rest(RandomSource random) {
        phase = Phase.REST;
        int min = LavaSheeperConfig.geyserMinIntervalTicks();
        remaining = Math.max(1, min + random.nextInt(LavaSheeperConfig.geyserMaxIntervalTicks() - min + 1));
    }

    private void erupt(Level level, BlockPos pos, BlockState state) {
        phase = Phase.ERUPTION;
        remaining = LavaSheeperConfig.geyserEruptionTicks();
        hit.clear();
        level.blockEvent(pos, state.getBlock(), EVENT_ERUPTION, remaining);
        hitPlayers(level, pos);
    }

    /** Hurts and launches each player in the fountain once per eruption; creative and spectating players pass. */
    private void hitPlayers(Level level, BlockPos pos) {
        AABB fountain = new AABB(pos.getX(), pos.getY() + 0.5, pos.getZ(), pos.getX() + 1,
                pos.getY() + 0.5 + FOUNTAIN_HEIGHT, pos.getZ() + 1);
        for (Player player : level.getEntitiesOfClass(Player.class, fountain,
                player -> !player.isCreative() && !player.isSpectator() && player.isAlive())) {
            if (!hit.add(player.getUUID())) {
                continue;
            }
            double damage = LavaSheeperConfig.GEYSER_DAMAGE.get();
            if (player.hasEffect(MobEffects.FIRE_RESISTANCE)) {
                damage /= 2;
            }
            if (damage > 0) {
                player.hurt(DAMAGE, (float) damage);
            }
            double height = LavaSheeperConfig.GEYSER_LAUNCH_HEIGHT_BLOCKS.get();
            if (height > 0) {
                player.setDeltaMovement(player.getDeltaMovement().x, launchSpeed(height),
                        player.getDeltaMovement().z);
                player.hasImpulse = true;
                if (player instanceof ServerPlayer serverPlayer) {
                    // The player's client moves the player, so it gets the launch at once, and only once.
                    serverPlayer.connection.send(new ClientboundSetEntityMotionPacket(serverPlayer));
                    serverPlayer.hurtMarked = false;
                }
            }
        }
    }

    /**
     * Returns the upward speed in blocks per tick that lifts a player by a height under vanilla gravity and drag.
     *
     * @param height the height to reach, in blocks
     */
    static double launchSpeed(double height) {
        double low = 0;
        double high = 4;
        for (int i = 0; i < 40; i++) {
            double speed = (low + high) / 2;
            if (peak(speed) < height) {
                low = speed;
            } else {
                high = speed;
            }
        }
        return high;
    }

    /** Returns how high a body rises with an upward speed, moving first and then slowing like vanilla does. */
    private static double peak(double speed) {
        double y = 0;
        while (speed > 0) {
            y += speed;
            speed = (speed - GRAVITY) * DRAG;
        }
        return y;
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id != EVENT_WARNING && id != EVENT_ERUPTION) {
            return super.triggerEvent(id, param);
        }
        if (level != null && level.isClientSide) {
            shown = id == EVENT_WARNING ? Phase.WARNING : Phase.ERUPTION;
            shownRemaining = param;
            BlockPos pos = getBlockPos();
            if (shown == Phase.WARNING) {
                level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 0.6F, false);
            } else {
                level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1.2F, 0.5F, false);
            }
        }
        return true;
    }

    private void tickClient(Level level, BlockPos pos) {
        if (shown == Phase.REST) {
            return;
        }
        RandomSource random = level.getRandom();
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.55;
        double z = pos.getZ() + 0.5;
        BlockState state = getBlockState();
        if (shown == Phase.WARNING) {
            for (int i = 0; i < 2; i++) {
                GeyserBlock.steam(level, state, ParticleTypes.CLOUD, x + (random.nextDouble() - 0.5) * 0.6, y,
                        z + (random.nextDouble() - 0.5) * 0.6, 0, 0.08 + random.nextDouble() * 0.06, 0);
            }
        } else {
            // A column about as high as the fountain that hits.
            for (int i = 0; i < 6; i++) {
                GeyserBlock.steam(level, state, ParticleTypes.CLOUD, x + (random.nextDouble() - 0.5) * 0.5,
                        y + random.nextDouble() * FOUNTAIN_HEIGHT * 0.6, z + (random.nextDouble() - 0.5) * 0.5,
                        (random.nextDouble() - 0.5) * 0.05, 0.35 + random.nextDouble() * 0.15,
                        (random.nextDouble() - 0.5) * 0.05);
            }
            if (random.nextInt(3) == 0) {
                GeyserBlock.steam(level, state, ParticleTypes.LARGE_SMOKE, x, y + FOUNTAIN_HEIGHT * random.nextDouble(),
                        z, 0, 0.1, 0);
            }
        }
        if (--shownRemaining <= 0) {
            shown = Phase.REST;
        }
    }
}
