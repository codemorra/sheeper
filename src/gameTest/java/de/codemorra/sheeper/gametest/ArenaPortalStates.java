package de.codemorra.sheeper.gametest;

import java.util.stream.Collectors;

import de.codemorra.sheeper.world.arena.ArenaSlots;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.registries.ForgeRegistries;

/** Describes portal sites, their arena reservations and visitors for failure messages of arena tests. */
final class ArenaPortalStates {
    private ArenaPortalStates() {
    }

    /**
     * @param overworld the level of the portal
     * @param anchor    the portal's anchor, the lowest opening block of a frame along the X axis
     * @return the blocks of the portal frame relative to the anchor and the state of its reservation
     */
    static String portal(ServerLevel overworld, BlockPos anchor) {
        String blocks = BlockPos.betweenClosedStream(anchor.offset(-1, -1, 0), anchor.offset(2, 3, 0))
                .map(pos -> "[" + (pos.getX() - anchor.getX()) + "," + (pos.getY() - anchor.getY()) + "]="
                        + ForgeRegistries.BLOCKS.getKey(overworld.getBlockState(pos).getBlock()).getPath())
                .collect(Collectors.joining(" "));
        return "portal " + blocks + "; " + reservation(overworld, anchor);
    }

    /**
     * @param overworld the level of the portal
     * @param anchor    the portal's anchor
     * @return the slot, state and encounter of the arena bound to the portal, or that there is none
     */
    static String reservation(ServerLevel overworld, BlockPos anchor) {
        ServerLevel arenas = overworld.getServer().getLevel(SheeperArenas.DIMENSION);
        ArenaSlots slots = ArenaSlots.get(arenas);
        return slots.reservationForPortal(anchor).map(reservation -> "slot " + reservation.slotId() + " "
                + slots.state(reservation).map(Enum::name).orElse("gone") + ", encounter "
                + slots.encounter(reservation).map(Object::toString).orElse("none")).orElse("no reservation");
    }

    /**
     * @param label  names the player in the message, since all test players share one name
     * @param player the player to describe
     * @return the label with the player's dimension and block position
     */
    static String player(String label, TestPlayer player) {
        return label + " in " + player.getLevel().dimension().location().getPath() + " at "
                + player.blockPosition().toShortString();
    }
}
