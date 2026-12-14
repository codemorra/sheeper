package de.codemorra.sheeper.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Matrix4f;
import de.codemorra.sheeper.block.QuicksandBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/**
 * Covers the screen with dark sand while the player's eyes are in quicksand, under the HUD. Vanilla's wall
 * overlay cannot do this: it reacts to whole blocks, but eyes above a quicksand slab's half are free.
 */
public final class QuicksandScreenOverlay {
    /**
     * Multiplies quicksand's sand texture, darkening it to wet sand: the vanilla texture stays, so resource packs
     * change quicksand with sand.
     */
    public static final int TINT = 0xA08A70;
    /** Brightness of the sunken view relative to the tinted block, as vanilla's wall overlay. */
    private static final float BRIGHTNESS = 0.1F;
    /**
     * Share of the sprite's height that vanilla's wall overlay shows: it draws the sprite on a square two units
     * wide, half a unit in front of the camera, under the hand's fixed 70-degree field of view.
     */
    private static final float VISIBLE_HEIGHT = (float) (0.5 * Math.tan(Math.toRadians(70.0 / 2)));

    private QuicksandScreenOverlay() {
    }

    /**
     * Renders the sand sprite over the whole screen for the player's own first-person camera.
     *
     * @param gui         the Forge HUD invoking this overlay
     * @param poseStack   the current GUI transformations
     * @param partialTick interpolation between client ticks
     * @param width       the scaled viewport width
     * @param height      the scaled viewport height
     */
    public static void render(ForgeGui gui, PoseStack poseStack, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.getCameraEntity() != minecraft.player
                || !minecraft.options.getCameraType().isFirstPerson() || minecraft.player.isSpectator()
                || !QuicksandBlock.contains(minecraft.level, minecraft.player.getEyePosition(partialTick))) {
            return;
        }
        TextureAtlasSprite sprite = minecraft.getBlockRenderer().getBlockModelShaper()
                .getTexture(Blocks.SAND.defaultBlockState(), minecraft.level, minecraft.player.blockPosition());

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, InventoryMenu.BLOCK_ATLAS);
        RenderSystem.setShaderColor(channel(16) * BRIGHTNESS, channel(8) * BRIGHTNESS, channel(0) * BRIGHTNESS, 1.0F);

        Matrix4f matrix = poseStack.last().pose();
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        // The centered part of the sprite that vanilla's wall overlay shows at this aspect ratio, so texels stay
        // square and as large as with any other block.
        float halfU = (sprite.getU1() - sprite.getU0()) / 2 * Math.min(1.0F, VISIBLE_HEIGHT * width / height);
        float halfV = (sprite.getV1() - sprite.getV0()) / 2 * VISIBLE_HEIGHT;
        float centerU = (sprite.getU0() + sprite.getU1()) / 2;
        float centerV = (sprite.getV0() + sprite.getV1()) / 2;
        buffer.vertex(matrix, 0, height, 0).uv(centerU - halfU, centerV + halfV).endVertex();
        buffer.vertex(matrix, width, height, 0).uv(centerU + halfU, centerV + halfV).endVertex();
        buffer.vertex(matrix, width, 0, 0).uv(centerU + halfU, centerV - halfV).endVertex();
        buffer.vertex(matrix, 0, 0, 0).uv(centerU - halfU, centerV - halfV).endVertex();
        BufferUploader.drawWithShader(buffer.end());

        // Restore GUI rendering defaults for the overlays that follow this one.
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    private static float channel(int shift) {
        return (TINT >> shift & 0xFF) / 255.0F;
    }
}
