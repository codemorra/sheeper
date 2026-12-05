package de.codemorra.sheeper.client.renderer;

import java.util.List;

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

/**
 * Renders the sheep body and magma fleece at their original model size.
 * The red-brown body tint and the magma overlay strength are set per body part, so the face and the
 * legs keep more of their original texture than the fleece.
 */
public final class LavaSheeperRenderer extends MobRenderer<LavaSheeperEntity, QuadrupedModel<LavaSheeperEntity>> {
    private static final ResourceLocation BODY = ResourceLocations.create("minecraft", "textures/entity/sheep/sheep.png");
    private static final ResourceLocation FLEECE = ResourceLocations.create("minecraft", "textures/entity/sheep/sheep_fur.png");
    private static final ResourceLocation MAGMA = ResourceLocations.create("minecraft", "block/magma");

    /** Original red-brown tint of the whole body. */
    private static final float[] BODY_TINT = {0.65F, 0.34F, 0.24F};
    /** Tint per part: the share of {@link #BODY_TINT} that is kept, the rest blends toward the plain texture. */
    private static final float[] FLEECE_BODY_COLOR = tint(0.85F);
    private static final float[] LEG_COLOR = tint(0.65F);
    private static final float[] HEAD_COLOR = tint(0.4F);
    /**
     * Opacity of the animated magma surface over the fleece model's body, legs and head. The head shell only
     * covers the skull behind the face, so its magma matches the fleece while the face keeps its texture.
     */
    private static final float MAGMA_BODY_ALPHA = 0.6F;
    private static final float MAGMA_LEG_ALPHA = 0.42F;
    private static final float MAGMA_HEAD_ALPHA = MAGMA_BODY_ALPHA;

    public LavaSheeperRenderer(EntityRendererProvider.Context context) {
        super(context, new LavaModel(context.bakeLayer(ModelLayers.SHEEP)) {
            @Override
            public void renderToBuffer(PoseStack poses, VertexConsumer vertices, int light, int overlay,
                    float red, float green, float blue, float alpha) {
                renderParts(poses, vertices, light, overlay,
                        scaled(HEAD_COLOR, red, green, blue, alpha),
                        scaled(FLEECE_BODY_COLOR, red, green, blue, alpha),
                        scaled(LEG_COLOR, red, green, blue, alpha));
            }
        }, 0.7F);
        addLayer(new MagmaFleeceLayer(context.bakeLayer(ModelLayers.SHEEP_FUR)));
    }

    @Override
    public ResourceLocation getTextureLocation(LavaSheeperEntity mob) {
        return BODY;
    }

    /** Blends the body tint toward white; strength 1 is the full tint, 0 leaves the texture unchanged. */
    private static float[] tint(float strength) {
        return new float[] {1.0F - strength * (1.0F - BODY_TINT[0]), 1.0F - strength * (1.0F - BODY_TINT[1]),
                1.0F - strength * (1.0F - BODY_TINT[2])};
    }

    private static float[] scaled(float[] tint, float red, float green, float blue, float alpha) {
        return new float[] {tint[0] * red, tint[1] * green, tint[2] * blue, alpha};
    }

    // Bake the vanilla sheep layers and use their quadruped animation without grazing.
    private static class LavaModel extends QuadrupedModel<LavaSheeperEntity> {
        private LavaModel(ModelPart root) {
            super(root, false, 8.0F, 4.0F, 2.0F, 2.0F, 24);
        }

        /** Renders head, body and legs, each with its own {red, green, blue, alpha} color. */
        void renderParts(PoseStack poses, VertexConsumer vertices, int light, int overlay,
                float[] headColor, float[] bodyColor, float[] legColor) {
            renderPart(head, poses, vertices, light, overlay, headColor);
            renderPart(body, poses, vertices, light, overlay, bodyColor);
            for (ModelPart leg : List.of(rightHindLeg, leftHindLeg, rightFrontLeg, leftFrontLeg)) {
                renderPart(leg, poses, vertices, light, overlay, legColor);
            }
        }

        private static void renderPart(ModelPart part, PoseStack poses, VertexConsumer vertices, int light,
                int overlay, float[] color) {
            part.render(poses, vertices, light, overlay, color[0], color[1], color[2], color[3]);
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
            // The emissive surface lights every face equally instead of shading it by direction.
            fleece.renderParts(poses, ElementalFleeceLayer.emissiveBlockSurface(buffers, MAGMA, 0.002F),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    new float[] {pulse, pulse, pulse, MAGMA_HEAD_ALPHA},
                    new float[] {pulse, pulse, pulse, MAGMA_BODY_ALPHA},
                    new float[] {pulse, pulse, pulse, MAGMA_LEG_ALPHA});
        }

    }
}
