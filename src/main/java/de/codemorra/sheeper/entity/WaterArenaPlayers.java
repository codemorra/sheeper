package de.codemorra.sheeper.entity;

import java.util.Optional;

import de.codemorra.sheeper.world.arena.ArenaBosses;
import de.codemorra.sheeper.world.arena.ArenaEntry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Decides who fights the Abyss Sheeper: players in its arena's fight area, which is the whole arena except the portal
 * cave behind the barrier, also above the water, whom the arena's entry rules admit to the running fight. Rechecked
 * at every use, so leaving into the cave ends participation at once.
 */
final class WaterArenaPlayers {
    private final AbyssSheeperEntity boss;

    WaterArenaPlayers(AbyssSheeperEntity boss) {
        this.boss = boss;
    }

    /** Participants: admitted, non-creative players in the fight area of the running fight. */
    boolean contains(ServerPlayer player) {
        return inFightArea(player) && !player.isCreative()
                && entry().filter(entry -> entry.admits(player.getUUID())).isPresent();
    }

    /**
     * Resolves the permission at hit time, including arrows and other attributable attacks: participants, players in
     * the fight area while the boss waits (their hit starts the fight), and creative players in the fight area.
     */
    boolean canDamage(ServerPlayer player) {
        return inFightArea(player) && (player.isCreative() || entry().filter(entry -> entry.admits(player.getUUID())
                || entry.stage() == ArenaEntry.Stage.WAITING).isPresent());
    }

    private boolean inFightArea(ServerPlayer player) {
        return boss.isAlive() && boss.isCombatReady() && player.isAlive() && !player.isRemoved()
                && !player.isSpectator() && player.level == boss.level && boss.containsAttackPoint(player.position());
    }

    private Optional<ArenaEntry> entry() {
        return boss.level instanceof ServerLevel level ? ArenaBosses.entry(level, boss) : Optional.empty();
    }
}
