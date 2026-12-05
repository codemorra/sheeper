package de.codemorra.sheeper.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.codemorra.sheeper.entity.LavaProjectile;
import de.codemorra.sheeper.util.ResourceLocations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;

/** Renders a lava cube and its pulsing glow around the projectile's flight ray. */
public final class LavaProjectileRenderer extends EntityRenderer<LavaProjectile> {
    private static final ResourceLocation LAVA = ResourceLocations.create("minecraft", "block/lava_still");
    private final ModelPart cube;

    public LavaProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("lava", CubeListBuilder.create().texOffs(1, 1)
                .addBox(-2.0F, -2.0F, -2.0F, 4.0F, 4.0F, 4.0F), PartPose.ZERO);
        // The unfolded cube is 16 by 8 texels. Pad it so UVs stay inside the atlas sprite.
        cube = LayerDefinition.create(mesh, 18, 10).bakeRoot();
    }

    @Override
    public void render(LavaProjectile projectile, float yaw, float partialTick, PoseStack poses,
            MultiBufferSource buffers, int light) {
        ResourceLocation atlas = getTextureLocation(projectile);
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(atlas).apply(LAVA);
        // ModelPart sends complete vertices, which lets the sprite remap their UVs.
        cube.render(poses, sprite.wrap(buffers.getBuffer(RenderType.entityCutout(atlas))),
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);

        VertexConsumer glow = sprite.wrap(buffers.getBuffer(RenderType.eyes(atlas)));
        float pulse = 0.8F + 0.2F * Mth.sin((projectile.tickCount + partialTick) * 0.45F);
        renderGlow(poses, glow, 1.18F, 0.65F * pulse);
        renderGlow(poses, glow, 1.38F, 0.28F * pulse);

        super.render(projectile, yaw, partialTick, poses, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(LavaProjectile projectile) {
        return InventoryMenu.BLOCK_ATLAS;
    }

    private void renderGlow(PoseStack poses, VertexConsumer glow, float scale, float intensity) {
        poses.pushPose();
        poses.scale(scale, scale, scale);
        cube.render(poses, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                intensity, intensity * 0.55F, intensity * 0.18F, 0.65F);
        poses.popPose();
    }
}
