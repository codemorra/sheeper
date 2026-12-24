package de.codemorra.sheeper.client.renderer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.client.ArenaEffectColors;
import de.codemorra.sheeper.client.renderer.layer.ElementalFleeceLayer;
import de.codemorra.sheeper.entity.LeviaramEntity;
import de.codemorra.sheeper.entity.LeviaramPart;
import de.codemorra.sheeper.entity.SeveredSegment;
import de.codemorra.sheeper.entity.TailPose;
import de.codemorra.sheeper.util.ResourceLocations;
import de.codemorra.sheeper.world.arena.ArenaLook;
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
 * into bubble form and at its appearance and the sinking, dissolving death.
 */
public class LeviaramRenderer extends MobRenderer<LeviaramEntity, LeviaramModel> {
    private static final Map<ArenaLook, ResourceLocation> TEXTURES = Map.of(
            ArenaLook.NORMAL, texture("leviaram"),
            ArenaLook.VOID, texture("leviaram_void"),
            ArenaLook.RAINBOW, texture("leviaram_rainbow"));
    /** Luminous spots on black, added over the body regardless of the light around it. */
    private static final Map<ArenaLook, RenderType> GLOW = Map.of(
            ArenaLook.NORMAL, RenderType.eyes(texture("leviaram_glow")),
            ArenaLook.VOID, RenderType.eyes(texture("leviaram_void_glow")),
            ArenaLook.RAINBOW, RenderType.eyes(texture("leviaram_rainbow_glow")));
    private static final ResourceLocation WATER = ResourceLocations.create("minecraft", "block/water_flow");
    private static final Vec3 WATER_COLOR = new Vec3(0.3, 0.8, 1);
    private final ModelPart[] tailSegments;
    private final ModelPart[] tailStumps;

    public LeviaramRenderer(EntityRendererProvider.Context context) {
        super(context, new LeviaramModel(context.bakeLayer(LeviaramModel.LAYER)), 0.7F);
        ModelPart tail = context.bakeLayer(LeviaramModel.TAIL_LAYER);
        tailSegments = LeviaramModel.tailSegments(tail);
        tailStumps = LeviaramModel.tailStumps(tail);
        // The water lies over the glow and would hide it if it were drawn first.
        addLayer(new GlowLayer(this));
        addLayer(new WaterSurfaceLayer(this));
    }

    @Override
    public ResourceLocation getTextureLocation(LeviaramEntity boss) {
        return TEXTURES.get(look(boss));
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocations.create(SheeperMod.MODID, "textures/entity/" + name + ".png");
    }

    /** Returns the look of the arena's layout around the boss. */
    static ArenaLook look(LeviaramEntity boss) {
        return ArenaLook.at(boss.level, boss.blockPosition());
    }

