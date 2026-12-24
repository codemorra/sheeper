package de.codemorra.sheeper.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import de.codemorra.sheeper.entity.WaterShot;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

/** The regular Water Sheeper's shot: the boss's water cube, a little smaller. */
public final class WaterShotRenderer extends EntityRenderer<WaterShot> {
    private static final float SCALE = 0.75F;

    public WaterShotRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(WaterShot shot, float yaw, float partialTick, PoseStack poses, MultiBufferSource buffers,
            int light) {
        poses.pushPose();
        poses.translate(0.0D, shot.getBbHeight() / 2.0D, 0.0D);
        poses.scale(SCALE, SCALE, SCALE);
        WaterProjectileRenderer.renderCube(poses, buffers, light, shot.level, shot.blockPosition(), shot.getId());
        poses.popPose();
        super.render(shot, yaw, partialTick, poses, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(WaterShot shot) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
