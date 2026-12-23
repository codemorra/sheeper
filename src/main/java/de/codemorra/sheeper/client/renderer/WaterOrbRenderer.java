package de.codemorra.sheeper.client.renderer;

import java.util.List;
import java.util.function.DoubleFunction;

import com.mojang.blaze3d.vertex.PoseStack;
import de.codemorra.sheeper.client.ArenaEffectColors;
import de.codemorra.sheeper.entity.LeviaramEntity;
import de.codemorra.sheeper.entity.WaterOrbDisplay;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;

/** Draws the water orb above the raised trident and its beams, as thick as the server's hits reach. */
final class WaterOrbRenderer {
    private static final int RINGS = 12;
    private static final int SIDES = 18;
    /** Share of the outer radius taken by the denser core of orb and beams. */
    private static final double CORE = 0.6D;

    private WaterOrbRenderer() {
    }

    /**
     * @param boss        owner of the orb; nothing is drawn without one
     * @param poses       entity-local pose stack in world axes
     * @param buffers     shared render buffers
     * @param light       world lighting at the boss
     * @param partialTick interpolation fraction
     */
    static void render(LeviaramEntity boss, PoseStack poses, MultiBufferSource buffers, int light,
            float partialTick) {
        WaterOrbDisplay orb = boss.getWaterOrb();
        if (!orb.isVisible()) {
            return;
        }
        float time = boss.tickCount + partialTick;
        double radius = orb.getRadius(partialTick) * (1 + 0.03D * Math.sin(time * 0.3D));
        double beamRadius = orb.getBeamRadius();
        Vec3 origin = orb.getCenter(partialTick).subtract(boss.getPosition(partialTick));
        ArenaEffectColors colors = WaterBeamRenderer.colors(boss, partialTick);
        poses.pushPose();
        poses.translate(origin.x, origin.y, origin.z);
        WaterBeamRenderer.drawBall(poses, buffers, radius * CORE, RINGS, SIDES, time * 0.08D, colors::flowing, 0.9F,
                light);
        List<Vec3> beams = orb.getBeams(partialTick);
        for (int index = 0; index < beams.size(); index++) {
            Vec3 beam = beams.get(index);
            double length = beam.length();
            if (length <= radius * CORE) {
                continue;
            }
            Vec3 color = colors.single(index);
            DoubleFunction<Vec3> evenly = distance -> color;
            Vec3 start = beam.scale(radius * CORE / length);
            WaterBeamRenderer.drawTube(poses, buffers, start, beam, beamRadius * CORE, 2.5D, 0, time, evenly, 0.85F,
                    light);
            WaterBeamRenderer.drawTube(poses, buffers, start, beam, beamRadius, 2.5D, beamRadius * 0.05D, time, evenly,
                    0.5F, light);
        }
        WaterBeamRenderer.drawBall(poses, buffers, radius, RINGS, SIDES, -time * 0.05D, colors::flowing, 0.6F, light);
        poses.popPose();
    }
}
