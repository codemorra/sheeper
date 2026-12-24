package de.codemorra.sheeper.entity.goal;

import java.util.EnumSet;

import javax.annotation.Nullable;

import de.codemorra.sheeper.entity.WaterSheeperEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/** Follows the target through water and over land until the mob sees it from a few blocks away. */
public final class WaterSheeperCombatGoal extends Goal {
    /** The mob comes no nearer than this to a target it sees, in blocks. */
    private static final double KEEP_DISTANCE = 6.0D;
    private static final int REPATH_TICKS = 10;

    private final WaterSheeperEntity mob;
    @Nullable
    private BlockPos lastPathTarget;
    private int ticksUntilRepath;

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
    }

    @Override
    public void stop() {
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
        if (mob.distanceToSqr(target) <= KEEP_DISTANCE * KEEP_DISTANCE && mob.getSensing().hasLineOfSight(target)) {
            mob.getNavigation().stop();
            return;
        }
        pursue(target);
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
