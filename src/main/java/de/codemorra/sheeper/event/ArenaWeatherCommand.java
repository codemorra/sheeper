package de.codemorra.sheeper.event;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.world.arena.ArenaSlots;
import de.codemorra.sheeper.world.arena.LightningArenaSettings;
import de.codemorra.sheeper.world.arena.LightningArenaWeather;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Registers the operator command {@code /sheeper arena weather [stage]}, which reports or sets the weather stage of
 * the lightning arena the executing player stands in.
 */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ArenaWeatherCommand {
    private static final int OPERATOR_LEVEL = 2;

    private ArenaWeatherCommand() {
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> weather = Commands.literal("weather")
                .executes(context -> report(context.getSource()));
        for (LightningArenaWeather stage : LightningArenaWeather.values()) {
            weather.then(Commands.literal(stage.serializedName()).executes(context -> set(context.getSource(), stage)));
        }
        event.getDispatcher().register(Commands.literal("sheeper").then(Commands.literal("arena")
                .requires(source -> source.hasPermission(OPERATOR_LEVEL)).then(weather)));
    }

    private static int report(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ArenaSlots.Reservation reservation = lightningArena(player);
        if (reservation == null) {
            source.sendFailure(Component.translatable("command.sheeper.arena.weather.outside"));
            return 0;
        }
        LightningArenaWeather stage = ArenaSlots.get(player.getLevel()).weather(reservation)
                .orElse(LightningArenaWeather.SUNNY);
        source.sendSuccess(Component.translatable("command.sheeper.arena.weather.query", name(stage)), false);
        return stage.ordinal() + 1;
    }

    private static int set(CommandSourceStack source, LightningArenaWeather stage) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ArenaSlots.Reservation reservation = lightningArena(player);
        if (reservation == null || !ArenaSlots.get(player.getLevel()).setWeather(reservation, stage)) {
            source.sendFailure(Component.translatable("command.sheeper.arena.weather.outside"));
            return 0;
        }
        source.sendSuccess(Component.translatable("command.sheeper.arena.weather.set", name(stage)), true);
        return 1;
    }

    /** Returns the lightning arena the player stands in, or null outside every lightning arena. */
    private static ArenaSlots.Reservation lightningArena(ServerPlayer player) {
        ServerLevel level = player.getLevel();
        if (!SheeperArenas.DIMENSION.equals(level.dimension())) {
            return null;
        }
        return ArenaSlots.get(level).reservationAt(player.blockPosition())
                .filter(reservation -> LightningArenaSettings.ELEMENT.equals(reservation.element())).orElse(null);
    }

    private static Component name(LightningArenaWeather stage) {
        return Component.translatable("command.sheeper.arena.weather.stage." + stage.serializedName());
    }
}
