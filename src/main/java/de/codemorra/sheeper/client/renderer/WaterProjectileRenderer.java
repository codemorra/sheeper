package de.codemorra.sheeper.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import de.codemorra.sheeper.client.ArenaEffectColors;
import de.codemorra.sheeper.entity.WaterProjectile;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Small translucent water cube using the animated resource-pack water sprite.
 */
public class WaterProjectileRenderer extends EntityRenderer<WaterProjectile> {
    private static final ResourceLocation WATER = ResourceLocations.create("minecraft",
            "block/water_still");
    private static final Vec3 COLOR = new Vec3(0.3, 0.8, 1);
    private static final ModelPart CUBE = createCube();

    public WaterProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    private static ModelPart createCube() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("water", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-2.0F, -2.0F, -2.0F, 4.0F, 4.0F, 4.0F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 16, 16).bakeRoot();
    }

    /**
     * Draws the projectile's water cube, also for water still held by its thrower.
     *
     * @param poses pose stack standing at the cube's center
     * @param buffers shared render buffers
     * @param light packed light of the cube
     * @param level the client's level
     * @param pos the cube's position, whose layout colours it
     * @param number the throw's number, which gives it its own colour in the rainbow layout
     */
    static void renderCube(PoseStack poses, MultiBufferSource buffers, int light, Level level, BlockPos pos,
            int number) {
        Vec3 color = ArenaEffectColors.at(level, pos, COLOR, 0).single(number);
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(WATER);
        CUBE.render(poses,
                sprite.wrap(buffers.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS))),
                light, OverlayTexture.NO_OVERLAY, (float) color.x, (float) color.y, (float) color.z, 0.85F);
    }

    @Override
    public void render(WaterProjectile projectile, float yaw, float partialTick, PoseStack poses,
            MultiBufferSource buffers, int light) {
        poses.pushPose();
        poses.translate(0.0D, projectile.getBbHeight() / 2.0D, 0.0D);
        renderCube(poses, buffers, light, projectile.level, projectile.blockPosition(), projectile.getNumber());
        poses.popPose();
        super.render(projectile, yaw, partialTick, poses, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(WaterProjectile projectile) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
