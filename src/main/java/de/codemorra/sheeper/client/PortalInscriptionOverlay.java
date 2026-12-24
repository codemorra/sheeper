package de.codemorra.sheeper.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;

import de.codemorra.sheeper.client.renderer.PortalInscriptionRenderer;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/**
 * Shows the text of the portal inscription that the player reads, in the colour of its signs. Its letters appear one by
 * one as runes where they stay, turn one by one into readable ones, and vanish one by one.
 */
public final class PortalInscriptionOverlay {
    private static final String TEXT = "portal.sheeper.inscription";
    /** Vanilla's runes, which exist for the letters A to Z only. */
    private static final Style RUNES = Style.EMPTY.withFont(ResourceLocations.create("minecraft", "alt"));

    /** The bottom of the text above the screen's bottom, clear of the action bar, in pixels. */
    private static final int BOTTOM = 82;
    private static final int LINE_HEIGHT = 12;
    // Test values. Times are in ticks.
    /** The time in which the runes appear in random order, and how long each of them takes. */
    private static final float APPEARING = 26;
    private static final float APPEAR = 8;
    /**
     * The time until all runes have appeared and the letters begin to turn. The text also vanishes in this time, letter
     * by letter in random order.
     */
    static final float APPEARANCE = APPEARING + APPEAR;
    /** The share of that time that each letter takes to vanish. */
    private static final float VANISH = APPEAR / APPEARANCE;
    /** The time from the first letter's turn to the last one's, and how long each of them takes. */
    private static final float TURNING = 28;
    private static final float TURN = 8;
    /** The share of chance in the order in which the letters turn; the rest is their place in the line. */
    private static final float DISORDER = 0.5F;
    /** Mixed into the signs' colour, so that it reads well. */
    private static final double WHITE = 0.25;
    private static final double OUTLINE = 0.12;
    /** The outline's copies cover each other, so each is fainter than the letters. */
    private static final float OUTLINE_OPACITY = 0.6F;
    /** The font draws an even lower opacity as fully opaque. */
    private static final int MIN_ALPHA = 4;

    private PortalInscriptionOverlay() {
    }

    /**
     * Draws the text while the player reads it and while it fades.
     *
     * @param gui         the Forge HUD invoking this overlay
     * @param poses       the current GUI transformations
     * @param partialTick interpolation between client ticks
     * @param width       the scaled viewport width
     * @param height      the scaled viewport height
     */
    public static void render(ForgeGui gui, PoseStack poses, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        BlockPos tablet = PortalInscriptionReading.tablet();
        float strength = PortalInscriptionReading.strength(partialTick);
        if (minecraft.level == null || minecraft.options.hideGui || tablet == null || strength <= 0) {
            return;
        }
        ArenaEffectColors colors = ArenaEffectColors.at(minecraft.level, tablet, PortalInscriptionRenderer.COLOR,
                partialTick);
        float age = PortalInscriptionReading.age(partialTick);
        String[] lines = Language.getInstance().getOrDefault(TEXT).split("\n");
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        MultiBufferSource.BufferSource buffers = MultiBufferSource.immediate(Tesselator.getInstance().getBuilder());
        // All outlines first, so that none covers a neighbouring letter.
        for (boolean outline : new boolean[] { true, false }) {
            // The same order of letters in every frame.
            RandomSource random = RandomSource.create(TEXT.hashCode());
            for (int line = 0; line < lines.length; line++) {
                int y = height - BOTTOM - (lines.length - line) * LINE_HEIGHT;
                line(gui.getFont(), poses, buffers, lines[line], width / 2, y, age, strength, colors, random, outline);
            }
            // Vanilla sorts the letters of a batch by place, so in a shared one outlines would cover letters.
            buffers.endBatch();
        }
        RenderSystem.disableBlend();
    }

    private static void line(Font font, PoseStack poses, MultiBufferSource buffers, String text, int middle, int y,
            float age, float strength, ArenaEffectColors colors, RandomSource random, boolean outline) {
        int width = font.width(text);
        int left = middle - width / 2;
        for (int i = 0; i < text.length(); i++) {
            char letter = text.charAt(i);
            Component readable = Component.literal(String.valueOf(letter));
            int offset = font.width(text.substring(0, i));
            float place = (float) offset / width;
            Vec3 color = colors.flowing(place).scale(1 - WHITE).add(WHITE, WHITE, WHITE);
            float appeared = Mth.clamp((age - random.nextFloat() * APPEARING) / APPEAR, 0, 1);
            float remaining = Mth.clamp((strength - random.nextFloat() * (1 - VANISH)) / VANISH, 0, 1);
            float opacity = appeared * remaining;
            float turnsAt = APPEARANCE + Mth.lerp(DISORDER, place, random.nextFloat()) * TURNING;
            float turned = hasRune(letter) ? Mth.clamp((age - turnsAt) / TURN, 0, 1) : 1;
            if (turned < 1) {
                Component rune = Component.literal(String.valueOf(letter)).withStyle(RUNES);
                int centered = Math.round((font.width(readable) - font.width(rune)) / 2F);
                letter(font, poses, buffers, rune, left + offset + centered, y, color, opacity * (1 - turned),
                        outline);
            }
            letter(font, poses, buffers, readable, left + offset, y, color, opacity * turned, outline);
        }
    }

    private static boolean hasRune(char letter) {
        return letter >= 'a' && letter <= 'z' || letter >= 'A' && letter <= 'Z';
    }

    private static void letter(Font font, PoseStack poses, MultiBufferSource buffers, Component letter, int x, int y,
            Vec3 color, float opacity, boolean outline) {
        if (!outline) {
            draw(font, poses, buffers, letter, x, y, color, opacity);
            return;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                if (dx != 0 || dy != 0) {
                    draw(font, poses, buffers, letter, x + dx, y + dy, color.scale(OUTLINE),
                            opacity * opacity * OUTLINE_OPACITY);
                }
            }
        }
    }

    private static void draw(Font font, PoseStack poses, MultiBufferSource buffers, Component letter, int x, int y,
            Vec3 color, float opacity) {
        int alpha = Math.round(opacity * 255);
        if (alpha >= MIN_ALPHA) {
            font.drawInBatch(letter, x, y, alpha << 24 | Mth.color((float) color.x, (float) color.y, (float) color.z),
                    false, poses.last().pose(), buffers, false, 0, LightTexture.FULL_BRIGHT);
        }
    }
}
