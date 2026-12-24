package de.codemorra.sheeper.client.renderer;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;

/** A baked vanilla sheep layer, body or fleece, with the quadruped animation, no grazing and a color per part. */
class TintedSheepModel<T extends LivingEntity> extends QuadrupedModel<T> {
    TintedSheepModel(ModelPart root) {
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
