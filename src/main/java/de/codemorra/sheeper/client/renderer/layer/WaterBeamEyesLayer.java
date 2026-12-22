package de.codemorra.sheeper.client.renderer.layer;

import com.mojang.blaze3d.vertex.PoseStack;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.client.renderer.LeviaramModel;
import de.codemorra.sheeper.entity.LeviaramEntity;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Uses the existing red eye texture without the body's water tint. */
public final class WaterBeamEyesLayer extends RenderLayer<LeviaramEntity, LeviaramModel> {
    private static final RenderType EYES = RenderType.eyes(ResourceLocations.create(
            SheeperMod.MODID, "textures/entity/sheeper_eyes.png"));
    private final ModelPart eyes;
    private final ModelPart waist;
    private final ModelPart head;

    /**
     * Creates untinted eye cubes so the red warning remains visible on the blue body.
     *
     * @param parent renderer supplying the animated body model
     * @param models baked model set holding Leviaram's eye layer
     */
    public WaterBeamEyesLayer(RenderLayerParent<LeviaramEntity, LeviaramModel> parent, EntityModelSet models) {
        super(parent);
        eyes = models.bakeLayer(LeviaramModel.EYES_LAYER);
        waist = eyes.getChild("waist");
        head = waist.getChild("head");
    }

    /** Renders only the synchronized warning, leaned and turned with the body's head. */
    @Override
    public void render(PoseStack poses, MultiBufferSource buffers, int light, LeviaramEntity boss,
            float limbSwing, float limbSwingAmount, float partialTick, float age, float yaw, float pitch) {
        if (boss.isInvisible()) {
            return;
        }
        float intensity = boss.getBeamEyeIntensity(partialTick) * boss.getBubbleBodyOpacity(partialTick);
        if (intensity <= 0.0F) {
            return;
        }
        waist.copyFrom(getParentModel().waist());
        head.copyFrom(getParentModel().head());
        eyes.render(poses, buffers.getBuffer(EYES), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                intensity, intensity, intensity, 1.0F);
    }
}
