package de.codemorra.sheeper.client.renderer;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.entity.WaterSheeperEntity;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * The Water Sheeper's wool, worn over the vanilla sheep: overlapping masses of wool with a ruff and a forelock, ear
 * fins and a low crest on the back. Head and legs turn about the same joints as the sheep's. The texture comes from
 * {@code scripts/textures/generate_water_sheeper_textures.py}, which mirrors the texture offsets, sizes and places of
 * the cubes here; change both together.
 */
public final class WaterSheeperFleeceModel extends TintedSheepModel<WaterSheeperEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocations.create(SheeperMod.MODID, "water_sheeper"), "fleece");
    private static final PartPose HEAD = PartPose.offset(0, 6, -8);
    private static final float EAR_TURN = 0.35F;
    private static final float EAR_LIFT = 0.12F;
    /** Texture size in model units; the image holds two pixels per unit. */
    private static final int TEXTURE_WIDTH = 128;
    private static final int TEXTURE_HEIGHT = 64;

    private final ModelPart rightEar;
    private final ModelPart leftEar;

    WaterSheeperFleeceModel(ModelPart root) {
        super(root);
        rightEar = head.getChild("right_ear");
        leftEar = head.getChild("left_ear");
    }

    /** @return the wool of head, body and legs with ear fins and crest */
    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        addBody(root);
        addHead(root);
        CubeListBuilder frontLeg = leg(103, 0);
        CubeListBuilder hindLeg = leg(91, 45);
        root.addOrReplaceChild("right_hind_leg", hindLeg, PartPose.offset(-3, 12, 7));
        root.addOrReplaceChild("left_hind_leg", hindLeg, PartPose.offset(3, 12, 7));
        root.addOrReplaceChild("right_front_leg", frontLeg, PartPose.offset(-3, 12, -5));
        root.addOrReplaceChild("left_front_leg", frontLeg, PartPose.offset(3, 12, -5));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }

    /** Slightly inflated, so the sides of legs and trunk do not lie in the same plane and flicker. */
    private static CubeListBuilder leg(int u, int v) {
        return CubeListBuilder.create().texOffs(u, v)
                .addBox(-2.5F, 0, -2.5F, 5, 4.5F, 5, new CubeDeformation(0.1F));
    }

    private static void addBody(PartDefinition root) {
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5.5F, 4.5F, -8.5F, 11, 8.5F, 17)
                .texOffs(56, 0).addBox(-4.5F, 3.2F, -7, 9, 2, 14.5F)
                .texOffs(35, 26).addBox(-6, 5.5F, -6.5F, 12, 6, 5.5F)
                .texOffs(70, 26).addBox(-6, 5.8F, 1.5F, 12, 6, 6)
                .texOffs(56, 17).addBox(-4.5F, 5, 8, 9, 7, 2), PartPose.ZERO);
        // Narrow in front and wide only behind the head's joint: the turned face reaches 6 units from there and would
        // otherwise sink into the wool.
        body.addOrReplaceChild("ruff", CubeListBuilder.create()
                .texOffs(0, 26).addBox(-5, -5.5F, -1.5F, 10, 9.5F, 4)
                .texOffs(27, 45).addBox(-6.5F, -5.5F, 1.5F, 13, 9.5F, 3)
                .texOffs(59, 45).addBox(-4.5F, -6.7F, -1, 9, 1.5F, 3.5F),
                PartPose.offsetAndRotation(0, 8, -8, -0.12F, 0, 0));
        // Low, high, low; each membrane rises toward the tail.
        for (int index = 0; index < 3; index++) {
            CubeListBuilder spine = index == 1
                    ? CubeListBuilder.create()
                            .texOffs(111, 10).addBox(-0.25F, -1, 0, 0.5F, 1.5F, 4)
                            .texOffs(109, 16).addBox(-0.25F, -2, 1.5F, 0.5F, 1, 3)
                    : CubeListBuilder.create()
                            .texOffs(103, 10).addBox(-0.25F, -0.5F, 0, 0.5F, 1, 3.5F)
                            .texOffs(103, 16).addBox(-0.25F, -1.5F, 1.5F, 0.5F, 1, 2.5F);
            body.addOrReplaceChild("crest" + index, spine,
                    PartPose.offsetAndRotation(0, 3.4F, -4.6F + 3.8F * index, -0.22F, 0, 0));
        }
    }

    /** A cap that covers the sheep's head but for the face, with a forelock rolling in over the forehead. */
    private static void addHead(PartDefinition root) {
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 40).addBox(-3.5F, -4.5F, -4, 7, 6.5F, 6.5F)
                .texOffs(106, 26).addBox(-3, -5.6F, -3.5F, 6, 1.5F, 5), HEAD);
        head.addOrReplaceChild("forelock", CubeListBuilder.create()
                .texOffs(50, 40).addBox(-2.5F, -1.4F, -1.6F, 5, 2, 3),
                PartPose.offsetAndRotation(0, -5, -3.4F, 0.1F, 0, 0))
                .addOrReplaceChild("curl", CubeListBuilder.create()
                        .texOffs(66, 40).addBox(-2, -0.7F, -1.4F, 4, 1.5F, 1.5F),
                        PartPose.offsetAndRotation(0.3F, -0.9F, -1.4F, 0.4F, 0, 0.06F))
                .addOrReplaceChild("tip", CubeListBuilder.create()
                        .texOffs(77, 40).addBox(-1.5F, -0.6F, -0.6F, 3, 1, 1),
                        PartPose.offsetAndRotation(0, -0.1F, -1.4F, 0.75F, 0, 0));
        head.addOrReplaceChild("right_ear", CubeListBuilder.create().mirror()
                .texOffs(85, 40).addBox(-2.5F, -1, -0.25F, 2.5F, 2.5F, 0.5F),
                PartPose.offsetAndRotation(-3.3F, -2.4F, -3.2F, 0, EAR_TURN, EAR_LIFT));
        head.addOrReplaceChild("left_ear", CubeListBuilder.create()
                .texOffs(85, 40).addBox(0, -1, -0.25F, 2.5F, 2.5F, 0.5F),
                PartPose.offsetAndRotation(3.3F, -2.4F, -3.2F, 0, -EAR_TURN, -EAR_LIFT));
    }

    /** Lets the ear fins drift in the water. */
    @Override
    public void setupAnim(WaterSheeperEntity mob, float limbSwing, float limbSwingAmount, float age, float headYaw,
            float headPitch) {
        super.setupAnim(mob, limbSwing, limbSwingAmount, age, headYaw, headPitch);
        float lift = EAR_LIFT + 0.12F * Mth.sin(age * 0.09F);
        float turn = EAR_TURN + 0.1F * Mth.sin(age * 0.09F + 1);
        rightEar.zRot = lift;
        leftEar.zRot = -lift;
        rightEar.yRot = turn;
        leftEar.yRot = -turn;
    }
}
