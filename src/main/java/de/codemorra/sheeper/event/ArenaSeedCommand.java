package de.codemorra.sheeper.event;

import java.util.OptionalInt;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.world.arena.ArenaCode;
import de.codemorra.sheeper.world.arena.ArenaSlots;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import de.codemorra.sheeper.world.arena.WaterArenaSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Registers {@code /sheeper seed}, which tells players inside an arena how it was created. */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ArenaSeedCommand {
    private ArenaSeedCommand() {
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("sheeper")
                .then(Commands.literal("seed").executes(context -> report(context.getSource()))));
    }

    private static int report(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        ServerLevel level = player.getLevel();
        if (!SheeperArenas.DIMENSION.equals(level.dimension())) {
            return outside(source);
        }
        var reservation = ArenaSlots.get(level).reservationAt(player.blockPosition()).orElse(null);
        if (reservation == null) {
            return outside(source);
        }

        // Keep the text the player entered, which is easier to share, but always add the area and a water arena's
        // depth so the code recreates the same layout whatever the config of the next server says.
        OptionalInt depth = reservation.settings() instanceof WaterArenaSettings water ? OptionalInt.of(water.depth())
                : OptionalInt.empty();
        ArenaCode entered = reservation.code().isEmpty() ? null : ArenaCode.parse(reservation.code()).code();
        if (entered == null) {
            entered = ArenaCode.parse(Long.toString(reservation.seed())).code();
        }
        String copyable = entered.withArenaSize(reservation.targetArea(), depth);
        MutableComponent code = Component.literal(copyable).withStyle(style -> style.withColor(ChatFormatting.GREEN)
                .withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, copyable))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                        Component.translatable("command.sheeper.seed.copy"))));
        MutableComponent message = Component.translatable("command.sheeper.seed.header",
                Component.translatable("element." + reservation.element().getNamespace() + "."
                        + reservation.element().getPath()))
                .withStyle(ChatFormatting.GOLD)
                .append("\n").append(Component.translatable("command.sheeper.seed.seed", reservation.seed()))
                .append("\n").append(Component.translatable("command.sheeper.seed.code", code));
        source.sendSuccess(message, false);
        return 1;
    }

    private static int outside(CommandSourceStack source) {
        source.sendFailure(Component.translatable("command.sheeper.seed.outside"));
        return 0;
    }
}
