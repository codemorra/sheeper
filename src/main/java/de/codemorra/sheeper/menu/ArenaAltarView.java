package de.codemorra.sheeper.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.world.arena.ArenaCode;
import de.codemorra.sheeper.world.arena.ArenaCodes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

/**
 * What the arena altar's screen needs to know about the core in the player's slot, decided by the server: the
 * defaults the screen shows for an unmodified core and fills pasted prefixes with, the core's current values, the
 * values the server allows and the layouts the player may choose.
 *
 * @param defaults the values of an unmodified core, with the seed the altar offers it
 * @param current the core's current values: its stored code, or the defaults for an unmodified core
 * @param area the areas the server allows
 * @param depth the water depths the server allows
 * @param randomArea the range random arenas of the element draw their area from
 * @param randomDepth the range random water arenas draw their depth from
 * @param enabled the layout tokens of the element the server enables
 * @param unlocked the enabled layout tokens the player has unlocked
 */
public record ArenaAltarView(ArenaCode defaults, ArenaCode current, ArenaCodes.Bounds area,
        ArenaCodes.Bounds depth, ArenaCodes.Bounds randomArea, ArenaCodes.Bounds randomDepth, List<String> enabled,
        List<String> unlocked) {
    /** Limits the token lists a client accepts; elements have far fewer layouts. */
    private static final int MAX_TOKENS = 32;

    /** Returns the element of the core. */
    public ArenaPortalBlock.Type element() {
        return defaults.element();
    }

    /**
     * Checks a code against what the server and the player allow, from this view alone, so the screen and the
     * server judge alike: an enabled layout the player has unlocked, or the one the core already has (a configured
     * core given to another player stays adjustable); an allowed area and water depth.
     *
     * @param code a valid code of the core's element
     * @return the message naming why the code is refused, empty if it is allowed
     */
    public Optional<Component> refusal(ArenaCode code) {
        Optional<String> layout = code.layout();
        if (layout.isPresent() && !enabled.contains(layout.get())) {
            return Optional.of(Component.translatable("portal.sheeper.activation.layout_disabled",
                    ArenaCodes.layoutName(code.element(), layout)));
        }
        if (layout.isPresent() && !unlocked.contains(layout.get()) && !layout.equals(current.layout())) {
            return Optional.of(Component.translatable("gui.sheeper.arena_altar.layout_locked",
                    ArenaCodes.layoutName(code.element(), layout)));
        }
        if (!area.contains(code.area())) {
            return Optional.of(Component.translatable("portal.sheeper.activation.area_not_allowed", code.area(),
                    area.min(), area.max()));
        }
        if (code.values() instanceof ArenaCode.WaterValues water && !depth.contains(water.depth())) {
            return Optional.of(Component.translatable("portal.sheeper.activation.depth_not_allowed", water.depth(),
                    depth.min(), depth.max()));
        }
        return Optional.empty();
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeEnum(element());
        buffer.writeNbt(defaults.save());
        buffer.writeNbt(current.save());
        writeBounds(buffer, area);
        writeBounds(buffer, depth);
        writeBounds(buffer, randomArea);
        writeBounds(buffer, randomDepth);
        buffer.writeCollection(enabled, FriendlyByteBuf::writeUtf);
        buffer.writeCollection(unlocked, FriendlyByteBuf::writeUtf);
    }

    /**
     * Reads a view written by {@link #encode}.
     *
     * @throws IllegalArgumentException if a code is invalid or a list implausibly long
     */
    public static ArenaAltarView decode(FriendlyByteBuf buffer) {
        ArenaPortalBlock.Type element = buffer.readEnum(ArenaPortalBlock.Type.class);
        ArenaCode defaults = code(buffer, element);
        ArenaCode current = code(buffer, element);
        ArenaCodes.Bounds area = readBounds(buffer);
        ArenaCodes.Bounds depth = readBounds(buffer);
        ArenaCodes.Bounds randomArea = readBounds(buffer);
        ArenaCodes.Bounds randomDepth = readBounds(buffer);
        List<String> enabled = buffer.readCollection(size -> new ArrayList<>(limit(size)), FriendlyByteBuf::readUtf);
        List<String> unlocked = buffer.readCollection(size -> new ArrayList<>(limit(size)), FriendlyByteBuf::readUtf);
        return new ArenaAltarView(defaults, current, area, depth, randomArea, randomDepth, List.copyOf(enabled),
                List.copyOf(unlocked));
    }

    private static ArenaCode code(FriendlyByteBuf buffer, ArenaPortalBlock.Type element) {
        CompoundTag tag = buffer.readNbt();
        if (tag == null) {
            throw new IllegalArgumentException("Missing arena code in altar view");
        }
        ArenaCode.Result result = ArenaCode.load(tag, element, ArenaCodes.layoutTokens(element));
        if (!result.isValid()) {
            throw new IllegalArgumentException("Invalid arena code in altar view: " + result.problem());
        }
        return result.code();
    }

    private static int limit(int size) {
        if (size < 0 || size > MAX_TOKENS) {
            throw new IllegalArgumentException("Invalid layout count in altar view: " + size);
        }
        return size;
    }

    private static void writeBounds(FriendlyByteBuf buffer, ArenaCodes.Bounds bounds) {
        buffer.writeVarInt(bounds.min());
        buffer.writeVarInt(bounds.max());
    }

    private static ArenaCodes.Bounds readBounds(FriendlyByteBuf buffer) {
        int min = buffer.readVarInt();
        int max = buffer.readVarInt();
        if (min > max) {
            throw new IllegalArgumentException("Invalid bounds in altar view: " + min + "–" + max);
        }
        return new ArenaCodes.Bounds(min, max);
    }
}
