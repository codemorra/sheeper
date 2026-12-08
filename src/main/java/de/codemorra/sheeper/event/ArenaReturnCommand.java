package de.codemorra.sheeper.event;

import java.util.Collection;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.world.arena.LavaArenaPortal;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Registers the operator command {@code /sheeper arena return <targets>}, which safely brings stuck players from
 * an arena back to the Overworld, near the portal they entered through.
 */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ArenaReturnCommand {
    private static final int OPERATOR_LEVEL = 2;

    private ArenaReturnCommand() {
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("sheeper").then(Commands.literal("arena")
                .requires(source -> source.hasPermission(OPERATOR_LEVEL))
                .then(Commands.literal("return").then(Commands.argument("targets", EntityArgument.players())
                        .executes(context -> returnPlayers(context.getSource(),
                                EntityArgument.getPlayers(context, "targets")))))));
    }

    /**
     * Returns every target that is in the arena dimension.
     *
     * @return the number of returned players
     */
    private static int returnPlayers(CommandSourceStack source, Collection<ServerPlayer> targets) {
        int returned = 0;
        for (ServerPlayer target : targets) {
            if (LavaArenaPortal.leave(target)) {
                returned++;
            }
        }
        if (returned == 0) {
            source.sendFailure(Component.translatable("command.sheeper.arena.return.none"));
        } else {
            source.sendSuccess(Component.translatable("command.sheeper.arena.return.success", returned), true);
        }
        return returned;
    }
}
