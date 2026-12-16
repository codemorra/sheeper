package de.codemorra.sheeper.event;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.world.arena.ArenaCodes;
import de.codemorra.sheeper.world.arena.ArenaLayoutUnlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Registers the operator commands {@code /sheeper layouts unlock|lock <targets> <element> <layout|all>} and
 * {@code /sheeper layouts list <target>}, which grant, take or show the arena layouts players may choose at the
 * arena altar. They change the same hidden advancements entering an arena grants.
 */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ArenaLayoutCommand {
    private static final int OPERATOR_LEVEL = 2;
    private static final String ALL = "all";
    private static final DynamicCommandExceptionType UNKNOWN_LAYOUT = new DynamicCommandExceptionType(
            layout -> Component.translatable("command.sheeper.layouts.unknown", layout));

    private ArenaLayoutCommand() {
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("sheeper").then(Commands.literal("layouts")
                .requires(source -> source.hasPermission(OPERATOR_LEVEL))
                .then(change("unlock", true))
                .then(change("lock", false))
                .then(Commands.literal("list").then(Commands.argument("target", EntityArgument.player())
                        .executes(context -> list(context.getSource(),
                                EntityArgument.getPlayer(context, "target")))))));
    }

    /** Builds {@code <name> <targets> <element> <layout|all>} with the element's layouts as suggestions. */
    private static LiteralArgumentBuilder<CommandSourceStack> change(String name, boolean unlock) {
        var targets = Commands.argument("targets", EntityArgument.players());
        for (ArenaPortalBlock.Type element : ArenaPortalBlock.Type.values()) {
            List<String> choices = new ArrayList<>(ArenaCodes.layoutTokens(element));
            choices.add(ALL);
            targets.then(Commands.literal(element.getSerializedName()).then(Commands
                    .argument("layout", StringArgumentType.word())
                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(choices, builder))
                    .executes(context -> change(context, element, unlock))));
        }
        return Commands.literal(name).then(targets);
    }

    /**
     * Unlocks or locks one layout, or every layout of the element, for every target.
     *
     * @return the number of unlocks changed
     */
    private static int change(CommandContext<CommandSourceStack> context, ArenaPortalBlock.Type element,
            boolean unlock) throws CommandSyntaxException {
        String layout = StringArgumentType.getString(context, "layout");
        List<String> layouts = layout.equals(ALL) ? ArenaCodes.layoutTokens(element) : List.of(layout);
        if (!ArenaCodes.layoutTokens(element).containsAll(layouts)) {
            throw UNKNOWN_LAYOUT.create(layout);
        }
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(context, "targets");
        int changed = 0;
        for (ServerPlayer target : targets) {
            for (String token : layouts) {
                if (unlock ? ArenaLayoutUnlocks.grant(target, element, token)
                        : ArenaLayoutUnlocks.revoke(target, element, token)) {
                    changed++;
                }
            }
        }
        String key = "command.sheeper.layouts." + (unlock ? "unlocked" : "locked");
        if (changed == 0) {
            context.getSource().sendFailure(Component.translatable(key + ".none"));
        } else {
            context.getSource().sendSuccess(Component.translatable(key, changed, targets.size()), true);
        }
        return changed;
    }

    /** Shows every layout of every element the target has unlocked. */
    private static int list(CommandSourceStack source, ServerPlayer target) {
        MutableComponent message = Component.translatable("command.sheeper.layouts.list", target.getDisplayName())
                .withStyle(ChatFormatting.GOLD);
        int unlocked = 0;
        for (ArenaPortalBlock.Type element : ArenaPortalBlock.Type.values()) {
            MutableComponent names = Component.empty();
            for (String token : ArenaCodes.layoutTokens(element)) {
                if (ArenaLayoutUnlocks.hasEntered(target, element, token)) {
                    if (!names.getSiblings().isEmpty()) {
                        names.append(", ");
                    }
                    names.append(ArenaCodes.layoutName(element, Optional.of(token)));
                    unlocked++;
                }
            }
            message.append("\n").append(Component.translatable("command.sheeper.layouts.list.element",
                    Component.translatable("element.sheeper." + element.getSerializedName()),
                    names.getSiblings().isEmpty() ? Component.translatable("command.sheeper.layouts.list.none")
                            : names).withStyle(ChatFormatting.GRAY));
        }
        source.sendSuccess(message, false);
        return unlocked;
    }
}
