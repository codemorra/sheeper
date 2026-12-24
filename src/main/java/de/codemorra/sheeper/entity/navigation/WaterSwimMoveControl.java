package de.codemorra.sheeper.entity.navigation;

import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;

/**
 * Converts three-dimensional water waypoints into body-relative swimming input.
 * Unlike vanilla's swim controller, this explicitly recognizes custom boss
 * water
 * and keeps head tracking independent of the body's navigation direction.
 */
public final class WaterSwimMoveControl extends MoveControl {
    private final BooleanSupplier swimming;
    private final DoubleSupplier speedFactor;

    /**
     * @param mob owner whose navigation supplies the current waypoint
     * @param swimming whether the mob swims now; otherwise it moves as on land
     * @param speedFactor factor on the swimming speed, asked every tick
     */
    public WaterSwimMoveControl(Mob mob, BooleanSupplier swimming, DoubleSupplier speedFactor) {
        super(mob);
        this.swimming = swimming;
        this.speedFactor = speedFactor;
    }

    @Override
    public void tick() {
        if (!swimming.getAsBoolean()) {
            super.tick();
            return;
        }
        if (operation == Operation.JUMPING) {
            // A jump into the water would only end on the ground, and until then no waypoint is accepted.
            operation = Operation.MOVE_TO;
        }
        if (operation != Operation.MOVE_TO || mob.getNavigation().isDone()) {
            stopInputs();
            return;
        }
        double dx = wantedX - mob.getX();
        double dy = wantedY - mob.getY();
        double dz = wantedZ - mob.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        double distance = Math.sqrt(horizontal * horizontal + dy * dy);
        if (distance < 1.0E-4D) {
            stopInputs();
            return;
        }
        if (horizontal > 1.0E-4D) {
            float yaw = (float) (Mth.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F;
            mob.setYRot(rotlerp(mob.getYRot(), yaw, 20.0F));
            mob.yBodyRot = mob.getYRot();
        }
        // Every swimming route passes here, so the factor slows all of them alike.
        float speed = (float) (speedModifier * mob.getAttributeValue(Attributes.MOVEMENT_SPEED)
                * speedFactor.getAsDouble());
        mob.setSpeed(speed);
        // Steer toward the waypoint even while the body is still turning. Pure
        // forward thrust otherwise traces circles around close water nodes.
        float yawRadians = mob.getYRot() * Mth.DEG_TO_RAD;
        double sin = Mth.sin(yawRadians);
        double cos = Mth.cos(yawRadians);
        double approach = Math.min(1.0D, distance / 0.5D);
        if (distance < 0.5D) {
            // Brake water momentum near a turn instead of overshooting its node.
            mob.setDeltaMovement(mob.getDeltaMovement().scale(0.5D));
        }
        double input = speed * approach / distance;
        mob.setXxa((float) ((dx * cos + dz * sin) * input));
        mob.setZza((float) ((dz * cos - dx * sin) * input));
        mob.setYya((float) (dy * input));
    }

    /**
     * Neutral input allows water drag to slow the mob without steering it toward
     * the floor.
     */
    private void stopInputs() {
        mob.setSpeed(0);
        mob.setXxa(0);
        mob.setYya(0);
        mob.setZza(0);
    }
}
