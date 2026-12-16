package de.codemorra.sheeper.menu;

import java.util.List;
import java.util.Optional;

import javax.annotation.Nullable;

import de.codemorra.sheeper.block.ArenaAltarBlockEntity;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.item.ElementalCoreItem;
import de.codemorra.sheeper.network.ArenaAltarStatePacket;
import de.codemorra.sheeper.network.ModNetwork;
import de.codemorra.sheeper.registry.ModBlocks;
import de.codemorra.sheeper.registry.ModMenuTypes;
import de.codemorra.sheeper.world.arena.ArenaAllowance;
import de.codemorra.sheeper.world.arena.ArenaCode;
import de.codemorra.sheeper.world.arena.ArenaCodes;
import de.codemorra.sheeper.world.arena.ArenaLayoutUnlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The menu of an arena altar: one core slot of the player's own, like the enchanting table's, and the player's
 * inventory. The core returns to the player when the menu closes. The server tells the screen what it may offer for
 * the core and checks every change the screen asks for: unlocks, the server's bounds and switches, and the levels it
 * costs.
 */
public final class ArenaAltarMenu extends AbstractContainerMenu {
    /** The index of the core slot; the player's inventory follows. */
    public static final int CORE_SLOT = 0;
    /** Where the core slot lies in the screen. */
    public static final int CORE_X = 80;
    public static final int CORE_Y = 26;
    /** Where the player's inventory starts in the screen. */
    public static final int INVENTORY_Y = 116;
    private static final int INVENTORY_END = 1 + 36;

