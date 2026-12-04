package de.codemorra.sheeper.world.arena;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Persistent Overworld portal structures indexed by both anchor and member blocks. */
public final class ArenaPortals {
    record Structure(BlockPos anchor, ResourceLocation element, Map<BlockPos, BlockState> blocks) {
        Structure {
            anchor = anchor.immutable();
            blocks = Map.copyOf(blocks);
            if (element == null || !blocks.containsKey(anchor) || blocks.values().stream().anyMatch(BlockState::isAir)) {
                throw new IllegalArgumentException("Invalid portal structure at " + anchor);
            }
        }

        boolean isIntact(ServerLevel level) {
            return blocks.entrySet().stream().allMatch(entry -> level.getBlockState(entry.getKey()) == entry.getValue());
        }

        boolean hasLoadedDamage(ServerLevel level) {
            return blocks.entrySet().stream().anyMatch(entry -> {
                BlockPos pos = entry.getKey();
                var chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()),
                        SectionPos.blockToSectionCoord(pos.getZ()));
                return chunk != null && chunk.getBlockState(pos) != entry.getValue();
            });
        }
    }

    private final Map<BlockPos, Structure> anchors = new LinkedHashMap<>();
    private final Map<BlockPos, Structure> members = new LinkedHashMap<>();
    private final Set<BlockPos> pendingValidation = new LinkedHashSet<>();
    private final Map<UUID, BlockPos> waiting = new LinkedHashMap<>();

    Structure at(BlockPos pos) {
        return members.get(pos);
    }

    Structure anchor(BlockPos pos) {
        return anchors.get(pos);
    }

    /** Returns whether the portal has visitors or is awaiting retirement after a victory. */
    public static boolean protects(ServerLevel overworld, BlockPos pos) {
        if (!Level.OVERWORLD.equals(overworld.dimension())) {
            return false;
        }
        ServerLevel arenas = overworld.getServer().getLevel(SheeperArenas.DIMENSION);
        if (arenas == null) {
            return false;
        }
        ArenaSlots slots = ArenaSlots.get(arenas);
        Structure portal = slots.portalStructures().at(pos);
        return portal != null && (!slots.isReadable() || keepsPortal(arenas, slots, portal));
    }

    static boolean deniesWrite(ServerLevel overworld, BlockPos pos, @Nullable BlockState state) {
        ServerLevel arenas = overworld.getServer().getLevel(SheeperArenas.DIMENSION);
        if (arenas == null) {
            return false;
        }
        ArenaSlots slots = ArenaSlots.get(arenas);
        ArenaPortals catalog = slots.portalStructures();
        Structure portal = catalog.at(pos);
        if (portal == null || state == portal.blocks().get(pos)) {
            return false;
        }
        if (!slots.isReadable() || keepsPortal(arenas, slots, portal)) {
            return true;
        }
        catalog.markForValidation(arenas, slots, portal);
        return false;
    }

    void markForValidation(ServerLevel arenas, ArenaSlots slots, Structure portal) {
        if (pendingValidation.add(portal.anchor())) {
            try {
                slots.savePortalChanges(arenas);
            } catch (IllegalStateException failure) {
                pendingValidation.remove(portal.anchor());
                throw failure;
            }
        }
    }

    void validate(ServerLevel overworld, ServerLevel arenas, ArenaSlots slots) {
        // Check a possible write even if the portal chunk unloaded or the server restarted.
        List<Structure> checks = new ArrayList<>();
        for (BlockPos anchor : pendingValidation) {
            checks.add(anchors.get(anchor));
        }
        for (Structure portal : checks) {
            if (portal.isIntact(overworld)) {
                overworld.getChunkSource().save(true);
                pendingValidation.remove(portal.anchor());
                slots.setDirty();
            } else if (!keepsPortal(arenas, slots, portal)) {
                retire(overworld, arenas, slots, portal);
            }
        }
        if (overworld.getGameTime() % 20 == 0) {
            // Detect damage made outside the normal block write path when those chunks load.
            for (Structure portal : List.copyOf(anchors.values())) {
                if (!pendingValidation.contains(portal.anchor()) && portal.hasLoadedDamage(overworld)
                        && !keepsPortal(arenas, slots, portal)) {
                    markForValidation(arenas, slots, portal);
                    retire(overworld, arenas, slots, portal);
                }
            }
        }
    }

    private void retire(ServerLevel overworld, ServerLevel arenas, ArenaSlots slots, Structure portal) {
        slots.reservationForPortal(portal.anchor()).ifPresent(reservation -> slots.requestCleanup(arenas, reservation));
        removeStructure(overworld, arenas, slots, portal);
    }

    void removeStructure(ServerLevel overworld, ServerLevel arenas, ArenaSlots slots, Structure portal) {
        for (var entry : portal.blocks().entrySet()) {
            BlockPos pos = entry.getKey();
            if (overworld.getBlockState(pos) == entry.getValue()
                    && !ArenaProtection.setInfrastructureBlock(overworld, pos, Blocks.AIR.defaultBlockState(),
                            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) {
                throw new IllegalStateException("Could not remove portal block at " + pos);
            }
        }
        // Keep the membership record until the Overworld no longer contains any orphaned pieces.
        overworld.getChunkSource().save(true);
        remove(portal);
        try {
            slots.savePortalChanges(arenas);
        } catch (IllegalStateException failure) {
            add(portal);
            pendingValidation.add(portal.anchor());
            throw failure;
        }
    }

    private static boolean keepsPortal(ServerLevel arenas, ArenaSlots slots, Structure portal) {
        var reservation = slots.reservationForPortal(portal.anchor()).orElse(null);
        return reservation != null && (slots.hasVictory(reservation) || arenas.players().stream().anyMatch(
                player -> player.isAlive() && slots.containsPlayer(reservation, player)));
    }

    Map<UUID, BlockPos> waiting() {
        return waiting;
    }

    boolean add(Structure portal) {
        if (portal.blocks().keySet().stream().anyMatch(members::containsKey)) {
            return false;
        }
        anchors.put(portal.anchor(), portal);
        portal.blocks().keySet().forEach(pos -> members.put(pos, portal));
        return true;
    }

    void remove(Structure portal) {
        anchors.remove(portal.anchor());
        portal.blocks().keySet().forEach(members::remove);
        pendingValidation.remove(portal.anchor());
    }

    ListTag save() {
        ListTag portals = new ListTag();
        for (Structure portal : anchors.values()) {
            CompoundTag tag = new CompoundTag();
            tag.putLong("Anchor", portal.anchor().asLong());
            tag.putString("Element", portal.element().toString());
            tag.putBoolean("NeedsValidation", pendingValidation.contains(portal.anchor()));
            ListTag blocks = new ListTag();
            portal.blocks().forEach((pos, state) -> {
                CompoundTag block = new CompoundTag();
                block.putLong("Pos", pos.asLong());
                block.put("State", NbtUtils.writeBlockState(state));
                blocks.add(block);
            });
            tag.put("Blocks", blocks);
            portals.add(tag);
        }
        return portals;
    }

    void load(ListTag portals) {
        for (Tag entry : portals) {
            CompoundTag tag = (CompoundTag) entry;
            Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
            for (Tag member : tag.getList("Blocks", Tag.TAG_COMPOUND)) {
                CompoundTag block = (CompoundTag) member;
                if (blocks.putIfAbsent(BlockPos.of(block.getLong("Pos")),
                        NbtUtils.readBlockState(block.getCompound("State"))) != null) {
                    throw new IllegalArgumentException("Duplicate portal member");
                }
            }
            BlockPos anchor = BlockPos.of(tag.getLong("Anchor"));
            if (!add(new Structure(anchor,
                    ResourceLocation.tryParse(tag.getString("Element")), blocks))) {
                throw new IllegalArgumentException("Overlapping saved portal structures");
            }
            if (tag.getBoolean("NeedsValidation")) {
                pendingValidation.add(anchor);
            }
        }
    }
}
