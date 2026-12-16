package de.codemorra.sheeper.block;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import de.codemorra.sheeper.item.ElementalCoreItem;
import de.codemorra.sheeper.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Shows which cores lie on an arena altar. Every player working at the altar has an own core slot in the altar's
 * menu, which returns the core when it closes; the altar only learns the cores to display them. Onlookers see the
 * core that has lain there longest, so the display stays steady while others come and go. Nothing is saved: the
 * cores belong to the open menus.
 */
public final class ArenaAltarBlockEntity extends BlockEntity {
    private static final String SHOWN_TAG = "Shown";

    /** The cores lying on the altar on the server, by the player working with each, oldest first. */
    private final Map<UUID, ItemStack> cores = new LinkedHashMap<>();
    private ItemStack shown = ItemStack.EMPTY;

    public ArenaAltarBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ARENA_ALTAR.get(), pos, state);
    }

    /** Returns the core onlookers see above the altar, empty if none; the stack must not be changed. */
    public ItemStack shownCore() {
        return shown;
    }

    /**
     * Records the core a player has laid on the altar, or that the player's slot is empty again. A changed core
     * counts as newly laid down.
     *
     * @param player the player working at the altar
     * @param core a single elemental core, or an empty stack when the player's slot is empty
     * @throws IllegalArgumentException if the stack holds more than one item or no elemental core
     */
    public void setCore(UUID player, ItemStack core) {
        if (!core.isEmpty() && (core.getCount() != 1 || !(core.getItem() instanceof ElementalCoreItem))) {
            throw new IllegalArgumentException("An altar holds a single elemental core, not " + core);
        }
        cores.remove(player);
        if (!core.isEmpty()) {
            cores.put(player, core.copy());
        }
        ItemStack oldest = cores.values().stream().findFirst().orElse(ItemStack.EMPTY);
        if (!ItemStack.matches(oldest, shown)) {
            shown = oldest.copy();
            if (level != null) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        if (!shown.isEmpty()) {
            tag.put(SHOWN_TAG, shown.save(new CompoundTag()));
        }
        return tag;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        // Only update packets carry the shown core; saved altars hold none.
        shown = tag.contains(SHOWN_TAG) ? ItemStack.of(tag.getCompound(SHOWN_TAG)) : ItemStack.EMPTY;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
