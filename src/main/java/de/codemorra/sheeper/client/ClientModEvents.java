package de.codemorra.sheeper.client;

import java.io.IOException;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.particle.BubbleColumnUpParticle;
import net.minecraft.client.particle.BubbleParticle;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraftforge.client.event.RegisterShadersEvent;
import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.registry.ModBlockEntities;
import de.codemorra.sheeper.registry.ModBlocks;
import de.codemorra.sheeper.registry.ModEntities;
import de.codemorra.sheeper.registry.ModMenuTypes;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.client.ConfigScreenHandler;
import de.codemorra.sheeper.client.renderer.ArenaAltarRenderer;
import de.codemorra.sheeper.client.renderer.ArenaBarrierRenderer;
import de.codemorra.sheeper.client.renderer.ElementalSheeperRenderer;
import de.codemorra.sheeper.client.renderer.LeviaramModel;
import de.codemorra.sheeper.client.renderer.LeviaramRenderer;
import de.codemorra.sheeper.client.renderer.LavaProjectileRenderer;
import de.codemorra.sheeper.client.renderer.LavaSheeperRenderer;
import de.codemorra.sheeper.client.renderer.LightningStrikeRenderer;
import de.codemorra.sheeper.client.renderer.RainbowLightningBoltRenderer;
import de.codemorra.sheeper.client.renderer.SheeperRenderer;
import de.codemorra.sheeper.client.renderer.WaterProjectileRenderer;
import de.codemorra.sheeper.client.renderer.WaterSheeperFleeceModel;
import de.codemorra.sheeper.client.renderer.WaterSheeperRenderer;
import de.codemorra.sheeper.client.renderer.WaterShotRenderer;
import de.codemorra.sheeper.client.renderer.PortalInscriptionRenderer;
import de.codemorra.sheeper.client.renderer.PrimedSheeperWoolRenderer;
import de.codemorra.sheeper.client.renderer.layer.PlayerMuttonTintLayer;
import de.codemorra.sheeper.client.particle.ArenaBubbleParticle;
import de.codemorra.sheeper.client.particle.ArenaUnderwaterParticle;
import de.codemorra.sheeper.client.particle.MuttonCloudParticle;
import de.codemorra.sheeper.client.particle.MaelstromWaveParticle;
import de.codemorra.sheeper.client.particle.WaterMineParticle;
import de.codemorra.sheeper.client.particle.WaterMineWaveParticle;
import de.codemorra.sheeper.client.particle.LightningSurfaceSparkParticle;
import de.codemorra.sheeper.client.particle.VoidAshParticle;
import de.codemorra.sheeper.registry.ModParticles;
import de.codemorra.sheeper.util.ResourceLocations;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Client-side event handling for the Sheeper mod.
 */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientModEvents {
    @SubscribeEvent
    public static void registerDimensionEffects(RegisterDimensionSpecialEffectsEvent event) {
        event.register(SheeperArenas.DIMENSION.location(), new ArenaDimensionEffects());
    }

    @SubscribeEvent
    public static void registerBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tintIndex) -> QuicksandScreenOverlay.TINT, ModBlocks.QUICKSAND.get(),
                ModBlocks.QUICKSAND_SLAB.get());
    }

    @SubscribeEvent
    public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tintIndex) -> QuicksandScreenOverlay.TINT, ModBlocks.QUICKSAND.get(),
                ModBlocks.QUICKSAND_SLAB.get());
    }

    /** Opens the client config's own screen from the mod list's config button. */
    public static void registerConfigScreen(FMLJavaModLoadingContext context) {
        context.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> new SheeperConfigScreen(parent)));
    }

    @SubscribeEvent
    public static void setupArenaLookups(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            de.codemorra.sheeper.world.ArenaWeather.setClientLookup(LightningWeatherVisuals::intensity);
            de.codemorra.sheeper.world.LightningArenaBoundaryDrag.setClientLookup(LightningWeatherVisuals::visibleArenas);
            de.codemorra.sheeper.world.LightningArenaWind.setClientLookup(LightningWeatherVisuals::windFields);
            de.codemorra.sheeper.world.LightningTornadoMotion.setClientLookup(LightningTornadoVisuals::activeTornados);
            de.codemorra.sheeper.block.ArenaAltarBlockEntity.setOwnCoreLookup(ArenaAltarClient::ownCore);
            MenuScreens.register(ModMenuTypes.ARENA_ALTAR.get(), ArenaAltarScreen::new);
        });
    }

    /** Registers the arena shaders through the resource-pack reload lifecycle. */
    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceManager(),
                ResourceLocations.create(SheeperMod.MODID, "arena_fog"),
                DefaultVertexFormat.POSITION_TEX), ArenaFogRenderer::setShader);
        event.registerShader(new ShaderInstance(event.getResourceManager(),
                ResourceLocations.create(SheeperMod.MODID, "lightning_scene_depth"),
                DefaultVertexFormat.POSITION_TEX), LightningWorldRender::setCopyDepthShader);
        event.registerShader(new ShaderInstance(event.getResourceManager(),
                ResourceLocations.create(SheeperMod.MODID, "lightning_shelter_glow"),
                DefaultVertexFormat.POSITION_COLOR), LightningWorldRender::setGlowShader);
        event.registerShader(new ShaderInstance(event.getResourceManager(),
                ResourceLocations.create(SheeperMod.MODID, "arena_sky_color"),
                DefaultVertexFormat.POSITION_COLOR), ArenaRainbow::setOverPackColorShader);
        event.registerShader(new ShaderInstance(event.getResourceManager(),
                ResourceLocations.create(SheeperMod.MODID, "arena_sky_tex"),
                DefaultVertexFormat.POSITION_TEX), ArenaRainbow::setOverPackTexShader);
    }

    /** Binds the vapor provider to the shared vanilla smoke sprite animation. */
    @SubscribeEvent
    public static void registerParticleProviders(RegisterParticleProvidersEvent event) {
        event.register(ModParticles.MUTTON_CLOUD.get(), MuttonCloudParticle.Provider::new);
        event.register(ModParticles.ARENA_BUBBLE.get(),
                sprites -> new ArenaBubbleParticle.Provider(sprites, BubbleParticle.Provider::new));
        event.register(ModParticles.ARENA_BUBBLE_COLUMN.get(),
                sprites -> new ArenaBubbleParticle.Provider(sprites, BubbleColumnUpParticle.Provider::new));
        event.register(ModParticles.BUBBLE_FORM.get(),
                sprites -> new ArenaBubbleParticle.Provider(sprites, BubbleParticle.Provider::new));
        event.register(ModParticles.WATER_MINE.get(), WaterMineParticle.Provider::new);
        event.register(ModParticles.WATER_MINE_WAVE.get(), WaterMineWaveParticle.Provider::new);
        event.register(ModParticles.MAELSTROM_WAVE.get(), MaelstromWaveParticle.Provider::new);
        event.register(ModParticles.LIGHTNING_SURFACE_SPARK.get(), LightningSurfaceSparkParticle.Provider::new);
        event.register(ModParticles.VOID_ASH.get(), VoidAshParticle.Provider::new);
        // Replaces vanilla's provider, whose colour is fixed.
        event.register(ParticleTypes.UNDERWATER, ArenaUnderwaterParticle.Provider::new);
    }

    /**
     * Adds the mutton tint to every registered vanilla player skin model,
     * including the regular and slim variants.
     */
    @SubscribeEvent
    public static void addPlayerLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins()) {
            PlayerRenderer renderer = event.getSkin(skin);
            if (renderer != null) {
                renderer.addLayer(new PlayerMuttonTintLayer(renderer));
            }
        }
    }

    /**
     * Registers the screen tint after the world vignette and before HUD content.
     */
    @SubscribeEvent
    public static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.VIGNETTE.id(), "quicksand", QuicksandScreenOverlay::render);
        event.registerAbove(VanillaGuiOverlay.VIGNETTE.id(), "mutton_tint", MuttonScreenOverlay::render);
        event.registerAbove(VanillaGuiOverlay.RECORD_OVERLAY.id(), "portal_inscription",
                PortalInscriptionOverlay::render);
    }

    /**
     * Private constructor to prevent instantiation of this utility class.
     */
    private ClientModEvents() {
    }

    /** Registers the layers of the mod's own entity models. */
    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LeviaramModel.LAYER, LeviaramModel::createBodyLayer);
        event.registerLayerDefinition(LeviaramModel.TAIL_LAYER, LeviaramModel::createTailLayer);
        event.registerLayerDefinition(WaterSheeperFleeceModel.LAYER, WaterSheeperFleeceModel::createLayer);
    }

    /**
     * Registers entity renderers for custom entities.
     * 
     * @param event The event used to register entity renderers
     */
    @SubscribeEvent
    public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.ARENA_BARRIER.get(), ArenaBarrierRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ARENA_ALTAR.get(), ArenaAltarRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PORTAL_INSCRIPTION.get(), PortalInscriptionRenderer::new);
        event.registerEntityRenderer(ModEntities.LAVA_SHEEPER.get(), LavaSheeperRenderer::new);
        event.registerEntityRenderer(ModEntities.WATER_SHEEPER.get(), WaterSheeperRenderer::new);
        event.registerEntityRenderer(ModEntities.WATER_SHOT.get(), WaterShotRenderer::new);
        event.registerEntityRenderer(ModEntities.LAVA_PROJECTILE.get(), LavaProjectileRenderer::new);
        event.registerEntityRenderer(ModEntities.LIGHTNING_SHEEPER.get(), ElementalSheeperRenderer::new);
        event.registerEntityRenderer(ModEntities.LIGHTNING_STRIKE.get(), LightningStrikeRenderer::new);
        event.registerEntityRenderer(EntityType.LIGHTNING_BOLT, RainbowLightningBoltRenderer::new);
        event.registerEntityRenderer(ModEntities.LEVIARAM.get(), LeviaramRenderer::new);
        event.registerEntityRenderer(ModEntities.WATER_PROJECTILE.get(), WaterProjectileRenderer::new);

        event.registerEntityRenderer(
                ModEntities.SHEEPER.get(), SheeperRenderer::new);

        event.registerEntityRenderer(
                ModEntities.PRIMED_SHEEPER_WOOL.get(),
                PrimedSheeperWoolRenderer::new);
    }
}
