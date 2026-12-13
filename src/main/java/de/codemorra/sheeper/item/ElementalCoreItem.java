package de.codemorra.sheeper.item;

import java.util.List;
import java.util.Optional;

import javax.annotation.Nullable;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** An elemental core, which opens a portal to its element's arena and can carry the arena code of that arena. */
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
        arenaCode(stack).ifPresentOrElse(
                code -> tooltip.add(Component.translatable("item.sheeper.elemental_core.arena_code", code)
                        .withStyle(ChatFormatting.GRAY)),
                () -> tooltip.add(Component.translatable("item.sheeper.elemental_core.arena_code_hint")
                        .withStyle(ChatFormatting.GRAY)));
    }

    /**
     * Reads the stored code.
     *
     * @param core the core stack
     * @return the stored text, empty for a core without a code
     */
    public static Optional<String> arenaCode(ItemStack core) {
        return core.hasTag() && core.getTag().contains(ARENA_CODE_TAG)
                ? Optional.of(core.getTag().getString(ARENA_CODE_TAG)) : Optional.empty();
    }

    /**
     * Stores or removes the code.
     *
     * @param core the core stack to change
     * @param code the text to store, or null to remove the code
     */
    public static void setArenaCode(ItemStack core, @Nullable String code) {
        if (code == null) {
            core.removeTagKey(ARENA_CODE_TAG);
        } else {
            core.getOrCreateTag().putString(ARENA_CODE_TAG, code);
        }
    }
}
