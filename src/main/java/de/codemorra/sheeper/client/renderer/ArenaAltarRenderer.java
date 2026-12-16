package de.codemorra.sheeper.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import de.codemorra.sheeper.block.ArenaAltarBlock;
import de.codemorra.sheeper.block.ArenaAltarBlockEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/** Draws the core lying on an arena altar floating above it, turning slowly and lit at full brightness. */
public final class ArenaAltarRenderer implements BlockEntityRenderer<ArenaAltarBlockEntity> {
    private static final double HOVER = 0.45D;
    private static final double BOB_BLOCKS = 0.06D;
    private static final float DEGREES_PER_TICK = 1.5F;
    private static final float SCALE = 0.6F;

    private final ItemRenderer items;

    public ArenaAltarRenderer(BlockEntityRendererProvider.Context context) {
        items = context.getItemRenderer();
    }

    @Override
    public void render(ArenaAltarBlockEntity altar, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        ItemStack core = altar.displayedCore();
        if (core.isEmpty() || altar.getLevel() == null) {
            return;
        }
        // Offset by the position so neighbouring altars do not move in step.
        float time = altar.getLevel().getGameTime() + partialTick + (altar.getBlockPos().hashCode() & 0xff);
        pose.pushPose();
        pose.translate(0.5D, ArenaAltarBlock.TOP + HOVER + Mth.sin(time / 12.0F) * BOB_BLOCKS, 0.5D);
        pose.mulPose(Vector3f.YP.rotationDegrees(time * DEGREES_PER_TICK));
        pose.scale(SCALE, SCALE, SCALE);
        items.renderStatic(core, ItemTransforms.TransformType.FIXED, LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, pose, buffers, (int) altar.getBlockPos().asLong());
        pose.popPose();
    }
}
