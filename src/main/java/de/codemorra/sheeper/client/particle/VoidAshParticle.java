package de.codemorra.sheeper.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.WhiteAshParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/** The vanilla white ash, drifting the same way, in dark violet for the void arenas. */
public final class VoidAshParticle extends WhiteAshParticle {
    private VoidAshParticle(ClientLevel level, double x, double y, double z, double motionX, double motionY,
            double motionZ, SpriteSet sprites) {
        super(level, x, y, z, motionX, motionY, motionZ, 1, sprites);
        setColor(0.3F, 0.16F, 0.42F);
    }

    /** Starts each flake with the vanilla white ash's random drift. */
    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                double motionX, double motionY, double motionZ) {
            RandomSource random = level.random;
            double driftX = random.nextFloat() * -1.9 * random.nextFloat() * 0.1;
            double driftY = random.nextFloat() * -0.5 * random.nextFloat() * 0.5;
            double driftZ = random.nextFloat() * -1.9 * random.nextFloat() * 0.1;
            return new VoidAshParticle(level, x, y, z, driftX, driftY, driftZ, sprites);
        }
    }
}
