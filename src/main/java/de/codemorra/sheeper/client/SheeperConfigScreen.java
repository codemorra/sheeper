package de.codemorra.sheeper.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.annotation.Nullable;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import de.codemorra.sheeper.config.SheeperClientConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.client.gui.widget.ForgeSlider;
import net.minecraftforge.common.ForgeConfigSpec;

/**
 * The client config's screen behind the mod list's config button (D183), built from {@link SheeperClientConfig}'s
 * spec: a switch per boolean, a slider per range and a cycling button per enum, under a heading per section, with the
 * config's comment and default as the label's tooltip. Every change is written to the config at once and applies as its key documents;
 * the file is saved when the screen closes.
 */
final class SheeperConfigScreen extends Screen {
    private static final String KEY = "config.sheeper.client.";
    private static final int ROW_HEIGHT = 24;
    private static final int ROW_WIDTH = 330;
    private static final int WIDGET_WIDTH = 140;
    private static final int TOOLTIP_WIDTH = 260;
    /** Decimal values move in hundredths, as finer steps cannot be told apart on a slider. */
    private static final double DECIMAL_STEP = 0.01;

    private final Screen parent;
    @Nullable
    private List<FormattedCharSequence> tooltip;

    SheeperConfigScreen(Screen parent) {
        super(Component.translatable(KEY + "title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        OptionList list = new OptionList(minecraft, width, height, 32, height - 32);
        String section = null;
        for (ForgeConfigSpec.ConfigValue<?> value : values(SheeperClientConfig.SPEC.getValues())) {
            List<String> path = value.getPath();
            // The arenas' options fall into one section per element, all others into one per first key.
            String valueSection = path.get(0).equals("arenas") ? path.get(0) + "." + path.get(1) : path.get(0);
            if (!valueSection.equals(section)) {
                section = valueSection;
                list.add(new Heading(Component.translatable(KEY + section)));
            }
            AbstractWidget widget = widget(value);
            if (widget != null) {
                list.add(new Option(Component.translatable(KEY + String.join(".", path)), widget, tooltip(value)));
            }
        }
        addRenderableWidget(list);
        addRenderableWidget(new Button(width / 2 - 100, height - 27, 200, 20, CommonComponents.GUI_DONE,
                button -> onClose()));
    }

    /** Returns the config's values in the order they are defined. */
    private static List<ForgeConfigSpec.ConfigValue<?>> values(UnmodifiableConfig config) {
        List<ForgeConfigSpec.ConfigValue<?>> values = new ArrayList<>();
        for (Object entry : config.valueMap().values()) {
            if (entry instanceof ForgeConfigSpec.ConfigValue<?> value) {
                values.add(value);
            } else if (entry instanceof UnmodifiableConfig section) {
                values.addAll(values(section));
            }
        }
        return values;
    }

    /** Returns the widget that edits the value, or null for a type the screen does not offer. */
    @Nullable
    @SuppressWarnings("unchecked")
    private static AbstractWidget widget(ForgeConfigSpec.ConfigValue<?> value) {
        ForgeConfigSpec.ValueSpec spec = spec(value);
        if (value instanceof ForgeConfigSpec.BooleanValue bool) {
            return CycleButton.onOffBuilder(bool.get()).displayOnlyValue()
                    .create(0, 0, WIDGET_WIDTH, 20, Component.empty(), (button, chosen) -> bool.set(chosen));
        }
        if (value instanceof ForgeConfigSpec.EnumValue enumValue) {
            String key = KEY + String.join(".", value.getPath()) + ".";
            Enum<?> current = (Enum<?>) enumValue.get();
            return CycleButton.<Enum<?>>builder(
                    chosen -> Component.translatable(key + chosen.name().toLowerCase(Locale.ROOT)))
                    .withValues(current.getDeclaringClass().getEnumConstants()).withInitialValue(current)
                    .displayOnlyValue()
                    .create(0, 0, WIDGET_WIDTH, 20, Component.empty(), (button, chosen) -> enumValue.set(chosen));
        }
        ForgeConfigSpec.Range<?> range = spec.getRange();
        if (range == null) {
            return null;
        }
        if (value instanceof ForgeConfigSpec.IntValue integer) {
            return new ForgeSlider(0, 0, WIDGET_WIDTH, 20, Component.empty(), Component.empty(),
                    (Integer) range.getMin(), (Integer) range.getMax(), integer.get(), 1, 0, true) {
                @Override
                protected void applyValue() {
                    integer.set(getValueInt());
                }
            };
        }
        if (value instanceof ForgeConfigSpec.DoubleValue decimal) {
            return new ForgeSlider(0, 0, WIDGET_WIDTH, 20, Component.empty(), Component.empty(),
                    (Double) range.getMin(), (Double) range.getMax(), decimal.get(), DECIMAL_STEP, 2, true) {
                @Override
                protected void applyValue() {
                    decimal.set(getValue());
                }
            };
        }
        return null;
    }

    private static ForgeConfigSpec.ValueSpec spec(ForgeConfigSpec.ConfigValue<?> value) {
        return SheeperClientConfig.SPEC.getSpec().get(value.getPath());
    }

    /** Returns the value's tooltip: the config's comment and its default. */
    private List<FormattedCharSequence> tooltip(ForgeConfigSpec.ConfigValue<?> value) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        String comment = spec(value).getComment();
        if (comment != null) {
            for (String line : comment.split("\n")) {
                lines.addAll(font.split(Component.literal(line), TOOLTIP_WIDTH));
            }
        }
        Object fallback = value.getDefault();
        Component shown = fallback instanceof Boolean bool ? CommonComponents.optionStatus(bool)
                : fallback instanceof Enum<?> constant ? Component.translatable(
                        KEY + String.join(".", value.getPath()) + "." + constant.name().toLowerCase(Locale.ROOT))
                : Component.literal(fallback instanceof Double decimal ? String.format(Locale.ROOT, "%.2f", decimal)
                        : String.valueOf(fallback));
        lines.add(Component.translatable(KEY + "default", shown).withStyle(ChatFormatting.GRAY)
                .getVisualOrderText());
        return lines;
    }

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
        renderBackground(pose);
        tooltip = null;
        super.render(pose, mouseX, mouseY, partialTick);
        drawCenteredString(pose, font, title, width / 2, 12, 0xFFFFFF);
        if (tooltip != null) {
            renderTooltip(pose, tooltip, mouseX, mouseY);
        }
    }

