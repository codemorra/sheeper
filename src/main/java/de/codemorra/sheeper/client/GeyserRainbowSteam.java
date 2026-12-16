package de.codemorra.sheeper.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** The rainbow geysers' steam: the vanilla steam and smoke particles in random bright colours. */
public final class GeyserRainbowSteam {
    /** The colours' saturation: bright, but light enough to still read as steam (test value). */
    private static final float SATURATION = 0.55F;

    private GeyserRainbowSteam() {
    }

    /** Adds a particle of the steam in a random colour of the rainbow. */
    public static void add(SimpleParticleType type, double x, double y, double z, double speedX, double speedY,
            double speedZ) {
        Minecraft minecraft = Minecraft.getInstance();
        Particle particle = minecraft.particleEngine.createParticle(type, x, y, z, speedX, speedY, speedZ);
        if (particle != null) {
            RandomSource random = minecraft.level != null ? minecraft.level.getRandom() : RandomSource.create();
            int rgb = Mth.hsvToRgb(random.nextFloat(), SATURATION, 1);
            particle.setColor((rgb >> 16 & 0xFF) / 255.0F, (rgb >> 8 & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F);
        }
    }
}
