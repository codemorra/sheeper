package de.codemorra.sheeper.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;

import de.codemorra.sheeper.block.ArenaBarrierBlock;
import de.codemorra.sheeper.block.ArenaBarrierBlockEntity;
import de.codemorra.sheeper.client.ArenaBarrierFade;
import de.codemorra.sheeper.client.ArenaBarrierFog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/**
 * Draws nothing itself: vanilla calls it only for barriers inside the view frustum and render distance, and it hands
 * those to the arena fog, which draws them after the world like the water arena's fog.
 */
public final class ArenaBarrierRenderer implements BlockEntityRenderer<ArenaBarrierBlockEntity> {
    public ArenaBarrierRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(ArenaBarrierBlockEntity barrier, float partialTick, PoseStack poseStack,
            MultiBufferSource buffers, int light, int overlay) {
        // An arena without a running fight shows no barrier once its fog has dissolved; the local player's arena is the
        // only one in view.
        if (ArenaBarrierFade.shown() > 0) {
            ArenaBarrierFog.mark(barrier.getBlockPos(), barrier.getBlockState().getValue(ArenaBarrierBlock.ELEMENT));
        }
    }

    /** Hands over barriers up to the render distance instead of vanilla's 64 blocks; the arena fog fades them out. */
    @Override
    public int getViewDistance() {
        return Minecraft.getInstance().options.getEffectiveRenderDistance() * 16;
    }
}
