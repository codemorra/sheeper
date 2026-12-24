package de.codemorra.sheeper.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.codemorra.sheeper.client.renderer.layer.ElementalFleeceLayer;
import de.codemorra.sheeper.entity.WaterSheeperEntity;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Renders a bluish sheep whose fleece is covered by a thin layer of flowing water. */
public final class WaterSheeperRenderer extends MobRenderer<WaterSheeperEntity, QuadrupedModel<WaterSheeperEntity>> {
    private static final ResourceLocation BODY = ResourceLocations.create("minecraft", "textures/entity/sheep/sheep.png");
    private static final ResourceLocation FLEECE = ResourceLocations.create("minecraft", "textures/entity/sheep/sheep_fur.png");
    private static final ResourceLocation WATER = ResourceLocations.create("minecraft", "block/water_flow");

    /** Tints of the sheep's skin; the face keeps most of its texture. */
    private static final float[] HEAD_COLOR = {0.78F, 0.9F, 1.0F};
    private static final float[] SKIN_COLOR = {0.5F, 0.72F, 0.88F};
    /** The wool under the water. */
    private static final float[] WOOL_COLOR = {0.12F, 0.5F, 0.68F, 1.0F};
    private static final float[] WATER_COLOR = {0.3F, 0.8F, 1.0F};
    /** Average opacity of the water over wool and legs, and how far it rises and falls. */
    private static final float WATER_ALPHA = 0.58F;
    private static final float LEG_ALPHA = 0.4F;
    private static final float ALPHA_SWING = 0.08F;

    public WaterSheeperRenderer(EntityRendererProvider.Context context) {
        super(context, new TintedSheepModel<>(context.bakeLayer(ModelLayers.SHEEP)) {
            @Override
            public void renderToBuffer(PoseStack poses, VertexConsumer vertices, int light, int overlay,
                    float red, float green, float blue, float alpha) {
                renderParts(poses, vertices, light, overlay,
                        scaled(HEAD_COLOR, red, green, blue, alpha),
                        scaled(SKIN_COLOR, red, green, blue, alpha),
                        scaled(SKIN_COLOR, red, green, blue, alpha));
            }
        }, 0.7F);
        addLayer(new WaterFleeceLayer(context.bakeLayer(ModelLayers.SHEEP_FUR)));
    }

    @Override
    public ResourceLocation getTextureLocation(WaterSheeperEntity mob) {
        return BODY;
    }

    private static float[] scaled(float[] tint, float red, float green, float blue, float alpha) {
        return new float[] {tint[0] * red, tint[1] * green, tint[2] * blue, alpha};
    }

    private static float[] water(float alpha) {
        return new float[] {WATER_COLOR[0], WATER_COLOR[1], WATER_COLOR[2], alpha};
    }

    private final class WaterFleeceLayer extends RenderLayer<WaterSheeperEntity, QuadrupedModel<WaterSheeperEntity>> {
        private final TintedSheepModel<WaterSheeperEntity> fleece;

        private WaterFleeceLayer(ModelPart root) {
            super(WaterSheeperRenderer.this);
            fleece = new TintedSheepModel<>(root);
        }

        @Override
        public void render(PoseStack poses, MultiBufferSource buffers, int light, WaterSheeperEntity mob,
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
            fleece.renderToBuffer(poses, buffers.getBuffer(RenderType.entityCutoutNoCull(FLEECE)), light,
                    LivingEntityRenderer.getOverlayCoords(mob, 0.0F),
                    WOOL_COLOR[0], WOOL_COLOR[1], WOOL_COLOR[2], WOOL_COLOR[3]);

            float swing = ALPHA_SWING * Mth.sin(age * 0.08F);
            fleece.renderParts(poses,
                    ElementalFleeceLayer.blockSurface(buffers, WATER, 0.002F, age * 0.002F % 1.0F),
                    light, OverlayTexture.NO_OVERLAY, water(WATER_ALPHA + swing), water(WATER_ALPHA + swing),
                    water(LEG_ALPHA + swing));
        }
    }
}
