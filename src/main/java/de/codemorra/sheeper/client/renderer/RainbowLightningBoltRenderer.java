package de.codemorra.sheeper.client.renderer;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import de.codemorra.sheeper.client.LightningArenaWeatherVisuals;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LightningBoltRenderer;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the vanilla lightning bolts in the lightning rainbow arena, its storm stage's strikes on the wall, as jagged
 * bolts from its clouds in a colour of their own; every other bolt keeps the vanilla look.
 */
public final class RainbowLightningBoltRenderer extends LightningBoltRenderer {
    public RainbowLightningBoltRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(LightningBolt bolt, float yaw, float partialTick, PoseStack poses, MultiBufferSource buffers,
            int light) {
        float[][] colors = RainbowLightning.colors(bolt);
        double clouds = colors != null && bolt.level instanceof ClientLevel level
                ? LightningArenaWeatherVisuals.cloudStrikeY(level, bolt.getX(), bolt.getZ())
                : Double.NaN;
        // A bolt without clouds above it, as during a layout change, keeps the vanilla look.
        if (Double.isNaN(clouds) || clouds <= bolt.getY() + 1) {
            super.render(bolt, yaw, partialTick, poses, buffers, light);
            return;
        }
        LightningStrikeRenderer.drawBolt(poses.last().pose(), buffers.getBuffer(RenderType.lightning()),
                bolt.position(), (float) (clouds - bolt.getY()), 1, bolt.seed, List.of(), colors);
    }
}
