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
 * Gives shader packs the arena's time of day. Packs take the sun's angle, and with it their light and shadows, from the
 * dimension's fixed time, noon in every arena. While a shader pack is in use the client's level carries a copy of the
 * dimension type fixed at another time: midnight in the cave and void layouts, which the moon lights instead of full
 * sunlight (D185), and under the skies with a sun their sun's time, at which vanilla's sun stands where the arena
 * draws it, so the shadows fall away from it (D186). The server, gameplay and every other case keep noon. The level's dimension type is final,
 * so it is swapped by reflection, before every frame; a failure only leaves the noon in place.
 */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, value = Dist.CLIENT)
final class ArenaShaderTime {
    private static final long MIDNIGHT = 18000;
    @Nullable
    private static Field dimensionType = findDimensionType();
    /** The level carrying a copy, its copy's time and its own dimension type to restore; null while none does. */
    @Nullable
    private static ClientLevel shiftedLevel;
    private static long shiftedTime;
    @Nullable
    private static Holder<DimensionType> ownType;

    private ArenaShaderTime() {
    }

    @SubscribeEvent
    public static void beforeFrame(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || dimensionType == null) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (shiftedLevel != null && shiftedLevel != level) {
            // A level left behind is discarded with its copy.
            shiftedLevel = null;
            ownType = null;
        }
        long time = level == null ? -1 : wantedTime(level);
        if (shiftedLevel != null && time == shiftedTime || shiftedLevel == null && time < 0) {
            return;
        }
        if (shiftedLevel != null) {
            set(shiftedLevel, ownType);
            shiftedLevel = null;
            ownType = null;
        }
        if (time >= 0) {
            Holder<DimensionType> own = level.dimensionTypeRegistration();
            if (set(level, Holder.direct(at(own.value(), time)))) {
                shiftedLevel = level;
                shiftedTime = time;
                ownType = own;
            }
        }
    }

    /**
     * Returns the time a shader pack is to see at the camera: midnight in a cave or void layout, the sun's time under a
     * sky with a sun (the lightning forest, island and desert and the reef), or -1 for the dimension's own noon: in
     * every other layout, the rainbow layouts included, and always without a shader pack.
     */
    private static long wantedTime(ClientLevel level) {
        ArenaBoundary boundary = ArenaConfinement.clientBoundary();
        if (!SheeperArenas.DIMENSION.equals(level.dimension()) || boundary == null || !ShaderPacks.inUse()) {
            return -1;
        }
        LightningArenaVariant layout = LightningArenaWeather.clientLayout();
        if (layout == LightningArenaVariant.VOID || layout == null && (boundary.roofed() || boundary.voidEdge()
                || level.getBiome(Minecraft.getInstance().gameRenderer.getMainCamera().getBlockPosition())
                        .is(ArenaBiomes.WATER_VOID))) {
            return MIDNIGHT;
        }
        return ArenaSky.sunTime(level);
    }

    private static DimensionType at(DimensionType type, long time) {
        return new DimensionType(OptionalLong.of(time), type.hasSkyLight(), type.hasCeiling(), type.ultraWarm(),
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
        SheeperMod.LOGGER.warn("Could not give shader packs the arenas' time of day", exception);
    }
}
