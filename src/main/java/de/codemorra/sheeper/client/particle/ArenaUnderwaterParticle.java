package de.codemorra.sheeper.client.particle;

import javax.annotation.Nullable;

import de.codemorra.sheeper.world.arena.ArenaBiomes;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.SuspendedParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;

/** Vanilla's specks floating in water, violet in the water void instead of blue. */
public final class ArenaUnderwaterParticle {
    private ArenaUnderwaterParticle() {
    }

    /** Creates vanilla's particle everywhere and only colours those in the water void. */
    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final ParticleProvider<SimpleParticleType> vanilla;

        public Provider(SpriteSet sprites) {
            vanilla = new SuspendedParticle.UnderwaterProvider(sprites);
        }

        @Override
        @Nullable
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                double motionX, double motionY, double motionZ) {
            Particle speck = vanilla.createParticle(type, level, x, y, z, motionX, motionY, motionZ);
            if (speck != null && level.getBiome(new BlockPos(x, y, z)).is(ArenaBiomes.WATER_VOID)) {
                // About as bright as vanilla's blue (test values).
                speck.setColor(0.58F, 0.3F, 0.8F);
            }
            return speck;
        }
    }
}
