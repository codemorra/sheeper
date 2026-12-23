package de.codemorra.sheeper.client.renderer;

import java.util.function.DoubleFunction;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.codemorra.sheeper.client.ArenaEffectColors;
import de.codemorra.sheeper.entity.LeviaramEntity;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;

/**
 * Animated water tube with an opaque-looking core and a gently rippling outer
 * surface, and the water ball at the trident's tip that warns of it and stays as its source. The water orb is drawn
 * from the same shapes, see {@link WaterOrbRenderer}.
 */
final class WaterBeamRenderer {
    private static final ResourceLocation WATER = ResourceLocations.create("minecraft",
            "block/water_flow");

    private static final Vec3 COLOR = new Vec3(0.3, 0.75, 1);
    /** Blocks of the beam covered by one whole rainbow. */
    private static final double RAINBOW_LENGTH = 10;
    /** Radius of the fully grown ball, slightly wider than the tube. */
    private static final double BALL_RADIUS = 0.3D;
    private static final int BALL_RINGS = 6;
    private static final int BALL_SIDES = 10;

    private WaterBeamRenderer() {
    }

    /**
     * Renders in entity-local world axes after the boss's model restores its pose, from the drawn trident's tip.
     * Repeated short texture sections avoid stretching one water sprite over the
     * full range; the tube ends where the server has clipped the beam.
     *
     * @param boss        owner supplying the trident's tip and the synchronized end
     * @param poses       entity-local pose stack
     * @param buffers     shared render buffers
     * @param light       world lighting at the boss
     * @param partialTick interpolation fraction
     */
    static void render(LeviaramEntity boss, PoseStack poses, MultiBufferSource buffers, int light,
            float partialTick) {
        Vec3 tip = boss.getTridentTip(partialTick);
        renderBall(boss, tip, poses, buffers, light, partialTick);
        if (!boss.isBeamVisible()) {
            return;
        }
        Vec3 offset = boss.getBeamEnd(partialTick).subtract(tip);
        if (offset.length() < 1.0E-4D) {
            return;
        }
        poses.pushPose();
        Vec3 origin = tip.subtract(boss.getPosition(partialTick));
        poses.translate(origin.x, origin.y, origin.z);
        float time = boss.tickCount + partialTick;
        ArenaEffectColors colors = colors(boss, partialTick);
        DoubleFunction<Vec3> color = distance -> colors.flowing(distance / RAINBOW_LENGTH);
        drawTube(poses, buffers, Vec3.ZERO, offset, 0.15D, 1.0D, 0, time, color, 0.98F, light);
        drawTube(poses, buffers, Vec3.ZERO, offset, 0.22D, 1.0D, 0.02D, time, color, 0.8F, light);
        poses.popPose();
    }

    /** Returns the colours of the boss's beams and water balls. */
    static ArenaEffectColors colors(LeviaramEntity boss, float partialTick) {
        return ArenaEffectColors.at(boss.level, boss.blockPosition(), COLOR, partialTick);
    }

    /** Draws the slowly turning ball, which grows with the beam's charge. */
    private static void renderBall(LeviaramEntity boss, Vec3 tip, PoseStack poses, MultiBufferSource buffers,
            int light, float partialTick) {
        double radius = BALL_RADIUS * boss.getBeamCharge(partialTick);
        if (radius <= 0) {
            return;
        }
        Vec3 origin = tip.subtract(boss.getPosition(partialTick));
        poses.pushPose();
        poses.translate(origin.x, origin.y, origin.z);
        ArenaEffectColors colors = colors(boss, partialTick);
        drawBall(poses, buffers, radius, BALL_RINGS, BALL_SIDES, (boss.tickCount + partialTick) * 0.1D,
                down -> colors.flowing(down / 2), 0.95F, light);
        poses.popPose();
    }