    private final ContainerLevelAccess access;
    private final BlockPos altar;
    private final Player player;
    private final Container core = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            slotsChanged(this);
        }
    };
    /** The seed the altar offers an unmodified core in this menu; drawn once, so it stays while the menu is open. */
    private final String offeredSeed;
    /** The latest state the server sent, on the client; null without a core. */
    @Nullable
    private ArenaAltarView view;
    @Nullable
    private Component message;
    private boolean error;
    /** Counts the states received, so the screen notices a new one. */
    private int revision;

    /** Opens the menu on the client, which learns the altar's position from the server. */
    public ArenaAltarMenu(int containerId, Inventory inventory, FriendlyByteBuf data) {
        this(containerId, inventory, ContainerLevelAccess.NULL, data.readBlockPos());
    }

    /**
     * Opens the menu on the server.
     *
     * @param containerId the menu's ID
     * @param inventory the inventory of the player working at the altar
     * @param access the altar's level and position
     * @param altar the altar's position
     */
    public ArenaAltarMenu(int containerId, Inventory inventory, ContainerLevelAccess access, BlockPos altar) {
        super(ModMenuTypes.ARENA_ALTAR.get(), containerId);
        this.access = access;
        this.altar = altar;
        this.player = inventory.player;
        this.offeredSeed = Long.toString(player.getRandom().nextLong());
        addSlot(new Slot(core, 0, CORE_X, CORE_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof ElementalCoreItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, INVENTORY_Y + 58));
        }
    }

    /** Returns the altar's position. */
    public BlockPos altar() {
        return altar;
    }

    /** Returns the core in the player's slot, empty if none. */
    public ItemStack core() {
        return core.getItem(0);
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (player instanceof ServerPlayer serverPlayer) {
            ItemStack stack = core();
            access.execute((level, pos) -> {
                if (level.getBlockEntity(pos) instanceof ArenaAltarBlockEntity entity) {
                    entity.setCore(player.getUUID(), stack);
                }
            });
            sendState(serverPlayer, null, false);
        }
    }

    /**
     * Configures the core in the player's slot with a full code, once the server allows the code, the player has
     * unlocked a layout it changes and has the levels it costs: one level per changed option, none in creative mode
     * and none for removing arena extras the server forbids.
     * Tells the player's screen the outcome.
     *
     * @param serverPlayer the player working at the altar
     * @param text the full code the screen composed
     */
    public void apply(ServerPlayer serverPlayer, String text) {
        ItemStack stack = core();
        if (stack.isEmpty()) {
            return;
        }
        ArenaAltarView state = view(serverPlayer, stack);
        ArenaCode.Result parsed = ArenaCode.parse(text, state.defaults(),
                ArenaCodes.layoutTokens(state.element()));
        if (!parsed.isValid()) {
            sendState(serverPlayer, Component.translatable("gui.sheeper.arena_altar.invalid_code",
                    ArenaCodes.problem(parsed.problem())), true);
            return;
        }
        ArenaCode code = parsed.code();
        Optional<Component> refusal = state.refusal(code);
        if (refusal.isPresent()) {
            sendState(serverPlayer, refusal.get(), true);
            return;
        }
        if (code.equals(state.current())) {
            return;
        }
        // Removing extras the server forbids is free; only the player's own changes cost levels.
        int cost = state.cost(code);
        boolean free = serverPlayer.getAbilities().instabuild;
        if (!free && serverPlayer.experienceLevel < cost) {
            sendState(serverPlayer, Component.translatable("gui.sheeper.arena_altar.missing_levels", cost), true);
            return;
        }
        ItemStack configured = stack.copy();
        ElementalCoreItem.setArenaCode(configured, code);
        if (!free) {
            serverPlayer.giveExperienceLevels(-cost);
        }
        core.setItem(0, configured);
        access.execute((level, pos) -> level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE,
                SoundSource.BLOCKS, 1.0F, level.getRandom().nextFloat() * 0.1F + 0.9F));
        sendState(serverPlayer, Component.translatable("gui.sheeper.arena_altar.applied"), false);
    }

    /** Sends the state of the player's core to the screen, with a message about the last request if any. */
    private void sendState(ServerPlayer serverPlayer, @Nullable Component text, boolean failed) {
        ItemStack stack = core();
        ModNetwork.sendArenaAltarState(serverPlayer, new ArenaAltarStatePacket(containerId,
                stack.isEmpty() ? null : view(serverPlayer, stack), text, failed));
    }

    /**
     * Decides what the screen may offer for a core.
     *
     * @param serverPlayer the player working at the altar
     * @param stack an elemental core
     * @return the core's state for the player
     */
    private ArenaAltarView view(ServerPlayer serverPlayer, ItemStack stack) {
        ArenaPortalBlock.Type element = ((ElementalCoreItem) stack.getItem()).portalType();
        ArenaCode defaults = ArenaCodes.defaults(element, offeredSeed);
        Optional<ArenaCode.Result> stored = ElementalCoreItem.arenaCode(stack);
        ArenaCode current = stored.map(ArenaCode.Result::code).orElse(null);
        ArenaAllowance allowance = ArenaCodes.allowance(element);
        List<String> unlocked = allowance.layouts().stream()
                .filter(token -> ArenaLayoutUnlocks.isUnlocked(serverPlayer, element, token)).toList();
        return new ArenaAltarView(defaults, current == null ? defaults : current, allowance,
                ArenaCodes.randomArea(element), ArenaCodes.randomDepth(), unlocked);
    }

    /**
     * Takes a state the server sent, on the client.
     *
     * @param state the state of the core in the slot, null without a core
     * @param text a message about the last request, null if none
     * @param failed whether the message names a refusal
     */
    public void receive(@Nullable ArenaAltarView state, @Nullable Component text, boolean failed) {
        view = state;
        message = text;
        error = failed;
        revision++;
    }

    /** Returns the latest state the server sent, null without a core. */
    @Nullable
    public ArenaAltarView view() {
        return view;
    }

    /** Returns the message about the player's last request, null if none. */
    @Nullable
    public Component message() {
        return message;
    }

    /** Returns whether the message names a refusal. */
    public boolean messageIsError() {
        return error;
    }

    /** Returns a number that changes with every state the server sends. */
    public int revision() {
        return revision;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.ARENA_ALTAR.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index == CORE_SLOT) {
            if (!moveItemStackTo(stack, 1, INVENTORY_END, true)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.getItem() instanceof ElementalCoreItem && !slots.get(CORE_SLOT).hasItem()) {
            slots.get(CORE_SLOT).set(stack.split(1));
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    /**
     * Returns the core to the player: into the inventory, or dropped before the player when it is full; dropped
     * where a player died. Logging out closes the menu before the inventory is saved, so the core is kept.
     */
    @Override
    public void removed(Player player) {
        super.removed(player);
        if (player.level.isClientSide) {
            return;
        }
        ItemStack stack = core.removeItemNoUpdate(0);
        access.execute((level, pos) -> {
            if (level.getBlockEntity(pos) instanceof ArenaAltarBlockEntity entity) {
                entity.setCore(player.getUUID(), ItemStack.EMPTY);
            }
        });
        if (stack.isEmpty()) {
            return;
        }
        if (player.isAlive()) {
            player.getInventory().placeItemBackInInventory(stack);
        } else {
            player.drop(stack, false);
        }
    }
}
