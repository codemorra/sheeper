package de.codemorra.sheeper.client.renderer;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.entity.LeviaramEntity;
import de.codemorra.sheeper.entity.LeviaramPose;
import de.codemorra.sheeper.util.ResourceLocations;
import de.codemorra.sheeper.world.arena.ArenaLook;
import it.unimi.dsi.fastutil.floats.FloatConsumer;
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
 * Leviaram's body: an upright torso with a wool collar, two arms and a ram's head with crown and curled horns, built
 * from plain cubes, and one part per tail segment. At size 1 torso and head fill the height of the boss's unscaled
 * hitbox, which crown and horns exceed a little; the renderer scales the body with the boss and draws the tail's parts
 * at the segments' places. The torso leans forward with the boss's swimming speed, bending between belly and chest,
 * while the head stays level. The body fades with the boss's bubble form; in the maelstrom it circles level and dives
 * head first, and dead it goes limp, lies on the ground and dissolves piece by piece. The texture comes from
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
    private static final float EAR_DROOP = 0.5F;
    /** How far the head points up or down while the body swims up or down at full speed. */
    private static final float CLIMB_HEAD_PITCH = 0.3F;
    /** Largest turn of the head against the upper body while that turns to a strike. */
    private static final float MAX_HEAD_YAW = 75;
    /** How far the face points below the horizontal while the body lies level, so the neck does not bend fully. */
    private static final float LEVEL_HEAD_PITCH = 15 * Mth.DEG_TO_RAD;
    /** Width and height of the texture in model units; the image holds two pixels per unit. */
    /** The head of the dead boss, hanging in the water and lying on the ground. */
    private static final float LIMP_HEAD_PITCH = 0.35F;
    private static final float LYING_HEAD_PITCH = -0.5F;
    private static final float LYING_HEAD_YAW = 1.2F;
    /** How far the dead right arm lies from the body, so that the trident lies clear of the head. */
    private static final float LYING_RIGHT_SPREAD = 0.45F;
    private static final int TEXTURE_SIZE = 128;
    /** Per piece of a horn from the root to the tip: texture offset u, width, length and bend against the last one. */
    private static final float[][] HORN = {{64, 3, 3, -0.85F}, {76, 2.5F, 3, -0.85F}, {86, 2.5F, 3, -0.85F},
            {96, 2, 3, -0.85F}, {104, 2, 2.5F, -0.85F}, {112, 1.5F, 2.5F, -0.85F}, {118, 1, 2, -0.7F}};
    /** How far each piece of a horn lies outward of the last one. */
    private static final float HORN_SPREAD = 0.45F;
    /**
     * Per tail segment from the waist to the tip: texture offset (u, v), width and depth, about those of the segments
     * that {@code LeviaramTail} moves.
     */
    private static final float[][] TAIL_CUBES = {{0, 32, 6.5F, 4.5F}, {24, 32, 5.5F, 4}, {0, 42, 4.5F, 3},
            {20, 42, 3, 2}, {38, 42, 2, 1.5F}};
    /** Longer than a segment, so neighbouring cubes overlap and bends show no gaps. */
    private static final float TAIL_LENGTH = 5.5F;
    /**
     * Per tail segment the stump that shows in its place once it is severed: texture offset (u, v), width and depth,
     * which fit into the segment or waist before it, and the place of its cut end.
     */
    private static final float[][] STUMPS = {{64, 106, 6, 4, -0.6F}, {82, 106, 5.5F, 3.5F, 0.4F},
            {100, 106, 4.5F, 3, 0.4F}, {64, 114, 3.5F, 2, 0.4F}, {78, 114, 2, 1, 0.4F}};
    private static final float STUMP_LENGTH = 2.5F;

    private final ModelPart root;
    private final ModelPart waist;
    private final ModelPart chest;
    private final ModelPart ribs;
    private final ModelPart frontStrands;
    private final ModelPart backStrands;
    private final ModelPart head;
    /** Completes the crown's broken prong. */
    private final ModelPart mendedProng;
    private final ModelPart rightEar;
    private final ModelPart leftEar;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart trident;
    /** The parts drawn at one opacity while the body dissolves: belly, chest with arms and collar, head. */
    private final List<List<ModelPart>> pieces;
    private final float[] pieceOpacities = {1, 1, 1};
    private boolean dissolving;
    private int overlay;
    private float opacity = 1;
    private LeviaramPose pose = LeviaramPose.REST;

    public LeviaramModel(ModelPart root) {
        this.root = root;
        waist = root.getChild("waist");
        chest = waist.getChild("chest");
        ribs = chest.getChild("ribs");
        ModelPart collar = chest.getChild("collar");
        frontStrands = collar.getChild("front_strands");
        backStrands = collar.getChild("back_strands");
        head = chest.getChild("head");
        mendedProng = head.getChild("crown").getChild("mended_prong");
        rightEar = head.getChild("right_ear");
        leftEar = head.getChild("left_ear");
        rightArm = chest.getChild("right_arm");
        leftArm = chest.getChild("left_arm");
        trident = rightArm.getChild("trident");
        pieces = List.of(List.of(waist),
                List.of(chest, ribs, collar, frontStrands, backStrands, rightArm, leftArm, trident),
                head.getAllParts().toList());
    }

    /** @return torso with the wool collar, arms with the trident in the right hand, and the crowned, horned head */
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition waist = mesh.getRoot().addOrReplaceChild("waist", CubeListBuilder.create()
                .texOffs(64, 29).addBox(-3.5F, -3, -2.5F, 7, 3, 5)
                .texOffs(64, 20).addBox(-2.5F, -7.5F, -2, 5, 4.5F, 4), WAIST);
        // The ribs reach below their joint, so the bent torso shows no gap in front or behind.
        PartDefinition chest = waist.addOrReplaceChild("chest", CubeListBuilder.create(), CHEST);
        // Breathing widens the ribs alone, so the arms stay where attacks start.
        chest.addOrReplaceChild("ribs", CubeListBuilder.create()
                .texOffs(64, 11).addBox(-4, -3, -2.75F, 8, 3.5F, 5.5F)
                .texOffs(64, 0).addBox(-5, -7, -3.25F, 10, 4, 6.5F), PartPose.ZERO);
        PartDefinition headPart = chest.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 51).addBox(-2, -2.5F, -2.2F, 4, 3, 4)
                .texOffs(30, 0).addBox(-3, -6.5F, -3, 6, 5, 5), NECK);
        addHorn(headPart, "right_horn", -1);
        addHorn(headPart, "left_horn", 1);
        addCrown(headPart);
        addCollar(chest);
        // A ram's long, narrow face, which narrows further to the muzzle.
        headPart.addOrReplaceChild("face", CubeListBuilder.create()
                .texOffs(34, 20).addBox(-2.5F, 0, -4, 5, 5, 5)
                .texOffs(30, 10).addBox(-2, 0.4F, -7.5F, 4, 4, 4), FACE);
        headPart.addOrReplaceChild("right_ear", CubeListBuilder.create().mirror()
                .texOffs(52, 17).addBox(-3, 0, -0.5F, 3, 1.5F, 1),
                PartPose.offsetAndRotation(-2.8F, -4.4F, -2.4F, 0, 0, -EAR_DROOP));
        headPart.addOrReplaceChild("left_ear", CubeListBuilder.create()
                .texOffs(52, 17).addBox(0, 0, -0.5F, 3, 1.5F, 1),
                PartPose.offsetAndRotation(2.8F, -4.4F, -2.4F, 0, 0, EAR_DROOP));
        PartDefinition rightArm = chest.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(98, 0).addBox(-3, -1.5F, -1.75F, 3, 4, 3.5F)
                // The golden guard sits on the arm that never swings toward the head.
                .texOffs(64, 70).addBox(-3.5F, -2, -2.25F, 3.5F, 2.5F, 4.5F)
                .texOffs(82, 70).addBox(-4, -1, -1.75F, 1, 3, 3.5F)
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
     * A chain of pieces that rises from the crown and curls back, down behind the ear and forward again, moving outward
     * and getting thinner. Barnacles and coral have grown on it, differently on each side.
     */
    private static void addHorn(PartDefinition head, String name, int side) {
        PartDefinition piece = head;
        for (int index = 0; index < HORN.length; index++) {
            float[] horn = HORN[index];
            float width = horn[1];
            CubeListBuilder cubes = CubeListBuilder.create().mirror(side < 0).texOffs((int) horn[0], 40)
                    .addBox(-width / 2, -horn[2], -width / 2, width, horn[2], width);
            float surface = side * width / 2;
            if (index == (side < 0 ? 1 : 2)) {
                cubes.texOffs(64, 80).addBox(surface - 0.5F, -2, -1, 1, 1, 1)
                        .texOffs(64, 80).addBox(surface - 0.5F, -1.25F, 0.25F, 1, 1, 1);
            } else if (side < 0 && index == 3) {
                cubes.texOffs(64, 80).addBox(surface - 0.5F, -1.5F, -0.5F, 1, 1, 1);
            } else if (side > 0 && index == 1) {
                cubes.texOffs(70, 80).addBox(-0.5F, -2, -width / 2 - 2, 1, 1, 2.5F)
                        .texOffs(78, 80).addBox(-0.5F, -3, -width / 2 - 2, 1, 1, 1)
                        .texOffs(78, 80).addBox(0.5F, -2, -width / 2 - 1.5F, 1, 1, 1);
            }
            piece = piece.addOrReplaceChild(index == 0 ? name : "piece" + index, cubes, index == 0
                    ? PartPose.offsetAndRotation(side * 3.2F, -5.5F, -1.5F, horn[3], 0, 0)
                    : PartPose.offsetAndRotation(side * HORN_SPREAD, 0.5F - HORN[index - 1][2], 0, horn[3], 0, 0));
        }
    }

    /** A crooked golden band around the head; one of its prongs has broken off, except in the rainbow layout. */
    private static void addCrown(PartDefinition head) {
        head.addOrReplaceChild("crown", CubeListBuilder.create()
                .texOffs(64, 48).addBox(-3.25F, -1.5F, -3, 6.5F, 1.5F, 0.5F)
                .texOffs(80, 48).addBox(-3.25F, -1.5F, -2.5F, 0.5F, 1.5F, 5)
                .texOffs(80, 48).addBox(2.75F, -1.5F, -2.5F, 0.5F, 1.5F, 5)
                .texOffs(64, 51).addBox(-3.25F, -1.5F, 2.5F, 6.5F, 1.5F, 0.5F)
                .texOffs(64, 54).addBox(-0.5F, -4, -3, 1, 2.5F, 0.5F)
                .texOffs(68, 54).addBox(2.25F, -3, -3, 1, 1.5F, 0.5F)
                .texOffs(72, 54).addBox(-3.25F, -2, -3, 1, 0.5F, 0.5F)
                .texOffs(68, 54).addBox(-2, -3, 2.5F, 1, 1.5F, 0.5F)
                .texOffs(68, 54).addBox(1, -3, 2.5F, 1, 1.5F, 0.5F),
                PartPose.offsetAndRotation(0, -6.25F, -0.5F, -0.06F, 0, 0.07F))
                .addOrReplaceChild("mended_prong", CubeListBuilder.create()
                        .texOffs(68, 54).addBox(-3.25F, -3, -3, 1, 1, 0.5F), PartPose.ZERO);
    }

    /** Wet wool around the neck, with tufts and strands hanging over chest and back. */
    private static void addCollar(PartDefinition chest) {
        PartDefinition collar = chest.addOrReplaceChild("collar", CubeListBuilder.create()
                .texOffs(64, 58).addBox(-4.5F, -1, -3.75F, 9, 2.5F, 7.5F)
                .texOffs(98, 58).addBox(-3, 1, -4, 6, 2, 1)
                .texOffs(98, 62).addBox(-3.5F, 1, 3, 7, 2, 1), NECK);
        collar.addOrReplaceChild("front_strands", CubeListBuilder.create()
                .texOffs(98, 66).addBox(-4.25F, 0, -0.25F, 1, 3, 0.5F)
                .texOffs(98, 66).addBox(-1.5F, 1.5F, -0.25F, 1, 3, 0.5F)
                .texOffs(98, 66).addBox(1.25F, 1, -0.25F, 1, 3, 0.5F)
                .texOffs(98, 66).addBox(3.25F, -0.5F, -0.25F, 1, 3, 0.5F), PartPose.offset(0, 1, -3.65F));
        collar.addOrReplaceChild("back_strands", CubeListBuilder.create()
                .texOffs(98, 66).addBox(-2.5F, 1, -0.25F, 1, 3, 0.5F)
                .texOffs(98, 66).addBox(0.75F, 1.5F, -0.25F, 1, 3, 0.5F), PartPose.offset(0, 1, 3.65F));
    }

    /**
     * The tail segments and the stumps in their place, each centered on its segment: the width lies along x, the belly
     * toward positive y and the waist end toward positive z.
     *
     * @return the tail's parts for {@link #tailSegments} and {@link #tailStumps}
     */
    public static LayerDefinition createTailLayer() {
        MeshDefinition mesh = new MeshDefinition();
        for (int index = 0; index < TAIL_CUBES.length; index++) {
            float[] cube = TAIL_CUBES[index];
            float back = -cube[3] / 2;
            CubeListBuilder segment = CubeListBuilder.create().texOffs((int) cube[0], (int) cube[1])
                    .addBox(-cube[2] / 2, back, -TAIL_LENGTH / 2, cube[2], cube[3], TAIL_LENGTH)
                    // The crest along the back; its spines lean toward the tip.
                    .texOffs(64, 84).addBox(-0.25F, back - 1, -2, 0.5F, 1, 4);
            switch (index) {
                case 0, 3 -> segment.texOffs(82, 84).addBox(-0.25F, back - 1.5F, -2.5F, 0.5F, 0.5F, 3);
                case 1, 2 -> segment.texOffs(74, 84).addBox(-0.25F, back - 2, -2.5F, 0.5F, 1, 3);
                default -> {
                }
            }
            if (index == 1) {
                segment.texOffs(64, 90).addBox(-3.25F, -2.5F, -0.5F, 6.5F, 5, 1);
            } else if (index == 3) {
                segment.texOffs(80, 90).addBox(-2, -1.5F, -0.5F, 4, 3, 1);
            }
            PartDefinition part = mesh.getRoot().addOrReplaceChild("segment" + index, segment, PartPose.ZERO);
            if (index == TAIL_CUBES.length - 1) {
                addFin(part);
            }
            float[] stump = STUMPS[index];
            mesh.getRoot().addOrReplaceChild("stump" + index, CubeListBuilder.create()
                    .texOffs((int) stump[0], (int) stump[1])
                    .addBox(-stump[2] / 2, -stump[3] / 2, stump[4], stump[2], stump[3], STUMP_LENGTH), PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, TEXTURE_SIZE, TEXTURE_SIZE);
    }

    /** A broad level fin of two lobes on each side and a short one between them. */
    private static void addFin(PartDefinition segment) {
        segment.addOrReplaceChild("fin", CubeListBuilder.create()
                .texOffs(102, 98).addBox(-1.5F, -0.25F, -3.5F, 3, 0.5F, 3.5F), PartPose.offset(0, 0, -1.5F));
        for (int side = -1; side <= 1; side += 2) {
            String name = side < 0 ? "right" : "left";
            // Slightly different heights keep the lobes' surfaces from flickering where they overlap.
            segment.addOrReplaceChild(name + "_lobe", CubeListBuilder.create().mirror(side < 0)
                    .texOffs(64, 98).addBox(side < 0 ? -3.5F : 0, -0.25F, -6.5F, 3.5F, 0.5F, 6.5F),
                    PartPose.offsetAndRotation(side * 0.25F, side * 0.05F, -1, 0, side * -0.42F, 0));
            segment.addOrReplaceChild(name + "_outer_lobe", CubeListBuilder.create().mirror(side < 0)
                    .texOffs(84, 98).addBox(side < 0 ? -3 : 0, -0.25F, -5.5F, 3, 0.5F, 5.5F),
                    PartPose.offsetAndRotation(side * 0.5F, 0.15F + side * 0.05F, -0.5F, 0, side * -0.95F, 0));
        }
    }

    /**
     * @param root the baked tail layer
     * @return the segments from the waist to the tip
     */
    static ModelPart[] tailSegments(ModelPart root) {
        return tailParts(root, "segment");
    }

    /**
     * @param root the baked tail layer
     * @return per segment the stump that closes the tail once the segment is severed
     */
    static ModelPart[] tailStumps(ModelPart root) {
        return tailParts(root, "stump");
    }

    private static ModelPart[] tailParts(ModelPart root, String name) {
        ModelPart[] parts = new ModelPart[TAIL_CUBES.length];
        for (int index = 0; index < parts.length; index++) {
            parts[index] = root.getChild(name + index);
        }
        return parts;
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(LeviaramEntity boss, float limbSwing, float limbSwingAmount, float partialTick) {
        opacity = boss.getBubbleBodyOpacity(partialTick);
        pose = boss.getUpperBodyPose(partialTick);
        overlay = LeviaramRenderer.overlay(boss);
        mendedProng.visible = LeviaramRenderer.look(boss) == ArenaLook.RAINBOW;
        dissolving = boss.isDissolving();
        pieceOpacities[0] = boss.getBellyOpacity(partialTick);
        pieceOpacities[1] = boss.getChestOpacity(partialTick);
        pieceOpacities[2] = boss.getHeadOpacity(partialTick);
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
        float gaze = headPitch * Mth.DEG_TO_RAD - CLIMB_HEAD_PITCH * pose.climb();
        head.xRot = Mth.lerp(pose.focus(), gaze * freedom, pose.pitch())
                - Math.min(pose.waist(), Mth.HALF_PI) + maelstrom.level() * LEVEL_HEAD_PITCH;
        // A dead head hangs from the chest; on the ground it comes to rest on its cheek.
        LeviaramPose.Collapse collapse = pose.collapse();
        head.xRot = Mth.lerp(collapse.slump(), head.xRot, Mth.lerp(collapse.lying(), LIMP_HEAD_PITCH,
                LYING_HEAD_PITCH));
        head.yRot = Mth.lerp(collapse.slump(), head.yRot, collapse.lying() * LYING_HEAD_YAW);
        float sway = 0.12F + 0.05F * Mth.sin(age * 0.09F);
        float stroke = Mth.cos(limbSwing * 0.6662F) * 0.6F * limbSwingAmount;
        // Swimming moves an arm only as far as no attack holds it, so hand and trident stay where attacks start.
        float rightSwim = (1 - pose.rightAim()) * (1 - maelstrom.planted());
        float leftSwim = 1 - pose.leftAim();
        rightArm.zRot = sway * rightSwim + collapse.lying() * LYING_RIGHT_SPREAD;
        leftArm.zRot = -sway * leftSwim - pose.leftSpread();
        // The left arm swims; the right one hardly moves and keeps the trident upright to the torso.
        rightArm.xRot = pose.rightArm() + stroke * 0.2F * rightSwim;
        leftArm.xRot = pose.leftArm() - stroke * leftSwim;
        trident.xRot = pose.trident() - rightArm.xRot;
        trident.zRot = -rightArm.zRot;
        animateRest(boss.isDeadOrDying() ? 0 : age);
    }

    /** Breathes and lets ears and strands of wool move in the water; none of it moves where attacks start. */
    private void animateRest(float age) {
        float breath = 0.5F - 0.5F * Mth.cos(age * 0.08F);
        ribs.xScale = 1 + 0.03F * breath;
        ribs.zScale = 1 + 0.07F * breath;
        // Swimming presses the ears back; now and then one twitches.
        float lean = Mth.clamp(pose.waist(), 0, 0.6F);
        float drift = 0.06F * Mth.sin(age * 0.07F);
        rightEar.yRot = 0.5F * lean;
        leftEar.yRot = -0.5F * lean;
        rightEar.zRot = -EAR_DROOP + drift + 0.3F * twitch(age);
        leftEar.zRot = EAR_DROOP - drift - 0.3F * twitch(age + 67);
        // Strands hang down from the leaning chest in front and trail behind the back.
        frontStrands.xRot = -0.6F * lean - 0.06F * (1 + Mth.sin(age * 0.1F));
        backStrands.xRot = 0.3F * lean + 0.06F * (1 + Mth.sin(age * 0.1F + 1.5F));
    }

    /** @return a short double flick every seven seconds, from 0 to 1 */
    private static float twitch(float age) {
        float time = age % 140;
        return time < 12 ? Math.abs(Mth.sin(time * Mth.PI / 6)) : 0;
    }

    /** Fades the body with the bubble form and while it dissolves. */
    @Override
    public void renderToBuffer(PoseStack poses, VertexConsumer vertices, int light, int vanillaOverlay,
            float red, float green, float blue, float alpha) {
        // Vanilla would tint the dead body red until it is gone.
        renderPieces(opacity -> root.render(poses, vertices, light, overlay, red, green, blue, alpha * opacity));
    }

    /**
     * Draws the whole body, at once or piece by piece while it dissolves; also for the layers over it.
     *
     * @param draw renders the root at the given opacity
     */
    void renderPieces(FloatConsumer draw) {
        if (!dissolving) {
            draw.accept(opacity);
            return;
        }
        for (int index = 0; index < pieceOpacities.length; index++) {
            if (pieceOpacities[index] > 0) {
                for (int other = 0; other < pieceOpacities.length; other++) {
                    boolean skipped = other != index;
                    pieces.get(other).forEach(part -> part.skipDraw = skipped);
                }
                draw.accept(pieceOpacities[index]);
            }
        }
        pieces.forEach(parts -> parts.forEach(part -> part.skipDraw = false));
    }

    /** @return whether some of the body is drawn translucent */
    boolean isTranslucent() {
        return dissolving || opacity < 1;
    }
}