    /**
     * Draws one layer of a water tube.
     *
     * @param poses pose stack in world axes
     * @param buffers shared render buffers
     * @param from the tube's start
     * @param to its end
     * @param radius its radius in blocks
     * @param section length covered by one repetition of the water texture
     * @param ripple how far the surface moves in and out; 0 keeps it smooth
     * @param time animation time in ticks
     * @param color the colour at a distance in blocks from the start
     * @param alpha opacity
     * @param light packed light
     */
    static void drawTube(PoseStack poses, MultiBufferSource buffers, Vec3 from, Vec3 to, double radius,
            double section, double ripple, float time, DoubleFunction<Vec3> color, float alpha, int light) {
        double length = to.distanceTo(from);
        Vec3 direction = to.subtract(from).normalize();
        Vec3 reference = Math.abs(direction.y) > 0.99D ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 side = direction.cross(reference).normalize();
        Vec3 up = direction.cross(side).normalize();
        TextureAtlasSprite sprite = waterSprite();
        VertexConsumer vertices = waterVertices(buffers);
        for (double start = 0; start < length; start += section) {
            Vec3 near = from.add(direction.scale(start));
            double end = Math.min(length, start + section);
            Vec3 far = from.add(direction.scale(end));
            Vec3 nearColor = color.apply(start);
            Vec3 farColor = color.apply(end);
            double width = radius + ripple * Math.sin(time * 0.6D - start * 2);
            for (int face = 0; face < 8; face++) {
                double angle = face * Math.PI / 4;
                double nextAngle = (face + 1) * Math.PI / 4;
                Vec3 first = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
                Vec3 second = side.scale(Math.cos(nextAngle)).add(up.scale(Math.sin(nextAngle)));
                Vec3 normal = first.add(second).normalize();
                Vec3 a = first.scale(width);
                Vec3 b = second.scale(width);
                vertex(vertices, poses.last(), a.add(near), normal, sprite.getU0(), sprite.getV0(), nearColor, alpha,
                        light);
                vertex(vertices, poses.last(), a.add(far), normal, sprite.getU0(), sprite.getV1(), farColor, alpha,
                        light);
                vertex(vertices, poses.last(), b.add(far), normal, sprite.getU1(), sprite.getV1(), farColor, alpha,
                        light);
                vertex(vertices, poses.last(), b.add(near), normal, sprite.getU1(), sprite.getV0(), nearColor, alpha,
                        light);
            }
        }
    }

    /**
     * Draws a water ball around the pose stack's origin.
     *
     * @param poses pose stack in world axes
     * @param buffers shared render buffers
     * @param radius its radius in blocks
     * @param rings number of rows between the poles
     * @param sides number of faces around
     * @param turn its rotation about the vertical axis in radians
     * @param color the colour at a share of the way from the upper to the lower pole
     * @param alpha opacity
     * @param light packed light
     */
    static void drawBall(PoseStack poses, MultiBufferSource buffers, double radius, int rings, int sides,
            double turn, DoubleFunction<Vec3> color, float alpha, int light) {
        TextureAtlasSprite sprite = waterSprite();
        VertexConsumer vertices = waterVertices(buffers);
        for (int ring = 0; ring < rings; ring++) {
            double top = (double) ring / rings;
            double bottom = (double) (ring + 1) / rings;
            Vec3 topColor = color.apply(top);
            Vec3 bottomColor = color.apply(bottom);
            for (int side = 0; side < sides; side++) {
                double left = (double) side / sides;
                double right = (double) (side + 1) / sides;
                ballVertex(vertices, poses.last(), sprite, radius, turn, top, left, topColor, alpha, light);
                ballVertex(vertices, poses.last(), sprite, radius, turn, bottom, left, bottomColor, alpha, light);
                ballVertex(vertices, poses.last(), sprite, radius, turn, bottom, right, bottomColor, alpha, light);
                ballVertex(vertices, poses.last(), sprite, radius, turn, top, right, topColor, alpha, light);
            }
        }
    }

    private static TextureAtlasSprite waterSprite() {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(WATER);
    }

    private static VertexConsumer waterVertices(MultiBufferSource buffers) {
        return buffers.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
    }

    /** Adds the vertex at a share of the way from pole to pole and of the way around. */
    private static void ballVertex(VertexConsumer vertices, PoseStack.Pose pose, TextureAtlasSprite sprite,
            double radius, double turn, double down, double around, Vec3 color, float alpha, int light) {
        double height = Math.PI * down;
        double angle = turn + 2 * Math.PI * around;
        Vec3 normal = new Vec3(Math.sin(height) * Math.cos(angle), Math.cos(height),
                Math.sin(height) * Math.sin(angle));
        vertex(vertices, pose, normal.scale(radius), normal, sprite.getU(16.0D * around), sprite.getV(16.0D * down),
                color, alpha, light);
    }

    private static void vertex(VertexConsumer vertices, PoseStack.Pose pose, Vec3 point, Vec3 normal,
            float u, float v, Vec3 color, float alpha, int light) {
        vertices.vertex(pose.pose(), (float) point.x, (float) point.y, (float) point.z)
                .color((float) color.x, (float) color.y, (float) color.z, alpha)
                .uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(pose.normal(), (float) normal.x, (float) normal.y, (float) normal.z).endVertex();
    }
}
