package de.codemorra.sheeper.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.ToIntFunction;

import javax.annotation.Nullable;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.menu.ArenaAltarMenu;
import de.codemorra.sheeper.menu.ArenaAltarView;
import de.codemorra.sheeper.network.ArenaAltarApplyPacket;
import de.codemorra.sheeper.network.ModNetwork;
import de.codemorra.sheeper.util.ResourceLocations;
import de.codemorra.sheeper.world.arena.ArenaCode;
import de.codemorra.sheeper.world.arena.ArenaCodes;
import de.codemorra.sheeper.world.arena.WaterArenaLimits;
import de.codemorra.sheeper.world.arena.LavaArenaLimits;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.client.gui.widget.ForgeSlider;

/**
 * The arena altar's screen: the core slot with the player's inventory on the left, the core's values on the right.
 * Every field always holds a value; an unmodified core shows the defaults the server sent. Editing a field updates
 * the full code below it, and pasting a code there fills every field. The server decides and checks everything this
 * screen offers, so it only previews refusals and the cost.
 */
public final class ArenaAltarScreen extends AbstractContainerScreen<ArenaAltarMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocations.create(SheeperMod.MODID,
            "textures/gui/arena_altar.png");
    private static final int TEXTURE_WIDTH = 512;
    private static final int TEXTURE_HEIGHT = 256;
    private static final int LABEL_X = 182;
    private static final int FIELD_X = 222;
    private static final int FIELD_WIDTH = 128;
    /**
     * The options below the seed start further right, which leaves their labels room, also in longer languages;
     * the seed's label stays short in every language.
     */
    private static final int OPTION_X = FIELD_X + 16;
    private static final int OPTION_WIDTH = FIELD_X + FIELD_WIDTH - OPTION_X;
    private static final int NUMBER_WIDTH = 42;
    /** Vanilla's button texture is 20 pixels high; lower buttons lose their bottom edge. */
    private static final int ROW_HEIGHT = 20;
    private static final int FIRST_ROW_Y = 6;
    private static final int ROW_STEP = 22;
    /** Lava uses the most rows: seed, area, layout, lava share, geysers and forms. */
    private static final int VALUE_ROWS = 6;
    private static final int STATUS_Y = FIRST_ROW_Y + VALUE_ROWS * ROW_STEP + 2;
    private static final int IMAGE_HEIGHT = 198;
    /** The apply button sits at the window's bottom edge, below the messages. */
    private static final int BUTTONS_Y = IMAGE_HEIGHT - 6 - ROW_HEIGHT;
    private static final int LEFT_PANEL_WIDTH = 176;
    private static final int CODE_X = 36;
    private static final int CODE_Y = 50;
    private static final int COPY_WIDTH = ROW_HEIGHT;
    private static final int COPY_ICON_U = 360;
    private static final int COPY_ICON_WIDTH = 10;
    private static final int COPY_ICON_HEIGHT = 11;
    private static final int STATUS_WIDTH = FIELD_X + FIELD_WIDTH - LABEL_X;
    private static final int SHARE_STEP = 5;
    private static final int HELP_WIDTH = 200;
    private static final int HELP_SIZE = 12;
    private static final int LABEL_COLOUR = 0x404040;
    /** Vanilla's text colour of edit boxes. */
    private static final int FIELD_COLOUR = 0xE0E0E0;
    private static final int UNUSUAL_COLOUR = 0xFFFF55;
    private static final int LIST_ENTRY_HEIGHT = 12;
    /** Where an entry's text starts in a checklist, after its tick box. */
    private static final int LIST_TEXT_X = 16;
    private static final int SELECTED_COLOUR = 0xFFFF55;
    private static final int INFO_COLOUR = 0x905000;
    private static final int CHANGES_COLOUR = 0x606060;
    private static final String ELLIPSIS = "...";
    private static final List<String> LAVA_FORMS = List.of("lakes", "rivers", "puddles");

    /** Which list below a button is open. */
    private enum OpenList {
        NONE,
        LAYOUT,
        FORMS
    }

    /**
     * One entry of an open list.
     *
     * @param label the entry's text
     * @param enabled whether it can be chosen; disabled entries are grey
     * @param marked whether it is the chosen layout or a ticked form
     * @param choose what choosing it does
     */
    private record ListEntry(Component label, boolean enabled, boolean marked, Runnable choose) {
    }

    /**
     * A button smaller than vanilla's 20 pixels that keeps the bottom edge, which vanilla cuts off by drawing only
     * the top of the button texture. Without an action, pressing it does nothing; it then only shows a tooltip.
     */
    private static class CompactButton extends Button {
        private static final int EDGE = 2;

        CompactButton(int x, int y, int width, int height, Component message) {
            this(x, y, width, height, message, button -> {
            });
        }

        CompactButton(int x, int y, int width, int height, Component message, OnPress action) {
            super(x, y, width, height, message, action);
        }

        @Override
        public void renderButton(PoseStack pose, int mouseX, int mouseY, float partialTick) {
            drawBackground(pose);
            drawCenteredString(pose, Minecraft.getInstance().font, getMessage(), x + width / 2,
                    y + (height - 8) / 2 + 1, getFGColor() | Mth.ceil(alpha * 255.0F) << 24);
        }

        /** Draws vanilla's button texture at this size, its bottom edge included. */
        void drawBackground(PoseStack pose) {
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0, WIDGETS_LOCATION);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alpha);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableDepthTest();
            int v = 46 + getYImage(isHoveredOrFocused()) * 20;
            int half = width / 2;
            int top = height - EDGE;
            blit(pose, x, y, 0, v, half, top);
            blit(pose, x + half, y, 200 - half, v, half, top);
            blit(pose, x, y + top, 0, v + 20 - EDGE, half, EDGE);
            blit(pose, x + half, y + top, 200 - half, v + 20 - EDGE, half, EDGE);
        }
    }

    /**
     * A button showing an icon from the altar's texture instead of its message, which stays its tooltip and
     * narration, so the button fits every language. Pressing it runs the given action.
     */
    private static final class IconButton extends CompactButton {
        private final int iconU;
        private final int iconWidth;
        private final int iconHeight;

        IconButton(int x, int y, int size, Component message, int iconU, int iconWidth, int iconHeight,
                OnPress action) {
            super(x, y, size, size, message, action);
            this.iconU = iconU;
            this.iconWidth = iconWidth;
            this.iconHeight = iconHeight;
        }

        @Override
        public void renderButton(PoseStack pose, int mouseX, int mouseY, float partialTick) {
            drawBackground(pose);
            RenderSystem.setShaderTexture(0, TEXTURE);
            blit(pose, x + (width - iconWidth) / 2, y + (height - iconHeight) / 2, iconU, 0, iconWidth, iconHeight,
                    TEXTURE_WIDTH, TEXTURE_HEIGHT);
        }
    }

    /** One element value the altar exposes, with its bounds and slider step. */
    private record ValueRow(String key, ArenaCodes.Bounds bounds, int step, ToIntFunction<ArenaCode> value,
            @Nullable ArenaCodes.Bounds random) {
    }

    /** A value row whose number field shows a tooltip while its value lies outside the random range. */
    private record RandomHint(ValueRow row, EditBox number) {
        boolean outside(ArenaCode code) {
            return !row.random().contains(row.value().applyAsInt(code));
        }
    }

    private int seenRevision = -1;
    @Nullable
    private ArenaAltarView view;
    /** The values the fields hold; null without a core. */
    @Nullable
    private ArenaCode draft;
    @Nullable
    private Component status;
    private boolean statusIsError;
    /** Set while the screen writes into its own fields, so their responders ignore it. */
    private boolean updating;
    private final List<EditBox> boxes = new ArrayList<>();
    private final List<Runnable> refreshers = new ArrayList<>();
    private final List<RandomHint> hints = new ArrayList<>();
    @Nullable
    private EditBox codeBox;
    @Nullable
    private Button applyButton;
    @Nullable
    private Button helpButton;
    @Nullable
    private Button layoutButton;
    @Nullable
    private Button copyButton;
    @Nullable
    private Button formsButton;
    @Nullable
    private ForgeSlider lavaSlider;
    @Nullable
    private EditBox lavaNumber;
    /** The layouts the list below the layout button offers, random first. */
    private List<Optional<String>> layoutChoices = List.of();
    private OpenList openList = OpenList.NONE;

    public ArenaAltarScreen(ArenaAltarMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 356;
        imageHeight = IMAGE_HEIGHT;
        inventoryLabelY = ArenaAltarMenu.INVENTORY_Y - 12;
    }

    @Override
    protected void init() {
        super.init();
        // Holding an arrow key or backspace repeats it in the fields, as in the anvil.
        minecraft.keyboardHandler.setSendRepeatsToGui(true);
        boxes.clear();
        refreshers.clear();
        hints.clear();
        codeBox = null;
        applyButton = null;
        layoutButton = null;
        copyButton = null;
        formsButton = null;
        lavaSlider = null;
        lavaNumber = null;
        layoutChoices = List.of();
        openList = OpenList.NONE;
        // Tooltips are drawn in render, after every widget, so no field covers them.
        helpButton = addRenderableWidget(new CompactButton(leftPos + 158, topPos + 4, HELP_SIZE, HELP_SIZE,
                Component.literal("?")));
        int buttonsY = topPos + BUTTONS_Y;
        applyButton = addRenderableWidget(new Button(leftPos + LABEL_X, buttonsY, FIELD_X + FIELD_WIDTH - LABEL_X,
                ROW_HEIGHT,
                Component.translatable("gui.sheeper.arena_altar.apply"), button -> {
                    if (draft != null) {
                        ModNetwork.requestArenaAltarApply(new ArenaAltarApplyPacket(menu.containerId,
                                draft.text()));
                    }
                }));
        if (view == null || draft == null) {
            refreshApply();
            return;
        }
        ArenaAltarView state = view;
        addSeedRow(row(0));
        addValueRow(row(1), new ValueRow("area", state.allowance().area(), ArenaCodes.AREA_STEP, ArenaCode::area,
                state.randomArea()));
        addLayoutRow(row(2), state);
        List<ValueRow> values = valueRows(state);
        for (int index = 0; index < values.size(); index++) {
            addValueRow(row(3 + index), values.get(index));
        }
        if (state.element() == ArenaPortalBlock.Type.LAVA) {
            addFormsRow(row(3 + values.size()));
        }
        addCodeRow();
        refresh();
    }

    private int row(int index) {
        return topPos + FIRST_ROW_Y + index * ROW_STEP;
    }

    /** Returns the element values the altar exposes for the view's element. */
    private static List<ValueRow> valueRows(ArenaAltarView state) {
        ArenaCodes.Bounds shares = new ArenaCodes.Bounds(0, LavaArenaLimits.MAX_LAVA_PERCENT);
        return switch (state.element()) {
            case LAVA -> List.of(new ValueRow("lava_percent", shares, SHARE_STEP,
                    code -> ((ArenaCode.LavaValues) code.values()).lavaPercent(), null),
                    // A server without geysers allows only none.
                    new ValueRow("geyser_percent", new ArenaCodes.Bounds(0, state.allowance().geysers() ? 100 : 0),
                            SHARE_STEP, code -> ((ArenaCode.LavaValues) code.values()).geyserPercent(), null));
            case LIGHTNING -> List.of(new ValueRow("water_percent", shares, SHARE_STEP,
                    code -> ((ArenaCode.LightningValues) code.values()).waterPercent(), null));
            case WATER -> List.of(new ValueRow("depth", state.allowance().depth(), 1,
                    code -> ((ArenaCode.WaterValues) code.values()).depth(), state.randomDepth()),
                    new ValueRow("vent_percent", new ArenaCodes.Bounds(0, 100), SHARE_STEP,
                            code -> ((ArenaCode.WaterValues) code.values()).ventPercent(), null));
        };
    }

    /** Rounds a slider value to the nearest multiple of the step within the bounds, as the slider shows it. */
    private static int snap(double value, ArenaCodes.Bounds bounds, int step) {
        long rounded = Math.round(value / step) * step;
        return (int) Math.max(bounds.min(), Math.min(bounds.max(), rounded));
    }

    /** Returns the draft with one exposed value changed. */
    private static ArenaCode with(ArenaCode code, String key, int value) {
        ArenaCode.Values values = code.values();
        int area = code.area();
        if (key.equals("area")) {
            area = value;
        } else if (values instanceof ArenaCode.LavaValues lava) {
            boolean geysers = key.equals("geyser_percent");
            values = new ArenaCode.LavaValues(geysers ? lava.lavaPercent() : value, lava.craterLakePercent(),
                    lava.lakes(), lava.rivers(), lava.puddles(), geysers ? value : lava.geyserPercent());
        } else if (values instanceof ArenaCode.LightningValues) {
            values = new ArenaCode.LightningValues(value);
        } else if (values instanceof ArenaCode.WaterValues water) {
            values = key.equals("depth") ? new ArenaCode.WaterValues(value, water.ventPercent())
                    : new ArenaCode.WaterValues(water.depth(), value);
        }
        return new ArenaCode(code.element(), code.seedText(), area, code.layout(), values);
    }

    private void addSeedRow(int y) {
        EditBox seed = box(leftPos + FIELD_X, y, FIELD_WIDTH, "seed");
        seed.setMaxLength(64);
        seed.setFilter(text -> !text.contains("@"));
        seed.setResponder(text -> {
            if (updating || draft == null || view == null) {
                return;
            }
            // Parsing the seed as a code prefix keeps a number in the same canonical form as the server.
            ArenaCode.Result result = ArenaCode.parse(text, draft, ArenaCodes.layoutTokens(view.element()));
            if (result.isValid()) {
                change(result.code());
            } else {
                problem(ArenaCodes.problem(result.problem()));
            }
        });
        refreshers.add(() -> set(seed, draft.seedText()));
    }

    private void addValueRow(int y, ValueRow row) {
        ArenaCodes.Bounds bounds = row.bounds();
        boolean fixed = bounds.min() == bounds.max();
        // A slider over a single value would divide by zero; it then stands still at the one value.
        ForgeSlider slider = addRenderableWidget(new ForgeSlider(leftPos + OPTION_X, y,
                OPTION_WIDTH - NUMBER_WIDTH - 4, ROW_HEIGHT, Component.empty(), Component.empty(), bounds.min(),
                fixed ? bounds.min() + 1 : bounds.max(), bounds.min(), row.step(), 0, false) {
            @Override
            protected void applyValue() {
                // Vanilla's drag first sets the unrounded value and calls this; Forge rounds only afterwards and then
                // sees no change, so the value is rounded to the step here.
                if (!updating && draft != null) {
                    change(with(draft, row.key(), snap(getValue(), current(row), row.step())));
                }
            }
        });
        slider.active = !fixed;
        number(row, slider);
    }

    private void number(ValueRow row, ForgeSlider slider) {
        ArenaCodes.Bounds bounds = row.bounds();
        boolean fixed = bounds.min() == bounds.max();
        int y = slider.y;
        EditBox number = new EditBox(font, leftPos + FIELD_X + FIELD_WIDTH - NUMBER_WIDTH, y, NUMBER_WIDTH,
                ROW_HEIGHT, Component.translatable("gui.sheeper.arena_altar." + row.key()));
        number.setMaxLength(5);
        number.setFilter(text -> text.chars().allMatch(Character::isDigit));
        number.setResponder(text -> {
            if (updating || draft == null) {
                return;
            }
            Integer value = text.isEmpty() ? null : Integer.valueOf(text);
            ArenaCodes.Bounds allowed = current(row);
            if (value == null || !allowed.contains(value)) {
                problem(Component.translatable("gui.sheeper.arena_altar.out_of_bounds",
                        Component.translatable("gui.sheeper.arena_altar." + row.key()), allowed.min(),
                        allowed.max()));
                return;
            }
            change(with(draft, row.key(), value));
        });
        boxes.add(addRenderableWidget(number));
        RandomHint hint = row.random() == null ? null : new RandomHint(row, number);
        if (hint != null) {
            hints.add(hint);
        }
        number.setEditable(!fixed);
        if (row.key().equals("lava_percent")) {
            lavaSlider = slider;
            lavaNumber = number;
        }
        refreshers.add(() -> {
            int value = row.value().applyAsInt(draft);
            slider.setValue(value);
            set(number, Integer.toString(value));
            if (row.key().equals("lava_percent")) {
                // Without a form the lava share has nothing to fill.
                boolean anyForm = !formsOf(draft).isEmpty();
                slider.active = anyForm;
                number.setEditable(anyForm);
            }
            // Allowed but unusual: random arenas never get this value, so it shows in yellow, not as an error.
            number.setTextColor(hint != null && hint.outside(draft) ? UNUSUAL_COLOUR : FIELD_COLOUR);
        });
    }

    /**
     * Returns a row's bounds for the draft: the vent density's minimum follows the chosen layout, such as the water
     * void's, which has no other air.
     */
    private ArenaCodes.Bounds current(ValueRow row) {
        ArenaCodes.Bounds bounds = row.bounds();
        if (!row.key().equals("vent_percent") || draft == null) {
            return bounds;
        }
        return new ArenaCodes.Bounds(Math.max(bounds.min(), WaterArenaLimits.minVentPercent(draft.layout())),
                bounds.max());
    }

    /** Returns a water code's vent density raised to its layout's minimum, as when switching to the water void. */
    private static ArenaCode withLayoutMinimum(ArenaCode code) {
        if (code.values() instanceof ArenaCode.WaterValues water
                && water.ventPercent() < WaterArenaLimits.minVentPercent(code.layout())) {
            return new ArenaCode(code.element(), code.seedText(), code.area(), code.layout(),
                    new ArenaCode.WaterValues(water.depth(), WaterArenaLimits.minVentPercent(code.layout())));
        }
        return code;
    }

    /** Returns the lava forms a code allows, in list order; none for other elements. */
    private static List<String> formsOf(ArenaCode code) {
        if (!(code.values() instanceof ArenaCode.LavaValues lava)) {
            return List.of();
        }
        List<String> forms = new ArrayList<>();
        if (lava.lakes()) {
            forms.add("lakes");
        }
        if (lava.rivers()) {
            forms.add("rivers");
        }
        if (lava.puddles()) {
            forms.add("puddles");
        }
        return forms;
    }

    /** Returns the draft with one lava form switched. */
    private static ArenaCode toggled(ArenaCode code, String form) {
        ArenaCode.LavaValues lava = (ArenaCode.LavaValues) code.values();
        ArenaCode.LavaValues values = new ArenaCode.LavaValues(lava.lavaPercent(), lava.craterLakePercent(),
                lava.lakes() ^ form.equals("lakes"), lava.rivers() ^ form.equals("rivers"),
                lava.puddles() ^ form.equals("puddles"), lava.geyserPercent());
        return new ArenaCode(code.element(), code.seedText(), code.area(), code.layout(), values);
    }

    private static boolean allows(ArenaAltarView state, String form) {
        return switch (form) {
            case "lakes" -> state.allowance().lakes();
            case "rivers" -> state.allowance().rivers();
            default -> state.allowance().puddles();
        };
    }

    /** Adds the button opening the checklist of lava forms; it shows how many are ticked. */
    private void addFormsRow(int y) {
        Button forms = addRenderableWidget(new Button(leftPos + OPTION_X, y, OPTION_WIDTH, ROW_HEIGHT,
                Component.empty(), button -> openList = draft != null ? OpenList.FORMS : OpenList.NONE));
        formsButton = forms;
        refreshers.add(() -> forms.setMessage(Component.translatable("gui.sheeper.arena_altar.forms_summary",
                formsOf(draft).size(), LAVA_FORMS.size())));
    }

    private void addLayoutRow(int y, ArenaAltarView state) {
        List<Optional<String>> choices = new ArrayList<>();
        choices.add(Optional.empty());
        state.unlocked().forEach(token -> choices.add(Optional.of(token)));
        // A configured core keeps its layout even where the player has not unlocked it.
        if (state.current().layout().isPresent() && !choices.contains(state.current().layout())) {
            choices.add(state.current().layout());
        }
        Button layout = addRenderableWidget(new Button(leftPos + OPTION_X, y, OPTION_WIDTH, ROW_HEIGHT,
                Component.empty(), button -> openList = draft != null ? OpenList.LAYOUT : OpenList.NONE));
        layout.active = choices.size() > 1;
        layoutButton = layout;
        layoutChoices = List.copyOf(choices);
        refreshers.add(() -> layout.setMessage(ArenaCodes.layoutName(draft.element(), draft.layout())));
    }

    /** Adds the code field below the core slot, where it belongs to the core rather than to one value. */
    private void addCodeRow() {
        int y = topPos + CODE_Y;
        EditBox code = box(leftPos + CODE_X, y, 172 - CODE_X - COPY_WIDTH - 4, "code");
        code.setMaxLength(ArenaAltarApplyPacket.MAX_CODE_LENGTH);
        code.setResponder(text -> {
            if (updating || view == null) {
                return;
            }
            ArenaCode.Result result = ArenaCode.parse(text, view.defaults(),
                    ArenaCodes.layoutTokens(view.element()));
            if (!result.isValid()) {
                problem(Component.translatable("gui.sheeper.arena_altar.invalid_code",
                        ArenaCodes.problem(result.problem())));
                return;
            }
            Optional<Component> refusal = view.refusal(result.code());
            if (refusal.isPresent()) {
                problem(refusal.get());
                return;
            }
            change(result.code());
        });
        codeBox = code;
        refreshers.add(() -> set(code, draft.text()));
        // An icon instead of a word, so the button fits every language; the word shows as its tooltip.
        copyButton = addRenderableWidget(new IconButton(leftPos + 172 - COPY_WIDTH, y, COPY_WIDTH,
                Component.translatable("gui.sheeper.arena_altar.copy"), COPY_ICON_U, COPY_ICON_WIDTH,
                COPY_ICON_HEIGHT, button -> {
                    if (draft != null) {
                        minecraft.keyboardHandler.setClipboard(draft.text());
                        status = Component.translatable("item.sheeper.elemental_core.code_copied");
                        statusIsError = false;
                    }
                }));
    }

    private EditBox box(int x, int y, int width, String key) {
        EditBox box = new EditBox(font, x, y, width, ROW_HEIGHT,
                Component.translatable("gui.sheeper.arena_altar." + key));
        ellipsize(box);
        boxes.add(addRenderableWidget(box));
        return box;
    }

    /**
     * Ends the visible text of a field with dots while it is not being edited and runs on beyond its end, so a long
     * seed or code does not look complete. Only the display changes; editing shows the text as it is.
     */
    private void ellipsize(EditBox box) {
        box.setFormatter((chunk, start) -> {
            String value = box.getValue();
            // Unfocused fields show their start (see mouseClicked), drawn as one chunk from position 0.
            if (box.isFocused() || chunk.isEmpty() || start != 0 || chunk.length() >= value.length()) {
                return FormattedCharSequence.forward(chunk, Style.EMPTY);
            }
            int room = font.width(chunk);
            String cut = chunk;
            while (!cut.isEmpty() && font.width(cut + ELLIPSIS) > room) {
                cut = cut.substring(0, cut.length() - 1);
            }
            return FormattedCharSequence.forward(cut + ELLIPSIS, Style.EMPTY);
        });
    }

    /**
     * Takes a changed draft from one field and shows it in every other field; the field the player edits keeps its
     * text and cursor.
     */
    private void change(ArenaCode changed) {
        draft = withLayoutMinimum(changed);
        status = null;
        updating = true;
        try {
            for (Runnable refresher : refreshers) {
                refresher.run();
            }
        } finally {
            updating = false;
        }
        refreshApply();
    }

    private void refresh() {
        if (draft != null) {
            change(draft);
        }
    }

    /** Writes a field's text unless the player is typing in it, so the cursor stays where it is. */
    private void set(EditBox box, String text) {
        if (!box.isFocused() && !box.getValue().equals(text)) {
            box.setValue(text);
            // Setting a value scrolls to its end; the start of a seed or code says more.
            box.moveCursorToStart();
        }
    }

    private void problem(Component message) {
        status = message;
        statusIsError = true;
        if (applyButton != null) {
            applyButton.active = false;
        }
    }

    /** Shows the cost on the apply button and allows it only for an allowed change the player can pay. */
    private void refreshApply() {
        if (applyButton == null) {
            return;
        }
        if (view == null || draft == null) {
            applyButton.active = false;
            applyButton.setMessage(Component.translatable("gui.sheeper.arena_altar.apply"));
            return;
        }
        // Removing extras the server forbids is a change, but a free one.
        boolean changed = !draft.equals(view.current());
        int cost = view.cost(draft);
        boolean free = minecraft.player.getAbilities().instabuild || cost == 0;
        boolean affordable = free || minecraft.player.experienceLevel >= cost;
        applyButton.setMessage(!changed ? Component.translatable("gui.sheeper.arena_altar.apply")
                : Component.translatable("gui.sheeper.arena_altar.apply_cost", free
                        ? Component.translatable("gui.sheeper.arena_altar.free")
                        : Component.translatable("gui.sheeper.arena_altar.levels", cost)));
        Optional<Component> refusal = view.refusal(draft);
        refusal.ifPresent(this::problem);
        applyButton.active = changed && affordable && refusal.isEmpty();
        if (changed && !affordable && refusal.isEmpty()) {
            status = Component.translatable("gui.sheeper.arena_altar.missing_levels", cost);
            statusIsError = true;
        }
    }

    /** Returns the help lines, wrapped so the tooltip fits small windows: how the altar works, not its values. */
    private List<FormattedCharSequence> helpLines() {
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.sheeper.arena_altar.help.title").withStyle(ChatFormatting.GOLD)
                .getVisualOrderText());
        for (String key : List.of("values", "cost", "unlock", "core")) {
            lines.addAll(font.split(Component.translatable("gui.sheeper.arena_altar.help." + key), HELP_WIDTH));
        }
        return lines;
    }

    @Override
    public void containerTick() {
        super.containerTick();
        if (menu.revision() != seenRevision) {
            seenRevision = menu.revision();
            view = menu.view();
            // Extras the server forbids are left out from the start; applying removes them for free.
            draft = view == null ? null : view.base();
            status = menu.message();
            statusIsError = menu.messageIsError();
            Component kept = status;
            boolean keptError = statusIsError;
            rebuildWidgets();
            // Rebuilding refreshes the fields, which clears the status; the server's message stays visible.
            if (kept != null) {
                status = kept;
                statusIsError = keptError;
            }
        }
        boxes.forEach(EditBox::tick);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (openList != OpenList.NONE && key == 256) {
            openList = OpenList.NONE;
            return true;
        }
        // Typed letters must reach the focused field instead of closing the screen or moving items.
        for (EditBox box : boxes) {
            if (box.isFocused() && box.canConsumeInput() && key != 256) {
                box.keyPressed(key, scanCode, modifiers);
                return true;
            }
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // An open list takes every click: one on an entry chooses it, any other closes the list. The checklist
        // of forms stays open while its entries are switched.
        if (openList != OpenList.NONE) {
            List<ListEntry> entries = listEntries();
            int entry = entryAt(mouseX, mouseY, entries);
            if (entry >= 0 && entries.get(entry).enabled()) {
                entries.get(entry).choose().run();
                if (openList == OpenList.FORMS) {
                    return true;
                }
            } else if (entry >= 0) {
                return true;
            }
            openList = OpenList.NONE;
            return true;
        }
        // A click reaches the fields only up to the one hit, so the others would stay focused. A field left shows
        // its start again, where the dots of an overlong text belong.
        boxes.forEach(box -> {
            // A click into the field being edited must keep its scroll position.
            if (box.isFocused() && !box.isMouseOver(mouseX, mouseY)) {
                box.setFocus(false);
                box.moveCursorToStart();
            }
        });
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        // The container screen handles drags only for items; a slider held down must follow the mouse.
        if (button == 0 && isDragging() && getFocused() instanceof AbstractSliderButton slider) {
            return slider.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public void removed() {
        super.removed();
        minecraft.keyboardHandler.setSendRepeatsToGui(false);
    }

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
        renderBackground(pose);
        // While the list is open it takes every click, so nothing beneath may look hovered.
        boolean listOpen = openList != OpenList.NONE;
        super.render(pose, listOpen ? -1 : mouseX, listOpen ? -1 : mouseY, partialTick);
        renderArrow(pose, layoutButton);
        renderArrow(pose, formsButton);
        if (listOpen) {
            renderList(pose, mouseX, mouseY);
            return;
        }
        renderTooltip(pose, mouseX, mouseY);
        if (helpButton != null && helpButton.isMouseOver(mouseX, mouseY)) {
            renderTooltip(pose, helpLines(), mouseX, mouseY);
        } else if (randomHint(mouseX, mouseY) != null) {
            renderTooltip(pose, font.split(randomHint(mouseX, mouseY), HELP_WIDTH), mouseX, mouseY);
        } else if (labelUnder(mouseX, mouseY) != null) {
            renderTooltip(pose, font.split(Component.translatable("gui.sheeper.arena_altar.tooltip."
                    + labelUnder(mouseX, mouseY)), HELP_WIDTH), mouseX, mouseY);
        } else if (copyButton != null && copyButton.isMouseOver(mouseX, mouseY)) {
            renderTooltip(pose, copyButton.getMessage(), mouseX, mouseY);
        } else if (layoutButton != null && !layoutButton.active && layoutButton.isMouseOver(mouseX, mouseY)) {
            renderTooltip(pose, Component.translatable("gui.sheeper.arena_altar.no_unlocks"), mouseX, mouseY);
        } else if (lavaSlider != null && !lavaSlider.active
                && (lavaSlider.isMouseOver(mouseX, mouseY) || lavaNumber.isMouseOver(mouseX, mouseY))) {
            renderTooltip(pose, Component.translatable("gui.sheeper.arena_altar.no_lava_form"), mouseX, mouseY);
        }
    }

    /** Returns the button the open list hangs below, null without one. */
    @Nullable
    private Button listAnchor() {
        return switch (openList) {
            case LAYOUT -> layoutButton;
            case FORMS -> formsButton;
            case NONE -> null;
        };
    }

    /** Returns the entries of the open list: the layout choices, or the lava forms with their ticks. */
    private List<ListEntry> listEntries() {
        List<ListEntry> entries = new ArrayList<>();
        if (draft == null || view == null) {
            return entries;
        }
        ArenaCode code = draft;
        if (openList == OpenList.LAYOUT) {
            for (Optional<String> layout : layoutChoices) {
                entries.add(new ListEntry(ArenaCodes.layoutName(code.element(), layout), true,
                        layout.equals(code.layout()), () -> change(code.withLayout(layout))));
            }
        } else if (openList == OpenList.FORMS) {
            for (String form : LAVA_FORMS) {
                entries.add(new ListEntry(Component.translatable("gui.sheeper.arena_altar.form." + form),
                        allows(view, form), formsOf(code).contains(form), () -> change(toggled(code, form))));
            }
        }
        return entries;
    }

    /** Returns the open list's width: the button's, or wider when an entry's text needs it. */
    private int listWidth(Button anchor, List<ListEntry> entries) {
        int width = anchor.getWidth();
        for (ListEntry entry : entries) {
            width = Math.max(width, font.width(entry.label()) + LIST_TEXT_X + 6);
        }
        return width;
    }

    /** Returns the index of the open list's entry under the mouse, -1 if none. */
    private int entryAt(double mouseX, double mouseY, List<ListEntry> entries) {
        Button anchor = listAnchor();
        if (anchor == null) {
            return -1;
        }
        int top = anchor.y + anchor.getHeight();
        if (mouseX < anchor.x || mouseX >= anchor.x + listWidth(anchor, entries) || mouseY < top) {
            return -1;
        }
        int entry = (int) ((mouseY - top - 1) / LIST_ENTRY_HEIGHT);
        return entry < entries.size() ? entry : -1;
    }

    /** Draws a small downward triangle at a list button's right end, so it reads as a list. */
    private void renderArrow(PoseStack pose, @Nullable Button button) {
        if (button == null) {
            return;
        }
        int colour = button.active ? 0xFFE0E0E0 : 0xFFA0A0A0;
        int x = button.x + button.getWidth() - 12;
        int y = button.y + 8;
        for (int line = 0; line < 4; line++) {
            fill(pose, x + line, y + line, x + 7 - line, y + line + 1, colour);
        }
    }

    /**
     * Draws the open list over the fields below its button. The chosen layout is yellow; the forms show a tick box,
     * those the server forbids grey.
     */
    private void renderList(PoseStack pose, int mouseX, int mouseY) {
        Button anchor = listAnchor();
        if (anchor == null) {
            return;
        }
        List<ListEntry> entries = listEntries();
        boolean checklist = openList == OpenList.FORMS;
        int x = anchor.x;
        int y = anchor.y + anchor.getHeight();
        int width = listWidth(anchor, entries);
        int height = entries.size() * LIST_ENTRY_HEIGHT + 2;
        int hovered = entryAt(mouseX, mouseY, entries);
        pose.pushPose();
        // Above the fields and their text.
        pose.translate(0.0D, 0.0D, 300.0D);
        fill(pose, x, y, x + width, y + height, 0xFFA0A0A0);
        fill(pose, x + 1, y + 1, x + width - 1, y + height - 1, 0xFF000000);
        for (int index = 0; index < entries.size(); index++) {
            ListEntry entry = entries.get(index);
            int top = y + 1 + index * LIST_ENTRY_HEIGHT;
            if (index == hovered && entry.enabled()) {
                fill(pose, x + 1, top, x + width - 1, top + LIST_ENTRY_HEIGHT, 0xFF404040);
            }
            int colour = !entry.enabled() ? 0x707070 : !checklist && entry.marked() ? SELECTED_COLOUR : 0xFFFFFF;
            if (checklist) {
                int boxColour = 0xFF000000 | colour;
                fill(pose, x + 4, top + 2, x + 12, top + 10, boxColour);
                fill(pose, x + 5, top + 3, x + 11, top + 9, 0xFF000000);
                if (entry.marked()) {
                    fill(pose, x + 6, top + 4, x + 10, top + 8, boxColour);
                }
            }
            font.draw(pose, entry.label(), x + (checklist ? LIST_TEXT_X : 5), top + 2, colour);
        }
        pose.popPose();
    }

    /** Returns the key of the value's label under the mouse, its row's height high, or null over none. */
    @Nullable
    private String labelUnder(int mouseX, int mouseY) {
        if (view == null) {
            return null;
        }
        List<String> keys = labelKeys(view);
        for (int index = 0; index < keys.size(); index++) {
            if (overLabel(keys.get(index), LABEL_X, FIRST_ROW_Y + index * ROW_STEP, mouseX, mouseY)) {
                return keys.get(index);
            }
        }
        return overLabel("code", 8, CODE_Y, mouseX, mouseY) ? "code" : null;
    }

    private boolean overLabel(String key, int x, int y, int mouseX, int mouseY) {
        int width = font.width(Component.translatable("gui.sheeper.arena_altar." + key));
        return mouseX >= leftPos + x && mouseX < leftPos + x + width && mouseY >= topPos + y
                && mouseY < topPos + y + ROW_HEIGHT;
    }

    /** Returns the keys of the value labels from the top down. */
    private static List<String> labelKeys(ArenaAltarView state) {
        List<String> keys = new ArrayList<>(List.of("seed", "area", "layout"));
        valueRows(state).forEach(row -> keys.add(row.key()));
        if (state.element() == ArenaPortalBlock.Type.LAVA) {
            keys.add("forms");
        }
        return keys;
    }

    /** Returns the note on a value outside its random range under the mouse, null if there is none. */
    @Nullable
    private Component randomHint(int mouseX, int mouseY) {
        if (draft == null) {
            return null;
        }
        for (RandomHint hint : hints) {
            // Only over the number: over the slider the tooltip would cover it while it is dragged.
            if (hint.outside(draft) && hint.number().isMouseOver(mouseX, mouseY)) {
                ArenaCodes.Bounds random = hint.row().random();
                return Component.translatable("gui.sheeper.arena_altar.outside_random." + hint.row().key(),
                        random.min(), random.max());
            }
        }
        return null;
    }

    @Override
    protected void renderBg(PoseStack pose, float partialTick, int mouseX, int mouseY) {
        RenderSystem.setShaderTexture(0, TEXTURE);
        blit(pose, leftPos, topPos, 0, 0, imageWidth, imageHeight, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }

    @Override
    protected void renderLabels(PoseStack pose, int mouseX, int mouseY) {
        super.renderLabels(pose, mouseX, mouseY);
        if (view == null) {
            // Below the empty slot, where the code field appears once a core lies there.
            int y = CODE_Y;
            for (FormattedCharSequence line : font.split(Component.translatable("gui.sheeper.arena_altar.no_core"),
                    LEFT_PANEL_WIDTH - 16)) {
                font.draw(pose, line, (LEFT_PANEL_WIDTH - font.width(line)) / 2.0F, y, LABEL_COLOUR);
                y += font.lineHeight + 1;
            }
            return;
        }
        List<String> keys = labelKeys(view);
        for (int index = 0; index < keys.size(); index++) {
            font.draw(pose, Component.translatable("gui.sheeper.arena_altar." + keys.get(index)), LABEL_X,
                    FIRST_ROW_Y + index * ROW_STEP + 6, LABEL_COLOUR);
        }
        font.draw(pose, Component.translatable("gui.sheeper.arena_altar.code"), 8, CODE_Y + 6, LABEL_COLOUR);
        int y = STATUS_Y;
        if (status != null) {
            y = drawStatus(pose, status, statusIsError ? 0xA01010 : 0x207020, y);
        } else if (view.usesForbiddenExtras()) {
            y = drawStatus(pose, Component.translatable("gui.sheeper.arena_altar.extras_removed"), INFO_COLOUR, y);
        }
        if (draft != null) {
            drawStatus(pose, changesLine(view, draft), CHANGES_COLOUR, y);
        }
    }

    /**
     * Draws a wrapped message above the apply button, as far as room is left.
     *
     * @return the height below the last drawn line
     */
    private int drawStatus(PoseStack pose, Component text, int colour, int top) {
        int y = top;
        for (FormattedCharSequence line : font.split(text, STATUS_WIDTH)) {
            if (y + font.lineHeight > BUTTONS_Y - 2) {
                break;
            }
            font.draw(pose, line, LABEL_X, y, colour);
            y += font.lineHeight + 1;
        }
        return y;
    }

    /** Names the options the draft changes against the core, which the apply button's cost counts. */
    private static Component changesLine(ArenaAltarView state, ArenaCode code) {
        List<Integer> changed = state.base().changedPositions(code);
        // Removing forbidden extras alone is a change, too, though a free one.
        if (changed.isEmpty()) {
            return Component.translatable(code.equals(state.current()) ? "gui.sheeper.arena_altar.no_changes"
                    : "gui.sheeper.arena_altar.changes", Component.translatable("gui.sheeper.arena_altar.extras"));
        }
        List<String> keys = optionKeys(code.element());
        MutableComponent names = Component.empty();
        for (int index = 0; index < changed.size(); index++) {
            if (index > 0) {
                names.append(", ");
            }
            names.append(Component.translatable("gui.sheeper.arena_altar." + keys.get(changed.get(index))));
        }
        return Component.translatable("gui.sheeper.arena_altar.changes", names);
    }

    /** Returns the label keys of an element's options in the order of the full code. */
    private static List<String> optionKeys(ArenaPortalBlock.Type element) {
        List<String> keys = new ArrayList<>(List.of("seed", "area", "layout"));
        keys.addAll(switch (element) {
            case LAVA -> List.of("lava_percent", "crater_lake_percent", "forms", "geyser_percent");
            case LIGHTNING -> List.of("water_percent");
            case WATER -> List.of("depth", "vent_percent");
        });
        return keys;
    }
}
