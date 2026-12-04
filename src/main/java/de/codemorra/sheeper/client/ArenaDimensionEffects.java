package de.codemorra.sheeper.client;

import com.mojang.math.Vector3f;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Provides neutral lighting and position-dependent fog for the arena dimension. */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ArenaDimensionEffects extends DimensionSpecialEffects {
    private static final Vector3f WHITE = new Vector3f(1, 1, 1);
    private static final float AMBIENT_LIGHT = 0.28F;

    public ArenaDimensionEffects() {
        super(Float.NaN, false, SkyType.NONE, false, false);
    }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) {
        return color;
    }

    @Override
    public boolean isFoggyAt(int x, int z) {
        return false;
    }

    @Override
    public boolean renderSnowAndRain(ClientLevel level, int ticks, float partialTick, LightTexture lightTexture,
            double cameraX, double cameraY, double cameraZ) {
        return true;
    }

    @Override
    public boolean tickRain(ClientLevel level, int ticks, Camera camera) {
        return true;
    }

    @Override
    public void adjustLightmapColors(ClientLevel level, float partialTick, float skyDarken, float blockLightFlicker,
            float skyLight, int blockLightLevel, int skyLightLevel, Vector3f colors) {
        // Add constant ambient light while retaining vanilla block light and player effects.
        colors.lerp(WHITE, AMBIENT_LIGHT);
    }

    @SubscribeEvent
    public static void applyLocalFog(ViewportEvent.ComputeFogColor event) {
        ClientLevel level = Minecraft.getInstance().level;
        Camera camera = event.getCamera();
        if (level == null || !SheeperArenas.DIMENSION.equals(level.dimension())
                || camera.getFluidInCamera() != FogType.NONE) {
            return;
        }

        Vec3 tint = SheeperArenas.atmosphereAt(new BlockPos(camera.getPosition())).fogTint();
        float brightness = event.getRed() * 0.2126F + event.getGreen() * 0.7152F + event.getBlue() * 0.0722F;
        event.setRed(brightness * (float) tint.x);
        event.setGreen(brightness * (float) tint.y);
        event.setBlue(brightness * (float) tint.z);
    }
}
