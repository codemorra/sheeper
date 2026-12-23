package de.codemorra.sheeper.entity;

import javax.annotation.Nullable;

import de.codemorra.sheeper.registry.ModParticles;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Leviaram's death: it slumps forward, sinks to the ground, lies there and dissolves into bubbles from the tail to the
 * head. The server moves the body and fixes at the lethal hit how long it sinks; the arena is already won by then.
 * Both sides follow the same synchronized ticks.
 */
final class LeviaramDeath {
    /** The body's pieces above the tail, in the order in which they dissolve after it. */
    enum Piece {
        BELLY(4), CHEST(10), HEAD(17);

        /** Height of the piece's middle above the waist, in model units along the unbent torso. */
        private final float height;

        Piece(float height) {
            this.height = height;
        }
    }

    private static final int SLUMP_TICKS = 20;
    private static final int MAX_SINK_TICKS = 80;
    /** Average sinking speed in blocks per tick; deeper water than it covers in time makes the body sink faster. */
    private static final double SINK_SPEED = 0.12;
    /** Share of the sinking time in which the body speeds up; water holds it at an even speed afterwards. */
    private static final float SPEED_UP = 0.3F;
    /** Ticks before the impact in which the body turns level. */
    private static final int LAND_TICKS = 10;
    private static final int REST_TICKS = 40;
    private static final int DISSOLVE_TICKS = 40;
    /** Ticks in which a single piece dissolves. */
    private static final int FADE_TICKS = 12;
    /** Distance and number of the points along the lying body under which the ground is searched, at size 1. */
    private static final double GROUND_STEP = 0.4;
    private static final int GROUND_POINTS = 4;
    private static final double SEARCH_DEPTH = 32;

    private final LeviaramEntity boss;
    /** Where the body begins to sink and how deep it sinks; only the server moves it. */
    private double startY;
    private double depth;

    LeviaramDeath(LeviaramEntity boss) {
        this.boss = boss;
    }

    /** Fixes how deep and how long the body sinks. Call once on the server at the lethal hit. */
    void start() {
        startY = boss.getY();
        Double ground = findGround();
        // Without ground the body dissolves in open water, but never below the arena's water.
        depth = Math.max(0, ground != null ? startY - ground
                : Math.min(startY - boss.getArenaWaterMinimumY(), MAX_SINK_TICKS * SINK_SPEED));
        boss.setDeathFall(Math.min(MAX_SINK_TICKS, Mth.ceil(depth / SINK_SPEED)), ground != null);
    }

    /** Returns the height of the highest ground below the body lying forward from here, or null without any. */
    @Nullable
    private Double findGround() {
        Vec3 forward = Vec3.directionFromRotation(0, boss.yBodyRot).scale(GROUND_STEP * boss.getSizeMultiplier());
        Vec3 middle = boss.position().add(0, boss.getBbHeight() / 2, 0);
        Double highest = null;
        for (int index = 0; index < GROUND_POINTS; index++) {
            Vec3 start = middle.add(forward.scale(index));
            BlockHitResult hit = boss.level.clip(new ClipContext(start, start.subtract(0, SEARCH_DEPTH, 0),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss));
            // A point inside a wall in front of the body says nothing about the ground.
            if (hit.getType() != HitResult.Type.MISS && !hit.isInside()
                    && (highest == null || hit.getLocation().y > highest)) {
                highest = hit.getLocation().y;
            }
        }
        return highest;
    }

    /** Advances the death by one tick; the server removes the boss once it has dissolved. */
    void tick() {
        int previous = boss.deathTime;
        boss.deathTime = Math.min(duration(), Math.max(previous + 1, boss.getDeathTicks()));
        if (boss.level.isClientSide) {
            if (!boss.isInvisible() && boss.deathTime > previous) {
                spawnBubbles(boss.isDeathGrounded() && previous < landingTick() && boss.deathTime >= landingTick());
            }
            return;
        }
        boss.setDeathTicks(boss.deathTime);
        int sinkTicks = boss.getDeathSinkTicks();
        int sinking = boss.deathTime - SLUMP_TICKS;
        if (sinking > 0 && sinking <= sinkTicks) {
            boss.setPos(boss.getX(), startY - depth * sunk(sinking / (float) sinkTicks), boss.getZ());
        }
        if (boss.isDeathGrounded() && boss.deathTime == landingTick()) {
            boss.playSound(SoundEvents.ELDER_GUARDIAN_FLOP, 2, 0.5F);
        }
        int dissolving = boss.deathTime - dissolveTick();
        if (dissolving >= 0 && dissolving < DISSOLVE_TICKS && dissolving % 10 == 0) {
            boss.playSound(SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 1.5F, 0.7F + dissolving * 0.01F);
        }
        if (boss.deathTime >= duration()) {
            // The ordinary reason lets the arena lifecycle event perform the cleanup.
            boss.remove(Entity.RemovalReason.KILLED);
        }
    }

