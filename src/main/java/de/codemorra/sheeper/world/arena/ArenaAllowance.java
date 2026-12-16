package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import de.codemorra.sheeper.world.arena.ArenaCodes.Bounds;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

/**
 * What a server allows the arenas of one element to use: its enabled layouts, the allowed area and water depth and
 * the arena extras it permits. Every rule works alike: a code that uses something the server does not allow is
 * refused, never silently changed, so a code builds its arena exactly or not at all. Portal activation, the arena
 * altar and its screen judge codes by the same allowance.
 *
 * @param layouts the layout tokens the server enables
 * @param area the allowed areas
 * @param depth the allowed water depths
 * @param lakes whether lava side lakes are allowed
 * @param rivers whether lava rivers are allowed
 * @param puddles whether lava puddles are allowed
 * @param geysers whether lava geysers are allowed
 */
public record ArenaAllowance(List<String> layouts, Bounds area, Bounds depth, boolean lakes, boolean rivers,
        boolean puddles, boolean geysers) {
    /** Limits the layout list a client accepts; elements have far fewer layouts. */
    private static final int MAX_LAYOUTS = 32;

    /**
     * Checks a valid code against this allowance.
     *
     * @param code a valid code
     * @return the message naming why the code is refused, empty if it is allowed
     */
    public Optional<Component> refusal(ArenaCode code) {
        if (code.layout().isPresent() && !layouts.contains(code.layout().get())) {
            return Optional.of(Component.translatable("portal.sheeper.activation.layout_disabled",
                    ArenaCodes.layoutName(code.element(), code.layout())));
        }
        if (!area.contains(code.area())) {
            return Optional.of(Component.translatable("portal.sheeper.activation.area_not_allowed", code.area(),
                    area.min(), area.max()));
        }
        if (code.values() instanceof ArenaCode.WaterValues water && !depth.contains(water.depth())) {
            return Optional.of(Component.translatable("portal.sheeper.activation.depth_not_allowed", water.depth(),
                    depth.min(), depth.max()));
        }
        if (code.values() instanceof ArenaCode.LavaValues lava) {
            String form = lava.lakes() && !lakes ? "lakes" : lava.rivers() && !rivers ? "rivers"
                    : lava.puddles() && !puddles ? "puddles" : null;
            if (form != null) {
                return Optional.of(Component.translatable("portal.sheeper.activation.lava_form_disabled",
                        Component.translatable("arena_code.sheeper.lava_forms." + form)));
            }
            if (lava.geyserPercent() > 0 && !geysers) {
                return Optional.of(Component.translatable("portal.sheeper.activation.geysers_disabled"));
            }
        }
        return Optional.empty();
    }

    /**
     * Removes the arena extras this allowance forbids from a code: disallowed lava forms are switched off and the
     * geyser density set to 0. Layout, area and depth stay, since they have no obvious replacement.
     *
     * @param code a valid code
     * @return the code without forbidden extras; the same code if it uses none
     */
    public ArenaCode withoutForbiddenExtras(ArenaCode code) {
        if (!(code.values() instanceof ArenaCode.LavaValues lava)) {
            return code;
        }
        ArenaCode.LavaValues allowed = new ArenaCode.LavaValues(lava.lavaPercent(), lava.craterLakePercent(),
                lava.lakes() && lakes, lava.rivers() && rivers, lava.puddles() && puddles,
                geysers ? lava.geyserPercent() : 0);
        return allowed.equals(lava) ? code
                : new ArenaCode(code.element(), code.seedText(), code.area(), code.layout(), allowed);
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeCollection(layouts, FriendlyByteBuf::writeUtf);
        writeBounds(buffer, area);
        writeBounds(buffer, depth);
        buffer.writeBoolean(lakes);
        buffer.writeBoolean(rivers);
        buffer.writeBoolean(puddles);
        buffer.writeBoolean(geysers);
    }

    /**
     * Reads an allowance written by {@link #encode}.
     *
     * @throws IllegalArgumentException if the layout list is implausibly long or bounds are inverted
     */
    public static ArenaAllowance decode(FriendlyByteBuf buffer) {
        List<String> layouts = List.copyOf(buffer.readCollection(size -> {
            if (size < 0 || size > MAX_LAYOUTS) {
                throw new IllegalArgumentException("Invalid layout count: " + size);
            }
            return new ArrayList<>(size);
        }, FriendlyByteBuf::readUtf));
        return new ArenaAllowance(layouts, readBounds(buffer), readBounds(buffer), buffer.readBoolean(),
                buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean());
    }

    /** Writes inclusive bounds. */
    public static void writeBounds(FriendlyByteBuf buffer, Bounds bounds) {
        buffer.writeVarInt(bounds.min());
        buffer.writeVarInt(bounds.max());
    }

    /**
     * Reads bounds written by {@link #writeBounds}.
     *
     * @throws IllegalArgumentException if the bounds are inverted
     */
    public static Bounds readBounds(FriendlyByteBuf buffer) {
        int min = buffer.readVarInt();
        int max = buffer.readVarInt();
        if (min > max) {
            throw new IllegalArgumentException("Invalid bounds: " + min + " to " + max);
        }
        return new Bounds(min, max);
    }
}
