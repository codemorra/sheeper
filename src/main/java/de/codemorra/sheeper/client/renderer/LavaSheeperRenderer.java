package de.codemorra.sheeper.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.codemorra.sheeper.client.renderer.layer.ElementalFleeceLayer;
import de.codemorra.sheeper.entity.LavaSheeperEntity;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.DyeColor;

/** Renders the sheep body and magma fleece at their original model size. */
public final class LavaSheeperRenderer extends MobRenderer<LavaSheeperEntity, QuadrupedModel<LavaSheeperEntity>> {
    private static final ResourceLocation BODY = ResourceLocations.create("minecraft", "textures/entity/sheep/sheep.png");
    private static final ResourceLocation FLEECE = ResourceLocations.create("minecraft", "textures/entity/sheep/sheep_fur.png");
    private static final ResourceLocation MAGMA = ResourceLocations.create("minecraft", "block/magma");

    public LavaSheeperRenderer(EntityRendererProvider.Context context) {
        super(context, new LavaModel(context.bakeLayer(ModelLayers.SHEEP)) {
            @Override
            public void renderToBuffer(PoseStack poses, VertexConsumer vertices, int light, int overlay,
                    float red, float green, float blue, float alpha) {
                super.renderToBuffer(poses, vertices, light, overlay, red * 0.65F, green * 0.34F, blue * 0.24F, alpha);
            }
        }, 0.7F);
        addLayer(new MagmaFleeceLayer(context.bakeLayer(ModelLayers.SHEEP_FUR)));
    }

    @Override
    public ResourceLocation getTextureLocation(LavaSheeperEntity mob) {
        return BODY;
    }

    // Bake the vanilla sheep layers and use their quadruped animation without grazing.
    private static class LavaModel extends QuadrupedModel<LavaSheeperEntity> {
        private LavaModel(ModelPart root) {
            super(root, false, 8.0F, 4.0F, 2.0F, 2.0F, 24);
        }
    }

    private final class MagmaFleeceLayer extends RenderLayer<LavaSheeperEntity, QuadrupedModel<LavaSheeperEntity>> {
        private final LavaModel fleece;

        private MagmaFleeceLayer(ModelPart root) {
            super(LavaSheeperRenderer.this);
            fleece = new LavaModel(root);
        }

        @Override
        public void render(PoseStack poses, MultiBufferSource buffers, int light, LavaSheeperEntity mob,
                float limbSwing, float limbSwingAmount, float partialTick, float age, float yaw, float pitch) {
            boolean invisible = mob.isInvisible();
            if (invisible && !Minecraft.getInstance().shouldEntityAppearGlowing(mob)) {
                return;
            }
            getParentModel().copyPropertiesTo(fleece);
            fleece.prepareMobModel(mob, limbSwing, limbSwingAmount, partialTick);
            fleece.setupAnim(mob, limbSwing, limbSwingAmount, age, yaw, pitch);
            if (invisible) {
                fleece.renderToBuffer(poses, buffers.getBuffer(RenderType.outline(FLEECE)), light,
                        OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
                return;
            }
            float[] color = Sheep.getColorArray(DyeColor.BLACK);
            fleece.renderToBuffer(poses, buffers.getBuffer(RenderType.entityCutoutNoCull(FLEECE)), light,
                    LivingEntityRenderer.getOverlayCoords(mob, 0.0F), color[0], color[1], color[2], 1.0F);

            float pulse = 0.85F + 0.15F * Mth.sin(age * 0.06F);
            fleece.renderToBuffer(poses, ElementalFleeceLayer.blockSurface(buffers, MAGMA, 0.002F, 0.0F),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pulse, pulse, pulse, 0.7F);
        }

    }
}
