package de.codemorra.sheeper.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.entity.LeviaramEntity;
import de.codemorra.sheeper.entity.LeviaramPose;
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
 * Leviaram's body: an upright torso with two arms and a ram's head with curled horns, built from plain cubes, and one
 * cube per tail segment. At size 1 the upper body fills the height of the boss's unscaled hitbox; the renderer scales
 * it with the boss and draws the tail cubes at the segments' places. The torso leans forward with the boss's swimming
 * speed, bending between belly and chest, while the head stays level. The body fades with the boss's bubble form; in
 * the maelstrom it circles level and dives head first. The texture comes from
 * {@code scripts/textures/generate_leviaram_textures.py}, which mirrors the texture offsets and sizes of the cubes
 * here; change both together. Arms, trident and lean follow {@link LeviaramPose}, which also gives attacks their
 * origins from the joints here.
 */
public final class LeviaramModel extends HierarchicalModel<LeviaramEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocations.create(SheeperMod.MODID, "leviaram"), "main");
    public static final ModelLayerLocation TAIL_LAYER = new ModelLayerLocation(
            ResourceLocations.create(SheeperMod.MODID, "leviaram"), "tail");
    /** The bottom of the torso, where the belly leans and the tail begins. */
    private static final PartPose WAIST = PartPose.offset(0, 24, 0);
    /** The joint between belly and chest, where the torso bends; the chest carries head and arms. */
    private static final PartPose CHEST = PartPose.offset(0, -LeviaramPose.BELLY_LENGTH, 0);
    /** Height of the shoulders above that joint. */
    private static final float SHOULDER_Y = LeviaramPose.SHOULDER_Y + LeviaramPose.BELLY_LENGTH;
    /** The neck, where the head turns. */
    private static final PartPose NECK = PartPose.offset(0, -7, 0);
    /** The forehead, from which the long face slopes down. */
    private static final PartPose FACE = PartPose.offsetAndRotation(0, -5.8F, -2.8F, 0.55F, 0, 0);
    /** Largest turn of the head against the upper body while that turns to a strike. */
    private static final float MAX_HEAD_YAW = 75;
    /** How far the face points below the horizontal while the body lies level, so the neck does not bend fully. */
    private static final float LEVEL_HEAD_PITCH = 15 * Mth.DEG_TO_RAD;
    /** Width and height of the texture in model units; the image holds two pixels per unit. */
    private static final int TEXTURE_SIZE = 128;
    private static final int TAIL_LENGTH = 5;
    /** Per tail segment from the waist to the tip: texture offset (u, v), width and depth in model units. */
    private static final int[][] TAIL_CUBES = {{0, 32, 7, 5}, {24, 32, 6, 4}, {0, 42, 5, 3}, {20, 42, 3, 2},
            {38, 42, 2, 1}};

    private final ModelPart root;
    private final ModelPart waist;
    private final ModelPart chest;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart trident;
    private float opacity = 1;
    private LeviaramPose pose = LeviaramPose.REST;

    public LeviaramModel(ModelPart root) {
        this.root = root;
        waist = root.getChild("waist");
        chest = waist.getChild("chest");
        head = chest.getChild("head");
        rightArm = chest.getChild("right_arm");
        leftArm = chest.getChild("left_arm");
        trident = rightArm.getChild("trident");
    }

    /** @return torso, arms with the trident in the right hand, and horned head */
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition waist = mesh.getRoot().addOrReplaceChild("waist", CubeListBuilder.create()
                .texOffs(64, 29).addBox(-3.5F, -3, -2.5F, 7, 3, 5)
                .texOffs(64, 20).addBox(-2.5F, -7.5F, -2, 5, 4.5F, 4), WAIST);
        // The ribs reach below their joint, so the bent torso shows no gap in front or behind.
        PartDefinition chest = waist.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(64, 11).addBox(-4, -3, -2.75F, 8, 3.5F, 5.5F)
                .texOffs(64, 0).addBox(-5, -7, -3.25F, 10, 4, 6.5F), CHEST);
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
        PartDefinition headPart = chest.addOrReplaceChild("head", head.mirror(false), NECK);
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
        PartDefinition rightArm = chest.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(98, 0).addBox(-3, -1.5F, -1.75F, 3, 4, 3.5F)
                .texOffs(24, 19).addBox(-2.5F, 2, -1.25F, 2.5F, 7, 2.5F),
                PartPose.offset(-LeviaramPose.SHOULDER_X, SHOULDER_Y, 0));
        // The trident turns about its grip in the hoof.
        rightArm.addOrReplaceChild("trident", CubeListBuilder.create()
                .texOffs(60, 20).addBox(-0.5F, -12, -0.5F, 1, 20, 1)
                .texOffs(32, 55).addBox(-1, -13, -1, 2, 2, 2)
                .texOffs(20, 52).addBox(-3.5F, -14, -0.5F, 7, 1, 1)
                .texOffs(20, 55).addBox(-3.5F, -19, -0.5F, 1, 5, 1)
                .texOffs(20, 55).addBox(2.5F, -19, -0.5F, 1, 5, 1)
                .texOffs(26, 55).addBox(-0.5F, -21, -0.5F, 1, 7, 1),
                PartPose.offset(-LeviaramPose.GRIP_X, LeviaramPose.GRIP_Y, 0));
        chest.addOrReplaceChild("left_arm", CubeListBuilder.create().mirror()
                .texOffs(98, 0).addBox(0, -1.5F, -1.75F, 3, 4, 3.5F)
                .texOffs(24, 19).addBox(0, 2, -1.25F, 2.5F, 7, 2.5F),
                PartPose.offset(LeviaramPose.SHOULDER_X, SHOULDER_Y, 0));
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

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(LeviaramEntity boss, float limbSwing, float limbSwingAmount, float partialTick) {
        opacity = boss.getBubbleBodyOpacity(partialTick);
        pose = boss.getUpperBodyPose(partialTick);
    }

    @Override
    public void setupAnim(LeviaramEntity boss, float limbSwing, float limbSwingAmount, float age, float headYaw,
            float headPitch) {
        waist.xRot = pose.waist() - pose.bend();
        chest.xRot = pose.bend();
        LeviaramPose.Maelstrom maelstrom = pose.maelstrom();
        waist.zRot = -maelstrom.bank();
        waist.y = WAIST.y - maelstrom.rise();
        // The head keeps looking where it did while the upper body turns, but follows the aim of throws and beam.
        // The maelstrom has turned the body away from where the head would look.
        float freedom = 1 - Math.max(maelstrom.level(), maelstrom.planted());
        float look = pose.turn() == 0 ? headYaw : Mth.clamp(Mth.wrapDegrees(headYaw - pose.turn()),
                -MAX_HEAD_YAW, MAX_HEAD_YAW);
        head.yRot = look * (1 - pose.focus()) * freedom * Mth.DEG_TO_RAD;
        // The head turns back against the lean, so it stays level, but in a dive it only stretches ahead.
        head.xRot = Mth.lerp(pose.focus(), headPitch * freedom * Mth.DEG_TO_RAD, pose.pitch())
                - Math.min(pose.waist(), Mth.HALF_PI) + maelstrom.level() * LEVEL_HEAD_PITCH;
        float sway = 0.12F + 0.05F * Mth.sin(age * 0.09F);
        float stroke = Mth.cos(limbSwing * 0.6662F) * 0.6F * limbSwingAmount;
        // Swimming moves an arm only as far as no attack holds it, so hand and trident stay where attacks start.
        float rightSwim = (1 - pose.rightAim()) * (1 - maelstrom.planted());
        float leftSwim = 1 - pose.leftAim();
        rightArm.zRot = sway * rightSwim;
        leftArm.zRot = -sway * leftSwim - pose.leftSpread();
        // The left arm swims; the right one hardly moves and keeps the trident upright to the torso.
        rightArm.xRot = pose.rightArm() + stroke * 0.2F * rightSwim;
        leftArm.xRot = pose.leftArm() - stroke * leftSwim;
        trident.xRot = pose.trident() - rightArm.xRot;
        trident.zRot = -rightArm.zRot;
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
