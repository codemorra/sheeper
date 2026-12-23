package de.codemorra.sheeper.client.renderer;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.client.renderer.layer.ElementalFleeceLayer;
import de.codemorra.sheeper.entity.LeviaramEntity;
import de.codemorra.sheeper.entity.LeviaramPart;
import de.codemorra.sheeper.entity.SeveredSegment;
import de.codemorra.sheeper.entity.TailPose;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Draws Leviaram's body at the server's size with luminous spots and a faint water shimmer, its tail hanging from the
 * waist, the water forming in its hand and at its trident, its water beam and orb, the maelstrom's circling, the fade
 * into bubble form and the sinking, dissolving death.
 */
public class LeviaramRenderer extends MobRenderer<LeviaramEntity, LeviaramModel> {
    private static final ResourceLocation TEXTURE = ResourceLocations.create(SheeperMod.MODID,
            "textures/entity/leviaram.png");
    /** Luminous spots on black, added over the body regardless of the light around it. */
    private static final RenderType GLOW = RenderType.eyes(ResourceLocations.create(SheeperMod.MODID,
            "textures/entity/leviaram_glow.png"));
    private static final ResourceLocation WATER = ResourceLocations.create("minecraft", "block/water_flow");
    /** Lets neighbouring tail cubes overlap, so bends show no gaps. */
    private static final double SEGMENT_OVERLAP = 1.3;
    private final ModelPart[] tailSegments;

    public LeviaramRenderer(EntityRendererProvider.Context context) {
        super(context, new LeviaramModel(context.bakeLayer(LeviaramModel.LAYER)), 0.7F);
        tailSegments = LeviaramModel.tailSegments(context.bakeLayer(LeviaramModel.TAIL_LAYER));
        // The water lies over the glow and would hide it if it were drawn first.
        addLayer(new GlowLayer(this));
        addLayer(new WaterSurfaceLayer(this));
    }

    @Override
    public ResourceLocation getTextureLocation(LeviaramEntity boss) {
        return TEXTURE;
    }

    /** Draws the water tube outside the model's rotation and scale transforms. */
    @Override
    public void render(LeviaramEntity boss, float yaw, float partialTick, PoseStack poses, MultiBufferSource buffers,
            int light) {
        if (boss.getBubbleBodyOpacity(partialTick) <= 0) {
            shadowRadius = 0;
            return;
        }
        poses.pushPose();
        poses.translate(0, -boss.getDeathSinkOffset(partialTick), 0);
        Vec3 circling = boss.getMaelstromOffset(partialTick);
        poses.pushPose();
        poses.translate(circling.x, circling.y, circling.z);
        super.render(boss, yaw, partialTick, poses, buffers, light);
        poses.popPose();
        renderTail(boss, partialTick, poses, buffers, light);
        poses.popPose();
        if (boss.isAlive() && !boss.isInvisible()) {
            WaterBeamRenderer.render(boss, poses, buffers, light, partialTick);
            WaterOrbRenderer.render(boss, poses, buffers, light, partialTick);
            renderFormingProjectile(boss, partialTick, poses, buffers, light);
        }
    }

    /** Draws the projectile's cube growing in the left hand while the arm draws back. */
    private static void renderFormingProjectile(LeviaramEntity boss, float partialTick, PoseStack poses,
            MultiBufferSource buffers, int light) {
        float size = boss.getFormedProjectile(partialTick);
        if (size > 0) {
            Vec3 offset = boss.getLeftHand(partialTick).subtract(boss.getPosition(partialTick));
            poses.pushPose();
            poses.translate(offset.x, offset.y, offset.z);
            poses.scale(size, size, size);
            WaterProjectileRenderer.renderCube(poses, buffers, light);
            poses.popPose();
        }
    }

