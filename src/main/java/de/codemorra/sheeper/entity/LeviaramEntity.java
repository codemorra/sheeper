package de.codemorra.sheeper.entity;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.entity.goal.WaterOrbitGoal;
import de.codemorra.sheeper.entity.goal.WaterIdleSwimGoal;
import de.codemorra.sheeper.entity.navigation.WaterArenaNavigation;
import de.codemorra.sheeper.entity.navigation.WaterSwimMoveControl;
import de.codemorra.sheeper.registry.ModSounds;
import de.codemorra.sheeper.world.ArenaGeometry;
import de.codemorra.sheeper.world.ArenaWater;
import de.codemorra.sheeper.world.arena.ArenaBosses;
import de.codemorra.sheeper.world.arena.ArenaEntry;
import de.codemorra.sheeper.world.arena.ArenaWaterBody;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.entity.PartEntity;
import net.minecraftforge.fluids.FluidType;

/**
 * Owns its binding to the arena's encounter and water and the shared movement/attack
 * target. Dedicated controllers handle the rounds of projectiles and beams, tail spins and trident strikes.
 * A separate special scheduler owns the special attacks and their movement locks.
 */
public class LeviaramEntity extends ElementalBossEntity {
    // Counteracts the water's slowdown of mob movement; user tuning uses navigation speed.
    private static final double SWIM_SPEED_MULTIPLIER = 4.0D;
    private static final double LAVA_ESCAPE_SPEED = 0.16;
    private static final int DEATH_ANIMATION_TICKS = 60;
    private static final int BUBBLE_FADE_TICKS = 4;
    // Middle of the placeholder model's chest at size 1, in blocks above the feet.
    private static final double BUBBLE_TORSO_HEIGHT = 10.5 / 16;
    public static final double BEAM_RADIUS = 0.25D;
    /** Horizontal speed in blocks per tick at which the upper body leans fully; about half the default circling. */
    private static final double FULL_LEAN_SPEED = 0.08D;
    /** How far the drawn trident reaches beyond the main hitbox at size 1. */
    private static final double TRIDENT_REACH = 0.6D;
    /** The same during a trident strike, with the arm and the leaning body stretched out. */
    private static final double STRIKE_REACH = 1.9D;
    /** Value of the synchronized strike target while no strike runs; entity ids are positive. */
    static final int NO_STRIKE = 0;
    /** How far a severed segment sinks without ground below, at size 1; it clears the body before it dissolves. */
    private static final double SEVERED_FALL = 1.5D;
    /** Share of the remaining lean change applied per tick. */
    private static final float LEAN_SMOOTHING = 0.2F;
    /** The same while the boss slows down; it keeps the lean through the short stops between two waypoints. */
    private static final float LEAN_RETURN_SMOOTHING = 0.06F;
    /** The voice carries farther than a goat's, through most of an arena. */
    private static final float VOICE_VOLUME = 1.8F;
    private static final float VOICE_PITCH = 0.62F;
    /** Pitch of the voice's second layer relative to the first; the slight discord makes the bleat sound distorted. */
    private static final float VOICE_DISCORD = 0.88F;
    // Keeps the body's top below the water surface, so the boss never breaks it.
    private static final double SURFACE_MARGIN = 0.15D;
    private static final EntityDataAccessor<Float> DATA_BEAM_EYES = SynchedEntityData
            .defineId(LeviaramEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_BEAM_X = SynchedEntityData
            .defineId(LeviaramEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_BEAM_Y = SynchedEntityData
            .defineId(LeviaramEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_BEAM_Z = SynchedEntityData
            .defineId(LeviaramEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_COMBAT_READY = SynchedEntityData
            .defineId(LeviaramEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_DEATH_TICKS = SynchedEntityData
            .defineId(LeviaramEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_MAELSTROM_ROTATION = SynchedEntityData
            .defineId(LeviaramEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_SEVERED_SEGMENTS = SynchedEntityData
            .defineId(LeviaramEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_SEVER_PROGRESS = SynchedEntityData
            .defineId(LeviaramEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_EVADING = SynchedEntityData
            .defineId(LeviaramEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_TAIL_SPIN = SynchedEntityData
            .defineId(LeviaramEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SPIN_WITH_TORSO = SynchedEntityData
            .defineId(LeviaramEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_STRIKE_TARGET = SynchedEntityData
            .defineId(LeviaramEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_BUBBLE_FORM = SynchedEntityData
            .defineId(LeviaramEntity.class, EntityDataSerializers.BOOLEAN);

    // Measured from the arena on first use; not saved, the arena rebuilds the same water.
    @Nullable
    private ArenaWaterBody waterBody;
    // Not saved: a loaded boss is admitted only as its arena's encounter boss and confirms that once.
    private boolean encounterBound;

    private final WaterCombatSettings combatSettings = new WaterCombatSettings(this);
    private final WaterDefaultAttack defaultAttack = new WaterDefaultAttack(this);
    private final LeviaramPushback pushback = new LeviaramPushback(this);
    private final WaterArenaCombat arenaCombat = new WaterArenaCombat(this);
    private final WaterArenaPlayers arenaPlayers = new WaterArenaPlayers(this);
    private final WaterSpecialAttacks specialAttacks = new WaterSpecialAttacks(this);
    private final WaterBubbleTravel bubbleTravel = new WaterBubbleTravel(this);
    private final LeviaramEvasion evasion = new LeviaramEvasion(this);
    private float previousBeamEyeIntensity;
    private float previousMaelstromRotation;
    private int previousBubbleFade;
    private int bubbleFade;
    private WaterOrbitGoal orbitGoal;
    private WaterIdleSwimGoal idleGoal;
    private final LeviaramTail tail = new LeviaramTail(this);
    private final LeviaramSevering severing = new LeviaramSevering(this);
    // Client only: severed segments still sinking away, and the severed count already shown.
    private final List<SeveredSegment> sinkingSegments = new ArrayList<>();
    private int shownSevered;
    // Client only.
    private final LeviaramStrikeAnimation strikeAnimation = new LeviaramStrikeAnimation(this);
    // Client only: the upper body's forward lean from 0 (upright) to 1 (full).
    private float previousLean;
    private float lean;

    public LeviaramEntity(EntityType<? extends LeviaramEntity> type, Level level) {
        super(type, level, Element.WATER);
        moveControl = new WaterSwimMoveControl(this);
        getNavigation().setCanFloat(true);
        // This boss lives in water; ordinary mob water avoidance must not apply.
        setPathfindingMalus(BlockPathTypes.WATER, 0.0F);
        setPathfindingMalus(BlockPathTypes.WATER_BORDER, 0.0F);
        getAttribute(ForgeMod.SWIM_SPEED.get()).setBaseValue(SWIM_SPEED_MULTIPLIER);
        // Reserves the tail's ids right after the boss's own, as Forge does for the ender dragon's parts.
        setId(ENTITY_COUNTER.getAndAdd(LeviaramTail.SEGMENTS + 1) + 1);
    }

    /** Gives the tail segments the ids following the boss's, on the server and from the client's spawn packet. */
    @Override
    public void setId(int id) {
        super.setId(id);
        if (tail != null) {
            LeviaramPart[] parts = tail.parts();
            for (int index = 0; index < parts.length; index++) {
                parts[index].setId(id + index + 1);
            }
        }
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return tail.parts();
    }

    /** @return the tail segments, from the waist to the tip, severed ones included */
    public LeviaramPart[] getTailSegments() {
        return tail.parts();
    }

    /**
     * @param partialTick interpolation fraction
     * @return the drawn poses of all tail segments, from the waist to the tip, severed ones included
     */
    public List<TailPose> getTailPoses(float partialTick) {
        return tail.poses(partialTick,
                Mth.rotLerp(partialTick, yBodyRotO, yBodyRot) - getSpinRotation(partialTick));
    }

    /** @return how many segments have been severed from the tail's end, from 0 to all */
    public int getSeveredSegments() {
        return entityData.get(DATA_SEVERED_SEGMENTS);
    }

    /** @return the index of the segment that hits can sever next, or -1 once the whole tail is gone */
    public int getLastAttachedSegment() {
        return LeviaramTail.SEGMENTS - 1 - getSeveredSegments();
    }

    /**
     * @return the factor on all of the boss's movement speeds: 1 with the whole tail, less with every severed
     *         segment
     */
    public double getSpeedFactor() {
        return 1 - WaterSheeperConfig.WATER_SPEED_LOSS_PER_SEGMENT.get() * getSeveredSegments() / 100;
    }

    /** @return the seconds from the end of a dodge until the next may start, longer with every severed segment */
    public double getDodgeCooldownSeconds() {
        return WaterSheeperConfig.WATER_DODGE_COOLDOWN.get()
                + WaterSheeperConfig.WATER_DODGE_COOLDOWN_PER_SEGMENT.get() * getSeveredSegments();
    }

    /** @return the share of maximum health that hits on the last attached segment have removed so far, 0 to 1 */
    public float getSeverProgress() {
        return entityData.get(DATA_SEVER_PROGRESS);
    }

    void setSeverProgress(float progress) {
        entityData.set(DATA_SEVER_PROGRESS, progress);
    }

    /**
     * Severs the last attached segment; the next segment starts without progress. Each client lets the severed one
     * sink away.
     */
    void severLastSegment() {
        if (getLastAttachedSegment() >= 0) {
            tail.parts()[getLastAttachedSegment()].playSound(SoundEvents.TURTLE_EGG_CRACK, 1.2F, 0.8F);
            entityData.set(DATA_SEVERED_SEGMENTS, getSeveredSegments() + 1);
            entityData.set(DATA_SEVER_PROGRESS, 0.0F);
        }
    }

    /** @return the severed segments still sinking away, on the client */
    public List<SeveredSegment> getSinkingSegments() {
        return sinkingSegments;
    }

    /**
     * Lets segments that came off since the last update sink away where they were. A client that starts tracking the
     * boss only takes over the count, and a regrown tail ends the sinking.
     */
    private void startSinking() {
        int severed = getSeveredSegments();
        if (severed < shownSevered) {
            sinkingSegments.clear();
        }
        LeviaramPart[] parts = tail.parts();
        List<TailPose> poses = getTailPoses(1);
        for (int index = parts.length - severed; tickCount > 0 && index < parts.length - shownSevered; index++) {
            LeviaramPart part = parts[index];
            if (!part.isShown()) {
                continue;
            }
            TailPose pose = poses.get(index);
            Vec3 center = pose.center();
            float size = getSizeMultiplier();
            float width = (float) part.modelWidth() * size;
            float depth = (float) part.modelDepth() * size;
            float length = (float) LeviaramPart.modelLength() * size;
            double halfHeight = (Math.abs(pose.direction().y) * length
                    + pose.direction().horizontalDistance() * depth) / 2;
            double fall = SEVERED_FALL * size;
            double drop = fall;
            var ground = level.clip(new ClipContext(center, center.subtract(0, fall + halfHeight, 0),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (ground.getType() == HitResult.Type.BLOCK) {
                drop = Math.max(0, center.y - halfHeight - ground.getLocation().y);
            }
            sinkingSegments.add(new SeveredSegment(index, pose, width, depth, length, tickCount, fall, drop));
            spawnSegmentBubbles(center, width, 6);
        }
        shownSevered = severed;
    }

    /** Trails bubbles behind sinking segments and dissolves each one in a burst at its end. */
    private void tickSinkingSegments() {
        sinkingSegments.removeIf(segment -> {
            int age = tickCount - segment.startTick();
            Vec3 center = segment.centerAt(age);
            if (age >= SeveredSegment.SINK_TICKS) {
                spawnSegmentBubbles(center, segment.width(), 16);
                return true;
            }
            spawnSegmentBubbles(center, segment.width(), 1);
            return false;
        });
    }

    private void spawnSegmentBubbles(Vec3 center, double diameter, int count) {
        for (int index = 0; index < count; index++) {
            level.addParticle(ParticleTypes.BUBBLE, center.x + (random.nextDouble() - 0.5D) * diameter,
                    center.y + (random.nextDouble() - 0.5D) * diameter,
                    center.z + (random.nextDouble() - 0.5D) * diameter, 0, 0.08D, 0);
        }
    }

    /** Regrows every severed segment and forgets the progress on the last one. */
    void regrowTail() {
        entityData.set(DATA_SEVERED_SEGMENTS, 0);
        entityData.set(DATA_SEVER_PROGRESS, 0.0F);
    }

    /**
     * @return the main hitbox and those of the segments that can be hit, which together receive projectile hits
     */
    List<AABB> getHitBoxes() {
        List<AABB> boxes = new ArrayList<>();
        boxes.add(getBoundingBox());
        for (LeviaramPart part : tail.parts()) {
            if (part.isPickable()) {
                boxes.add(part.getBoundingBox());
            }
        }
        return boxes;
    }

    /** Includes trident, tail and sinking severed segments, so they are drawn while the main body is out of view. */
    @Override
    public AABB getBoundingBoxForCulling() {
        AABB bounds = super.getBoundingBoxForCulling()
                .inflate((strikeAnimation.isActive() ? STRIKE_REACH : TRIDENT_REACH) * getSizeMultiplier());
        for (LeviaramPart part : tail.parts()) {
            if (part.isShown()) {
                bounds = bounds.minmax(part.getBoundingBox());
            }
        }
        for (SeveredSegment segment : sinkingSegments) {
            Vec3 center = segment.pose().center();
            bounds = bounds.minmax(new AABB(center, center.subtract(0, segment.drop(), 0)).inflate(segment.length()));
        }
        return bounds;
    }

    /**
     * @param partialTick interpolation fraction
     * @return the upper body's forward lean from 0 (upright) to 1 (full lean), on the client
     */
    public float getLean(float partialTick) {
        return Mth.lerp(partialTick, previousLean, lean);
    }

    /** Leans with the horizontal swimming speed; upright when still, in bubble form, during beam and maelstrom. */
    private void tickLean() {
        previousLean = lean;
        boolean upright = !isAlive() || isInBubbleForm() || entityData.get(DATA_BEAM_EYES) > 0
                || entityData.get(DATA_MAELSTROM_ROTATION) != 0;
        float target = upright ? 0 : (float) Math.min(1, Math.hypot(getX() - xo, getZ() - zo) / FULL_LEAN_SPEED);
        lean += (target - lean) * (upright || target > lean ? LEAN_SMOOTHING : LEAN_RETURN_SMOOTHING);
    }

    /**
     * Includes the encounter's player-count bonus, retaining solo health during
     * base construction.
     */
    @Override
    public double getConfiguredMaxHealth() {
        return arenaCombat == null ? super.getConfiguredMaxHealth() : arenaCombat.getScaledMaxHealth();
    }

    /** @return world-space mouth position used by the water beam */
    public Vec3 getBeamOrigin() {
        return getBeamOrigin(1);
    }

    /**
     * @param partialTick interpolation fraction for the owner's position
     * @return mouth-height origin scaled with the boss
     */
    public Vec3 getBeamOrigin(float partialTick) {
        return getEyePosition(partialTick).add(0, -0.15 * getSizeMultiplier(), 0);
    }

    /** The sheep body's eye height, which places the beam's origin at the head. */
    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) {
        return 0.95F * dimensions.height;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_COMBAT_READY, false);
        entityData.define(DATA_DEATH_TICKS, 0);
        entityData.define(DATA_MAELSTROM_ROTATION, 0.0F);
        entityData.define(DATA_BEAM_EYES, 0.0F);
        entityData.define(DATA_BEAM_X, 0.0F);
        entityData.define(DATA_BEAM_Y, 0.0F);
        entityData.define(DATA_BEAM_Z, 0.0F);
        entityData.define(DATA_BUBBLE_FORM, false);
        entityData.define(DATA_EVADING, false);
        entityData.define(DATA_TAIL_SPIN, false);
        entityData.define(DATA_SPIN_WITH_TORSO, false);
        entityData.define(DATA_STRIKE_TARGET, NO_STRIKE);
        entityData.define(DATA_SEVERED_SEGMENTS, 0);
        entityData.define(DATA_SEVER_PROGRESS, 0.0F);
    }

    /** @return whether the boss is travelling as a bubble cloud */
    public boolean isInBubbleForm() {
        return bubbleTravel != null && entityData.get(DATA_BUBBLE_FORM);
    }

    /** @return whether the boss slithers out of a shot's way, visible but invulnerable */
    public boolean isEvading() {
        return entityData.get(DATA_EVADING);
    }

    void setEvading(boolean evading) {
        entityData.set(DATA_EVADING, evading);
    }

    /** @return whether the tail winds up or spins against players nearby */
    boolean isTailSpinning() {
        return entityData.get(DATA_TAIL_SPIN);
    }

    /**
     * Starts or ends the tail spin's animation on both sides.
     *
     * @param active whether the tail winds up and spins
     * @param withTorso whether the upper body turns with it
     */
    void setTailSpin(boolean active, boolean withTorso) {
        entityData.set(DATA_SPIN_WITH_TORSO, withTorso);
        entityData.set(DATA_TAIL_SPIN, active);
    }

    /** @return the entity id of the player a running trident strike aims at, or {@link #NO_STRIKE} */
    int getStrikeTargetId() {
        return entityData.get(DATA_STRIKE_TARGET);
    }

    void setStrikeTargetId(int id) {
        entityData.set(DATA_STRIKE_TARGET, id);
    }

    /**
     * @param partialTick interpolation fraction
     * @return the drawn trident strike, on the client; all zero without one
     */
    public StrikePose getStrikePose(float partialTick) {
        return strikeAnimation.pose(partialTick);
    }

    /** @return whether an evasion or bubble travel owns the movement, which also pauses the default attacks */
    public boolean isRelocating() {
        return isInBubbleForm() || isEvading();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return isInBubbleForm() ? WaterBubbleTravel.DIMENSIONS : super.getDimensions(pose);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_SEVERED_SEGMENTS.equals(key) && level.isClientSide) {
            startSinking();
        }
        if (DATA_BUBBLE_FORM.equals(key)) {
            refreshDimensions();
            if (level.isClientSide && tickCount == 0 && isInBubbleForm()) {
                // A newly tracking client should see the form the boss is already in.
                previousBubbleFade = bubbleFade = BUBBLE_FADE_TICKS;
            }
        }
    }

    /** @return eased body opacity for the client-side transition to or from bubbles */
    public float getBubbleBodyOpacity(float partialTick) {
        if (!isAlive()) {
            return 1;
        }
        float fade = Mth.lerp(partialTick, (float) previousBubbleFade, bubbleFade) / BUBBLE_FADE_TICKS;
        return 1 - fade * fade * (3 - 2 * fade);
    }

    /** Applies the validated dimensions without using a size change to relocate the boss. */
    void setBubbleForm(boolean active) {
        Vec3 feet = position();
        entityData.set(DATA_BUBBLE_FORM, active);
        if (!position().equals(feet)) {
            setPos(feet);
        }
    }

    /** @return interpolated red-eye warning intensity for client presentation */
    public float getBeamEyeIntensity(float partialTick) {
        return Mth.lerp(partialTick, previousBeamEyeIntensity, entityData.get(DATA_BEAM_EYES));
    }

    /** Updates the warning intensity on the server for all tracking clients. */
    void setBeamEyeIntensity(float intensity) {
        entityData.set(DATA_BEAM_EYES, Mth.clamp(intensity, 0, 1));
    }

    /** @return whether the beam warns or fires, during which the boss swims at its beam speed */
    public boolean isPerformingBeam() {
        return defaultAttack.isBeamActive();
    }

    /**
     * @return whether Maelstrom currently owns movement and attack scheduling
     */
    public boolean isPerformingMaelstrom() {
        return specialAttacks.isMaelstromActive();
    }

    /**
     * @param partialTick interpolation fraction
     * @return the drawn body's rotation in degrees by maelstrom, tail spin and trident strike, on top of its body yaw
     */
    public float getSpinRotation(float partialTick) {
        float tailSpin = entityData.get(DATA_SPIN_WITH_TORSO) ? tail.getSpinAngle(partialTick) : 0;
        return getMaelstromRotation(partialTick) - tailSpin - getStrikePose(partialTick).turn();
    }

    /**
     * @return interpolated visual rotation, independent of navigation and head
     *         tracking
     */
    private float getMaelstromRotation(float partialTick) {
        float rotation = entityData.get(DATA_MAELSTROM_ROTATION);
        // Clearing the effect must not interpolate backward through completed turns.
        return rotation == 0 ? 0 : Mth.lerp(partialTick, previousMaelstromRotation, rotation);
    }

    /**
     * Synchronizes unwrapped rotation so crossing a full turn cannot reverse
     * interpolation.
     */
    void setMaelstromRotation(float degrees) {
        entityData.set(DATA_MAELSTROM_ROTATION, degrees);
    }

    /** @return whether an attack waits for a clear line to the target, which navigation should look for */
    public boolean isSeekingAttackSight() {
        return defaultAttack.isSeekingSight();
    }

    /**
     * Tests the line of the pending or running default attack from its own origin, using collision
     * shapes so glass and other physical cover count.
     *
     * @param feet proposed boss position, or its current feet position
     * @param target player the boss is tracking
     * @return whether the target is visible from the attack's origin at the proposed position
     */
    public boolean hasAttackSightFrom(Vec3 feet, ServerPlayer target) {
        if (!(level instanceof ServerLevel server) || target.level != level) {
            return false;
        }
        Vec3 origin = (defaultAttack.usesBeamOrigin() ? getBeamOrigin() : getEyePosition())
                .add(feet.subtract(position()));
        var hit = WaterAttackBlocks.clipLoaded(this, server, origin, target.getEyePosition());
        return hit != null && hit.getType() == HitResult.Type.MISS;
    }

    /** @return server-authoritative collision segment relative to the mouth */
    public Vec3 getBeamOffset() {
        return new Vec3(entityData.get(DATA_BEAM_X), entityData.get(DATA_BEAM_Y), entityData.get(DATA_BEAM_Z));
    }

    /** Synchronizes the collision segment; a zero vector hides the beam. */
    void setBeamOffset(Vec3 offset) {
        entityData.set(DATA_BEAM_X, (float) offset.x);
        entityData.set(DATA_BEAM_Y, (float) offset.y);
        entityData.set(DATA_BEAM_Z, (float) offset.z);
    }

    /**
     * Stops swimming at the current depth while retaining ordinary falling physics
     * outside water.
     */
    private void stopMovement() {
        getNavigation().stop();
        Vec3 velocity = getDeltaMovement();
        setDeltaMovement(0.0D, isInArenaWater() ? 0 : velocity.y, 0.0D);
        setYya(0);
        setXxa(0.0F);
        setZza(0.0F);
    }

    /** Returns the water of the arena the boss fights in on the logical server, or null outside a water arena. */
    @Nullable
    private ArenaWaterBody waterBody() {
        if (waterBody == null && level instanceof ServerLevel server) {
            waterBody = ArenaWaterBody.at(server, blockPosition());
        }
        return waterBody;
    }

    /** Returns the arena's center column; outside a water arena the boss's own block. */
    public BlockPos getArenaCenter() {
        ArenaWaterBody body = waterBody();
        return body == null ? blockPosition() : new BlockPos(body.center());
    }

    /** Returns the largest horizontal distance from the arena's center to its water's edge, in blocks. */
    public double getCombatRadius() {
        ArenaWaterBody body = waterBody();
        return body == null ? 0 : body.radius();
    }

    /** The whole arena is the fight area, so its radius is the combat radius. */
    double getArenaRadius() {
        return getCombatRadius();
    }

    /**
     * @return a stopping distance compatible with melee entry and an enabled tail spin or trident strike
     */
    public double getMeleeStopDistance() {
        return combatSettings.meleeStopDistance();
    }

    /**
     * @return the safe outer width while retaining at least half the radius as
     *         dangerous
     */
    double getMaelstromSafeOuterWidth() {
        return combatSettings.safeOuterWidth();
    }

    /**
     * Derives the movement radius from body size and the configured clearance to
     * the arena edge.
     */
    public double getMovementRadius() {
        // The water's own edge limits the body; the circle only bounds waypoint searches.
        return getCombatRadius();
    }

    /**
     * @return whether the boss currently uses ordinary or custom arena-water
     *         physics
     */
    public boolean isInArenaWater() {
        return isInWaterOrBubble();
    }

    /**
     * @return captured water surface Y used by attacks and transport
     */
    double getArenaWaterSurfaceY() {
        ArenaWaterBody body = waterBody();
        return body == null ? getY() : body.surfaceY();
    }

    /**
     * @return lowest captured water cell
     */
    int getArenaWaterMinimumY() {
        ArenaWaterBody body = waterBody();
        return body == null ? getBlockY() : body.bottomY();
    }

    /**
     * Returns whether a point lies in the fight area: the whole arena, also above the water, except the portal cave
     * behind the barrier.
     */
    boolean containsAttackPoint(Vec3 point) {
        return waterBody() != null && waterBody.isInFightArea(point);
    }

    /** Returns whether the maelstrom may carry a player's body here: not into the void's ring or the portal cave. */
    boolean admitsCarriedBody(AABB body) {
        return waterBody() != null && waterBody.admitsCarriedBody(body);
    }

    /** @return whether swimming should give the target more space while mines are active */
    public boolean isPerformingWaterMines() {
        return specialAttacks.isMineAttackActive();
    }

    /**
     * Maintains neutral buoyancy in water without changing the persistent gravity
     * flag. On land, gravity and fall behavior remain vanilla.
     */
    @Override
    public Vec3 getFluidFallingAdjustedMovement(double gravity, boolean falling, Vec3 movement) {
        return isInArenaWater() ? movement : super.getFluidFallingAdjustedMovement(gravity, falling, movement);
    }

    /** Surfaces through open lava even when ordinary swim navigation cannot start. */
    @Override
    public void travel(Vec3 input) {
        if (isRelocating()) {
            return;
        }
        if (!level.isClientSide && isAlive() && !isNoAi() && isInLava()
                && isCombatReady() && containsAttackPoint(position())) {
            Vec3 movement = getDeltaMovement();
            // Lava can interrupt a downward swim leg. Rise using ordinary collision and fluid drag.
            setDeltaMovement(movement.x, Math.max(movement.y, LAVA_ESCAPE_SPEED), movement.z);
            super.travel(new Vec3(input.x, 0, input.z));
            return;
        }
        super.travel(input);
    }

    /**
     * Projects a requested feet position into the swim volume, accounting for the
     * boss's height and the inset needed at the top water surface.
     *
     * @param point desired world-space feet position
     * @return position inside the captured horizontal and vertical swim limits
     */
    public Vec3 clampSwimmingPosition(Vec3 point) {
        double centerX = getArenaCenter().getX() + 0.5D;
        double centerZ = getArenaCenter().getZ() + 0.5D;
        Vec3 horizontal = new Vec3(point.x - centerX, 0, point.z - centerZ);
        double radius = getMovementRadius();
        if (horizontal.lengthSqr() > radius * radius) {
            horizontal = horizontal.normalize().scale(radius);
        }
        double minimum = getArenaWaterMinimumY();
        double maximum = Math.max(minimum, getArenaWaterSurfaceY() - getBbHeight() - SURFACE_MARGIN);
        return new Vec3(centerX + horizontal.x, Mth.clamp(point.y, minimum, maximum), centerZ + horizontal.z);
    }

    /**
     * Checks a submerged waypoint against loaded water cells and block collision
     * for the whole scaled body. Used by both waypoint selection and swim nodes.
     *
     * @param point proposed world-space feet position
     * @return whether the boss fits completely inside water and the arena at this
     *         position
     */
    public boolean canSwimAt(Vec3 point) {
        return canSwimAt(point, getBoundingBox().move(point.subtract(position())));
    }

    /** Checks whether the normal body can safely materialize at the given feet position. */
    boolean canMaterializeAt(Vec3 point) {
        AABB fullBody = super.getDimensions(getPose()).makeBoundingBox(point);
        return canSwimAt(point, fullBody) && !level.getBlockCollisions(this, fullBody).iterator().hasNext();
    }

    private boolean canSwimAt(Vec3 point, AABB body) {
        if (waterBody() == null) {
            return false;
        }
        double ceiling = getArenaWaterSurfaceY() - SURFACE_MARGIN;
        return body.maxY <= ceiling + 1.0E-4 && waterBody.fits(this, body.deflate(0.01D));
    }

    /** Checks the swept bubble shape against the same terrain as the regular swim routes. */
    boolean canTravelAsBubbles(Vec3 from, Vec3 to) {
        return waterBody() != null && waterBody.fits(this, WaterBubbleTravel.DIMENSIONS.makeBoundingBox(from)
                .expandTowards(to.subtract(from)).deflate(0.001));
    }

    /** Lets the active movement goal report route progress before considering bubble travel. */
    public boolean tryBubbleRecovery(boolean hasPath) {
        return bubbleTravel.tryRecovery(hasPath);
    }

    /** Looks for a narrow route when ordinary swimming cannot reach the target's side of an obstacle. */
    public boolean tryBubbleRecoveryToward(ServerPlayer target) {
        return bubbleTravel.tryTargetRecovery(target);
    }

    /** Checks a corridor using the normal collision box, even when the boss is in bubble form. */
    boolean canTravelAtFullSize(Vec3 from, Vec3 to) {
        return canMaterializeAt(to) && waterBody.fits(this, super.getDimensions(getPose()).makeBoundingBox(from)
                .expandTowards(to.subtract(from)).deflate(0.01));
    }

    /** Forgets stalled motion when a movement goal intentionally stops or switches modes. */
    public void resetBubbleRecovery() {
        bubbleTravel.resetProgress();
    }

    WaterBubbleTravel bubbleTravel() {
        return bubbleTravel;
    }

    /**
     * Ignores currents in ordinary water while preserving other
     * fluids' push behavior. Fluid drag and collision handling remain unchanged.
     *
     * @param type fluid attempting to push this entity
     * @return whether the fluid may apply its current to the boss
     */
    @Override
    public boolean isPushedByFluid(FluidType type) {
        // Arena currents must not push the boss back down flooded steps.
        return type != ForgeMod.WATER_TYPE.get() && super.isPushedByFluid(type);
    }

    /**
     * Provides at least one block of step clearance in arena water, shared by
     * collision movement and pathfinding. Larger attribute bonuses are retained.
     *
     * @return effective step height in blocks
     */
    @Override
    public float getStepHeight() {
        float height = super.getStepHeight();
        return isInArenaWater() ? Math.max(1.0F, height) : height;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WaterArenaNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        orbitGoal = new WaterOrbitGoal(this);
        goalSelector.addGoal(0, orbitGoal);
        idleGoal = new WaterIdleSwimGoal(this);
        goalSelector.addGoal(1, idleGoal);
    }

    /**
     * Exposes the default attack's close-range mode to navigation without giving
     * the movement goal control over projectile timing or target selection.
     *
     * @return whether the boss should approach rather than circle its target
     */
    public boolean isClosingOnTarget() {
        return defaultAttack.isClosingOnTarget();
    }

    /**
     * Returns whether the boss keeps to its home zone because no fight runs: it waits for its fight or recovers after
     * every fighter has left.
     */
    public boolean isKeptHome() {
        return level instanceof ServerLevel server && ArenaBosses.entry(server, this)
                .filter(entry -> entry.stage() != ArenaEntry.Stage.FIGHT).isPresent();
    }

    /** Returns the horizontal radius of the home zone around the arena's center: its layout's middle clearing. */
    public double getHomeRadius() {
        ArenaWaterBody body = waterBody();
        return body == null ? 0 : body.homeRadius();
    }

    /** Returns whether the whole body would stand within the home zone at this horizontal feet position. */
    public boolean isWithinHome(double x, double z) {
        double reach = getHomeRadius() - getBbWidth() / 2;
        return reach > 0 && horizontalDistanceSquared(x, z) <= reach * reach;
    }

    /** Checks a horizontal circle around the arena's center that reaches its water's edge. */
    public boolean isWithinMovementArea(double x, double z) {
        return horizontalDistanceSquared(x, z) <= getMovementRadius() * getMovementRadius();
    }

    @Override
    public void move(MoverType type, Vec3 movement) {
        if (type == MoverType.SELF && isDeadOrDying()) {
            movement = Vec3.ZERO;
        }
        if (type == MoverType.SELF && !level.isClientSide
                && (!isCombatReady() || isNoAi() || specialAttacks.locksMovement())) {
            movement = isInArenaWater() ? Vec3.ZERO : new Vec3(0.0D, movement.y, 0.0D);
        }
        if (!level.isClientSide && isAlive() && (type == MoverType.SELF || isCombatReady())) {
            double dx = getX() - getArenaCenter().getX() - 0.5D;
            double dz = getZ() - getArenaCenter().getZ() - 0.5D;
            // Leave a numerical margin when converting back to world coordinates.
            // Outside the configured area, allow recovery without moving farther out.
            double radius = Math.max(Math.max(0.0D, getMovementRadius() - 1.0E-7D), Math.sqrt(dx * dx + dz * dz));
            double radiusSquared = radius * radius;
            double limitX = Math.sqrt(Math.max(0.0D, radiusSquared - dz * dz));
            double nextX = Mth.clamp(dx + movement.x, -limitX, limitX);
            // Keep the whole movement rectangle inside the circle, so sliding along
            // a collision cannot carry the boss outside when one axis is blocked.
            double limitZ = Math.sqrt(Math.max(0.0D, radiusSquared - Math.max(dx * dx, nextX * nextX)));
            double nextZ = Mth.clamp(dz + movement.z, -limitZ, limitZ);
            movement = new Vec3(nextX - dx, movement.y, nextZ - dz);
            if (waterBody() != null && isCombatReady()) {
                double minimumY = Math.min(getY(), getArenaWaterMinimumY());
                double top = Math.max(getArenaWaterMinimumY(), getArenaWaterSurfaceY() - getBbHeight() - SURFACE_MARGIN);
                double maximumY = Math.max(getY(), top);
                movement = new Vec3(movement.x, Mth.clamp(getY() + movement.y, minimumY, maximumY) - getY(),
                        movement.z);
            }
        }
        super.move(type, movement);
    }

    private double horizontalDistanceSquared(double x, double z) {
        return ArenaGeometry.horizontalDistanceSquared(getArenaCenter(), x, z);
    }

    /** Shows the health bar around the captured arena, even when the boss is out of entity tracking range. */
    @Override
    public void updateBossBarViewers() {
        if (waterBody() != null) {
            bossCore().updateArenaBossBarViewers(getArenaCenter(), getArenaRadius(), getArenaWaterMinimumY(),
                    getArenaWaterSurfaceY(), WaterSheeperConfig.WATER_BOSS_BAR_DISTANCE.get());
        }
    }

    /**
     * Uses the same fight area as targeting: the whole arena except the portal cave behind the barrier, also above
     * the water. Participants of the running fight may damage the boss, and so may players in the fight area while it
     * waits for its fight, whose hit starts it. Creative players retain damage permission without becoming targets or
     * stopping regeneration; spectators and players outside the fight area remain excluded.
     *
     * @param player responsible player of a direct or indirect attack
     * @return whether the player is alive and in this arena's fight area
     */
    boolean canPlayerDamage(ServerPlayer player) {
        return arenaPlayers.canDamage(player);
    }

    /**
     * Current server-side participants: non-creative, non-spectator players in the arena's fight area whom its entry
     * rules admit to the running fight, checked anew at every call. Empty while the boss waits or recovers.
     */
    public List<ServerPlayer> getCombatParticipants() {
        if (!(level instanceof ServerLevel server) || !isAlive()) {
            return List.of();
        }
        return server.players().stream()
                .filter(arenaPlayers::contains)
                .toList();
    }

    /**
     * Advances default attack target selection before the AI tick so movement and
     * shooting share a valid participant. Head tracking remains separate from the
     * body's navigation direction, including during firing pauses.
     */
    private void updateMovementTarget() {
        if (!isAlive() || !isCombatReady() || isNoAi()) {
            setTarget(null);
            evasion.stop();
            stopMovement();
            return;
        }
        List<ServerPlayer> participants = getCombatParticipants();
        specialAttacks.tickTimers(participants, defaultAttack);
        ServerPlayer target = defaultAttack.tickTarget(participants,
                !isRelocating() && !specialAttacks.suppressesDefault());
        setTarget(target);
        if (isEvading()) {
            if (target != null) {
                getLookControl().setLookAt(target, 90.0F, 45.0F);
            }
            return;
        }
        if (isInBubbleForm()) {
            return;
        }
        // An empty arena leaves navigation to the idle goal instead of cancelling
        // its current route every tick. Goal priorities handle combat transitions.
        if (target != null) {
            specialAttacks.tryStart(defaultAttack);
            if (defaultAttack.isComplete() && !specialAttacks.suppressesDefault()) {
                defaultAttack.addRound();
            }
            if (specialAttacks.allowsProjectileDodge() && !isPerformingBeam() && !pushback.isActing()
                    && level instanceof ServerLevel server && evasion.tryStart(server, participants)) {
                return;
            }
            if (isPerformingMaelstrom()) {
                return;
            }
            if (isPerformingBeam()) {
                Vec3 aim = defaultAttack.getBeamAimPosition();
                getLookControl().setLookAt(aim.x, aim.y, aim.z, 90.0F, 45.0F);
                return;
            }
            // Look control turns the head without overwriting navigation's body yaw.
            getLookControl().setLookAt(target, 90.0F, 45.0F);
        }
    }

    @Override
    public boolean isCombatReady() {
        return entityData.get(DATA_COMBAT_READY);
    }

    /**
     * Rejects combat damage unless its responsible player has arena damage
     * permission. Administrative removal and the void retain vanilla handling.
     *
     * @param source incoming damage source, including indirect attack ownership
     * @return whether this source is blocked by vanilla or arena rules
     */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source)
                || source != DamageSource.OUT_OF_WORLD
                        && (isEvading() || specialAttacks.isMaelstromImmune() || !arenaCombat.allowsDamage(source));
    }

    /**
     * A player's hit starts the fight of a waiting boss; the hit itself counts. Creative hits leave it waiting.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return hurt(null, source, amount);
    }

    /**
     * Damages the boss as a whole for a hit on its main body or a tail segment and counts it toward severing the
     * tail.
     *
     * @param part the tail segment hit, or null for the main body
     * @param source the hit's damage source
     * @param amount the hit's damage
     * @return whether the hit was accepted
     */
    boolean hurt(@Nullable LeviaramPart part, DamageSource source, float amount) {
        float health = getHealth();
        boolean hurt = super.hurt(source, amount);
        if (level instanceof ServerLevel) {
            severing.record(part, source, Math.max(0, health - getHealth()) / getMaxHealth());
        }
        if (hurt && level instanceof ServerLevel server) {
            ServerPlayer player = arenaCombat.responsiblePlayer(source);
            if (player != null && !player.isCreative()) {
                ArenaBosses.startFight(server, this);
            }
        }
        return hurt;
    }

    /**
     * Restores attack and movement controllers after full empty-arena recovery.
     * The encounter and its arena remain bound.
     */
    void resetArenaEncounter() {
        defaultAttack.reset();
        pushback.reset();
        specialAttacks.reset();
        evasion.reset();
        setTarget(null);
        orbitGoal.reset();
        idleGoal.reset();
    }

    /**
     * Starts its arena's encounter once the boss is part of the level, or confirms it after loading. A boss that
     * cannot become its arena's encounter boss, such as a second one summoned in the same tick, is removed.
     *
     * @return whether the boss is its arena's encounter boss
     */
    private boolean bindEncounter() {
        if (!encounterBound) {
            ServerLevel server = (ServerLevel) level;
            if (!ArenaBosses.isEncounterBoss(server, this)) {
                Vec3 placement = ArenaBosses.placeInWater(server, this);
                if (placement == null) {
                    SheeperMod.LOGGER.info("Removed boss {} at {}: no position in its arena's water below it fits it.",
                            getUUID(), blockPosition());
                    discard();
                    return false;
                }
                setPos(placement);
            }
            if (!ArenaBosses.bind(server, this)) {
                SheeperMod.LOGGER.info("Removed boss {} at {}: it could not start its arena's encounter.", getUUID(),
                        blockPosition());
                discard();
                return false;
            }
            encounterBound = true;
        }
        return true;
    }

    @Override
    public void tick() {
        previousBeamEyeIntensity = entityData.get(DATA_BEAM_EYES);
        previousMaelstromRotation = entityData.get(DATA_MAELSTROM_ROTATION);
        if (!level.isClientSide) {
            if (isAlive()) {
                if (!bindEncounter()) {
                    return;
                }
                entityData.set(DATA_COMBAT_READY, true);
                if (!isCombatReady()) {
                    stopMovement();
                }
            }
            getAttribute(ForgeMod.SWIM_SPEED.get()).setBaseValue(SWIM_SPEED_MULTIPLIER);
            updateMovementTarget();
        }
        super.tick();
        if (!level.isClientSide && isAlive() && isCombatReady()) {
            if (!isNoAi()) {
                arenaCombat.tick(getCombatParticipants());
                // The lock ends once the boss is healed and back in its home zone, after the lock's minimum time;
                // the reset that follows also covers a boss that had nothing to heal.
                if (getHealth() >= getMaxHealth() && isWithinHome(getX(), getZ()) && level instanceof ServerLevel server
                        && ArenaBosses.entry(server, this).filter(
                                entry -> entry.stage() == ArenaEntry.Stage.RECOVERING).isPresent()
                        && ArenaBosses.completeRecovery(server, this)) {
                    regrowTail();
                    arenaCombat.completeRecovery();
                }
                if (isInBubbleForm() && bubbleTravel.tick()) {
                    specialAttacks.cancelMaelstromApproach();
                }
                evasion.tick();
                specialAttacks.tickAttack();
                if (!isRelocating() && !specialAttacks.suppressesDefault()) {
                    defaultAttack.tickAttack();
                }
                pushback.tick((ServerLevel) level, getCombatParticipants());
            }
        }
        tail.tick();
        if (level.isClientSide) {
            tickLean();
            strikeAnimation.tick();
            tickSinkingSegments();
        }
        if (level.isClientSide && isAlive()) {
            tickBubbleAnimation();
            if (isEvading() && !isInvisible()) {
                spawnEvasionBubbles();
            }
            if (tail.isSweeping() && !isInvisible()) {
                spawnTailBubbles(4);
            }
        }
        if (level.isClientSide && isAlive() && !isInvisible() && tickCount % 2 == 0) {
            spawnBeamParticles();
        }
    }

    /** Anchors the cloud to the model's chest where the terrain leaves room. */
    private void tickBubbleAnimation() {
        previousBubbleFade = bubbleFade;
        bubbleFade = Mth.clamp(bubbleFade + (isInBubbleForm() ? 1 : -1), 0, BUBBLE_FADE_TICKS);
        if (bubbleFade == 0 || isInvisible()) {
            return;
        }
        int count = Mth.ceil(16F * bubbleFade / BUBBLE_FADE_TICKS);
        var bubbleSize = WaterBubbleTravel.DIMENSIONS;
        Vec3 torso = position().add(0, BUBBLE_TORSO_HEIGHT * getSizeMultiplier(), 0);
        double compactCenterY = getY() + bubbleSize.height * 0.5;
        double centerY = ArenaWater.isClearWaterColumn(level, torso, compactCenterY) ? torso.y : compactCenterY;
        for (int i = 0; i < count; i++) {
            level.addAlwaysVisibleParticle(ParticleTypes.BUBBLE,
                    getX() + (random.nextDouble() - 0.5) * bubbleSize.width,
                    centerY + (random.nextDouble() - 0.5) * bubbleSize.height,
                    getZ() + (random.nextDouble() - 0.5) * bubbleSize.width, 0, 0.04, 0);
        }
    }

    /** Surrounds upper body and tail with a shell of bubbles that partly follows an evading boss. */
    private void spawnEvasionBubbles() {
        double motionX = (getX() - xo) * 0.5;
        double motionZ = (getZ() - zo) * 0.5;
        for (int index = 0; index < 14; index++) {
            double angle = random.nextDouble() * Math.PI * 2;
            level.addAlwaysVisibleParticle(ParticleTypes.BUBBLE, getX() + Math.cos(angle) * getBbWidth() * 0.65,
                    getY() + random.nextDouble() * getBbHeight(), getZ() + Math.sin(angle) * getBbWidth() * 0.65,
                    motionX, 0.04, motionZ);
        }
        spawnTailBubbles(2);
    }

    private void spawnTailBubbles(int countPerSegment) {
        for (LeviaramPart part : tail.parts()) {
            if (part.isShown()) {
                spawnSegmentBubbles(part.position().add(0, part.getBbHeight() / 2, 0), part.getBbWidth() * 1.4,
                        countPerSegment);
            }
        }
    }

    /** Adds bounded, forward-moving bubbles along the synchronized water tube. */
    private void spawnBeamParticles() {
        Vec3 offset = getBeamOffset();
        if (offset.lengthSqr() < 1.0E-8D) {
            return;
        }
        Vec3 motion = offset.normalize().scale(1.5D);
        int count = Math.min(24, (int) Math.ceil(offset.length() / 2));
        for (int index = 0; index < count; index++) {
            Vec3 point = getBeamOrigin().add(offset.scale((index + random.nextDouble()) / count));
            level.addParticle(ParticleTypes.BUBBLE,
                    point.x + random.nextGaussian() * BEAM_RADIUS * 0.6D,
                    point.y + random.nextGaussian() * BEAM_RADIUS * 0.6D,
                    point.z + random.nextGaussian() * BEAM_RADIUS * 0.6D, motion.x, motion.y, motion.z);
        }
        if (tickCount % 4 == 0) {
            spawnBeamImpactBubbles(offset);
        }
    }

    /**
     * Shows an impact only when the synchronized tip actually touches solid
     * terrain.
     */
    private void spawnBeamImpactBubbles(Vec3 offset) {
        Vec3 tip = getBeamOrigin().add(offset);
        Vec3 step = offset.normalize().scale(0.2D);
        var hit = level.clip(new ClipContext(tip.subtract(step), tip.add(step),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        Vec3 outward = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
        Vec3 point = hit.getLocation().add(outward.scale(0.12D));
        for (int index = 0; index < 6; index++) {
            level.addParticle(ParticleTypes.BUBBLE,
                    point.x + random.nextGaussian() * 0.05D,
                    point.y + random.nextGaussian() * 0.05D,
                    point.z + random.nextGaussian() * 0.05D,
                    outward.x * 0.6D, outward.y * 0.6D, outward.z * 0.6D);
        }
    }

    @Override
    public SoundSource getSoundSource() {
        return SoundSource.HOSTILE;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.LEVIARAM_AMBIENT.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.LEVIARAM_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.LEVIARAM_DEATH.get();
    }

    @Override
    protected float getSoundVolume() {
        return VOICE_VOLUME;
    }

    @Override
    public float getVoicePitch() {
        return VOICE_PITCH + (random.nextFloat() - 0.5F) * 0.08F;
    }

    @Override
    public void playAmbientSound() {
        super.playAmbientSound();
        playVoiceDiscord(getAmbientSound());
    }

    @Override
    protected void playHurtSound(DamageSource source) {
        super.playHurtSound(source);
        playVoiceDiscord(getHurtSound(source));
    }

    /** Adds the voice's second, lower layer to a sound of its own. */
    private void playVoiceDiscord(SoundEvent sound) {
        playSound(sound, getSoundVolume(), getVoicePitch() * VOICE_DISCORD);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (dead && !level.isClientSide) {
            // Vanilla has just played the death sound itself.
            playVoiceDiscord(getDeathSound());
            setTarget(null);
            defaultAttack.reset();
            specialAttacks.reset();
            pushback.stopActing();
            stopMovement();
            setNoGravity(true);
        }
    }

    /**
     * Retains the arena while the body dissolves. Removal still uses the ordinary
     * killed reason, allowing the arena lifecycle event to perform the cleanup.
     */
    @Override
    protected void tickDeath() {
        int previousDeathTime = deathTime;
        deathTime = Math.min(DEATH_ANIMATION_TICKS, Math.max(deathTime + 1, entityData.get(DATA_DEATH_TICKS)));
        setDeltaMovement(Vec3.ZERO);
        setNoGravity(true);
        if (level.isClientSide) {
            if (!isInvisible() && deathTime > previousDeathTime && deathTime < DEATH_ANIMATION_TICKS) {
                spawnDeathBubbles();
            }
        } else {
            entityData.set(DATA_DEATH_TICKS, deathTime);
            if (deathTime >= DEATH_ANIMATION_TICKS) {
                if (!isInvisible() && level instanceof ServerLevel server) {
                    // Send the final burst before removal, even if a client missed the last animation tick.
                    server.sendParticles(ParticleTypes.BUBBLE, getX(),
                            getY() + getBbHeight() * 0.5D - getDeathSinkOffset(0), getZ(),
                            48, getBbWidth() * 0.2D, getBbHeight() * 0.15D, getBbWidth() * 0.2D, 0.15D);
                    for (LeviaramPart part : tail.parts()) {
                        if (part.isShown()) {
                            server.sendParticles(ParticleTypes.BUBBLE, part.getX(),
                                    part.getY() + part.getBbHeight() * 0.5D - getDeathSinkOffset(0), part.getZ(),
                                    8, part.getBbWidth() * 0.2D, part.getBbHeight() * 0.2D, part.getBbWidth() * 0.2D,
                                    0.15D);
                        }
                    }
                }
                remove(RemovalReason.KILLED);
            }
        }
    }

    /** @return synchronized death progress from zero to one, interpolated for rendering */
    public float getDeathAnimationProgress(float partialTick) {
        return isDeadOrDying() ? Mth.clamp((Math.max(deathTime, entityData.get(DATA_DEATH_TICKS))
                + partialTick) / DEATH_ANIMATION_TICKS, 0, 1) : 0;
    }

    /** @return visual downward offset; collision and drops keep their original world positions */
    public double getDeathSinkOffset(float partialTick) {
        return 0.6D * getSizeMultiplier() * getDeathAnimationProgress(partialTick);
    }

    /** @return remaining body scale as the final part of the animation dissolves into bubbles */
    public float getDeathBodyScale(float partialTick) {
        float dissolve = Mth.clamp((getDeathAnimationProgress(partialTick) - 0.65F) / 0.35F, 0, 1);
        return Math.max(0.001F, 1 - dissolve * dissolve * (3 - 2 * dissolve));
    }

    /** Local bubbles grow denser around the sinking body before a final outward burst. */
    private void spawnDeathBubbles() {
        float progress = getDeathAnimationProgress(0);
        int count = 2 + (int) (progress * 10);
        double width = getBbWidth() * Math.max(0.25F, getDeathBodyScale(0));
        double height = getBbHeight() * 0.5D;
        double centerY = getY() + height - getDeathSinkOffset(0);
        for (int index = 0; index < count; index++) {
            double dx = (random.nextDouble() - 0.5D) * width;
            double dz = (random.nextDouble() - 0.5D) * width;
            level.addParticle(ParticleTypes.BUBBLE, getX() + dx,
                    centerY + (random.nextDouble() - 0.5D) * height, getZ() + dz,
                    dx * 0.08D, 0.1D + progress * 0.1D, dz * 0.08D);
        }
        // The tail dissolves with the body.
        for (LeviaramPart part : tail.parts()) {
            if (part.isShown() && random.nextFloat() < 0.3F + progress * 0.5F) {
                double radius = part.getBbWidth() * 0.5D * Math.max(0.25F, getDeathBodyScale(0));
                level.addParticle(ParticleTypes.BUBBLE, part.getX() + (random.nextDouble() - 0.5D) * radius,
                        part.getY() + part.getBbHeight() * 0.5D - getDeathSinkOffset(0)
                                + (random.nextDouble() - 0.5D) * radius,
                        part.getZ() + (random.nextDouble() - 0.5D) * radius, 0, 0.1D + progress * 0.1D, 0);
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("WaterDefaultAttack", defaultAttack.save());
        tag.put("LeviaramPushback", pushback.save());
        tag.put("WaterArenaCombat", arenaCombat.save());
        tag.put("WaterSpecialAttacks", specialAttacks.save());
        tag.put("WaterBubbleTravel", bubbleTravel.save());
        tag.putInt("SeveredSegments", getSeveredSegments());
        tag.putFloat("SeverProgress", getSeverProgress());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(DATA_COMBAT_READY, false);
        entityData.set(DATA_DEATH_TICKS, Mth.clamp(deathTime, 0, DEATH_ANIMATION_TICKS));
        defaultAttack.load(tag.getCompound("WaterDefaultAttack"));
        pushback.load(tag.getCompound("LeviaramPushback"));
        arenaCombat.load(tag.getCompound("WaterArenaCombat"));
        specialAttacks.load(tag.getCompound("WaterSpecialAttacks"));
        setTarget(null);
        bubbleTravel.load(tag.getCompound("WaterBubbleTravel"));
        entityData.set(DATA_SEVERED_SEGMENTS, Mth.clamp(tag.getInt("SeveredSegments"), 0, LeviaramTail.SEGMENTS));
        entityData.set(DATA_SEVER_PROGRESS, Mth.clamp(tag.getFloat("SeverProgress"), 0, 1));
    }
}
