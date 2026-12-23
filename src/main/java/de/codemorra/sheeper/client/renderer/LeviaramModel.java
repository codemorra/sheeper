package de.codemorra.sheeper.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.entity.LeviaramEntity;
import de.codemorra.sheeper.entity.StrikePose;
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
 * forward from the waist with the boss's swimming speed while the head stays level, and fades with the boss's bubble
 * form. The texture comes from {@code scripts/textures/generate_leviaram_textures.py}, which mirrors the texture
 * offsets and sizes of the cubes here; change both together.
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
    /** The forehead, from which the long face slopes down; shared by the body and the eye layer. */
    private static final PartPose FACE = PartPose.offsetAndRotation(0, -5.8F, -2.8F, 0.55F, 0, 0);
    /** How far the right arm is raised forward to hold the trident. */
    private static final float HOLDING_ARM = 0.95F;
    /** Forward tilt of the held trident against the torso. */
    private static final float TRIDENT_TILT = 0.12F;
    /** The right arm's angles in a trident strike: drawn back and thrust forward at a target on the same height. */
    private static final float DRAWN_ARM = 0.6F;
    private static final float THRUST_ARM = -1.5F;
    /** How far the upper body leans back while the trident is drawn, and forward in the thrust. */
    private static final float DRAWN_LEAN = -0.2F;
    private static final float THRUST_LEAN = 0.35F;
    /** Largest turn of the head against the upper body while that turns to a strike. */
    private static final float MAX_HEAD_YAW = 75;
    private static final float FULL_LEAN = 30 * Mth.DEG_TO_RAD;
    /** Width and height of the texture in model units; the image holds two pixels per unit. */
    private static final int TEXTURE_SIZE = 64;
    private static final int TAIL_LENGTH = 5;
    /** Per tail segment from the waist to the tip: texture offset (u, v), width and depth in model units. */
    private static final int[][] TAIL_CUBES = {{0, 32, 7, 5}, {24, 32, 6, 4}, {0, 42, 5, 4}, {20, 42, 4, 3},
            {38, 42, 3, 2}};

    private final ModelPart root;
    private final ModelPart waist;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart trident;
    private float opacity = 1;
    private float lean;
    private StrikePose strike = new StrikePose(0, 0, 0, 0);

    public LeviaramModel(ModelPart root) {
        this.root = root;
        waist = root.getChild("waist");
        head = waist.getChild("head");
        rightArm = waist.getChild("right_arm");
        leftArm = waist.getChild("left_arm");
        trident = rightArm.getChild("trident");
    }

    /** @return torso, arms with the trident in the right hand, and horned head */
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition waist = mesh.getRoot().addOrReplaceChild("waist", CubeListBuilder.create()
                .texOffs(0, 13).addBox(-3.5F, -7, -2.5F, 7, 7, 5)
                .texOffs(0, 0).addBox(-4.5F, -14, -3, 9, 7, 6), WAIST);
        CubeListBuilder head = CubeListBuilder.create()
                .texOffs(0, 51).addBox(-2, -2.5F, -2.2F, 4, 3, 4)
                .texOffs(30, 0).addBox(-3, -6.5F, -3, 6, 5, 5);
        // Each horn rises from the crown, curls back and down behind the ear and ends pointing forward.
        for (int side = -1; side <= 1; side += 2) {
            head.mirror(side < 0)
                    .texOffs(52, 0).addBox(side < 0 ? -5 : 3, -7, -1, 2, 2, 3)
                    .texOffs(52, 5).addBox(side < 0 ? -6 : 4, -6, 2, 2, 4, 2)
                    .texOffs(52, 11).addBox(side < 0 ? -6 : 4.5F, -2.5F, -1.5F, 1.5F, 2, 3.5F);
        }
        PartDefinition headPart = waist.addOrReplaceChild("head", head.mirror(false), NECK);
        // A ram's long, narrow face, which narrows further to the muzzle.
        headPart.addOrReplaceChild("face", CubeListBuilder.create()
                .texOffs(34, 20).addBox(-2.5F, 0, -4, 5, 5, 5)
                .texOffs(30, 10).addBox(-2, 0.4F, -7.5F, 4, 4, 4), FACE);
        headPart.addOrReplaceChild("right_ear", CubeListBuilder.create().mirror()
                .texOffs(52, 17).addBox(-3, 0, -0.5F, 3, 1.5F, 1),
                PartPose.offsetAndRotation(-2.8F, -4.6F, -2, 0, 0, -0.35F));
        headPart.addOrReplaceChild("left_ear", CubeListBuilder.create()
                .texOffs(52, 17).addBox(0, 0, -0.5F, 3, 1.5F, 1),
                PartPose.offsetAndRotation(2.8F, -4.6F, -2, 0, 0, 0.35F));
        PartDefinition rightArm = waist.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(24, 19).addBox(-2.5F, -1, -1.25F, 2.5F, 10, 2.5F), PartPose.offset(-4.5F, -13, 0));
        // The trident turns about its grip in the hoof.
        rightArm.addOrReplaceChild("trident", CubeListBuilder.create()
                .texOffs(60, 20).addBox(-0.5F, -12, -0.5F, 1, 20, 1)
                .texOffs(32, 55).addBox(-1, -13, -1, 2, 2, 2)
                .texOffs(20, 52).addBox(-3.5F, -14, -0.5F, 7, 1, 1)
                .texOffs(20, 55).addBox(-3.5F, -19, -0.5F, 1, 5, 1)
                .texOffs(20, 55).addBox(2.5F, -19, -0.5F, 1, 5, 1)
                .texOffs(26, 55).addBox(-0.5F, -21, -0.5F, 1, 7, 1), PartPose.offset(-1.25F, 7.8F, 0));
        waist.addOrReplaceChild("left_arm", CubeListBuilder.create().mirror()
                .texOffs(24, 19).addBox(0, -1, -1.25F, 2.5F, 10, 2.5F), PartPose.offset(4.5F, -13, 0));
        return LayerDefinition.create(mesh, TEXTURE_SIZE, TEXTURE_SIZE);
    }

    /**
     * One cube per tail segment, centered on its origin: the width lies along x, the belly toward positive y and the
     * waist end toward positive z.
     *
     * @return the tail segments' cubes; {@link #tailSegments} brings them to block size
     */
    public static LayerDefinition createTailLayer() {
        MeshDefinition mesh = new MeshDefinition();
        for (int index = 0; index < TAIL_CUBES.length; index++) {
            int[] cube = TAIL_CUBES[index];
            mesh.getRoot().addOrReplaceChild("segment" + index, CubeListBuilder.create().texOffs(cube[0], cube[1])
                    .addBox(-cube[2] / 2F, -cube[3] / 2F, -TAIL_LENGTH / 2F, cube[2], cube[3], TAIL_LENGTH),
                    PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, TEXTURE_SIZE, TEXTURE_SIZE);
    }

    /**
     * @param root the baked tail layer
     * @return the segments from the waist to the tip, each scaled to one block along every axis, so the renderer can
     *         scale them to each segment's drawn size
     */
    static ModelPart[] tailSegments(ModelPart root) {
        ModelPart[] segments = new ModelPart[TAIL_CUBES.length];
        for (int index = 0; index < segments.length; index++) {
            segments[index] = root.getChild("segment" + index);
            segments[index].xScale = 16F / TAIL_CUBES[index][2];
            segments[index].yScale = 16F / TAIL_CUBES[index][3];
            segments[index].zScale = 16F / TAIL_LENGTH;
        }
        return segments;
    }

    /**
     * Two eye cubes over the eyes painted on the upper edges of the face, so the warning shows from the front and
     * from the side. They map onto the red pixels of the 64 × 32 eye texture; the eye layer turns them with the head.
     *
     * @return the eye cubes under a head part posed like the body's head
     */
    public static LayerDefinition createEyesLayer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("waist", CubeListBuilder.create(), WAIST)
                .addOrReplaceChild("head", CubeListBuilder.create(), NECK)
                .addOrReplaceChild("face", CubeListBuilder.create()
                        .texOffs(8, 9).addBox(-2.7F, -0.2F, -2, 1, 1, 1)
                        .texOffs(11, 9).addBox(1.7F, -0.2F, -2, 1, 1, 1), FACE);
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
        strike = boss.getStrikePose(partialTick);
    }

    @Override
    public void setupAnim(LeviaramEntity boss, float limbSwing, float limbSwingAmount, float age, float headYaw,
            float headPitch) {
        waist.xRot = Mth.lerp(strike.aim(), lean, Mth.lerp(strike.thrust(), DRAWN_LEAN, THRUST_LEAN));
        // The head keeps looking where it did while the upper body turns to a strike.
        head.yRot = (strike.turn() == 0 ? headYaw : Mth.clamp(Mth.wrapDegrees(headYaw - strike.turn()),
                -MAX_HEAD_YAW, MAX_HEAD_YAW)) * Mth.DEG_TO_RAD;
        // The head turns back against the lean, so it stays level.
        head.xRot = headPitch * Mth.DEG_TO_RAD - waist.xRot;
        float sway = 0.12F + 0.05F * Mth.sin(age * 0.09F);
        float stroke = Mth.cos(limbSwing * 0.6662F) * 0.6F * limbSwingAmount;
        rightArm.zRot = sway;
        leftArm.zRot = -sway;
        // The left arm swims; the right one hardly moves and keeps the trident upright to the torso.
        rightArm.xRot = stroke * 0.2F - HOLDING_ARM;
        leftArm.xRot = -stroke;
        trident.xRot = TRIDENT_TILT - rightArm.xRot;
        trident.zRot = -sway;
        if (strike.aim() > 0) {
            poseStrike();
        }
    }

    /** Blends the right arm and the trident from the carried pose into the strike, which points at the target. */
    private void poseStrike() {
        float carried = rightArm.xRot + trident.xRot;
        float arm = Mth.lerp(strike.thrust(), DRAWN_ARM, THRUST_ARM + strike.pitch() - waist.xRot);
        rightArm.xRot = Mth.lerp(strike.aim(), rightArm.xRot, arm);
        float lowered = Mth.HALF_PI + strike.pitch() - waist.xRot;
        trident.xRot = Mth.lerp(strike.aim(), carried, lowered) - rightArm.xRot;
    }

    /** Fades the body with the bubble form. */
    @Override
    public void renderToBuffer(PoseStack poses, VertexConsumer vertices, int light, int overlay,
            float red, float green, float blue, float alpha) {
        root.render(poses, vertices, light, overlay, red, green, blue, alpha * opacity);
    }

    /** @return the body's current opacity, which also fades the layers drawn over it */
    float opacity() {
        return opacity;
    }
}
