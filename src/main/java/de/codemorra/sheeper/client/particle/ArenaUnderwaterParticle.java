package de.codemorra.sheeper.client.particle;

import javax.annotation.Nullable;

import de.codemorra.sheeper.world.arena.ArenaLook;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.SuspendedParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** Vanilla's specks floating in water, violet in the water void and of all colours in the rainbow layout. */
public final class ArenaUnderwaterParticle {
    private ArenaUnderwaterParticle() {
    }

    /** Creates vanilla's particle everywhere and only colours those in the void and the rainbow layout. */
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
            if (speck == null) {
                return null;
            }
            switch (ArenaLook.at(level, new BlockPos(x, y, z))) {
                // About as bright as vanilla's blue (test values).
                case VOID -> speck.setColor(0.58F, 0.3F, 0.8F);
                case RAINBOW -> {
                    int color = Mth.hsvToRgb(level.random.nextFloat(), 0.6F, 0.9F);
                    speck.setColor((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F,
                            (color & 0xFF) / 255.0F);
                }
                default -> {
                }
            }
            return speck;
        }
    }
}
