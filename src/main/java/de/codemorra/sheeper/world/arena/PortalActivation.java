package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import javax.annotation.Nullable;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.block.SheeperWoolBlock;
import de.codemorra.sheeper.config.ArenaConfig;
import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.config.LightningSheeperConfig;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.item.ElementalCoreItem;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Turns a frame of Sheeper wool into an active arena portal when a player uses an elemental core on it. */
public final class PortalActivation {
    private static final int PLACEMENT_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int FLAMES_PER_OPENING_BLOCK = 4;
    private static final double FLAME_RISE_SPEED = 0.12D;
    private static final int SPARKS_PER_OPENING_BLOCK = 6;
    private static final int SPLASH_RING_POINTS = 24;
    private static final double SPLASH_RING_RADIUS = 2.2D;
    private static final int BUBBLES_PER_OPENING_BLOCK = 5;

    /** The result of an activation attempt; every value except {@link #ACTIVATED} leaves the world and the core unchanged. */
    public enum Status {
        ACTIVATED,
        NOT_OVERWORLD,
        INVALID_FRAME,
        FRAME_IN_USE,
        BLOCKED_OPENING,
        AMBIGUOUS_FRAME,
        INVALID_CODE,
        AREA_CODE_DISABLED,
        UNAVAILABLE
    }

    private enum FrameState {
        VALID, NOT_WOOL, IN_USE, BLOCKED
    }

    private PortalActivation() {
    }

    /**
     * Activates the portal frame around a clicked wool block. Checks first, then reserves the arena
     * with the seed and area of the core's code or the config, then places the opening and records the
     * portal, and only then consumes the core (not in Creative mode). A failure after the reservation
     * undoes everything.
     *
     * @param player the player using the core
     * @param clicked the clicked block
     * @param face the clicked side, null if unknown
     * @param core the core stack in the player's hand
     * @return the outcome
     * @throws IllegalArgumentException if the stack holds no elemental core
     */
    public static Status activate(ServerPlayer player, BlockPos clicked, @Nullable Direction face, ItemStack core) {
        if (!(core.getItem() instanceof ElementalCoreItem coreItem)) {
            throw new IllegalArgumentException("Not an elemental core: " + core);
        }
        ArenaPortalBlock.Type type = coreItem.portalType();
        ServerLevel level = player.getLevel();
        if (!Level.OVERWORLD.equals(level.dimension())) {
            return Status.NOT_OVERWORLD;
        }
        ServerLevel arenas = level.getServer().getLevel(SheeperArenas.DIMENSION);
        if (arenas == null || !ArenaSlots.get(arenas).isReadable()) {
            return Status.UNAVAILABLE;
        }
        ArenaSlots slots = ArenaSlots.get(arenas);
        ArenaPortals catalog = slots.portalStructures();

        FrameSearch search = findFrame(level, catalog, clicked, face);
        if (search.frame() == null) {
            return search.failure();
        }
        PortalFrame frame = search.frame();
        ArenaCode code = null;
        Optional<String> storedCode = ElementalCoreItem.arenaCode(core);
        if (storedCode.isPresent()) {
            code = ArenaCode.parse(storedCode.get()).code();
            if (code == null || !code.fitsCore(type == ArenaPortalBlock.Type.WATER)) {
                return Status.INVALID_CODE;
            }
            if (!ArenaConfig.allows(code)) {
                return Status.AREA_CODE_DISABLED;
            }
        }

        long seed = code != null ? code.seed() : level.getRandom().nextLong();
        int special = ArenaConfig.specialLayoutPercent();
        ArenaSettings settings = switch (type) {
            case LAVA -> new LavaArenaSettings(
                    LavaArenaVariant.forSeed(seed, LavaSheeperConfig.enabledLayouts(), special),
                    LavaSheeperConfig.terrain());
            case LIGHTNING -> new LightningArenaSettings(LightningArenaVariant.forSeed(seed,
                    LightningSheeperConfig.enabledLayouts(), special), LightningSheeperConfig.WATER_PERCENT.get());
            case WATER -> new WaterArenaSettings(
                    WaterArenaVariant.forSeed(seed, WaterSheeperConfig.enabledLayouts(), special),
                    code != null && code.depth().isPresent() ? code.depth().getAsInt()
                            : WaterSheeperConfig.depthSettings().depthFor(seed),
                    WaterSheeperConfig.AIR_VENT_DENSITY.get());
        };
        ArenaAreaSettings areas = switch (type) {
            case LAVA -> LavaSheeperConfig.areaSettings();
            case LIGHTNING -> LightningSheeperConfig.areaSettings();
            case WATER -> WaterSheeperConfig.areaSettings();
        };
        int area = code != null && code.area().isPresent() ? code.area().getAsInt() : areas.areaFor(seed);
        ArenaSlots.Reservation reservation;
        try {
            // An existing reservation without a portal is a leftover that must clear first.
            reservation = slots.reservationForPortal(frame.anchor()).isPresent() ? null
                    : slots.reserve(arenas, frame.anchor(), settings, area, seed,
                            code != null ? code.canonical() : "")
                            .orElse(null);
        } catch (IllegalStateException failure) {
            SheeperMod.LOGGER.error("Could not reserve an arena for the portal at {}", frame.anchor(), failure);
            return Status.UNAVAILABLE;
        }
        if (reservation == null) {
            return Status.UNAVAILABLE;
        }

        ArenaPortals.Structure portal = structure(level, frame, type);
        try {
            // Record membership first so a partially written portal can be retired after a crash.
            if (!catalog.add(portal)) {
                throw new IllegalStateException("The frame overlaps a recorded portal");
            }
            catalog.markForValidation(arenas, slots, portal);
            placeOpening(level, portal, frame);
        } catch (RuntimeException failure) {
            SheeperMod.LOGGER.error("Could not activate the portal at {}", frame.anchor(), failure);
            try {
                undo(level, arenas, slots, catalog, portal, frame, reservation);
            } catch (RuntimeException undoFailure) {
                SheeperMod.LOGGER.error("Could not undo the activation of the portal at {}", frame.anchor(), undoFailure);
            }
            return Status.UNAVAILABLE;
        }

        if (!player.getAbilities().instabuild) {
            core.shrink(1);
        }
        playEffect(level, frame, type);
        return Status.ACTIVATED;
    }

