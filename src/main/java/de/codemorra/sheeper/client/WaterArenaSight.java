package de.codemorra.sheeper.client;

import javax.annotation.Nullable;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.world.arena.ArenaBiomes;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import com.mojang.blaze3d.shaders.FogShape;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The sight under water in the water arenas of the arena dimension: every player sees equally far from the moment the
 * camera submerges, as vanilla does only after its slow build-up of water vision, and the fog takes the colour that
 * vanilla reaches at full water vision. Blindness and darkness keep their own fog. In the water void the view reaches
 * the render distance under a light haze.
 */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class WaterArenaSight {
    /**
     * How far the fog lets players see under water, in blocks; fixed, so the fight is the same for everyone. A
     * compile-time constant, so common code may use it without loading this client class.
     */
    public static final float SIGHT = 64.0F;
    /** Vanilla's underwater fog starts behind the camera. */
    private static final float FOG_START = -8.0F;
    /**
     * In the water void the view reaches the render distance under a light haze that starts this far away, at most
     * half the render distance, so the whole arena can be overlooked (D177, test value).
     */
    private static final float VOID_HAZE_START = 32.0F;

    private WaterArenaSight() {
    }

    @SubscribeEvent
    public static void applySight(ViewportEvent.RenderFog event) {
        if (!isUnderWaterInArena(event.getCamera())) {
            return;
        }
        float renderDistance = Minecraft.getInstance().gameRenderer.getRenderDistance();
        ClientLevel level = Minecraft.getInstance().level;
        if (level.getBiome(new BlockPos(event.getCamera().getPosition())).is(ArenaBiomes.WATER_VOID)) {
            event.setNearPlaneDistance(Math.min(VOID_HAZE_START, renderDistance / 2));
            event.setFarPlaneDistance(renderDistance);
            event.setFogShape(FogShape.CYLINDER);
            event.setCanceled(true);
            return;
        }
        event.setNearPlaneDistance(FOG_START);
        event.setFarPlaneDistance(Math.min(SIGHT, renderDistance));
        // Like vanilla, a fog reaching past the render distance follows the render distance's cylinder.
        event.setFogShape(SIGHT > renderDistance ? FogShape.CYLINDER : FogShape.SPHERE);
        event.setCanceled(true);
    }

    /**
     * Returns how far players see under water at a position in a water arena: to the render distance in the water void,
     * otherwise the arena's fixed sight.
     *
     * @param level the client level
     * @param pos   a position in the arena
     * @return the sight in blocks
     */
    public static double sightAt(Level level, BlockPos pos) {
        return level.getBiome(pos).is(ArenaBiomes.WATER_VOID)
                ? Minecraft.getInstance().gameRenderer.getRenderDistance()
                : SIGHT;
    }

    /**
     * Lights the fog's colour as vanilla does at full water vision: the biome's water fog colour at its brightest, then
     * darkened as the layout's atmosphere darkens its haze. The rainbow layout's fog runs through the rainbow instead.
     */
    @SubscribeEvent
    public static void applyColor(ViewportEvent.ComputeFogColor event) {
        Camera camera = event.getCamera();
        if (!isUnderWaterInArena(camera)) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        Holder<Biome> biome = level.getBiome(new BlockPos(camera.getPosition()));
        float[] lit = lit(biome.is(ArenaBiomes.WATER_RAINBOW) ? ArenaRainbow.waterFog(level)
                : biome.value().getWaterFogColor());
        if (lit != null) {
            event.setRed(lit[0]);
            event.setGreen(lit[1]);
            event.setBlue(lit[2]);
        }
    }

    /**
     * Returns the water rainbow's fog colour as it is lit under water, for a shader pack's image, whose own water fog
     * keeps the pack's colour; null for a colour without light.
     */
    @Nullable
    static float[] rainbowFogColor(ClientLevel level) {
        return lit(ArenaRainbow.waterFog(level));
    }

    /**
     * Returns an RGB colour lit as the fog's: its brightest channel at the atmosphere's light, never above a colour
     * channel's maximum of 1; null for black.
     */
    @Nullable
    private static float[] lit(int color) {
        float red = (color >> 16 & 255) / 255.0F;
        float green = (color >> 8 & 255) / 255.0F;
        float blue = (color & 255) / 255.0F;
        float brightest = Math.max(red, Math.max(green, blue));
        if (brightest <= 0) {
            return null;
        }
        float light = (float) Math.min(1, ArenaDimensionEffects.fogLight()) / brightest;
        return new float[] { red * light, green * light, blue * light };
    }

    /** Returns whether the camera is in the water of a water arena, without blindness or darkness. */
    private static boolean isUnderWaterInArena(Camera camera) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || camera.getFluidInCamera() != FogType.WATER
                || !SheeperArenas.DIMENSION.equals(level.dimension())) {
            return false;
        }
        if (camera.getEntity() instanceof LivingEntity living
                && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) {
            return false;
        }
        return ArenaBiomes.isWater(level.getBiome(new BlockPos(camera.getPosition())));
    }
}
