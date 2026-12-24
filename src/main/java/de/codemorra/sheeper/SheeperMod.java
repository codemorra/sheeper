package de.codemorra.sheeper;

import de.codemorra.sheeper.registry.ModEntities;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import de.codemorra.sheeper.entity.ElementalBossEntity;
import de.codemorra.sheeper.entity.ElementalSheeperEntity;
import de.codemorra.sheeper.entity.LavaSheeperEntity;
import de.codemorra.sheeper.entity.WaterSheeperEntity;
import de.codemorra.sheeper.registry.ModItems;
import de.codemorra.sheeper.registry.ModBlocks;
import de.codemorra.sheeper.registry.ModBlockEntities;
import de.codemorra.sheeper.registry.ModMenuTypes;
import de.codemorra.sheeper.config.SheeperConfig;
import de.codemorra.sheeper.config.ArenaConfig;
import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.config.LightningSheeperConfig;
import de.codemorra.sheeper.config.WaterSheeperConfig;
import de.codemorra.sheeper.config.SheeperClientConfig;
import de.codemorra.sheeper.network.ModNetwork;
import de.codemorra.sheeper.registry.ModParticles;
import de.codemorra.sheeper.registry.ModSounds;
import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import org.slf4j.Logger;

/**
 * Main class for the Sheeper mod.
 * Handles the registration of entities, blocks, items, and configuration.
 */
@Mod(SheeperMod.MODID)
public class SheeperMod {
    public static final String MODID = "sheeper";

    public static final Logger LOGGER = LogUtils.getLogger();

    /**
     * Registers network packets, entities, blocks, items, particles, sounds, and
     * gameplay/client configuration.
     * 
     * @param context The mod loading context used to register entities, blocks,
     *                items, and
     *                configuration
     */
    public SheeperMod(FMLJavaModLoadingContext context) {
        ModNetwork.register();
        ModEntities.register(context.getModEventBus());
        ModBlocks.register(context.getModEventBus());
        ModBlockEntities.register(context.getModEventBus());
        ModMenuTypes.register(context.getModEventBus());
        ModItems.register(context.getModEventBus());
        ModParticles.register(context.getModEventBus());
        ModSounds.register(context.getModEventBus());
        context.getModEventBus().addListener(this::registerEntityAttributes);
        context.getModEventBus().addListener(this::commonSetup);
        context.registerConfig(ModConfig.Type.SERVER, SheeperConfig.SPEC, SheeperConfig.FILE_NAME);
        context.registerConfig(ModConfig.Type.SERVER, ArenaConfig.SPEC, ArenaConfig.FILE_NAME);
        context.registerConfig(ModConfig.Type.SERVER, LavaSheeperConfig.SPEC, LavaSheeperConfig.FILE_NAME);
        context.registerConfig(ModConfig.Type.SERVER, WaterSheeperConfig.SPEC, WaterSheeperConfig.FILE_NAME);
        context.registerConfig(ModConfig.Type.SERVER, LightningSheeperConfig.SPEC, LightningSheeperConfig.FILE_NAME);
        context.registerConfig(ModConfig.Type.CLIENT, SheeperClientConfig.SPEC);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            de.codemorra.sheeper.client.ClientModEvents.registerConfigScreen(context);
        }
        LOGGER.info("SheeperMod initialized");
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            de.codemorra.sheeper.world.ArenaWeather.enable();
        });
    }

    /**
     * Registers the entity attributes for custom entities.
     * 
     * @param event The entity attribute creation event used to register attributes
     */
    private void registerEntityAttributes(EntityAttributeCreationEvent event) {
        // World configs load later. Each boss applies its configured health when created on the server.
        event.put(ModEntities.SHEEPER.get(), Sheep.createAttributes().build());
        event.put(ModEntities.LAVA_SHEEPER.get(), LavaSheeperEntity.createAttributes().build());
        event.put(ModEntities.WATER_SHEEPER.get(), WaterSheeperEntity.createAttributes().build());
        event.put(ModEntities.LIGHTNING_SHEEPER.get(), ElementalSheeperEntity.createBossAttributes().build());
        event.put(ModEntities.LEVIARAM.get(), ElementalBossEntity.createBossAttributes().build());
    }
}
