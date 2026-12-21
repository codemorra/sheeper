package de.codemorra.sheeper.entity;

import net.minecraft.server.level.ServerPlayer;

/**
 * Decides who fights the Abyss Sheeper: players in its arena's fight area, which is the whole arena except the portal
 * cave behind the barrier, also above the water. Rechecked at every use, so leaving into the cave ends participation
 * at once.
 */
final class WaterArenaPlayers {
    private final AbyssSheeperEntity boss;

    WaterArenaPlayers(AbyssSheeperEntity boss) {
        this.boss = boss;
    }

    /** Combat and damage share the fight area; creative players keep only the damage permission. */
    boolean contains(ServerPlayer player) {
        return canDamage(player) && !player.isCreative();
    }

    /** Resolves the permission at hit time, including arrows and other attributable attacks. */
    boolean canDamage(ServerPlayer player) {
        return boss.isAlive() && boss.isCombatReady() && player.isAlive() && !player.isRemoved()
                && !player.isSpectator() && player.level == boss.level && boss.containsAttackPoint(player.position());
    }
}
