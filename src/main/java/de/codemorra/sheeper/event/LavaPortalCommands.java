package de.codemorra.sheeper.event;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.world.arena.ArenaSizeLimits;
import de.codemorra.sheeper.world.arena.ArenaSlots;
import de.codemorra.sheeper.world.arena.LavaArenaPortal;
import de.codemorra.sheeper.world.arena.SheeperArenas;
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
                                        BlockPosArgument.getLoadedBlockPos(context, "pos")))))
                .then(Commands.literal("lava_preview").requires(source -> source.hasPermission(2))
                        .then(Commands.argument("area", IntegerArgumentType.integer(ArenaSizeLimits.MIN_AREA,
                                ArenaSizeLimits.MAX_AREA)).then(Commands.argument("seed", LongArgumentType.longArg())
                                        .executes(context -> select(context.getSource(),
                                                IntegerArgumentType.getInteger(context, "area"),
                                                LongArgumentType.getLong(context, "seed"))))))
                .then(Commands.literal("arena_leave").executes(context ->
                        LavaArenaPortal.leave(context.getSource().getPlayerOrException()) ? 1 : 0)));
    }

    private static int select(CommandSourceStack source, int area, long seed) throws CommandSyntaxException {
        var level = source.getServer().getLevel(SheeperArenas.DIMENSION);
        if (level == null) {
            throw new SimpleCommandExceptionType(Component.translatable("portal.sheeper.lava.unavailable")).create();
        }
        ArenaSlots.get(level).selectLavaPreview(level, area, seed);
        source.sendSuccess(Component.translatable("command.sheeper.lava_preview.ready", area, seed), true);
        return 1;
    }

    private static int place(CommandSourceStack source, BlockPos pos) throws CommandSyntaxException {
        if (!source.getLevel().dimension().equals(Level.OVERWORLD)) {
            throw new SimpleCommandExceptionType(Component.translatable("command.sheeper.lava_portal.overworld")).create();
        }
        if (!LavaArenaPortal.placeEntrance(source.getLevel(), pos)) {
            throw new SimpleCommandExceptionType(Component.translatable("command.sheeper.lava_portal.space")).create();
        }
        source.sendSuccess(Component.translatable("command.sheeper.lava_portal.created",
                pos.getX(), pos.getY(), pos.getZ()), true);
        return 1;
    }
}
