package de.codemorra.sheeper.entity.goal;

import java.util.EnumSet;

import javax.annotation.Nullable;

import de.codemorra.sheeper.config.SheeperConfig;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.entity.WaterSheeperEntity;
import de.codemorra.sheeper.entity.WaterShot;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Circles the target at a distance, in water at changing heights, and fires at it along a clear line; without one the
 * mob follows the target through water and over land. It never retreats: a target that comes closer is circled more
 * closely, and one right beside it makes the mob stay where it is.
 */
public final class WaterSheeperCombatGoal extends Goal {
    private static final double SHOT_BELOW_EYES = 0.15D;
    /** Preferred distance from the target in blocks; less if the shots do not reach that far. */
    private static final double ORBIT_RADIUS = 9.0D;
    private static final double RANGE_SHARE = 0.75D;
    /** Distance from the target below which the mob stays where it is, in blocks. */
    private static final double HOLD_DISTANCE = 6.0D;
    private static final double ORBIT_WAYPOINT_SPACING = 4.0D;
    /** Lowest and highest swimming height relative to the target, in blocks. */
    private static final int LOWEST = -2;
    private static final int HIGHEST = 3;
    /** How far a waypoint may move up or down to find water or ground, in blocks. */
    private static final int GROUND_SEARCH = 4;
    private static final int REPATH_TICKS = 10;

    private final WaterSheeperEntity mob;
    @Nullable
    private BlockPos lastPathTarget;
    private int ticksUntilRepath;
    private long nextShotTick;
    private boolean orbiting;
    private int orbitDirection = 1;
    private int orbitHeight;
    private long nextOrbitChangeTick;

    public WaterSheeperCombatGoal(WaterSheeperEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return canPursue(mob.getTarget());
    }

    @Override
    public void start() {
        lastPathTarget = null;
        ticksUntilRepath = 0;
        orbiting = false;
    }

    @Override
    public void stop() {
        orbiting = false;
        mob.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = mob.getTarget();
        if (!canPursue(target)) {
            mob.getNavigation().stop();
            return;
        }
        mob.getLookControl().setLookAt(target, 30.0F, 30.0F);

        Vec3 mouth = mob.getEyePosition().add(0.0D, -SHOT_BELOW_EYES, 0.0D);
        Vec3 aim = new Vec3(target.getX(), target.getY(0.65D), target.getZ());
        double range = WaterSheeperConfig.MOB_PROJECTILE_RANGE_BLOCKS.get();
        if (canShootFrom(mouth, aim, range) && mob.getSensing().hasLineOfSight(target)) {
            long now = mob.level.getGameTime();
            if (now >= nextShotTick
                    && mob.level.addFreshEntity(new WaterShot(mob, mouth, aim.subtract(mouth), range))) {
                nextShotTick = now
                        + SheeperConfig.secondsToTicks(WaterSheeperConfig.MOB_PROJECTILE_COOLDOWN_SECONDS.get());
                mob.playSound(SoundEvents.FISHING_BOBBER_SPLASH, 0.4F, 1.5F);
            }
            orbit(target, aim, range, now);
            return;
        }
        if (orbiting) {
            orbiting = false;
            restartMovement();
        }
        pursue(target);
    }

    private boolean canShootFrom(Vec3 mouth, Vec3 aim, double range) {
        return mouth.distanceToSqr(aim) <= range * range
                && mob.level.clip(new ClipContext(mouth, aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob))
                        .getType() == HitResult.Type.MISS;
    }

    private void orbit(LivingEntity target, Vec3 aim, double range, long now) {
        double farthest = Math.min(ORBIT_RADIUS, range * RANGE_SHARE);
        double nearest = Math.min(HOLD_DISTANCE, farthest);
        if (mob.distanceToSqr(target) <= nearest * nearest) {
            orbiting = false;
            restartMovement();
            return;
        }
        if (!orbiting || now >= nextOrbitChangeTick) {
            orbitDirection = orbiting ? -orbitDirection : mob.getRandom().nextBoolean() ? 1 : -1;
            orbiting = true;
            scheduleOrbitChange(now);
            restartMovement();
        }
        if (!shouldRepath(target.blockPosition())) {
            return;
        }
        Vec3 offset = mob.position().subtract(target.position());
        double radius = Mth.clamp(offset.horizontalDistance(), nearest, farthest);
        double angle = Math.atan2(offset.z, offset.x);
        double turn = Math.min(Math.PI / 4.0D, ORBIT_WAYPOINT_SPACING / radius);
        if (moveToOrbitPoint(target, aim, range, radius, angle + orbitDirection * turn)) {
            return;
        }
        if (moveToOrbitPoint(target, aim, range, radius, angle - orbitDirection * turn)) {
            orbitDirection = -orbitDirection;
            scheduleOrbitChange(now);
        } else {
            mob.getNavigation().stop();
        }
    }