    /** Draws the water tube outside the model's rotation and scale transforms. */
    @Override
    public void render(LeviaramEntity boss, float yaw, float partialTick, PoseStack poses, MultiBufferSource buffers,
            int light) {
        if (boss.getBubbleBodyOpacity(partialTick) <= 0) {
            shadowRadius = 0;
            return;
        }
        Vec3 circling = boss.getMaelstromOffset(partialTick);
        poses.pushPose();
        poses.translate(circling.x, circling.y, circling.z);
        super.render(boss, yaw, partialTick, poses, buffers, light);
        poses.popPose();
        renderTail(boss, partialTick, poses, buffers, light);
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
            WaterProjectileRenderer.renderCube(poses, buffers, light, boss.level, boss.blockPosition(),
                    boss.getThrowNumber());
            poses.popPose();
        }
    }

    /**
     * Draws the attached segments with the stump behind them and every severed segment still sinking away, then their
     * glow and the water over them; the pose stack stands at the boss's position.
     */
    private void renderTail(LeviaramEntity boss, float partialTick, PoseStack poses, MultiBufferSource buffers,
            int light) {
        List<TailPiece> pieces = tailPieces(boss, partialTick);
        if (pieces.isEmpty()) {
            return;
        }
        // One render type after the other: fetching another buffer may end the previous one.
        ResourceLocation texture = getTextureLocation(boss);
        int overlay = overlay(boss);
        renderPieces(pieces, false, poses, buffers.getBuffer(model.renderType(texture)), light, overlay);
        renderPieces(pieces, true, poses, buffers.getBuffer(RenderType.entityTranslucentCull(texture)), light,
                overlay);
        float age = boss.tickCount + partialTick;
        VertexConsumer glow = buffers.getBuffer(GLOW.get(look(boss)));
        for (TailPiece piece : pieces) {
            float intensity = glowIntensity(age) * piece.opacity();
            piece.push(poses);
            piece.part().render(poses, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    intensity, intensity, intensity, 1);
            poses.popPose();
        }
        VertexConsumer water = waterSurface(boss, buffers, age);
        Vec3 color = waterColor(boss, partialTick);
        for (TailPiece piece : pieces) {
            piece.push(poses);
            piece.part().render(poses, water, light, OverlayTexture.NO_OVERLAY, (float) color.x, (float) color.y,
                    (float) color.z, waterOpacity(age) * piece.opacity());
            poses.popPose();
        }
    }

    /** Returns the red tint after a hit, which also fades from a dead boss, unlike vanilla's. */
    static int overlay(LeviaramEntity boss) {
        return OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(boss.hurtTime > 0));
    }

    /** Returns the slowly pulsing brightness of the luminous spots. */
    private static float glowIntensity(float age) {
        return 0.8F + 0.2F * Mth.sin(age * 0.06F);
    }

    /** Returns the opacity of the water over the body, faint enough to leave the scales visible. */
    private static float waterOpacity(float age) {
        return 0.22F + 0.05F * Mth.sin(age * 0.08F);
    }

    /** Returns the colour of the water over the body. */
    private static Vec3 waterColor(LeviaramEntity boss, float partialTick) {
        return ArenaEffectColors.at(boss.level, boss.blockPosition(), WATER_COLOR, partialTick).pale();
    }

    private static VertexConsumer waterSurface(LeviaramEntity boss, MultiBufferSource buffers, float age) {
        return ElementalFleeceLayer.blockSurface(buffers, WATER, boss.getSizeMultiplier() * 0.002F,
                age * 0.002F % 1.0F);
    }

    /** Draws the opaque or the fading pieces. */
    private static void renderPieces(List<TailPiece> pieces, boolean fading, PoseStack poses, VertexConsumer vertices,
            int light, int overlay) {
        for (TailPiece piece : pieces) {
            if (piece.opacity() < 1 == fading) {
                piece.push(poses);
                piece.part().render(poses, vertices, light, overlay, 1, 1, 1, piece.opacity());
                poses.popPose();
            }
        }
    }

    /** Collects the attached segments and the stump, dissolving with a dead boss, and the sinking severed ones. */
    private List<TailPiece> tailPieces(LeviaramEntity boss, float partialTick) {
        LeviaramPart[] segments = boss.getTailSegments();
        List<TailPose> poses = boss.getTailPoses(partialTick);
        Vec3 origin = boss.getPosition(partialTick);
        float size = boss.getSizeMultiplier();
        float appearance = boss.getAppearanceOpacity(partialTick);
        int severedFrom = boss.getLastAttachedSegment() + 1;
        List<TailPiece> pieces = new ArrayList<>();
        for (int index = 0; index < poses.size(); index++) {
            // The stump goes with the segment before it; the waist is always there outside the bubble form.
            boolean stump = index == severedFrom
                    && (index == 0 ? !boss.isInBubbleForm() : segments[index - 1].isShown());
            if (stump || segments[index].isShown()) {
                TailPose pose = poses.get(index);
                float opacity = !stump ? boss.getSegmentOpacity(index, partialTick)
                        : index == 0 ? boss.getBellyOpacity(partialTick)
                                : boss.getSegmentOpacity(index - 1, partialTick);
                pieces.add(new TailPiece(stump ? tailStumps[index] : tailSegments[index],
                        pose.center().subtract(origin), pose, size, 0, opacity * appearance));
            }
        }
        for (SeveredSegment severed : boss.getSinkingSegments()) {
            float age = boss.tickCount - severed.startTick() + partialTick;
            pieces.add(new TailPiece(tailSegments[severed.index()], severed.centerAt(age).subtract(origin),
                    severed.pose(), severed.size(), severed.tiltAt(age), severed.opacityAt(age)));
        }
        return pieces;
    }

    /**
     * A part of the tail to draw.
     *
     * @param part the segment or stump
     * @param center the segment's center relative to the boss
     * @param pose gives its direction and width axis
     * @param size its scale
     * @param tilt how far a severed segment has tilted about its width axis, in degrees
     * @param opacity 1 for an opaque piece, less while a severed segment fades out
     */
    private record TailPiece(ModelPart part, Vec3 center, TailPose pose, float size, float tilt, float opacity) {
        /** Pushes a pose that centers the part on the segment, its length along z and its width along x. */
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
            poses.scale(size, size, size);
        }
    }

    /** Selects alpha blending for the model while it dissolves or rematerializes. */
    @Override
    protected RenderType getRenderType(LeviaramEntity boss, boolean visible, boolean translucent, boolean glowing) {
        if (visible && model.isTranslucent()) {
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
        float size = boss.getSizeMultiplier();
        poses.scale(size, size, size);
        shadowRadius = 0.7F * size * boss.getBubbleBodyOpacity(partialTick) * boss.getChestOpacity(partialTick);
    }

    /** Spins the complete model without letting head AI counteract the rotation. */
    @Override
    protected void setupRotations(LeviaramEntity boss, PoseStack poses, float age, float yaw, float partialTick) {
        super.setupRotations(boss, poses, age, yaw, partialTick);
        poses.mulPose(Vector3f.YP.rotationDegrees(boss.getSpinRotation(partialTick)));
    }

    /** Keeps the dead body in its own pose. */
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
            VertexConsumer glow = buffers.getBuffer(GLOW.get(look(boss)));
            getParentModel().renderPieces(opacity -> {
                float intensity = glowIntensity(age) * opacity;
                getParentModel().root().render(poses, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                        intensity, intensity, intensity, 1);
            });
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
            VertexConsumer water = waterSurface(boss, buffers, age);
            Vec3 color = waterColor(boss, partialTick);
            getParentModel().renderPieces(opacity -> getParentModel().root().render(poses, water, light,
                    OverlayTexture.NO_OVERLAY, (float) color.x, (float) color.y, (float) color.z,
                    waterOpacity(age) * opacity));
        }
    }
}
