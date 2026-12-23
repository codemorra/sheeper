package de.codemorra.sheeper.client.particle;

import java.util.function.Function;

import javax.annotation.Nullable;

import de.codemorra.sheeper.client.ArenaEffectColors;
import de.codemorra.sheeper.world.arena.ArenaLook;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Vanilla's bubbles in the colours of the arena's layout, for the effects of bosses and the air vents. */
public final class ArenaBubbleParticle {
    private static final Vec3 COLOR = new Vec3(1, 1, 1);

    private ArenaBubbleParticle() {
    }

    /**
     * Picks the sprite that suits a layout's colours.
     *
     * @param sprites vanilla's bubble, then the gray one for tints, as the particle definitions list them
     * @param look the look of the layout around the particle
     * @return a set of the one sprite
     */
    static SpriteSet sprites(SpriteSet sprites, ArenaLook look) {
        return new SingleSprite(sprites.get(look == ArenaLook.NORMAL ? 0 : 1, 1));
    }

    private record SingleSprite(TextureAtlasSprite sprite) implements SpriteSet {
        @Override
        public TextureAtlasSprite get(int age, int lifetime) {
            return sprite;
        }

        @Override
        public TextureAtlasSprite get(RandomSource random) {
            return sprite;
        }
    }

    /**
     * Creates vanilla's particle, so the bubble moves and ends like every other one.
     *
     * @param sprites as for {@link ArenaBubbleParticle#sprites}
     * @param vanilla creates vanilla's provider of the wanted kind of bubble for the chosen sprite
     */
    public record Provider(SpriteSet sprites, Function<SpriteSet, ParticleProvider<SimpleParticleType>> vanilla)
            implements ParticleProvider<SimpleParticleType> {
        @Override
        @Nullable
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                double motionX, double motionY, double motionZ) {
            ArenaEffectColors colors = ArenaEffectColors.at(level, new BlockPos(x, y, z), COLOR, 0);
            Particle bubble = vanilla.apply(ArenaBubbleParticle.sprites(sprites, colors.look()))
                    .createParticle(type, level, x, y, z, motionX, motionY, motionZ);
            if (bubble != null) {
                Vec3 color = colors.mixed(new Vec3(x, y, z));
                bubble.setColor((float) color.x, (float) color.y, (float) color.z);
            }
            return bubble;
        }
    }
}