    /**
     * Draws a cube per shown segment and per severed segment still sinking away, then their glow and the
     * water over them; the pose stack stands at the boss's position.
     */
    private void renderTail(LeviaramEntity boss, float partialTick, PoseStack poses, MultiBufferSource buffers,
            int light) {
        List<SegmentCube> cubes = tailCubes(boss, partialTick);
        if (cubes.isEmpty()) {
            return;
        }
        // One render type after the other: fetching another buffer may end the previous one.
        int overlay = getOverlayCoords(boss, 0);
        renderCubes(cubes, false, poses, buffers.getBuffer(model.renderType(TEXTURE)), light, overlay);
        renderCubes(cubes, true, poses, buffers.getBuffer(RenderType.entityTranslucentCull(TEXTURE)), light, overlay);
        float age = boss.tickCount + partialTick;
        VertexConsumer glow = buffers.getBuffer(GLOW);
        for (SegmentCube cube : cubes) {
            float intensity = glowIntensity(age) * cube.opacity();
            cube.push(poses);
            tailSegments[cube.index()].render(poses, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    intensity, intensity, intensity, 1);
            poses.popPose();
        }
        VertexConsumer water = waterSurface(boss, buffers, age);
        for (SegmentCube cube : cubes) {
            cube.push(poses);
            tailSegments[cube.index()].render(poses, water, light, OverlayTexture.NO_OVERLAY, 0.3F, 0.8F, 1.0F,
                    waterOpacity(age) * cube.opacity());
            poses.popPose();
        }
    }

    /** Returns the slowly pulsing brightness of the luminous spots. */
    private static float glowIntensity(float age) {
        return 0.8F + 0.2F * Mth.sin(age * 0.06F);
    }

    /** Returns the opacity of the water over the body, faint enough to leave the scales visible. */
    private static float waterOpacity(float age) {
        return 0.22F + 0.05F * Mth.sin(age * 0.08F);
    }

    private static VertexConsumer waterSurface(LeviaramEntity boss, MultiBufferSource buffers, float age) {
        return ElementalFleeceLayer.blockSurface(buffers, WATER, boss.getSizeMultiplier() * 0.002F,
                age * 0.002F % 1.0F);
    }

    /** Draws the opaque or the fading cubes. */
    private void renderCubes(List<SegmentCube> cubes, boolean fading, PoseStack poses, VertexConsumer vertices,
            int light, int overlay) {
        for (SegmentCube cube : cubes) {
            if (cube.opacity() < 1 == fading) {
                cube.push(poses);
                tailSegments[cube.index()].render(poses, vertices, light, overlay, 1, 1, 1, cube.opacity());
                poses.popPose();
            }
        }
    }

    /** Collects the attached segments, shrinking with a dying boss, and the sinking severed ones. */
    private static List<SegmentCube> tailCubes(LeviaramEntity boss, float partialTick) {
        LeviaramPart[] segments = boss.getTailSegments();
        List<TailPose> poses = boss.getTailPoses(partialTick);
        Vec3 origin = new Vec3(Mth.lerp(partialTick, boss.xo, boss.getX()), Mth.lerp(partialTick, boss.yo, boss.getY()),
                Mth.lerp(partialTick, boss.zo, boss.getZ()));
        float deathScale = boss.getDeathBodyScale(partialTick);
        float size = boss.getSizeMultiplier() * deathScale;
        List<SegmentCube> cubes = new ArrayList<>();
        for (int index = 0; index < poses.size(); index++) {
            LeviaramPart segment = segments[index];
            if (segment.isShown()) {
                TailPose pose = poses.get(index);
                cubes.add(new SegmentCube(index, pose.center().subtract(origin).scale(deathScale), pose,
                        (float) segment.modelWidth() * size, (float) segment.modelDepth() * size,
                        (float) LeviaramPart.modelLength() * size, 0, 1));
            }
        }
        for (SeveredSegment severed : boss.getSinkingSegments()) {
            float age = boss.tickCount - severed.startTick() + partialTick;
            cubes.add(new SegmentCube(severed.index(), severed.centerAt(age).subtract(origin), severed.pose(),
                    severed.width(), severed.depth(), severed.length(), severed.tiltAt(age), severed.opacityAt(age)));
        }
        return cubes;
    }