    private static FrameSearch findFrame(ServerLevel level, ArenaPortals catalog, BlockPos clicked,
            @Nullable Direction face) {
        List<PortalFrame> valid = new ArrayList<>();
        boolean inUse = false;
        boolean blocked = false;
        for (PortalFrame candidate : PortalFrame.containing(clicked)) {
            switch (check(level, catalog, candidate)) {
                case VALID -> valid.add(candidate);
                case IN_USE -> inUse = true;
                case BLOCKED -> blocked = true;
                case NOT_WOOL -> {
                }
            }
        }
        if (valid.isEmpty()) {
            return new FrameSearch(null, inUse ? Status.FRAME_IN_USE : blocked ? Status.BLOCKED_OPENING
                    : Status.INVALID_FRAME);
        }
        if (valid.size() > 1 && face != null) {
            valid.removeIf(candidate -> !candidate.isFacedBy(clicked, face));
        }
        return valid.size() == 1 ? new FrameSearch(valid.get(0), null) : new FrameSearch(null, Status.AMBIGUOUS_FRAME);
    }

    private static FrameState check(ServerLevel level, ArenaPortals catalog, PortalFrame frame) {
        List<BlockPos> ring = frame.ringBlocks();
        if (!ring.stream().allMatch(pos -> level.getBlockState(pos).getBlock() instanceof SheeperWoolBlock)) {
            return FrameState.NOT_WOOL;
        }
        if (ring.stream().anyMatch(pos -> catalog.at(pos) != null)) {
            return FrameState.IN_USE;
        }
        return frame.openingBlocks().stream().allMatch(pos -> level.getBlockState(pos).isAir())
                ? FrameState.VALID : FrameState.BLOCKED;
    }

    private static ArenaPortals.Structure structure(ServerLevel level, PortalFrame frame, ArenaPortalBlock.Type type) {
        Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        for (BlockPos pos : frame.ringBlocks()) {
            blocks.put(pos, level.getBlockState(pos));
        }
        BlockState surface = ModBlocks.ARENA_PORTAL.get().defaultBlockState().setValue(ArenaPortalBlock.AXIS, frame.axis())
                .setValue(ArenaPortalBlock.TYPE, type);
        for (BlockPos pos : frame.openingBlocks()) {
            blocks.put(pos, surface);
        }
        return new ArenaPortals.Structure(frame.anchor(), type.element(), blocks);
    }

