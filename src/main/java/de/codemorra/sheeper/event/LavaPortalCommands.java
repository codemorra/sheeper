package de.codemorra.sheeper.event;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.world.arena.LavaArenaPortal;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Registers the administrator command for creating prototype lava portals. */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LavaPortalCommands {
    private LavaPortalCommands() {
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("sheeper")
                .then(Commands.literal("lava_portal").requires(source -> source.hasPermission(2))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(context -> place(context.getSource(),
                                        BlockPosArgument.getLoadedBlockPos(context, "pos"))))));
    }

    private static int place(CommandSourceStack source, BlockPos pos) throws CommandSyntaxException {
        if (!source.getLevel().dimension().equals(Level.OVERWORLD)) {
            throw new SimpleCommandExceptionType(Component.translatable("command.sheeper.lava_portal.overworld")).create();
        }
        if (!LavaArenaPortal.place(source.getLevel(), pos)) {
            throw new SimpleCommandExceptionType(Component.translatable("command.sheeper.lava_portal.space")).create();
        }
        source.sendSuccess(Component.translatable("command.sheeper.lava_portal.created",
                pos.getX(), pos.getY(), pos.getZ()), true);
        return 1;
    }
}
