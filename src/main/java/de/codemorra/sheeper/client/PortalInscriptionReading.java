package de.codemorra.sheeper.client;

import javax.annotation.Nullable;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.block.PortalInscriptionBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Follows whether the local player reads a portal inscription, which only takes looking at it from nearby. The signs on
 * the tablet and {@link PortalInscriptionOverlay} show it.
 */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class PortalInscriptionReading {
    // Test values. Times are in ticks.
    private static final double MAX_DISTANCE = 3;
    private static final int DELAY = 10;
    private static final float FADE_IN = 8;
    private static final float FADE_OUT = PortalInscriptionOverlay.APPEARANCE;

    @Nullable
    private static ClientLevel level;
    /** The part of the tablet looked at last, kept while the text fades. */
    @Nullable
    private static BlockPos tablet;
    private static int looking;
    private static int age;
    private static float strength;
    private static float lastStrength;

    private PortalInscriptionReading() {
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || minecraft.isPaused()) {
            return;
        }
        if (minecraft.level != level) {
            level = minecraft.level;
            tablet = null;
            looking = 0;
            strength = 0;
        }
        BlockPos seen = seen(minecraft);
        looking = seen == null ? 0 : looking + 1;
        if (seen != null) {
            tablet = seen;
        }
        lastStrength = strength;
        strength = Mth.clamp(strength + (looking > DELAY ? 1 / FADE_IN : -1 / FADE_OUT), 0, 1);
        age = strength > 0 ? age + 1 : 0;
    }

    @Nullable
    private static BlockPos seen(Minecraft minecraft) {
        if (minecraft.level == null || minecraft.player == null || minecraft.getCameraEntity() != minecraft.player) {
            return null;
        }
        HitResult hit = minecraft.player.pick(MAX_DISTANCE, 1, false);
        return hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK
                && minecraft.level.getBlockState(block.getBlockPos()).getBlock() instanceof PortalInscriptionBlock
                ? block.getBlockPos() : null;
    }

    /** Returns the part of the tablet that is read or was read last, or null. */
    @Nullable
    static BlockPos tablet() {
        return tablet;
    }

    /** Returns how clearly the text shows, from 0 to 1. */
    static float strength(float partialTick) {
        return Mth.lerp(partialTick, lastStrength, strength);
    }

    /** Returns the ticks since the text began to show. */
    static float age(float partialTick) {
        return age + partialTick;
    }

    /** Returns how strongly the signs on a part light up, from 0 to 1: with every part of the tablet that is read. */
    public static float glow(BlockPos part, float partialTick) {
        return tablet != null && tablet.distManhattan(part) <= 2 ? strength(partialTick) : 0;
    }
}
