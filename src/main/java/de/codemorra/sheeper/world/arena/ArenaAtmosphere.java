package de.codemorra.sheeper.world.arena;

import net.minecraft.world.phys.Vec3;

/** Local presentation settings for an arena, independent of world weather. */
public record ArenaAtmosphere(Vec3 fogTint) {
    public static final ArenaAtmosphere NEUTRAL = new ArenaAtmosphere(new Vec3(1, 1, 1));
}