    private static void placeOpening(ServerLevel level, ArenaPortals.Structure portal, PortalFrame frame) {
        for (BlockPos pos : frame.openingBlocks()) {
            if (!ArenaProtection.setInfrastructureBlock(level, pos, portal.blocks().get(pos), PLACEMENT_FLAGS)) {
                throw new IllegalStateException("Could not place the portal block at " + pos);
            }
        }
    }

    /** Removes the opening and the record and releases the arena; the wool frame stays untouched. */
    private static void undo(ServerLevel level, ServerLevel arenas, ArenaSlots slots, ArenaPortals catalog,
            ArenaPortals.Structure portal, PortalFrame frame, ArenaSlots.Reservation reservation) {
        for (BlockPos pos : frame.openingBlocks()) {
            if (level.getBlockState(pos) == portal.blocks().get(pos)) {
                ArenaProtection.setInfrastructureBlock(level, pos, Blocks.AIR.defaultBlockState(), PLACEMENT_FLAGS);
            }
        }
        if (catalog.anchor(portal.anchor()) == portal) {
            catalog.remove(portal);
        }
        slots.requestCleanup(arenas, reservation);
        slots.savePortalChanges(arenas);
    }

    private static void playEffect(ServerLevel level, PortalFrame frame, ArenaPortalBlock.Type type) {
        Vec3 center = Vec3.atCenterOf(frame.anchor()).add(frame.axis() == Direction.Axis.X ? 0.5D : 0.0D, 1.0D,
                frame.axis() == Direction.Axis.Z ? 0.5D : 0.0D);
        switch (type) {
            case LAVA -> playLavaEffect(level, frame, center);
            case LIGHTNING -> playLightningEffect(level, frame, center);
            case WATER -> playWaterEffect(level, frame, center);
        }
    }

    private static void playLavaEffect(ServerLevel level, PortalFrame frame, Vec3 center) {
        for (BlockPos pos : frame.openingBlocks()) {
            for (int flame = 0; flame < FLAMES_PER_OPENING_BLOCK; flame++) {
                // With a count of 0 the offset is the particle's velocity, so the flames only rise.
                level.sendParticles(ParticleTypes.FLAME, pos.getX() + level.random.nextDouble(),
                        pos.getY() + level.random.nextDouble() * 0.5D, pos.getZ() + level.random.nextDouble(), 0,
                        0.0D, 1.0D, 0.0D, FLAME_RISE_SPEED + level.random.nextDouble() * 0.08D);
            }
            level.sendParticles(ParticleTypes.LAVA, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 2, 0.3D,
                    0.3D, 0.3D, 0.0D);
        }
        level.playSound(null, center.x, center.y, center.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 0.7F);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 1.0F, 0.6F);
    }

    /**
     * Strikes the top of the opening with a visual-only bolt: it neither burns, damages nor converts anything, and
     * its thunder is played by the client like that of a real bolt.
     */
    private static void playLightningEffect(ServerLevel level, PortalFrame frame, Vec3 center) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(center.x, center.y + 1.5D, center.z);
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
        for (BlockPos pos : frame.openingBlocks()) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                    SPARKS_PER_OPENING_BLOCK, 0.35D, 0.45D, 0.35D, 0.4D);
        }
    }

    /** A ring of splashes around the opening in the frame's plane, bubbles popping in the opening and a splash. */
    private static void playWaterEffect(ServerLevel level, PortalFrame frame, Vec3 center) {
        for (int point = 0; point < SPLASH_RING_POINTS; point++) {
            double angle = Math.PI * 2 * point / SPLASH_RING_POINTS;
            double along = Math.cos(angle) * SPLASH_RING_RADIUS;
            double up = Math.sin(angle) * SPLASH_RING_RADIUS;
            level.sendParticles(ParticleTypes.SPLASH, center.x + (frame.axis() == Direction.Axis.X ? along : 0.0D),
                    center.y + up, center.z + (frame.axis() == Direction.Axis.Z ? along : 0.0D), 3, 0.1D, 0.1D, 0.1D,
                    0.0D);
        }
        for (BlockPos pos : frame.openingBlocks()) {
            level.sendParticles(ParticleTypes.BUBBLE_POP, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                    BUBBLES_PER_OPENING_BLOCK, 0.35D, 0.45D, 0.35D, 0.02D);
        }
        level.playSound(null, center.x, center.y, center.z, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.BLOCKS,
                1.0F, 0.9F);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE,
                SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    /** The frame a click selects, or why none does. */
    private record FrameSearch(@Nullable PortalFrame frame, @Nullable Status failure) {
    }
}
