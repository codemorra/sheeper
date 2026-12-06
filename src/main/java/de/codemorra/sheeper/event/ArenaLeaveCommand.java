package de.codemorra.sheeper.event;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.world.arena.LavaArenaPortal;
import net.minecraft.commands.Commands;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Registers {@code /sheeper arena_leave}, which brings a player in an arena back to the Overworld.
 * It stays until the arenas get a portal room with a return portal.
 */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ArenaLeaveCommand {
    private ArenaLeaveCommand() {
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("sheeper").then(Commands.literal("arena_leave")
                .executes(context -> LavaArenaPortal.leave(context.getSource().getPlayerOrException()) ? 1 : 0)));
    }
}