    /** Tries the point at the wanted height, then the one at the mob's own height. */
    private boolean moveToOrbitPoint(LivingEntity target, Vec3 aim, double range, double radius, double angle) {
        double x = target.getX() + Math.cos(angle) * radius;
        double z = target.getZ() + Math.sin(angle) * radius;
        return mob.isInWater() && moveTo(new BlockPos(x, target.getY() + orbitHeight, z), aim, range)
                || moveTo(new BlockPos(x, mob.getY(), z), aim, range);
    }

    private boolean moveTo(BlockPos point, Vec3 aim, double range) {
        BlockPos waypoint = settle(point);
        if (waypoint == null || !mob.mayBeAt(Vec3.atBottomCenterOf(waypoint))) {
            return false;
        }
        PathNavigation navigation = mob.getNavigation();
        Path path = navigation.createPath(waypoint, 0);
        if (path == null || !path.canReach() || path.getNodeCount() < 2) {
            return false;
        }
        Vec3 end = path.getEntityPosAtNode(mob, path.getNodeCount() - 1);
        if (!canShootFrom(end.add(0.0D, mob.getEyeHeight() - SHOT_BELOW_EYES, 0.0D), aim, range)) {
            return false;
        }
        return path.sameAs(navigation.getPath()) ? !navigation.isDone() : navigation.moveTo(path, 1.0D);
    }

    /** Returns the nearest place above or below a point where the mob can swim or stand, or null without one. */
    @Nullable
    private BlockPos settle(BlockPos point) {
        for (int distance = 0; distance <= GROUND_SEARCH; distance++) {
            if (isPassable(point.below(distance)) && carries(point.below(distance))) {
                return point.below(distance);
            }
            if (isPassable(point.above(distance)) && carries(point.above(distance))) {
                return point.above(distance);
            }
        }
        return null;
    }

    private boolean isPassable(BlockPos pos) {
        return mob.level.isLoaded(pos) && mob.level.getBlockState(pos).getCollisionShape(mob.level, pos).isEmpty();
    }

    /** Returns whether the mob neither falls nor sinks from an open place: it is water or has ground right below. */
    private boolean carries(BlockPos pos) {
        return mob.level.getFluidState(pos).is(FluidTags.WATER) || !isPassable(pos.below());
    }

    private void scheduleOrbitChange(long now) {
        nextOrbitChangeTick = now + 100 + mob.getRandom().nextInt(61);
        orbitHeight = Mth.nextInt(mob.getRandom(), LOWEST, HIGHEST);
    }

    private void restartMovement() {
        mob.getNavigation().stop();
        ticksUntilRepath = 0;
    }

    private boolean canPursue(@Nullable LivingEntity target) {
        if (target == null || !mob.canAttack(target)) {
            return false;
        }
        double followRange = mob.getAttributeValue(Attributes.FOLLOW_RANGE);
        return mob.distanceToSqr(target) <= followRange * followRange;
    }

    private void pursue(LivingEntity target) {
        if (!shouldRepath(target.blockPosition())) {
            return;
        }
        PathNavigation navigation = mob.getNavigation();
        // Leave an unchanged path alone so the navigator can detect a stuck mob.
        Path path = navigation.createPath(target, 0);
        if (path != null && path.getNodeCount() > 1 && !path.sameAs(navigation.getPath())
                && navigation.moveTo(path, 1.0D)) {
            return;
        }
        if (navigation.isDone()) {
            Vec3 waypoint = DefaultRandomPos.getPosTowards(mob, 8, 4, target.position(), Math.PI / 2);
            if (waypoint != null) {
                navigation.moveTo(waypoint.x, waypoint.y, waypoint.z, 1.0D);
            }
        }
    }

    private boolean shouldRepath(BlockPos targetPos) {
        if (ticksUntilRepath > 0) {
            ticksUntilRepath--;
            return false;
        }
        if (!mob.getNavigation().isDone() && targetPos.equals(lastPathTarget)) {
            return false;
        }
        ticksUntilRepath = REPATH_TICKS;
        lastPathTarget = targetPos;
        return true;
    }
}
