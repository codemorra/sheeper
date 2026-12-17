package de.codemorra.sheeper.client;

import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.util.OptionalLong;

import javax.annotation.Nullable;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.world.arena.ArenaBiomes;
import de.codemorra.sheeper.world.arena.ArenaBoundary;
import de.codemorra.sheeper.world.arena.ArenaConfinement;
import de.codemorra.sheeper.world.arena.LightningArenaVariant;
import de.codemorra.sheeper.world.arena.LightningArenaWeather;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Lets shader packs light the cave and void layouts by the moon instead of the sun (D185). Packs take the sun's angle
 * from the dimension's fixed time, noon in every arena, and light the void's plateaus and the cave under its roof with
 * full sunlight. While a shader pack is in use and the player is in such an arena, the client's level carries a copy
 * of the dimension type fixed at midnight; the server, gameplay and the open layouts keep noon. The level's dimension
 * type is final, so it is swapped by reflection, before every frame; a failure only leaves the sun in place.
 */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, value = Dist.CLIENT)
final class ArenaShaderNight {
    private static final long MIDNIGHT = 18000;
    @Nullable
    private static Field dimensionType = findDimensionType();
    /** The level carrying the midnight copy, and its own dimension type to restore; null while none does. */
    @Nullable
    private static ClientLevel nightLevel;
    @Nullable
    private static Holder<DimensionType> dayType;

    private ArenaShaderNight() {
    }

    @SubscribeEvent
    public static void beforeFrame(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || dimensionType == null) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (nightLevel != null && nightLevel != level) {
            // A level left behind is discarded with its copy.
            nightLevel = null;
            dayType = null;
        }
        boolean night = level != null && wantsNight(level);
        if (night == (nightLevel != null)) {
            return;
        }
        if (night) {
            Holder<DimensionType> day = level.dimensionTypeRegistration();
            if (set(level, Holder.direct(atMidnight(day.value())))) {
                nightLevel = level;
                dayType = day;
            }
        } else {
            set(nightLevel, dayType);
            nightLevel = null;
            dayType = null;
        }
    }

    /** Returns whether the camera is in a cave or void layout while a shader pack is in use. */
    private static boolean wantsNight(ClientLevel level) {
        ArenaBoundary boundary = ArenaConfinement.clientBoundary();
        if (!SheeperArenas.DIMENSION.equals(level.dimension()) || boundary == null || !ShaderPacks.inUse()) {
            return false;
        }
        LightningArenaVariant layout = LightningArenaWeather.clientLayout();
        if (layout != null) {
            return layout == LightningArenaVariant.VOID;
        }
        return boundary.roofed() || boundary.voidEdge() || level
                .getBiome(Minecraft.getInstance().gameRenderer.getMainCamera().getBlockPosition())
                .is(ArenaBiomes.WATER_VOID);
    }

    private static DimensionType atMidnight(DimensionType type) {
        return new DimensionType(OptionalLong.of(MIDNIGHT), type.hasSkyLight(), type.hasCeiling(), type.ultraWarm(),
                type.natural(), type.coordinateScale(), type.bedWorks(), type.respawnAnchorWorks(), type.minY(),
                type.height(), type.logicalHeight(), type.infiniburn(), type.effectsLocation(), type.ambientLight(),
                type.monsterSettings());
    }

    private static boolean set(Level level, Holder<DimensionType> type) {
        try {
            dimensionType.set(level, type);
            return true;
        } catch (IllegalAccessException | RuntimeException exception) {
            disable(exception);
            return false;
        }
    }

    /** Finds the level's dimension type by its type, as its name differs between development and release builds. */
    @Nullable
    private static Field findDimensionType() {
        try {
            for (Field field : Level.class.getDeclaredFields()) {
                if (field.getType() == Holder.class && field.getGenericType() instanceof ParameterizedType holder
                        && holder.getActualTypeArguments()[0] == DimensionType.class) {
                    field.setAccessible(true);
                    return field;
                }
            }
            throw new NoSuchFieldException("Level holds no dimension type");
        } catch (ReflectiveOperationException | RuntimeException exception) {
            disable(exception);
            return null;
        }
    }

    private static void disable(Exception exception) {
        dimensionType = null;
        SheeperMod.LOGGER.warn("Could not give shader packs a night sky in the arena's cave and void layouts",
                exception);
    }
}
