package de.codemorra.sheeper.event;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Keeps the arena dimension dry when loading a world with active overworld weather. */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SheeperArenaEvents {
    private SheeperArenaEvents() {
    }

    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof Level level && SheeperArenas.DIMENSION.equals(level.dimension())) {
            // Vanilla prepares the initial weather from the overworld even without skylight.
            level.setRainLevel(0);
            level.setThunderLevel(0);
        }
    }
}
