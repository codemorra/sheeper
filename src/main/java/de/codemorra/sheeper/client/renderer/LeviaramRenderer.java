package de.codemorra.sheeper.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import de.codemorra.sheeper.client.renderer.layer.ElementalFleeceLayer;
import de.codemorra.sheeper.client.renderer.layer.WaterBeamEyesLayer;
import de.codemorra.sheeper.entity.LeviaramEntity;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * Draws Leviaram's placeholder body at the server's size with a water shimmer, its red beam eyes and water beam, the
 * maelstrom spin, the fade into bubble form and the sinking, dissolving death.
 */
public class LeviaramRenderer extends MobRenderer<LeviaramEntity, LeviaramModel> {
    /** A fully opaque vanilla texture, tinted by the model, until Leviaram has its own. */
    private static final ResourceLocation TEXTURE = ResourceLocations.create("minecraft",
            "textures/block/prismarine_bricks.png");
    private static final ResourceLocation WATER = ResourceLocations.create("minecraft", "block/water_flow");

    public LeviaramRenderer(EntityRendererProvider.Context context) {
        super(context, new LeviaramModel(context.bakeLayer(LeviaramModel.LAYER)), 0.7F);
        addLayer(new WaterSurfaceLayer(this));
        addLayer(new WaterBeamEyesLayer(this, context.getModelSet()));
    }

    @Override
    public ResourceLocation getTextureLocation(LeviaramEntity boss) {
        return TEXTURE;
    }

    /** Draws the water tube outside the model's rotation and scale transforms. */
    @Override
    public void render(LeviaramEntity boss, float yaw, float partialTick, PoseStack poses, MultiBufferSource buffers,
            int light) {
        if (boss.getBubbleBodyOpacity(partialTick) <= 0) {
            shadowRadius = 0;
            return;
        }
        poses.pushPose();
        poses.translate(0, -boss.getDeathSinkOffset(partialTick), 0);
        super.render(boss, yaw, partialTick, poses, buffers, light);
        poses.popPose();
        if (boss.isAlive() && !boss.isInvisible()) {
            WaterBeamRenderer.render(boss, poses, buffers, light, partialTick);
        }
    }

    /** Selects alpha blending for the model while it dissolves or rematerializes. */
    @Override
    protected RenderType getRenderType(LeviaramEntity boss, boolean visible, boolean translucent, boolean glowing) {
        if (visible && model.opacity() < 1) {
            return RenderType.entityTranslucentCull(getTextureLocation(boss));
        }
        return super.getRenderType(boss, visible, translucent, glowing);
    }

    /** Keeps a visible beam segment rendered even when the boss itself is outside the view. */
    @Override
    public boolean shouldRender(LeviaramEntity boss, Frustum frustum, double x, double y, double z) {
        if (boss.getBeamOffset().lengthSqr() > 0
                && frustum.isVisible(new AABB(boss.getBeamOrigin(), boss.getBeamOrigin().add(boss.getBeamOffset()))
                        .inflate(LeviaramEntity.BEAM_RADIUS))) {
            return true;
        }
        return super.shouldRender(boss, frustum, x, y, z);
    }

    /** Uses the synchronized scale that also defines the boss's collision bounds. */
    @Override
    protected void scale(LeviaramEntity boss, PoseStack poses, float partialTick) {
        float size = boss.getSizeMultiplier() * boss.getDeathBodyScale(partialTick);
        poses.scale(size, size, size);
        shadowRadius = 0.7F * size * boss.getBubbleBodyOpacity(partialTick);
    }

    /** Spins the complete model without letting head AI counteract the vortex, and tilts it while it dies. */
    @Override
    protected void setupRotations(LeviaramEntity boss, PoseStack poses, float age, float yaw, float partialTick) {
        super.setupRotations(boss, poses, age, yaw, partialTick);
        poses.mulPose(Vector3f.YP.rotationDegrees(boss.getMaelstromRotation(partialTick)));
        float progress = boss.getDeathAnimationProgress(partialTick);
        float tilt = progress * progress * (3 - 2 * progress);
        poses.mulPose(Vector3f.ZP.rotationDegrees(70 * tilt));
    }

    /** Keeps the body aligned with its custom death effect. */
    @Override
    protected float getFlipDegrees(LeviaramEntity boss) {
        return 0;
    }

    /** Flowing water over the body, fading with it. */
    private static final class WaterSurfaceLayer extends RenderLayer<LeviaramEntity, LeviaramModel> {
        private WaterSurfaceLayer(RenderLayerParent<LeviaramEntity, LeviaramModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack poses, MultiBufferSource buffers, int light, LeviaramEntity boss,
                float limbSwing, float limbSwingAmount, float partialTick, float age, float yaw, float pitch) {
            if (boss.isInvisible()) {
                return;
            }
            float shimmer = 0.58F + 0.08F * Mth.sin(age * 0.08F);
            float flow = age * 0.002F % 1.0F;
            getParentModel().root().render(poses,
                    ElementalFleeceLayer.blockSurface(buffers, WATER, boss.getSizeMultiplier() * 0.002F, flow),
                    light, OverlayTexture.NO_OVERLAY, 0.3F, 0.8F, 1.0F, shimmer * getParentModel().opacity());
        }
    }
}
