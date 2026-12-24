package de.codemorra.sheeper.registry;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.block.AirVentBlockEntity;
import de.codemorra.sheeper.block.ArenaAltarBlockEntity;
import de.codemorra.sheeper.block.ArenaBarrierBlockEntity;
import de.codemorra.sheeper.block.GeyserBlockEntity;
import de.codemorra.sheeper.block.PortalInscriptionBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Registers block entity types for the Sheeper mod.
 */
public final class ModBlockEntities {
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister
            .create(ForgeRegistries.BLOCK_ENTITY_TYPES, SheeperMod.MODID);

    @SuppressWarnings("DataFlowIssue") // Vanilla passes null as data fixer type for mod block entities.
    public static final RegistryObject<BlockEntityType<ArenaBarrierBlockEntity>> ARENA_BARRIER = BLOCK_ENTITIES
            .register("arena_barrier", () -> BlockEntityType.Builder.of(ArenaBarrierBlockEntity::new,
                    ModBlocks.ARENA_BARRIER.get()).build(null));

    @SuppressWarnings("DataFlowIssue") // Vanilla passes null as data fixer type for mod block entities.
    public static final RegistryObject<BlockEntityType<GeyserBlockEntity>> GEYSER = BLOCK_ENTITIES
            .register("geyser", () -> BlockEntityType.Builder.of(GeyserBlockEntity::new,
                    ModBlocks.GEYSER.get(), ModBlocks.RAINBOW_GEYSER.get()).build(null));

    @SuppressWarnings("DataFlowIssue") // Vanilla passes null as data fixer type for mod block entities.
    public static final RegistryObject<BlockEntityType<AirVentBlockEntity>> AIR_VENT = BLOCK_ENTITIES
            .register("air_vent", () -> BlockEntityType.Builder.of(AirVentBlockEntity::new,
                    ModBlocks.AIR_VENT.get()).build(null));

    @SuppressWarnings("DataFlowIssue") // Vanilla passes null as data fixer type for mod block entities.
    public static final RegistryObject<BlockEntityType<ArenaAltarBlockEntity>> ARENA_ALTAR = BLOCK_ENTITIES
            .register("arena_altar", () -> BlockEntityType.Builder.of(ArenaAltarBlockEntity::new,
                    ModBlocks.ARENA_ALTAR.get()).build(null));

    @SuppressWarnings("DataFlowIssue") // Vanilla passes null as data fixer type for mod block entities.
    public static final RegistryObject<BlockEntityType<PortalInscriptionBlockEntity>> PORTAL_INSCRIPTION = BLOCK_ENTITIES
            .register("portal_inscription", () -> BlockEntityType.Builder.of(PortalInscriptionBlockEntity::new,
                    ModBlocks.PORTAL_INSCRIPTION.get()).build(null));

    private ModBlockEntities() {
    }

    /**
     * Connects block entity registration to the mod lifecycle event bus.
     *
     * @param eventBus the mod event bus
     */
    public static void register(IEventBus eventBus) {
        BLOCK_ENTITIES.register(eventBus);
    }
}
