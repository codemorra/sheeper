package de.codemorra.sheeper.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.entity.LeviaramEntity;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Placeholder body of Leviaram until its final model: an upright torso with two arms and a ram's head with curled
 * horns, built from plain cubes, and one cube per tail segment. At size 1 the upper body fills the boss's unscaled
 * hitbox; the renderer scales it with the boss and draws the tail cubes at the segments' places. The upper body leans
 * forward from the waist with the boss's swimming speed while the head stays level. Everything is tinted in the water
 * colour; the upper body fades with the boss's bubble form.
 */
public final class LeviaramModel extends HierarchicalModel<LeviaramEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocations.create(SheeperMod.MODID, "leviaram"), "main");
    public static final ModelLayerLocation EYES_LAYER = new ModelLayerLocation(
            ResourceLocations.create(SheeperMod.MODID, "leviaram"), "eyes");
    public static final ModelLayerLocation TAIL_LAYER = new ModelLayerLocation(
            ResourceLocations.create(SheeperMod.MODID, "leviaram"), "tail");
    /** The bottom of the torso, where the upper body leans and the tail begins. */
    private static final PartPose WAIST = PartPose.offset(0, 24, 0);
    /** The neck, where the head turns; shared by the body and the eye layer. */
    private static final PartPose NECK = PartPose.offset(0, -14, 0);
    private static final float FULL_LEAN = 30 * Mth.DEG_TO_RAD;
    private static final float RED = 0.4F;
    private static final float GREEN = 0.8F;
    private static final float BLUE = 0.85F;

    private final ModelPart root;
    private final ModelPart waist;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private float opacity = 1;
    private float lean;

    public LeviaramModel(ModelPart root) {
        this.root = root;
        waist = root.getChild("waist");
        head = waist.getChild("head");
        rightArm = waist.getChild("right_arm");
        leftArm = waist.getChild("left_arm");
    }

    /**
     * The texture size is that of a block texture, which repeats over the cubes, so every cube is covered by opaque
     * pixels wherever its texture offset lies.
     *
     * @return torso, arms and horned head on a repeating 16 × 16 texture
     */
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition waist = mesh.getRoot().addOrReplaceChild("waist", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.5F, -7, -2.5F, 7, 7, 5)
                .texOffs(0, 12).addBox(-4.5F, -14, -3, 9, 7, 6), WAIST);
        CubeListBuilder head = CubeListBuilder.create()
                .texOffs(30, 0).addBox(-3, -6.5F, -3, 6, 5, 5);
        // Each horn rises from the crown, curls back and down behind the ear and ends pointing forward.
        for (int side = -1; side <= 1; side += 2) {
            head.mirror(side < 0)
                    .texOffs(44, 12).addBox(side < 0 ? -5 : 3, -7, -1, 2, 2, 3)
                    .texOffs(44, 17).addBox(side < 0 ? -6 : 4, -6, 2, 2, 4, 2)
                    .texOffs(52, 12).addBox(side < 0 ? -6 : 4.5F, -2.5F, -1.5F, 1.5F, 2, 3.5F);
        }
        PartDefinition headPart = waist.addOrReplaceChild("head", head.mirror(false), NECK);
        // A ram's long, narrow face: it starts at the forehead and slopes down to the nose.
        headPart.addOrReplaceChild("face", CubeListBuilder.create()
                .texOffs(30, 12).addBox(-2, 0, -5, 4, 4, 5), PartPose.offsetAndRotation(0, -6, -3, 0.6F, 0, 0));
        waist.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(0, 26).addBox(-2.5F, -1, -1.25F, 2.5F, 10, 2.5F), PartPose.offset(-4.5F, -13, 0));
        waist.addOrReplaceChild("left_arm", CubeListBuilder.create().mirror()
                .texOffs(0, 26).addBox(0, -1, -1.25F, 2.5F, 10, 2.5F), PartPose.offset(4.5F, -13, 0));
        return LayerDefinition.create(mesh, 16, 16);
    }

    /**
     * One block-sized cube centered on its origin, which the renderer scales to each tail segment's width, depth
     * and length.
     *
     * @return the tail segment cube on the same repeating texture as the body
     */
    public static LayerDefinition createTailLayer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("segment", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-8, -8, -8, 16, 16, 16), PartPose.ZERO);
        return LayerDefinition.create(mesh, 16, 16);
    }

    /**
     * Two eye cubes on the head's front beside the face, mapped onto the red pixels of the 64 × 32 eye texture; the
     * eye layer turns them with the head.
     *
     * @return the eye cubes under a head part posed like the body's head
     */
    public static LayerDefinition createEyesLayer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("waist", CubeListBuilder.create(), WAIST)
                .addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(8, 9).addBox(-3, -5.5F, -3.2F, 1, 1, 1)
                        .texOffs(11, 9).addBox(2, -5.5F, -3.2F, 1, 1, 1), NECK);
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    /** @return the waist, whose lean the eye layer copies */
    public ModelPart waist() {
        return waist;
    }

    /** @return the head, whose pose the eye layer copies */
    public ModelPart head() {
        return head;
    }

    @Override
    public void prepareMobModel(LeviaramEntity boss, float limbSwing, float limbSwingAmount, float partialTick) {
        opacity = boss.getBubbleBodyOpacity(partialTick);
        lean = boss.getLean(partialTick) * FULL_LEAN;
    }

    @Override
    public void setupAnim(LeviaramEntity boss, float limbSwing, float limbSwingAmount, float age, float headYaw,
            float headPitch) {
        waist.xRot = lean;
        head.yRot = headYaw * Mth.DEG_TO_RAD;
        // The head turns back against the lean, so it stays level.
        head.xRot = headPitch * Mth.DEG_TO_RAD - lean;
        float sway = 0.12F + 0.05F * Mth.sin(age * 0.09F);
        float stroke = Mth.cos(limbSwing * 0.6662F) * 0.6F * limbSwingAmount;
        rightArm.zRot = sway;
        leftArm.zRot = -sway;
        rightArm.xRot = stroke;
        leftArm.xRot = -stroke;
    }

    /** Tints the body in the water colour and fades it with the bubble form. */
    @Override
    public void renderToBuffer(PoseStack poses, VertexConsumer vertices, int light, int overlay,
            float red, float green, float blue, float alpha) {
        root.render(poses, vertices, light, overlay, red * RED, green * GREEN, blue * BLUE, alpha * opacity);
    }

    /** @return the body's current opacity, which also fades the layers drawn over it */
    float opacity() {
        return opacity;
    }

    /** Draws a tail cube in the body's water tint, with the given opacity. */
    static void renderTailSegment(ModelPart segment, PoseStack poses, VertexConsumer vertices, int light, int overlay,
            float alpha) {
        segment.render(poses, vertices, light, overlay, RED, GREEN, BLUE, alpha);
    }
}
