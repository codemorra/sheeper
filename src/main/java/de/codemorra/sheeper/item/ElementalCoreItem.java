package de.codemorra.sheeper.item;

import java.util.List;
import java.util.Optional;

import javax.annotation.Nullable;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.client.TooltipKeys;
import de.codemorra.sheeper.world.arena.ArenaCode;
import de.codemorra.sheeper.world.arena.ArenaCodes;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/**
 * An elemental core, which opens a portal to its element's arena. An unmodified core opens a random arena; a
 * configured core carries every value of its arena as an {@link ArenaCode}.
 */
public class ElementalCoreItem extends Item {
    private static final String ARENA_CODE_TAG = "ArenaCode";

    private final ArenaPortalBlock.Type portalType;

    /**
     * @param portalType the portal, and thereby the arena element, that this core opens
     */
    public ElementalCoreItem(ArenaPortalBlock.Type portalType, Properties properties) {
        super(properties);
        this.portalType = portalType;
    }

    /** Returns the portal, and thereby the arena element, that this core opens. */
    public ArenaPortalBlock.Type portalType() {
        return portalType;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        Optional<ArenaCode.Result> stored = arenaCode(stack);
        if (stored.isEmpty()) {
            tooltip.add(Component.translatable("item.sheeper.elemental_core.random_arena")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        ArenaCode code = stored.get().code();
        if (code == null) {
            tooltip.add(Component.translatable("item.sheeper.elemental_core.invalid_code",
                    ArenaCodes.problem(stored.get().problem())).withStyle(ChatFormatting.RED));
            return;
        }
        tooltip.addAll(ArenaCodes.describe(code));
        // Tooltips are built on the client; the key check must not load client classes on a dedicated server.
        if (Boolean.TRUE.equals(DistExecutor.unsafeCallWhenOn(Dist.CLIENT, () -> TooltipKeys::shiftDown))) {
            tooltip.addAll(ArenaCodes.details(code));
            tooltip.add(Component.translatable("item.sheeper.elemental_core.arena_code", code.text())
                    .withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("item.sheeper.elemental_core.copy_hint")
                    .withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.add(Component.translatable("item.sheeper.elemental_core.shift_hint")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /**
     * Reads the arena a configured core stores.
     *
     * @param core the core stack
     * @return the stored code or why it is invalid; empty for an unmodified core
     * @throws IllegalArgumentException if the stack holds no elemental core
     */
    public static Optional<ArenaCode.Result> arenaCode(ItemStack core) {
        if (!(core.getItem() instanceof ElementalCoreItem item)) {
            throw new IllegalArgumentException("Not an elemental core: " + core);
        }
        if (!core.hasTag() || !core.getTag().contains(ARENA_CODE_TAG, Tag.TAG_COMPOUND)) {
            return Optional.empty();
        }
        return Optional.of(ArenaCode.load(core.getTag().getCompound(ARENA_CODE_TAG), item.portalType,
                ArenaCodes.layoutTokens(item.portalType)));
    }

    /**
     * Stores every value of an arena on a core, or makes it an unmodified core again.
     *
     * @param core the core stack to change
     * @param code the arena to store, or null for an unmodified core
     * @throws IllegalArgumentException if the code belongs to another element than the core
     */
    public static void setArenaCode(ItemStack core, @Nullable ArenaCode code) {
        if (code == null) {
            core.removeTagKey(ARENA_CODE_TAG);
            return;
        }
        if (!(core.getItem() instanceof ElementalCoreItem item) || item.portalType != code.element()) {
            throw new IllegalArgumentException("A " + code.element() + " code does not fit " + core);
        }
        core.getOrCreateTag().put(ARENA_CODE_TAG, code.save());
    }
}
