package de.codemorra.sheeper.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.world.arena.ArenaAllowance;
import de.codemorra.sheeper.world.arena.ArenaCode;
import de.codemorra.sheeper.world.arena.ArenaCodes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

/**
 * What the arena altar's screen needs to know about the core in the player's slot, decided by the server: the
 * defaults the screen shows for an unmodified core and fills pasted prefixes with, the core's current values, what
 * the server allows and the layouts the player may choose.
 *
 * @param defaults the values of an unmodified core, with the seed the altar offers it
 * @param current the core's current values: its stored code, or the defaults for an unmodified core
 * @param allowance what the server allows arenas of the element to use
 * @param randomArea the range random arenas of the element draw their area from
 * @param randomDepth the range random water arenas draw their depth from
 * @param unlocked the enabled layout tokens the player has unlocked
 */
public record ArenaAltarView(ArenaCode defaults, ArenaCode current, ArenaAllowance allowance,
        ArenaCodes.Bounds randomArea, ArenaCodes.Bounds randomDepth, List<String> unlocked) {
    /** Limits the token list a client accepts; elements have far fewer layouts. */
    private static final int MAX_TOKENS = 32;

    /** Returns the element of the core. */
    public ArenaPortalBlock.Type element() {
        return defaults.element();
    }

    /**
     * Returns the values applying starts from: the core's current values without the arena extras the server
     * forbids. Removing them is free, since the player did not cause it.
     */
    public ArenaCode base() {
        return allowance.withoutForbiddenExtras(current);
    }

    /** Returns whether the core uses arena extras the server forbids, which applying removes. */
    public boolean usesForbiddenExtras() {
        return !base().equals(current);
    }

    /**
     * Returns the levels applying a code costs: one per option it changes against the base. Applying only the
     * removal of forbidden extras is free.
     *
     * @param code a valid code of the core's element
     * @return the number of changed options
     */
    public int cost(ArenaCode code) {
        return base().changes(code);
    }

    /**
     * Checks a code against what the server and the player allow, from this view alone, so the screen and the
     * server judge alike: an enabled layout the player has unlocked, or the one the core already has (a configured
     * core given to another player stays adjustable); then the server's allowance.
     *
     * @param code a valid code of the core's element
     * @return the message naming why the code is refused, empty if it is allowed
     */
    public Optional<Component> refusal(ArenaCode code) {
        Optional<String> layout = code.layout();
        if (layout.isPresent() && allowance.layouts().contains(layout.get()) && !unlocked.contains(layout.get())
                && !layout.equals(current.layout())) {
            return Optional.of(Component.translatable("gui.sheeper.arena_altar.layout_locked",
                    ArenaCodes.layoutName(code.element(), layout)));
        }
        return allowance.refusal(code);
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeEnum(element());
        buffer.writeNbt(defaults.save());
        buffer.writeNbt(current.save());
        allowance.encode(buffer);
        ArenaAllowance.writeBounds(buffer, randomArea);
        ArenaAllowance.writeBounds(buffer, randomDepth);
        buffer.writeCollection(unlocked, FriendlyByteBuf::writeUtf);
    }

    /**
     * Reads a view written by {@link #encode}.
     *
     * @throws IllegalArgumentException if a code is invalid, a list implausibly long or bounds inverted
     */
    public static ArenaAltarView decode(FriendlyByteBuf buffer) {
        ArenaPortalBlock.Type element = buffer.readEnum(ArenaPortalBlock.Type.class);
        ArenaCode defaults = code(buffer, element);
        ArenaCode current = code(buffer, element);
        ArenaAllowance allowance = ArenaAllowance.decode(buffer);
        ArenaCodes.Bounds randomArea = ArenaAllowance.readBounds(buffer);
        ArenaCodes.Bounds randomDepth = ArenaAllowance.readBounds(buffer);
        List<String> unlocked = buffer.readCollection(size -> {
            if (size < 0 || size > MAX_TOKENS) {
                throw new IllegalArgumentException("Invalid layout count in altar view: " + size);
            }
            return new ArrayList<>(size);
        }, FriendlyByteBuf::readUtf);
        return new ArenaAltarView(defaults, current, allowance, randomArea, randomDepth, List.copyOf(unlocked));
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
}
