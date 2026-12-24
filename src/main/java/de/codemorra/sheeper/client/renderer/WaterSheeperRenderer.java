package de.codemorra.sheeper.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.client.ArenaEffectColors;
import de.codemorra.sheeper.client.renderer.layer.ElementalFleeceLayer;
import de.codemorra.sheeper.entity.WaterSheeperEntity;
import de.codemorra.sheeper.util.ResourceLocations;
import de.codemorra.sheeper.world.arena.ArenaLook;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Renders a tinted vanilla sheep in its own wool with luminous spots, over which a faint film of water flows. The
 * colours follow the layout of the arena around it.
 */
public final class WaterSheeperRenderer extends MobRenderer<WaterSheeperEntity, QuadrupedModel<WaterSheeperEntity>> {
    /** The sheep under the wool, which shows in face and legs, keeps the texture of vanilla or the resource pack. */
    private static final ResourceLocation BODY = ResourceLocations.create("minecraft", "textures/entity/sheep/sheep.png");
    private static final Map<ArenaLook, ResourceLocation> FLEECES = Map.of(
            ArenaLook.NORMAL, texture("water_sheeper"),
            ArenaLook.VOID, texture("water_sheeper_void"),
            ArenaLook.RAINBOW, texture("water_sheeper_rainbow"));
    /** Luminous spots on black, added over the wool regardless of the light around it. */
    private static final Map<ArenaLook, RenderType> GLOW = Map.of(
            ArenaLook.NORMAL, RenderType.eyes(texture("water_sheeper_glow")),
            ArenaLook.VOID, RenderType.eyes(texture("water_sheeper_void_glow")),
            ArenaLook.RAINBOW, RenderType.eyes(texture("water_sheeper_rainbow_glow")));
    private static final ResourceLocation WATER = ResourceLocations.create("minecraft", "block/water_flow");

    /** Tints of the sheep's skin; the face keeps most of its texture. */
    private static final Map<ArenaLook, float[]> HEAD_COLORS = Map.of(
            ArenaLook.NORMAL, new float[] {0.86F, 0.94F, 1.0F},
            ArenaLook.VOID, new float[] {0.93F, 0.86F, 1.0F},
            ArenaLook.RAINBOW, new float[] {1.0F, 1.0F, 1.0F});
    private static final Map<ArenaLook, float[]> SKIN_COLORS = Map.of(
            ArenaLook.NORMAL, new float[] {0.42F, 0.6F, 0.74F},
            ArenaLook.VOID, new float[] {0.44F, 0.4F, 0.74F},
            ArenaLook.RAINBOW, new float[] {0.86F, 0.8F, 1.0F});
    private static final Vec3 WATER_COLOR = new Vec3(0.3, 0.8, 1);

    public WaterSheeperRenderer(EntityRendererProvider.Context context) {
        super(context, new BodyModel(context.bakeLayer(ModelLayers.SHEEP)), 0.7F);
        addLayer(new WaterFleeceLayer(context.bakeLayer(WaterSheeperFleeceModel.LAYER)));
    }

    @Override
    public ResourceLocation getTextureLocation(WaterSheeperEntity mob) {
        return BODY;
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocations.create(SheeperMod.MODID, "textures/entity/" + name + ".png");
    }

    /** Returns the look of the arena's layout around the mob. */
    private static ArenaLook look(WaterSheeperEntity mob) {
        return ArenaLook.at(mob.level, mob.blockPosition());
    }

    /** The sheep under the wool, tinted by the layout around the mob. */
    private static final class BodyModel extends TintedSheepModel<WaterSheeperEntity> {
        private ArenaLook look = ArenaLook.NORMAL;

        private BodyModel(ModelPart root) {
            super(root);
        }

        @Override
        public void prepareMobModel(WaterSheeperEntity mob, float limbSwing, float limbSwingAmount,
                float partialTick) {
            super.prepareMobModel(mob, limbSwing, limbSwingAmount, partialTick);
            look = look(mob);
        }

        @Override
        public void renderToBuffer(PoseStack poses, VertexConsumer vertices, int light, int overlay,
                float red, float green, float blue, float alpha) {
            float[] skin = scaled(SKIN_COLORS.get(look), red, green, blue, alpha);
            renderParts(poses, vertices, light, overlay, scaled(HEAD_COLORS.get(look), red, green, blue, alpha),
                    skin, skin);
        }

        private static float[] scaled(float[] tint, float red, float green, float blue, float alpha) {
            return new float[] {tint[0] * red, tint[1] * green, tint[2] * blue, alpha};
        }
    }

    private final class WaterFleeceLayer extends RenderLayer<WaterSheeperEntity, QuadrupedModel<WaterSheeperEntity>> {
        private final WaterSheeperFleeceModel fleece;

        private WaterFleeceLayer(ModelPart root) {
            super(WaterSheeperRenderer.this);
            fleece = new WaterSheeperFleeceModel(root);
        }

        @Override
        public void render(PoseStack poses, MultiBufferSource buffers, int light, WaterSheeperEntity mob,
                float limbSwing, float limbSwingAmount, float partialTick, float age, float yaw, float pitch) {
            ArenaLook look = look(mob);
            ResourceLocation fleeceTexture = FLEECES.get(look);
            boolean invisible = mob.isInvisible();
            if (invisible && !Minecraft.getInstance().shouldEntityAppearGlowing(mob)) {
                return;
            }
            getParentModel().copyPropertiesTo(fleece);
            fleece.prepareMobModel(mob, limbSwing, limbSwingAmount, partialTick);
            fleece.setupAnim(mob, limbSwing, limbSwingAmount, age, yaw, pitch);
            if (invisible) {
                fleece.renderToBuffer(poses, buffers.getBuffer(RenderType.outline(fleeceTexture)), light,
                        OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
                return;
            }
            fleece.renderToBuffer(poses, buffers.getBuffer(RenderType.entityCutoutNoCull(fleeceTexture)), light,
                    LivingEntityRenderer.getOverlayCoords(mob, 0.0F),
                    1.0F, 1.0F, 1.0F, 1.0F);

            float glow = 0.8F + 0.2F * Mth.sin(age * 0.06F);
            fleece.renderToBuffer(poses, buffers.getBuffer(GLOW.get(look)), LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, glow, glow, glow, 1.0F);

            Vec3 water = ArenaEffectColors.at(mob.level, mob.blockPosition(), WATER_COLOR, partialTick).pale();
            // Faint enough to leave the curls visible.
            float waterOpacity = 0.22F + 0.05F * Mth.sin(age * 0.08F);
            fleece.renderToBuffer(poses,
                    ElementalFleeceLayer.blockSurface(buffers, WATER, 0.002F, age * 0.002F % 1.0F),
                    light, OverlayTexture.NO_OVERLAY,
                    (float) water.x, (float) water.y, (float) water.z, waterOpacity);
        }
    }
}
