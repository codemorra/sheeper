package de.codemorra.sheeper.client;

import java.util.OptionalInt;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.config.ArenaConfig;
import de.codemorra.sheeper.item.ElementalCoreItem;
import de.codemorra.sheeper.world.arena.ArenaCode;
import de.codemorra.sheeper.world.arena.ArenaSizeLimits;
import de.codemorra.sheeper.world.arena.WaterDepthSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Shows above the anvil window, while an elemental core waits in the first slot, what the name
 * field means as an arena code. The server decides the actual result; the hint only mirrors its rules.
 */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class AnvilArenaCodeHint {
    /** Size of the anvil texture; the screen's own fields are not accessible. */
    private static final int WINDOW_HEIGHT = 166;
    private static final int GAP_ABOVE_WINDOW = 12;
    private static final int MIN_Y = 2;
    private static final int SCREEN_MARGIN = 8;
    private static final int HELP_COLOR = 0xA0A0A0;
    private static final int VALID_COLOR = 0x55FF55;
    private static final int PROBLEM_COLOR = 0xFF5555;

    private AnvilArenaCodeHint() {
    }

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof AnvilScreen screen)) {
            return;
        }
        ItemStack core = screen.getMenu().getSlot(0).getItem();
        if (!(core.getItem() instanceof ElementalCoreItem) || !screen.getMenu().getSlot(1).getItem().isEmpty()) {
            return;
        }
        String name = screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast)
                .findFirst().map(box -> effectiveName(core, box.getValue())).orElse("");
        ArenaCode.Result result = ArenaCode.parse(name);
        boolean waterCore = ((ElementalCoreItem) core.getItem()).portalType() == ArenaPortalBlock.Type.WATER;
        Font font = Minecraft.getInstance().font;
        // Long texts wrap and grow upwards, so the last line always stays next to the window.
        var lines = font.split(describe(result, waterCore), screen.width - 2 * SCREEN_MARGIN);
        int bottomY = (screen.height - WINDOW_HEIGHT) / 2 - GAP_ABOVE_WINDOW;
        int y = Math.max(MIN_Y, bottomY - (lines.size() - 1) * font.lineHeight);
        for (var line : lines) {
            GuiComponent.drawCenteredString(event.getPoseStack(), font, line, screen.width / 2, y,
                    color(result, waterCore));
            y += font.lineHeight;
        }
    }

    /** Mirrors the anvil screen, which sends an unchanged default name as an empty one. */
    private static String effectiveName(ItemStack core, String fieldText) {
        return !core.hasCustomHoverName() && fieldText.equals(core.getHoverName().getString()) ? "" : fieldText;
    }

    /** Describes the text as an arena code for the core: only water cores take a depth after a second {@code @}. */
    private static Component describe(ArenaCode.Result result, boolean waterCore) {
        if (result.isValid()) {
            ArenaCode code = result.code();
            if (!code.fitsCore(waterCore)) {
                return Component.translatable("gui.sheeper.arena_code.depth_not_water");
            }
            if (!ArenaConfig.allows(code)) {
                return Component.translatable("gui.sheeper.arena_code.area_disabled");
            }
            Component area = fromCodeOrServer(code.area());
            return waterCore
                    ? Component.translatable("gui.sheeper.arena_code.valid_water", code.seed(), area,
                            fromCodeOrServer(code.depth()))
                    : Component.translatable("gui.sheeper.arena_code.valid", code.seed(), area);
        }
        return switch (result.problem()) {
            case BLANK -> Component.translatable(waterCore ? "gui.sheeper.arena_code.help_water"
                    : "gui.sheeper.arena_code.help");
            case TOO_MANY_AT_SIGNS -> Component.translatable(waterCore
                    ? "gui.sheeper.arena_code.problem.too_many_at_signs"
                    : "gui.sheeper.arena_code.problem.multiple_at_signs");
            case MISSING_SEED -> Component.translatable("gui.sheeper.arena_code.problem.missing_seed");
            case MISSING_AREA, AREA_NOT_A_NUMBER, AREA_OUT_OF_RANGE -> Component.translatable(
                    "gui.sheeper.arena_code.problem.area", ArenaSizeLimits.MIN_AREA, ArenaSizeLimits.MAX_AREA);
            case MISSING_DEPTH, DEPTH_NOT_A_NUMBER, DEPTH_OUT_OF_RANGE -> waterCore
                    ? Component.translatable("gui.sheeper.arena_code.problem.depth", WaterDepthSettings.MIN_DEPTH,
                            WaterDepthSettings.MAX_DEPTH)
                    : Component.translatable("gui.sheeper.arena_code.problem.multiple_at_signs");
        };
    }

    private static Component fromCodeOrServer(OptionalInt value) {
        return value.isPresent() ? Component.literal(Integer.toString(value.getAsInt()))
                : Component.translatable("gui.sheeper.arena_code.area_from_server");
    }

    private static int color(ArenaCode.Result result, boolean waterCore) {
        if (result.isValid()) {
            return ArenaConfig.allows(result.code()) && result.code().fitsCore(waterCore) ? VALID_COLOR
                    : PROBLEM_COLOR;
        }
        return result.problem() == ArenaCode.Problem.BLANK ? HELP_COLOR : PROBLEM_COLOR;
    }
}
