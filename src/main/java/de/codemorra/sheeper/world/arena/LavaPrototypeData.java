package de.codemorra.sheeper.world.arena;

import javax.annotation.Nullable;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Freezes the inputs for the one shared prototype when it is first selected. */
final class LavaPrototypeData extends SavedData {
    private static final String FILE_NAME = "sheeper_lava_prototype";
    private Selection selection;
    private ArenaPlacement placement;

    static LavaPrototypeData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(LavaPrototypeData::load, LavaPrototypeData::new, FILE_NAME);
    }

    private static LavaPrototypeData load(CompoundTag tag) {
        LavaPrototypeData data = new LavaPrototypeData();
        if (tag.contains("Area", Tag.TAG_INT) && tag.contains("Seed", Tag.TAG_LONG)) {
            data.selection = new Selection(tag.getInt("Area"), tag.getLong("Seed"));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        if (selection != null) {
            tag.putInt("Area", selection.area());
            tag.putLong("Seed", selection.seed());
        }
        return tag;
    }

    boolean select(ServerLevel level, int area, long seed) {
        Selection requested = new Selection(area, seed);
        if (selection != null) {
            return selection.equals(requested);
        }
        selection = requested;
        // A later config change must also preserve the inputs of a partially built arena.
        setDirty();
        level.getDataStorage().save();
        return true;
    }

    @Nullable
    ArenaPlacement placement() {
        if (placement == null && selection != null) {
            LavaArenaTemplate template = new LavaArenaTemplate(selection.area(), selection.seed());
            placement = new ArenaPlacement(template, SheeperArenas.LAVA_CENTER.offset(
                    -template.arrival().getX(), 0, -template.arrival().getZ()));
        }
        return placement;
    }

    private record Selection(int area, long seed) {
    }
}
