package de.codemorra.sheeper.world.arena;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.config.ArenaConfig;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.advancements.Advancement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * The per-player layout unlocks: entering an arena unlocks its layout for the player, stored as a hidden advancement
 * under the "Arena Layouts" tab, whose root the first arrival in any arena grants.
 */
public final class ArenaLayoutUnlocks {
    /** The criterion of every unlock advancement, granted only in code. */
    static final String CRITERION = "entered";
    static final ResourceLocation ROOT = ResourceLocations.create(SheeperMod.MODID, "arena_layouts/root");

    private ArenaLayoutUnlocks() {
    }

    /** Returns the ID of the advancement that unlocks a layout of an element. */
    public static ResourceLocation advancement(ArenaPortalBlock.Type element, String layout) {
        return ResourceLocations.create(SheeperMod.MODID,
                "arena_layouts/" + element.getSerializedName() + "_" + layout);
    }

    /**
     * Unlocks the layout of an arena the player has just entered, and the tab with it.
     *
     * @param player the arriving player
     * @param reservation the arena entered
     */
    public static void unlock(ServerPlayer player, ArenaSlots.Reservation reservation) {
        ArenaCode code = ArenaCodes.of(reservation);
        award(player, ROOT);
        award(player, advancement(code.element(), code.layout().orElseThrow()));
    }

    private static void award(ServerPlayer player, ResourceLocation id) {
        Advancement advancement = player.getServer().getAdvancements().getAdvancement(id);
        if (advancement == null) {
            SheeperMod.LOGGER.warn("The layout unlock advancement {} is missing; {} cannot unlock it.", id,
                    player.getGameProfile().getName());
            return;
        }
        player.getAdvancements().award(advancement, CRITERION);
    }

    /**
     * Returns whether a player may choose a layout at an arena altar: always while unlocks are not required,
     * otherwise once the player has entered an arena of it.
     *
     * @param player the player
     * @param element the layout's element
     * @param layout the layout's token
     * @return whether the layout is unlocked for the player
     */
    public static boolean isUnlocked(ServerPlayer player, ArenaPortalBlock.Type element, String layout) {
        if (!ArenaConfig.UNLOCK_REQUIRED.get()) {
            return true;
        }
        Advancement advancement = player.getServer().getAdvancements().getAdvancement(advancement(element, layout));
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }
}
