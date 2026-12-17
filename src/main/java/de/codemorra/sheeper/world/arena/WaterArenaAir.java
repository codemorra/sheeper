package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.config.SheeperConfig;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;

/**
 * Breathing in the water arenas of the arena dimension: the air bar lasts longer than in vanilla, and the water column
 * above an air vent buried under the floor refills it and lifts players gently. Both follow only the blocks, which server and client know
 * alike, so the client predicts the lift without a packet; the server alone counts the air and synchronizes the bar.
 * In the drowning part of a water void's ring (D178) players drown whatever protects their breath.
 */
public final class WaterArenaAir {
    /** At a density of 100 percent, one vent per this much floor area in blocks squared. */
    public static final int AREA_PER_VENT_AT_FULL_DENSITY = 300;
    /** Air regained per tick in a vent's column: a twentieth of the bar, so a full bar in a second (test value). */
    private static final int REFILL_SHARE = 20;
    /** The lift raises a player's upward speed by this much per tick up to the limit, in blocks per tick (test values). */
    private static final double LIFT = 0.01;
    private static final double LIFT_LIMIT = 0.06;
    /** A vent is searched at most this many blocks below a point, through the water and the floor under it. */
    private static final int MAX_REACH = 96;
    /** Drowning damage in a water void's ring, every second as in vanilla. */
    private static final float DROWNING_DAMAGE = 2.0F;
    private static final int DROWNING_INTERVAL = 20;

    private WaterArenaAir() {
    }

    /** Returns whether a player is breathing the water of a water arena: eyes in its water in the arena dimension. */
    public static boolean applies(Player player) {
        Level level = player.level;
        return SheeperArenas.DIMENSION.equals(level.dimension())
                && player.getEyeInFluidType() == ForgeMod.WATER_TYPE.get()
                && ArenaBiomes.isWater(level.getBiome(new BlockPos(player.getEyePosition())));
    }

    /**
     * Returns whether a point lies in the water column above an air vent: an unbroken run of water down to the floor,
     * and under the floor, without water in between, the buried vent.
     *
     * @param level the level
     * @param point the point, such as a player's eyes
     */
    public static boolean inVentColumn(Level level, Vec3 point) {
        BlockPos.MutableBlockPos pos = new BlockPos(point).mutable();
        boolean inFloor = false;
        for (int i = 0; i <= MAX_REACH && pos.getY() >= level.getMinBuildHeight(); i++) {
            var state = level.getBlockState(pos);
            if (state.is(ModBlocks.AIR_VENT.get())) {
                return true;
            }
            boolean water = state.getFluidState().is(FluidTags.WATER);
            if (inFloor && water || state.is(Blocks.BEDROCK)) {
                // Another body of water or the bottom: the point lies above no vent.
                return false;
            }
            inFloor |= !water;
            pos.move(0, -1, 0);
        }
        return false;
    }

    /**
     * Returns a player's air after a tick under water in a water arena: refilled in a vent's column, otherwise lost
     * only as often as the longer air supply allows. The client keeps its bar for the server to synchronize.
     *
     * @param vanilla the air after vanilla's loss, which carries Respiration
     * @param player a player for whom {@link #applies} holds
     */
    public static int airAfterLoss(int vanilla, Player player) {
        int air = player.getAirSupply();
        if (player.level.isClientSide) {
            return air;
        }
        if (player instanceof ServerPlayer serverPlayer && drowns(serverPlayer)) {
            // Held at the bottom of the bar, so vanilla's own drowning stays out; drown deals the damage.
            return 0;
        }
        int capacity = player.getMaxAirSupply();
        if (inVentColumn(player.level, player.getEyePosition())) {
            return Math.min(capacity, Math.max(air, 0) + Math.max(1, capacity / REFILL_SHARE));
        }
        if (air <= 0) {
            // Drowning runs as in vanilla.
            return vanilla;
        }
        int duration = Math.max(1, SheeperConfig.secondsToTicks(WaterSheeperConfig.AIR_SUPPLY_SECONDS.get()));
        long tick = Math.floorMod(player.level.getGameTime(), duration);
        // Spread the bar's loss evenly over the duration: lose where the share of the bar steps down.
        return (tick + 1) * capacity / duration > tick * capacity / duration ? vanilla : air;
    }

    /**
     * Returns whether a player's eyes lie in the drowning part of a water void's ring, beyond its warning part and
     * outside the portal hall; never in creative or spectator mode.
     */
    public static boolean drowns(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) {
            return false;
        }
        Vec3 eyes = player.getEyePosition();
        ArenaPlacement placement = ArenaProtection.placementAt(player.getLevel(), new BlockPos(eyes));
        return placement != null
                && placement.boundary().ringDepth(eyes, placement.portalCave()) > ArenaBoundary.WARNING_RING;
    }

    /**
     * Drowns a player in a water void's ring once a tick, after vanilla's breathing: an empty air bar and vanilla's
     * drowning damage every second, also with Water Breathing, Respiration or a conduit.
     */
    public static void drown(ServerPlayer player) {
        if (!drowns(player)) {
            return;
        }
        player.setAirSupply(0);
        if (player.level.getGameTime() % DROWNING_INTERVAL == 0) {
            player.hurt(DamageSource.DROWN, DROWNING_DAMAGE);
        }
    }

    /**
     * Returns a player's movement after the water's drag, lifted gently in a vent's column.
     *
     * @param movement the movement after vanilla's fluid handling
     * @param player a player for whom {@link #applies} holds
     */
    public static Vec3 lifted(Vec3 movement, Player player) {
        if (player.getAbilities().flying || player.isPassenger() || movement.y >= LIFT_LIMIT
                || !inVentColumn(player.level, player.getEyePosition())) {
            return movement;
        }
        return new Vec3(movement.x, Math.min(LIFT_LIMIT, movement.y + LIFT), movement.z);
    }
}
