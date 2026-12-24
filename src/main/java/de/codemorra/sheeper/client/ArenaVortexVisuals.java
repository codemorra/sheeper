package de.codemorra.sheeper.client;

import javax.annotation.Nullable;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.entity.WaterVortexFunnel;
import de.codemorra.sheeper.registry.ModParticles;
import de.codemorra.sheeper.world.arena.ArenaVortex;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Draws the {@link ArenaVortex} of the arena around the local player, with a rush of water beside it. Every change of
 * its growth, its beginning and its end glide over about a second; only the swollen vortex bursts at its end.
 */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ArenaVortexVisuals {
    /** Share of the remaining change per tick; 95 percent of it are done after about a second. */
    private static final float GLIDE = 0.15F;
    /** Below this presence the vortex counts as gone. */
    private static final float MIN_PRESENCE = 0.02F;

    // Test values: the vortex just begun and full-grown. Lengths are in blocks.
    private static final double MIN_HEIGHT = 1;
    /** Space the full-grown vortex leaves below the surface or a roof hanging into the water. */
    private static final double SURFACE_GAP = 1;
    private static final double MIN_TOP = 0.6;
    private static final double MAX_TOP = 3.5;
    private static final double MIN_STRENGTH = 0.5;
    private static final double MAX_STRENGTH = 3;
    private static final double MIN_DEGREES_PER_TICK = 4;
    private static final double MAX_DEGREES_PER_TICK = 12;
    /** Height for which the bubble counts are meant, and the bounds of their change with the real height. */
    private static final double USUAL_HEIGHT = 8;
    private static final double MIN_DENSITY = 0.4;
    private static final double MAX_DENSITY = 2.5;
    private static final float MIN_VOLUME = 0.2F;
    private static final float MAX_VOLUME = 0.6F;
    /** The same for the swollen vortex; a volume above 1 carries farther. */
    private static final double SWOLLEN_TOP = 8;
    private static final double SWOLLEN_STRENGTH = 7;
    private static final double SWOLLEN_DEGREES_PER_TICK = 22;
    private static final float SWOLLEN_VOLUME = 2.5F;
    private static final int BURST_BUBBLES = 700;
    /** Initial speeds of the burst's bubbles; they cover about 1.3 times as many blocks. */
    private static final double MIN_BURST_SPEED = 2;
    private static final double MAX_BURST_SPEED = 9;

    @Nullable
    private static ClientLevel shownLevel;
    /** The last vortex received, kept while it fades. */
    @Nullable
    private static ArenaVortex shown;
    private static float presence;
    private static float growth;
    /** From 0 for the usual vortex to 1 for the swollen one. */
    private static float swelling;
    private static double rotation;
    /** The funnel last drawn, whose place and height the burst takes. */
    @Nullable
    private static WaterVortexFunnel funnel;
    @Nullable
    private static Rush sound;

    private ArenaVortexVisuals() {
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || minecraft.isPaused()) {
            return;
        }
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        ArenaVortex vortex = level != null && SheeperArenas.DIMENSION.equals(level.dimension()) ? ArenaVortex.client()
                : null;
        if (level != shownLevel || vortex != null && shown != null
                && (vortex.x() != shown.x() || vortex.z() != shown.z())) {
            clear();
            shownLevel = level;
        }
        if (vortex != null) {
            if (shown == null) {
                growth = vortex.growth();
            }
            shown = vortex;
        }
        if (level == null || player == null || shown == null) {
            return;
        }
        if (vortex == null && shown.swollen()) {
            burst(minecraft, level);
            clear();
            return;
        }
        presence = Mth.lerp(GLIDE, presence, vortex == null ? 0 : 1);
        swelling = Mth.lerp(GLIDE, swelling, shown.swollen() ? 1 : 0);
        growth = Mth.lerp(GLIDE, growth, shown.growth());
        if (vortex == null && presence < MIN_PRESENCE) {
            clear();
            return;
        }
        draw(minecraft, level, player, shown);
    }

    private static void draw(Minecraft minecraft, ClientLevel level, LocalPlayer player, ArenaVortex vortex) {
        rotation = (rotation + size(MIN_DEGREES_PER_TICK, MAX_DEGREES_PER_TICK, SWOLLEN_DEGREES_PER_TICK)) % 360;
        // From the middle of the water, because a cave's roof may hang into it from above.
        Vec3 middle = new Vec3(vortex.x(), (vortex.surface() + vortex.bottom()) / 2, vortex.z());
        if (!level.isLoaded(new BlockPos(middle))) {
            return;
        }
        // The water void's ground lies far below its fight; there the vortex ends in the open water.
        Vec3 tip = reach(level, player, middle, vortex.bottom());
        double full = Math.max(MIN_HEIGHT, reach(level, player, middle, vortex.surface()).y - SURFACE_GAP - tip.y);
        double height = presence * Mth.lerp(growth, MIN_HEIGHT, full);
        double density = Mth.clamp(height / USUAL_HEIGHT, MIN_DENSITY, MAX_DENSITY) * particleShare(minecraft);
        funnel = new WaterVortexFunnel(tip, height, presence * size(MIN_TOP, MAX_TOP, SWOLLEN_TOP),
                size(MIN_STRENGTH, MAX_STRENGTH, SWOLLEN_STRENGTH), presence * density, rotation, 0);
        funnel.spawnBubbles(level, level.random, true);

        if (sound == null || !minecraft.getSoundManager().isActive(sound)) {
            sound = new Rush();
            sound.update(player, tip, height);
            minecraft.getSoundManager().play(sound);
        }
        sound.update(player, tip, height);
    }

    /** Returns a value of the vortex between those of its beginning, of full growth and of the swollen vortex. */
    private static double size(double begun, double grown, double swollen) {
        return Mth.lerp(swelling, Mth.lerp(growth, begun, grown), swollen);
    }

    /** Returns which share of the far-visible bubbles the player's particle setting leaves. */
    private static double particleShare(Minecraft minecraft) {
        return switch (minecraft.options.particles().get()) {
            case ALL -> 1;
            // About what vanilla leaves of particles that are always visible nearby.
            case DECREASED -> 0.65;
            case MINIMAL -> 0.1;
        };
    }

    /** Flings the funnel's bubbles outward over its whole height. */
    private static void burst(Minecraft minecraft, ClientLevel level) {
        if (funnel == null) {
            return;
        }
        RandomSource random = level.random;
        for (int index = 0; index < BURST_BUBBLES * particleShare(minecraft); index++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double x = Math.cos(angle);
            double z = Math.sin(angle);
            Vec3 point = funnel.tip().add(x * 0.5, random.nextDouble() * funnel.height(), z * 0.5);
            double speed = Mth.lerp(random.nextDouble(), MIN_BURST_SPEED, MAX_BURST_SPEED);
            level.addAlwaysVisibleParticle(ModParticles.ARENA_BUBBLE.get(), true, point.x, point.y, point.z, x * speed,
                    random.nextGaussian(), z * speed);
        }
        Vec3 middle = funnel.tip().add(0, funnel.height() / 2, 0);
        level.playLocalSound(middle.x, middle.y, middle.z, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.HOSTILE,
                3, 0.6F, false);
    }

    /** Returns the first obstacle straight above or below a point, or the point at the given height without any. */
    private static Vec3 reach(ClientLevel level, LocalPlayer player, Vec3 from, double y) {
        return level.clip(new ClipContext(from, new Vec3(from.x, y, from.z), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player)).getLocation();
    }

    private static void clear() {
        shown = null;
        funnel = null;
        presence = 0;
        swelling = 0;
        if (sound != null) {
            sound.end();
            sound = null;
        }
    }

    /** The rush of the turning water, heard from the funnel's point at the listener's height. */
    private static final class Rush extends AbstractTickableSoundInstance {
        private Rush() {
            super(SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, SoundSource.HOSTILE, RandomSource.create());
            looping = true;
            delay = 0;
            pitch = 0.8F;
        }

        private void update(LocalPlayer player, Vec3 tip, double height) {
            x = tip.x;
            y = Mth.clamp(player.getEyeY(), tip.y, tip.y + height);
            z = tip.z;
            volume = presence * (float) size(MIN_VOLUME, MAX_VOLUME, SWOLLEN_VOLUME);
        }

        private void end() {
            stop();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            // The vortex moves and ends it.
        }
    }
}