    @Override
    public void removed() {
        SheeperClientConfig.SPEC.save();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    private final class OptionList extends ContainerObjectSelectionList<Row> {
        OptionList(Minecraft minecraft, int width, int height, int top, int bottom) {
            super(minecraft, width, height, top, bottom, ROW_HEIGHT);
        }

        void add(Row row) {
            addEntry(row);
        }

        @Override
        public int getRowWidth() {
            return ROW_WIDTH;
        }

        @Override
        protected int getScrollbarPosition() {
            return width / 2 + ROW_WIDTH / 2 + 6;
        }
    }

    private abstract static class Row extends ContainerObjectSelectionList.Entry<Row> {
    }

    private final class Heading extends Row {
        private final Component text;

        Heading(Component text) {
            this.text = text.copy().withStyle(ChatFormatting.YELLOW);
        }

        @Override
        public void render(PoseStack pose, int index, int top, int left, int rowWidth, int rowHeight, int mouseX,
                int mouseY, boolean hovered, float partialTick) {
            drawCenteredString(pose, font, text, left + rowWidth / 2, top + (rowHeight - font.lineHeight) / 2 + 2,
                    0xFFFFFF);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of();
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of();
        }
    }

    private final class Option extends Row {
        private final Component label;
        private final AbstractWidget widget;
        private final List<FormattedCharSequence> lines;

        Option(Component label, AbstractWidget widget, List<FormattedCharSequence> lines) {
            this.label = label;
            this.widget = widget;
            this.lines = lines;
        }

        @Override
        public void render(PoseStack pose, int index, int top, int left, int rowWidth, int rowHeight, int mouseX,
                int mouseY, boolean hovered, float partialTick) {
            int labelWidth = rowWidth - WIDGET_WIDTH - 8;
            List<FormattedCharSequence> wrapped = font.split(label, labelWidth);
            int y = top + (rowHeight - 4 - wrapped.size() * font.lineHeight) / 2;
            for (FormattedCharSequence line : wrapped) {
                font.draw(pose, line, left, y, 0xFFFFFF);
                y += font.lineHeight;
            }
            widget.x = left + rowWidth - WIDGET_WIDTH;
            widget.y = top;
            widget.render(pose, mouseX, mouseY, partialTick);
            // Over the label only, so the tooltip never covers a slider being dragged.
            if (hovered && mouseX < widget.x) {
                tooltip = lines;
            }
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of(widget);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of(widget);
        }
    }
}