    /**
     * A tail cube to draw.
     *
     * @param index the segment's place from the waist, which selects its texture
     * @param center its center relative to the boss
     * @param pose gives its direction and width axis
     * @param tilt how far a severed segment has tilted about its width axis, in degrees
     * @param opacity 1 for an opaque cube, less while a severed segment fades out
     */
    private record SegmentCube(int index, Vec3 center, TailPose pose, float width, float depth, float length,
            float tilt, float opacity) {
        /** Pushes a pose that centers the unit cube on the segment, its length along z and its width along x. */
        void push(PoseStack poses) {
            Vec3 direction = pose.direction();
            float yaw = (float) Mth.atan2(direction.x, direction.z);
            Vec3 level = new Vec3(Mth.cos(yaw), 0, -Mth.sin(yaw));
            float roll = (float) Mth.atan2(pose.side().dot(direction.cross(level)), pose.side().dot(level));
            poses.pushPose();
            poses.translate(center.x, center.y, center.z);
            poses.mulPose(Vector3f.YP.rotation(yaw));
            poses.mulPose(Vector3f.XP.rotation((float) -Mth.atan2(direction.y, direction.horizontalDistance())));
            poses.mulPose(Vector3f.ZP.rotation(roll));
            poses.mulPose(Vector3f.XP.rotationDegrees(-tilt));
            poses.scale(width, depth, length * (float) SEGMENT_OVERLAP);
        }
    }

    /** Selects alpha blending for the model while it dissolves or rematerializes. */
    @Override
    protected RenderType getRenderType(LeviaramEntity boss, boolean visible, boolean translucent, boolean glowing) {
        if (visible && model.opacity() < 1) {
            return RenderType.entityTranslucentCull(getTextureLocation(boss));
        }
        return super.getRenderType(boss, visible, translucent, glowing);
    }

    /** Keeps a visible beam and the water orb, whose beams reach all around, drawn while the boss is out of view. */
    @Override
    public boolean shouldRender(LeviaramEntity boss, Frustum frustum, double x, double y, double z) {
        if (boss.isBeamVisible()
                && frustum.isVisible(new AABB(boss.getTridentTip(1), boss.getBeamEnd(1))
                        .inflate(LeviaramEntity.BEAM_RADIUS))) {
            return true;
        }
        return boss.getWaterOrb().isVisible() || super.shouldRender(boss, frustum, x, y, z);
    }

    /** Uses the synchronized scale that also defines the boss's collision bounds. */
    @Override
    protected void scale(LeviaramEntity boss, PoseStack poses, float partialTick) {
        float size = boss.getSizeMultiplier() * boss.getDeathBodyScale(partialTick);
        poses.scale(size, size, size);
        shadowRadius = 0.7F * size * boss.getBubbleBodyOpacity(partialTick);
    }

    /** Spins the complete model without letting head AI counteract the rotation, and tilts it while it dies. */
    @Override
    protected void setupRotations(LeviaramEntity boss, PoseStack poses, float age, float yaw, float partialTick) {
        super.setupRotations(boss, poses, age, yaw, partialTick);
        poses.mulPose(Vector3f.YP.rotationDegrees(boss.getSpinRotation(partialTick)));
        float progress = boss.getDeathAnimationProgress(partialTick);
        float tilt = progress * progress * (3 - 2 * progress);
        poses.mulPose(Vector3f.ZP.rotationDegrees(70 * tilt));
    }

    /** Keeps the body aligned with its custom death effect. */
    @Override
    protected float getFlipDegrees(LeviaramEntity boss) {
        return 0;
    }

    /** The luminous spots of the body, fading with it. */
    private static final class GlowLayer extends RenderLayer<LeviaramEntity, LeviaramModel> {
        private GlowLayer(RenderLayerParent<LeviaramEntity, LeviaramModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack poses, MultiBufferSource buffers, int light, LeviaramEntity boss,
                float limbSwing, float limbSwingAmount, float partialTick, float age, float yaw, float pitch) {
            if (boss.isInvisible()) {
                return;
            }
            float intensity = glowIntensity(age) * getParentModel().opacity();
            getParentModel().root().render(poses, buffers.getBuffer(GLOW), LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, intensity, intensity, intensity, 1);
        }
    }

    /** Flowing water over the body, fading with it. */
    private static final class WaterSurfaceLayer extends RenderLayer<LeviaramEntity, LeviaramModel> {
        private WaterSurfaceLayer(RenderLayerParent<LeviaramEntity, LeviaramModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack poses, MultiBufferSource buffers, int light, LeviaramEntity boss,
                float limbSwing, float limbSwingAmount, float partialTick, float age, float yaw, float pitch) {
            if (boss.isInvisible()) {
                return;
            }
            getParentModel().root().render(poses, waterSurface(boss, buffers, age), light, OverlayTexture.NO_OVERLAY,
                    0.3F, 0.8F, 1.0F, waterOpacity(age) * getParentModel().opacity());
        }
    }
}