    /** Returns the share of the depth covered: at an even speed after a soft start. */
    private static double sunk(float progress) {
        float way = progress < SPEED_UP ? progress * progress / (2 * SPEED_UP) : progress - SPEED_UP / 2;
        return way / (1 - SPEED_UP / 2);
    }

    private int landingTick() {
        return SLUMP_TICKS + boss.getDeathSinkTicks();
    }

    private int dissolveTick() {
        return landingTick() + (boss.isDeathGrounded() ? REST_TICKS : 0);
    }

    private int duration() {
        return dissolveTick() + DISSOLVE_TICKS;
    }

    /** @return how far the body has slumped forward and how far it lies on the ground, at the end of this tick */
    LeviaramPose.Collapse collapse() {
        if (!boss.isDeadOrDying()) {
            return LeviaramPose.Collapse.NONE;
        }
        return new LeviaramPose.Collapse(Mth.clamp(boss.deathTime / (float) SLUMP_TICKS, 0, 1),
                boss.isDeathGrounded()
                        ? Mth.clamp((boss.deathTime - landingTick() + LAND_TICKS) / (float) LAND_TICKS, 0, 1) : 0);
    }

    /** @return whether the body has begun to dissolve */
    boolean isDissolving() {
        return boss.isDeadOrDying() && boss.deathTime >= dissolveTick();
    }

    /**
     * @param index tail segment, 0 at the waist
     * @param partialTick interpolation fraction
     * @return the attached segment's opacity
     */
    float segmentOpacity(int index, float partialTick) {
        return opacity(boss.getLastAttachedSegment() - index, partialTick);
    }

    /**
     * @param piece piece above the tail
     * @param partialTick interpolation fraction
     * @return the piece's opacity
     */
    float opacity(Piece piece, float partialTick) {
        return opacity(boss.getLastAttachedSegment() + 1 + piece.ordinal(), partialTick);
    }

    /** Returns the opacity of the piece at the given place in the order of dissolving. */
    private float opacity(int order, float partialTick) {
        if (!isDissolving()) {
            return 1;
        }
        int last = boss.getLastAttachedSegment() + Piece.values().length;
        float start = dissolveTick() + order * (DISSOLVE_TICKS - FADE_TICKS) / (float) last;
        float fade = Mth.clamp((boss.deathTime + partialTick - start) / FADE_TICKS, 0, 1);
        return 1 - fade * fade * (3 - 2 * fade);
    }

    /** Lets a few bubbles escape the sinking body, many at the impact and wherever a piece dissolves. */
    private void spawnBubbles(boolean impact) {
        float size = boss.getSizeMultiplier();
        for (Piece piece : Piece.values()) {
            Vec3 center = center(piece);
            if (impact) {
                burst(center, size);
            }
            float opacity = opacity(piece, 0);
            if (opacity > 0) {
                boss.spawnSegmentBubbles(center, 0.6 * size, opacity < 1 ? 8 : boss.deathTime % 4 == 0 ? 1 : 0);
            }
        }
        for (LeviaramPart part : boss.getTailSegments()) {
            float opacity = segmentOpacity(part.index(), 0);
            if (part.isShown() && opacity > 0 && opacity < 1) {
                boss.spawnSegmentBubbles(part.position().add(0, part.getBbHeight() / 2, 0), part.getBbWidth(), 6);
            }
        }
    }

    /** Drives bubbles outward over the ground on which the body lands. */
    private void burst(Vec3 center, float size) {
        for (int index = 0; index < 16; index++) {
            double angle = boss.getRandom().nextDouble() * Math.PI * 2;
            double x = Math.cos(angle);
            double z = Math.sin(angle);
            boss.level.addAlwaysVisibleParticle(ModParticles.ARENA_BUBBLE.get(), center.x + x * 0.3 * size, center.y,
                    center.z + z * 0.3 * size, x * 0.35, 0.08, z * 0.35);
        }
    }

    private Vec3 center(Piece piece) {
        return boss.getUpperBodyPose(1).onTorso(boss.position(), boss.getUpperBodyYaw(1), boss.getSizeMultiplier(),
                piece.height);
    }
}
