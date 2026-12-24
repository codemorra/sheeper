package de.codemorra.sheeper.client.renderer;

import java.util.EnumMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.block.PortalInscriptionBlock;
import de.codemorra.sheeper.block.PortalInscriptionBlockEntity;
import de.codemorra.sheeper.client.ArenaEffectColors;
import de.codemorra.sheeper.client.PortalInscriptionReading;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the glowing signs of a portal inscription over its stone, in the colour of the arena's layout. They pulse
 * faintly and light up while the player reads them.
 */
public final class PortalInscriptionRenderer implements BlockEntityRenderer<PortalInscriptionBlockEntity> {
    /** The signs' colour outside the void and rainbow layouts. */
    public static final Vec3 COLOR = new Vec3(0.27, 0.92, 0.84);
    // Test values: the bounds of the signs' opacity, which pulses while the player does not read them, and
    // the ticks that a pulse takes.
    private static final float MIN_FAINT = 0.3F;
    private static final float MAX_FAINT = 0.5F;
    private static final int PULSE = 80;
    /** Keeps the signs from flickering with the stone below them, in blocks. */
    private static final float GAP = 0.004F;
    private static final float FACE = 1 - PortalInscriptionBlock.THICKNESS / 16F - GAP;
    /** Squares per side of a part; each corner has its own colour in the rainbow layout. */
    private static final int SQUARES = 4;
    /** Turns of the rainbow across the whole tablet, from corner to corner. */
    private static final double RAINBOW_TURNS = 1;

    private final Map<PortalInscriptionBlock.Style, RenderType> signs = new EnumMap<>(
            PortalInscriptionBlock.Style.class);

    public PortalInscriptionRenderer(BlockEntityRendererProvider.Context context) {
        for (var style : PortalInscriptionBlock.Style.values()) {
            signs.put(style, RenderType.entityTranslucentEmissive(ResourceLocations.create(SheeperMod.MODID,
                    "textures/entity/portal_inscription_signs_" + style.getSerializedName() + ".png")));
        }
    }

    @Override
    public void render(PortalInscriptionBlockEntity inscription, float partialTick, PoseStack poses,
            MultiBufferSource buffers, int light, int overlay) {
        BlockState state = inscription.getBlockState();
        var part = state.getValue(PortalInscriptionBlock.PART);
        ArenaEffectColors colors = ArenaEffectColors.at(inscription.getLevel(), inscription.getBlockPos(), COLOR,
                partialTick);
        float pulse = (inscription.getLevel().getGameTime() % PULSE + partialTick) / PULSE;
        float faint = Mth.lerp((1 - Mth.cos(pulse * Mth.TWO_PI)) / 2, MIN_FAINT, MAX_FAINT);
        float opacity = Mth.lerp(PortalInscriptionReading.glow(inscription.getBlockPos(), partialTick), faint, 1);
        VertexConsumer buffer = buffers.getBuffer(signs.get(state.getValue(PortalInscriptionBlock.STYLE)));
        poses.pushPose();
        // Like the models, the signs are laid out for a tablet that faces north.
        poses.translate(0.5, 0, 0.5);
        poses.mulPose(Vector3f.YP.rotationDegrees(180 - state.getValue(PortalInscriptionBlock.FACING).toYRot()));
        poses.translate(-0.5, 0, -0.5);
        for (int column = 0; column < SQUARES; column++) {
            for (int row = 0; row < SQUARES; row++) {
                corner(buffer, poses.last(), part, colors, opacity, column, row);
                corner(buffer, poses.last(), part, colors, opacity, column, row + 1);
                corner(buffer, poses.last(), part, colors, opacity, column + 1, row + 1);
                corner(buffer, poses.last(), part, colors, opacity, column + 1, row);
            }
        }
        poses.popPose();
    }

    /** Adds the corner of a square, counted from the part's upper left as its readers see it. */
    private static void corner(VertexConsumer buffer, PoseStack.Pose pose, PortalInscriptionBlock.Part part,
            ArenaEffectColors colors, float opacity, int column, int row) {
        float right = (float) column / SQUARES;
        float down = (float) row / SQUARES;
        float u = ((part.isRight() ? 1 : 0) + right) / 2;
        float v = ((part.isUpper() ? 0 : 1) + down) / 2;
        Vec3 color = colors.flowing((u + v) / 2 * RAINBOW_TURNS);
        buffer.vertex(pose.pose(), 1 - right, 1 - down, FACE)
                .color((float) color.x, (float) color.y, (float) color.z, opacity)
                .uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(), 0, 0, -1).endVertex();
    }
}
