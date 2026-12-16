package de.codemorra.sheeper.client.renderer;

import java.util.List;

import javax.annotation.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import de.codemorra.sheeper.client.LightningRodShelterVisuals;
import de.codemorra.sheeper.client.LightningWorldRender;
import de.codemorra.sheeper.entity.LightningStrikeEffect;
import de.codemorra.sheeper.world.LightningRodShelter;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Keeps both ends of a jagged strike anchored to the storm cloud and the impact point. */
public final class LightningStrikeRenderer extends EntityRenderer<LightningStrikeEffect> {
    private static final Vec3 CROSS_X = new Vec3(1, 0, 0);
    private static final Vec3 CROSS_Z = new Vec3(0, 0, 1);

    public LightningStrikeRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(LightningStrikeEffect strike, float yaw, float partialTick, PoseStack poses,
            MultiBufferSource buffers, int light) {
        if (!LightningWorldRender.usesOptiFinePass()) {
            drawStrike(strike, partialTick, poses.last().pose(), buffers.getBuffer(RenderType.lightning()));
        }
    }

    /**
     * Writes the same cloud-to-ground strike into either the entity batch or the
     * late shaderpack pass. The caller translates the pose to the strike origin.
     */
    public static void drawStrike(LightningStrikeEffect strike, float partialTick, Matrix4f matrix,
            VertexConsumer vertices) {
        List<LightningRodShelter> shells = strike.level instanceof ClientLevel level
                ? LightningRodShelterVisuals.visibleShells(level, level.getGameTime() + (double) partialTick)
                : List.of();
        drawBolt(matrix, vertices, strike.position(), strike.getStrikeHeight(), strike.getStrikeWidth(), strike.seed,
                shells, RainbowLightning.colors(strike));
    }

    /**
     * Draws a jagged bolt from the cloud down to its foot, cut off below a visible rod shelter.
     *
     * @param origin the bolt's foot, to which the pose is translated
     * @param height the bolt's height above its foot
     * @param seed the jagged path's seed
     * @param colors the glow's and the core's colour, or null for the lightning's blue
     */
    static void drawBolt(Matrix4f matrix, VertexConsumer vertices, Vec3 origin, float height, float width, long seed,
            List<LightningRodShelter> shells, @Nullable float[][] colors) {
        int segments = Mth.clamp(Mth.ceil(height), 2, 24);
        double spread = Math.min(1.4, height * 0.12) * width;
        Vec3 across = CROSS_X.scale(width);
        Vec3 depth = CROSS_Z.scale(width);
        RandomSource random = RandomSource.create(seed);
        var points = new Vec3[segments + 1];
        points[0] = origin;
        for (int index = 1; index < segments; index++) {
            double fraction = (double) index / segments;
            double offset = Math.sin(fraction * Math.PI) * spread;
            points[index] = origin.add((random.nextDouble() * 2 - 1) * offset, height * fraction,
                    (random.nextDouble() * 2 - 1) * offset);
        }
        points[segments] = origin.add(0, height, 0);
        // Follow the jagged path from the cloud so it cannot reappear below a shelter.
        for (int index = segments; index > 0; index--) {
            Vec3 from = points[index];
            Vec3 to = points[index - 1];
            Vec3 hit = LightningRodShelterVisuals.clipSegment(shells, from, to);
            if (colors == null) {
                LightningTravelArcRenderer.drawSegment(vertices, matrix, hit.subtract(origin), from.subtract(origin),
                        across, depth, 0.9F);
            } else {
                LightningTravelArcRenderer.drawSegment(vertices, matrix, hit.subtract(origin), from.subtract(origin),
                        across, depth, 0.9F, colors[0], colors[1]);
            }
            if (hit != to) {
                break;
            }
        }
    }

    @Override
    public boolean shouldRender(LightningStrikeEffect strike, Frustum frustum, double x, double y, double z) {
        Vec3 bottom = strike.position();
        double width = strike.getStrikeWidth() * 1.7;
        return strike.shouldRender(x, y, z)
                && frustum.isVisible(new AABB(bottom, bottom.add(0, strike.getStrikeHeight(), 0)).inflate(width, 1.7, width));
    }

    @Override
    public ResourceLocation getTextureLocation(LightningStrikeEffect strike) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
