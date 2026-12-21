package de.codemorra.sheeper.entity;

import de.codemorra.sheeper.world.ArenaFallProtection;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Launches players with a boss impulse; the arena's own bounds confine them. */
final class WaterImpulse {
    private WaterImpulse() {
    }

    /** Sets the player's velocity and spares a launched survival player the fall damage of landing. */
    static void apply(ServerPlayer player, Vec3 motion) {
        if (player.isAlive() && !player.isSpectator() && !player.isCreative()) {
            ArenaFallProtection.protect(player);
        }
        player.setDeltaMovement(motion);
    }
}
