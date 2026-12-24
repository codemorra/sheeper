package de.codemorra.sheeper.world.arena;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.block.ArenaBarrierBlock;
import de.codemorra.sheeper.config.ArenaConfig;
import de.codemorra.sheeper.entity.LeviaramCalls;
import de.codemorra.sheeper.entity.LeviaramEntity;
import de.codemorra.sheeper.event.ArenaPortalCollapsedEvent;
import de.codemorra.sheeper.registry.ModBlocks;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;

/** Owns the durable reservations, queued builds and cleanup of the shared arena dimension. */
public final class ArenaSlots extends SavedData {
    private static final String FILE_NAME = "sheeper_arena_slots";
    private static final int PLACEMENT_Y = 96;
    private static final int CHUNKS_PER_TICK = 4;
    // Caps the work of one tick by written blocks, because the mountain range makes chunks differ a lot in cost.
    private static final int BUILD_BLOCKS_PER_TICK = 16000;
    private static final int FORMAT = 1;

    private final Map<Long, Slot> slots = new LinkedHashMap<>();
    private final Map<BlockPos, Slot> portals = new LinkedHashMap<>();
    private final ArenaPortals portalStructures = new ArenaPortals();
    private final Map<UUID, Slot> bosses = new LinkedHashMap<>();
    private final Set<Slot> closingEncounters = new LinkedHashSet<>();
    private final LeviaramCalls bossCalls = new LeviaramCalls();
    private final ArrayDeque<Slot> builds = new ArrayDeque<>();
    private final ArrayDeque<Slot> cleanups = new ArrayDeque<>();
    private long nextSlotId;
    /**
     * Horizontal reach beyond an arena above the void in which its darkness keeps surrounding a player: far past
     * any jump off its edge, and well inside the gap to the next cell.
     */
    static final int VOID_SURROUNDINGS = 64;
    private boolean readable = true;

    public enum State {
        BUILDING, READY, RELEASING, FREE
    }

    /**
     * Frozen inputs and measured footprint for one use of a slot. Portal positions are in the overworld.
     * The {@code settings} hold the element, the layout and the element's generation settings. The {@code code} is
     * the arena code of the core that activated the portal, empty if it had none.
     */
    public record Reservation(long slotId, UUID id, ArenaSettings settings, BlockPos origin, BlockPos min,
            BlockPos max, BlockPos portal, long seed, int targetArea, int actualArea, String code) {
        public ResourceLocation element() {
            return settings.element();
        }

        public ResourceLocation template() {
            return settings.templateId();
        }

        BoundingBox footprint() {
            return BoundingBox.fromCorners(min, max);
        }

        boolean covers(BlockPos pos) {
            return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                    && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                    && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
        }
    }

    private ArenaSlots() {
    }

    /** Gets arena data without silently replacing an unreadable reservation file. */
    public static ArenaSlots get(ServerLevel level) {
        if (!SheeperArenas.DIMENSION.equals(level.dimension())) {
            throw new IllegalArgumentException("Slot data belongs to the Sheeper arena dimension");
        }
        var storage = level.getDataStorage();
        ArenaSlots data = storage.get(ArenaSlots::load, FILE_NAME);
        if (data == null) {
            data = new ArenaSlots();
            Path world = level.getServer().getWorldPath(LevelResource.ROOT);
            Path file = DimensionType.getStorageFolder(level.dimension(), world).resolve("data/" + FILE_NAME + ".dat");
            data.readable = Files.notExists(file);
            storage.set(FILE_NAME, data);
        }
        return data;
    }

    /**
     * Reserves a clean cell or returns the current reservation for the same overworld portal.
     * The saved arena wins over later settings, area or seed requests.
     *
     * @param settings the element, layout and generation settings of a new arena
     * @param area the target area of the interior in blocks squared
     * @param code the canonical arena code of the activating core, empty if it had none
     * @return the reservation, or empty when the world border leaves no room
     */
    public Optional<Reservation> reserve(ServerLevel level, BlockPos overworldPortal, ArenaSettings settings,
            int area, long seed, String code) {
        requireReadable();
        Slot existing = portals.get(overworldPortal);
        if (existing != null) {
            return Optional.of(existing.reservation);
        }
        if (!ArenaSizeLimits.allows(area)) {
            throw new IllegalArgumentException("Invalid area for a new arena: " + area);
        }

        ArenaTemplate template = settings.newTemplate(area, seed);
        Slot slot = null;
        for (Slot candidate : slots.values()) {
            if (candidate.state == State.FREE && candidate.cell.fits(level.getWorldBorder())
                    && candidate.cell.contains(place(template, candidate.cell).footprint())) {
                slot = candidate;
                break;
            }
        }
        boolean newSlot = slot == null;
        if (newSlot) {
            var cells = slots.values().stream().map(existingSlot -> existingSlot.cell).toList();
            var cell = ArenaGrid.find(level.getWorldBorder(), ArenaShape.MAX_HALF_SPAN, cells);
            if (cell.isEmpty()) {
                return Optional.empty();
            }
            slot = new Slot(nextSlotId++, cell.get());
            slots.put(slot.id, slot);
        }

        ArenaPlacement placement = place(template, slot.cell);
        BoundingBox footprint = placement.footprint();
        Reservation reservation = new Reservation(slot.id, UUID.randomUUID(), settings, placement.origin(),
                new BlockPos(footprint.minX(), footprint.minY(), footprint.minZ()),
                new BlockPos(footprint.maxX(), footprint.maxY(), footprint.maxZ()),
                overworldPortal.immutable(), seed, area, template.area(), code);
        slot.reservation = reservation;
        slot.placement = placement;
        slot.state = State.BUILDING;
        setDirty();
        try {
            checkpoint(level);
        } catch (IllegalStateException failure) {
            slot.clear();
            if (newSlot) {
                slots.remove(slot.id);
                nextSlotId--;
            }
            throw failure;
        }
        portals.put(reservation.portal(), slot);
        builds.addLast(slot);
        return Optional.of(reservation);
    }

    /** Returns the current state only while the same arena instance owns the slot. */
    public Optional<State> state(Reservation reservation) {
        return current(reservation).map(slot -> slot.state);
    }

    /** Returns the weather stage of an arena while the same arena instance owns the slot; sunny until it is set. */
    public Optional<LightningArenaWeather> weather(Reservation reservation) {
        return current(reservation).map(slot -> slot.weather);
    }

    /**
     * Sets the weather stage of an arena; its players receive it with their next boundary update.
     *
     * @return whether the arena instance still owns its slot
     */
    public boolean setWeather(Reservation reservation, LightningArenaWeather weather) {
        Optional<Slot> slot = current(reservation);
        slot.ifPresent(current -> {
            current.weather = weather;
            setDirty();
        });
        return slot.isPresent();
    }

    /** Returns the weather stage of the arena a placement belongs to; sunny for a placement of no slot. */
    LightningArenaWeather weather(ArenaPlacement placement) {
        for (Slot slot : slots.values()) {
            if (slot.placement == placement && slot.reservation != null) {
                return slot.weather;
            }
        }
        return LightningArenaWeather.SUNNY;
    }

    /** Returns the vortex of the arena a placement belongs to; null without one and for a placement of no slot. */
    @Nullable
    ArenaVortex vortex(ServerLevel level, ArenaPlacement placement) {
        for (Slot slot : slots.values()) {
            if (slot.placement == placement && slot.reservation != null) {
                if (slot.preRound != null) {
                    return ArenaVortex.of(placement, slot.preRound);
                }
                return slot.encounter != null && level.getEntity(slot.encounter.bossId()) instanceof LeviaramEntity boss
                        && boss.isAppearanceVortexTurning() ? ArenaVortex.swollen(placement) : null;
            }
        }
        return null;
    }

    /**
     * Returns how the barriers of the arena a placement belongs to look: hidden without a running fight, locked while
     * its entry is closed, shown otherwise and for a placement of no slot.
     */
    ArenaBarrierBlock.Visibility barrierVisibility(ArenaPlacement placement, UUID player) {
        for (Slot slot : slots.values()) {
            if (slot.placement == placement && slot.reservation != null) {
                ArenaEntry entry = slot.entry;
                if (entry == null || entry.stage() == ArenaEntry.Stage.WAITING) {
                    return ArenaBarrierBlock.Visibility.HIDDEN;
                }
                return entry.mayJoin(player) ? ArenaBarrierBlock.Visibility.SHOWN : ArenaBarrierBlock.Visibility.LOCKED;
            }
        }
        return ArenaBarrierBlock.Visibility.SHOWN;
    }

    ArenaPortals portalStructures() {
        return portalStructures;
    }

    boolean isReadable() {
        return readable;
    }

    /** Returns the arena bound to this Overworld anchor. An arena being cleaned up is no longer bound. */
    public Optional<Reservation> reservationForPortal(BlockPos anchor) {
        Slot slot = portals.get(anchor);
        return slot == null ? Optional.empty() : Optional.of(slot.reservation);
    }

    boolean containsPlayer(Reservation reservation, ServerPlayer player) {
        return current(reservation).filter(slot -> slot.state != State.RELEASING
                && slot.placement().contains(player.blockPosition())).isPresent();
    }

    /**
     * Associates an existing, tracked boss with a ready arena and persists the association. During the return window
     * after a victory this starts a new encounter: the countdown ends and the defeated boss no longer belongs to the
     * arena.
     *
     * @return whether the boss is the arena's encounter boss afterwards
     */
    public boolean startEncounter(ServerLevel level, Reservation reservation, LivingEntity boss) {
        Slot slot = current(reservation).orElse(null);
        UUID bossId = boss.getUUID();
        if (slot == null || slot.state != State.READY || boss.level != level || !boss.isAlive()
                || level.getEntity(bossId) != boss || !slot.placement().contains(boss.blockPosition())) {
            return false;
        }
        ArenaEncounter previous = slot.encounter;
        if (previous != null && previous.phase() != ArenaEncounter.Phase.VICTORY) {
            return previous.phase() == ArenaEncounter.Phase.ACTIVE && previous.bossId().equals(bossId);
        }
        if (bosses.containsKey(bossId)) {
            return false;
        }
        if (boss instanceof Mob mob) {
            mob.setPersistenceRequired();
        }
        // The entity is stored separately from the slot. Flush it before committing its UUID.
        level.save(null, true, false);
        // A boss summoned early ends the round of regular mobs; those in unloaded chunks are refused when they load.
        ArenaPreRound preRound = slot.preRound;
        slot.preRound = null;
        // The boss's appearance starts its fight.
        slot.entry = ArenaEntry.fightingFrom(ArenaConfig.entryWindowTicks());
        try {
            saveEncounter(level, slot, new ArenaEncounter(bossId, ArenaEncounter.Phase.ACTIVE, 0));
        } catch (IllegalStateException failure) {
            slot.entry = null;
            slot.preRound = preRound;
            throw failure;
        }
        if (preRound != null) {
            preRound.alive().keySet().stream().map(level::getEntity).filter(Objects::nonNull).forEach(Entity::discard);
        }
        if (previous != null) {
            bosses.remove(previous.bossId());
            closingEncounters.remove(slot);
        }
        bosses.put(bossId, slot);
        return true;
    }

    /**
     * Starts the round of regular mobs of a ready arena with the arrival of its first player. An arena has only one
     * round: nothing happens while it runs and once the arena has had a boss.
     */
    void startPreRound(ServerLevel level, Reservation reservation) {
        Slot slot = current(reservation).orElse(null);
        if (slot != null && slot.state == State.READY && slot.preRound == null && slot.encounter == null) {
            slot.preRound = ArenaPreRounds.create(reservation.element(), slot.placement(), level.random);
            setDirty();
        }
    }

    /** Returns the running round of regular mobs of an arena; read it only. */
    public Optional<ArenaPreRound> preRound(Reservation reservation) {
        return current(reservation).map(slot -> slot.preRound);
    }

    /** Returns whether a mob belongs to the living ones of a running round; also true while the data is unreadable. */
    public boolean isInPreRound(UUID mob) {
        return !readable || slots.values().stream().anyMatch(slot -> slot.preRound != null
                && slot.preRound.contains(mob));
    }

    /** Counts a killed mob if it belongs to the running round of an arena, whose boss then screams in the distance. */
    public void recordPreRoundDeath(ServerLevel level, Entity mob) {
        for (Slot slot : slots.values()) {
            if (slot.preRound != null && slot.preRound.remove(mob.getUUID())) {
                setDirty();
                Reservation reservation = slot.reservation;
                bossCalls.call(level, ArenaLook.at(level, mob.blockPosition()),
                        ArenaPreRounds.bossPlace(slot.placement()),
                        player -> reservation.covers(player.blockPosition()), slot.preRound.progress());
            }
        }
    }

    private void tickPreRounds(ServerLevel level) {
        bossCalls.tick(level);
        // The boss's appearance saves the level and ends its arena's round.
        for (Slot slot : List.copyOf(slots.values())) {
            if (slot.preRound != null && slot.state == State.READY
                    && ArenaPreRounds.tick(level, this, slot.reservation, slot.preRound)) {
                setDirty();
            }
        }
    }

    /** Records a registered boss's defeat and opens its return window once. */
    public boolean recordVictory(ServerLevel level, UUID bossId) {
        if (!readable) {
            return false;
        }
        Slot slot = bosses.get(bossId);
        if (slot == null || slot.state != State.READY || slot.encounter.phase() != ArenaEncounter.Phase.ACTIVE) {
            return false;
        }
        saveEncounter(level, slot, new ArenaEncounter(bossId, ArenaEncounter.Phase.VICTORY, ArenaEncounter.RETURN_TICKS));
        // The entry rules end with the fight; the saved victory no longer carries them.
        slot.entry = null;
        closingEncounters.add(slot);
        return true;
    }

    /**
     * Returns the entry rules of a boss's running encounter. Read them only; they change through this class.
     *
     * @return the rules, or empty when the boss has no running encounter
     */
    public Optional<ArenaEntry> entry(UUID bossId) {
        Slot slot = bosses.get(bossId);
        return readable && slot != null && slot.entry != null ? Optional.of(slot.entry) : Optional.empty();
    }

    /**
     * Returns the entry rules of the running encounter of the arena whose footprint contains a position.
     *
     * @return the rules, or empty outside every arena and without a running encounter
     */
    Optional<ArenaEntry> entryAt(BlockPos pos) {
        Slot slot = slotAt(pos);
        return slot != null && slot.state == State.READY ? Optional.ofNullable(slot.entry) : Optional.empty();
    }

    /**
     * Returns the entry rules of the running encounter of an arena.
     *
     * @return the rules, or empty for an arena that is not ready or has no running encounter
     */
    Optional<ArenaEntry> entry(Reservation reservation) {
        return current(reservation).filter(slot -> slot.state == State.READY).map(slot -> slot.entry);
    }

    /**
     * Starts the fight of a waiting boss at once, for example when a player hits it.
     *
     * @return whether the fight started now
     */
    public boolean startFight(UUID bossId) {
        boolean started = entry(bossId).map(entry -> entry.startFight(ArenaConfig.entryWindowTicks())).orElse(false);
        if (started) {
            setDirty();
        }
        return started;
    }

    /**
     * Ends the entry lock once a boss has fully recovered in its home zone: it waits for its next fight. Refused until
     * the lock's minimum time has passed.
     *
     * @return whether the lock ended now
     */
    public boolean completeRecovery(UUID bossId) {
        boolean completed = entry(bossId).map(ArenaEntry::completeRecovery).orElse(false);
        if (completed) {
            setDirty();
        }
        return completed;
    }

    /**
     * Advances the entry rules of every running encounter. Players count as present in the fight area of the arena
     * they are in, and also while their body still touches its barrier, so a fighter on the way out leaves only once
     * through it; an arena without players skips the fight area check, so its template need not be restored.
     */
    private void tickEntries(ServerLevel level) {
        double startDistance = ArenaEntry.START_DISTANCE * ArenaEntry.START_DISTANCE;
        for (Slot slot : slots.values()) {
            if (slot.entry == null || slot.state != State.READY) {
                continue;
            }
            Entity boss = level.getEntity(slot.encounter.bossId());
            Set<UUID> present = new LinkedHashSet<>();
            boolean near = false;
            for (ServerPlayer player : level.players()) {
                if (player.isAlive() && !player.isRemoved() && !player.isSpectator() && !player.isCreative()
                        && slot.reservation.covers(player.blockPosition())
                        && (slot.placement().isInFightArea(player.position()) || touchesBarrier(level, player))) {
                    present.add(player.getUUID());
                    near |= boss != null && boss.distanceToSqr(player) <= startDistance;
                }
            }
            slot.entry.tick(present, near, ArenaBosses.recovers(slot.reservation.element()),
                    ArenaConfig.entryWindowTicks());
            setDirty();
        }
    }

    /** Returns the encounter only while this reservation still owns its arena slot. */
    public Optional<ArenaEncounter> encounter(Reservation reservation) {
        return current(reservation).map(slot -> slot.encounter);
    }

    /** Allows the active boss to regenerate while there are no living visitors in its arena. */
    public boolean mayRegenerate(ServerLevel level, UUID bossId) {
        Slot slot = bosses.get(bossId);
        return readable && slot != null && slot.state == State.READY
                && slot.encounter.phase() == ArenaEncounter.Phase.ACTIVE
                && level.players().stream().noneMatch(player -> player.isAlive()
                        && slot.placement().contains(player.blockPosition()));
    }

    boolean hasVictory(Reservation reservation) {
        return encounter(reservation).filter(encounter -> encounter.phase() != ArenaEncounter.Phase.ACTIVE).isPresent();
    }

    /** Returns whether the entity is the boss of a running, not yet won encounter. */
    boolean isActiveBoss(UUID bossId) {
        Slot slot = bosses.get(bossId);
        return readable && slot != null && slot.encounter.phase() == ArenaEncounter.Phase.ACTIVE;
    }

    /** A chunk may still contain the pre-defeat entity when the victory checkpoint reached disk first. */
    public boolean isDefeatedBoss(UUID bossId) {
        Slot slot = bosses.get(bossId);
        return readable && slot != null && slot.encounter.phase() != ArenaEncounter.Phase.ACTIVE;
    }

    private void saveEncounter(ServerLevel level, Slot slot, ArenaEncounter encounter) {
        ArenaEncounter previous = slot.encounter;
        slot.encounter = encounter;
        setDirty();
        try {
            checkpoint(level);
        } catch (IllegalStateException failure) {
            slot.encounter = previous;
            throw failure;
        }
    }

    private void tickClosingEncounters(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        // Retirement changes this set, and teleports fire Forge callbacks.
        for (Slot slot : List.copyOf(closingEncounters)) {
            if (slot.state != State.READY) {
                continue;
            }
            switch (slot.encounter.phase()) {
                case VICTORY -> tickReturnWindow(level, overworld, slot);
                case COLLAPSING -> tickCollapse(level, overworld, slot);
                case RETIRING -> retireWonPortal(level, overworld, slot);
                case ACTIVE -> throw new IllegalStateException("Active encounter scheduled for closing");
            }
        }
    }

    private void tickReturnWindow(ServerLevel level, ServerLevel overworld, Slot slot) {
        ArenaEncounter encounter = slot.encounter;
        Reservation reservation = slot.reservation;
        var players = level.getPlayers(player -> player.isAlive() && containsPlayer(reservation, player));
        if (players.isEmpty()) {
            startCollapse(level, overworld, slot);
            return;
        }
        int previous = encounter.remainingReturnTicks();
        if (previous > 1) {
            slot.encounter = new ArenaEncounter(encounter.bossId(), encounter.phase(), previous - 1);
            setDirty();
            return;
        }
        if (previous == 1) {
            saveEncounter(level, slot, new ArenaEncounter(encounter.bossId(), encounter.phase(), 0));
        } else if (level.getGameTime() % 20 != 0) {
            // Retry a blocked or cancelled teleport without repeating the search on every tick.
            return;
        }
        boolean everyoneReturned = true;
        for (ServerPlayer player : players) {
            everyoneReturned &= ArenaTravel.returnToOverworld(player, reservation.portal());
        }
        if (everyoneReturned) {
            startCollapse(level, overworld, slot);
        }
    }

    private void startCollapse(ServerLevel level, ServerLevel overworld, Slot slot) {
        saveEncounter(level, slot, new ArenaEncounter(slot.encounter.bossId(), ArenaEncounter.Phase.COLLAPSING,
                ArenaEncounter.COLLAPSE_TICKS));
        ArenaPortalCollapse.pulse(overworld, slot.reservation.portal());
    }

    private void tickCollapse(ServerLevel level, ServerLevel overworld, Slot slot) {
        ArenaEncounter encounter = slot.encounter;
        int remaining = encounter.remainingTicks() - 1;
        if (remaining == 0) {
            // Claim the finale before emitting it. Replay after a crash only removes the structure.
            saveEncounter(level, slot, new ArenaEncounter(encounter.bossId(), ArenaEncounter.Phase.RETIRING, 0));
            ArenaPortals.Structure portal = portalStructures.anchor(slot.reservation.portal());
            retireWonPortal(level, overworld, slot);
            ArenaPortalCollapse.finale(overworld, portal != null ? portal.blocks().keySet()
                    : List.of(slot.reservation.portal()));
        } else {
            ArenaEncounter next = new ArenaEncounter(encounter.bossId(), ArenaEncounter.Phase.COLLAPSING, remaining);
            if (remaining % ArenaPortalCollapse.PULSE_INTERVAL == 0) {
                saveEncounter(level, slot, next);
                ArenaPortalCollapse.pulse(overworld, slot.reservation.portal());
            } else {
                slot.encounter = next;
                setDirty();
            }
        }
    }

    private void retireWonPortal(ServerLevel level, ServerLevel overworld, Slot slot) {
        Reservation reservation = slot.reservation;
        ArenaPortals.Structure portal = portalStructures.anchor(reservation.portal());
        if (portal != null) {
            portalStructures.removeStructure(overworld, level, this, portal);
        }
        if (requestCleanup(level, reservation)) {
            MinecraftForge.EVENT_BUS.post(new ArenaPortalCollapsedEvent(overworld, reservation));
        }
    }

    void savePortalChanges(ServerLevel level) {
        requireReadable();
        setDirty();
        checkpoint(level);
    }

    @Nullable
    ArenaPlacement placementAt(BlockPos pos) {
        Slot slot = slotAt(pos);
        if (slot == null || slot.state == State.RELEASING) {
            return null;
        }
        ArenaPlacement placement = slot.placement();
        return placement.contains(pos) ? placement : null;
    }

    /**
     * Finds the arena above the void around a position outside the arena volume, for example the position of a
     * player falling past its edge or below its plateau: within {@link #VOID_SURROUNDINGS} blocks of its footprint,
     * at any height.
     *
     * @return the placement, or null if no arena above the void is that near or it is being cleaned up
     */
    @Nullable
    ArenaPlacement voidPlacementAround(BlockPos pos) {
        Slot slot = voidSlotAround(pos);
        return slot == null ? null : slot.placement();
    }

    /**
     * Finds the arena a player at a position belongs to: the arena containing it, or the arena above the void around
     * it (see {@link #voidPlacementAround}), for a player falling past its edge or below its plateau.
     *
     * @return the reservation, empty outside every arena and while an arena is being cleaned up
     */
    Optional<Reservation> reservationAround(BlockPos pos) {
        return reservationAt(pos).or(() -> Optional.ofNullable(voidSlotAround(pos)).map(slot -> slot.reservation));
    }

    @Nullable
    private Slot voidSlotAround(BlockPos pos) {
        if (!readable) {
            return null;
        }
        for (Slot slot : slots.values()) {
            Reservation reservation = slot.reservation;
            if (reservation != null && slot.state != State.RELEASING
                    && pos.getX() >= reservation.min().getX() - VOID_SURROUNDINGS
                    && pos.getX() <= reservation.max().getX() + VOID_SURROUNDINGS
                    && pos.getZ() >= reservation.min().getZ() - VOID_SURROUNDINGS
                    && pos.getZ() <= reservation.max().getZ() + VOID_SURROUNDINGS) {
                return slot.placement().boundary().voidEdge() ? slot : null;
            }
        }
        return null;
    }

    /**
     * Finds the arena that contains a position.
     *
     * @return the reservation, empty outside every arena and while an arena is being cleaned up
     */
    public Optional<Reservation> reservationAt(BlockPos pos) {
        Slot slot = slotAt(pos);
        return slot != null && slot.state != State.RELEASING && slot.placement().contains(pos)
                ? Optional.of(slot.reservation) : Optional.empty();
    }

    boolean protects(BlockPos pos) {
        if (!readable) {
            return true;
        }
        Slot slot = slotAt(pos);
        return slot != null && (slot.state == State.RELEASING || pos.getY() == slot.reservation.min().getY()
                || slot.placement().contains(pos));
    }

    Optional<ArenaPlacement> readyPlacement(Reservation reservation) {
        return current(reservation).filter(slot -> slot.state == State.READY).map(Slot::placement);
    }

    @Nullable
    private Slot slotAt(BlockPos pos) {
        if (readable) {
            for (Slot slot : slots.values()) {
                if (slot.reservation != null && slot.reservation.covers(pos)) {
                    return slot;
                }
            }
        }
        return null;
    }

    /** Stops any remaining build work and persists the cleanup obligation before terrain may be removed. */
    public boolean requestCleanup(ServerLevel level, Reservation reservation) {
        Slot slot = current(reservation).orElse(null);
        if (slot == null) {
            return false;
        }
        if (slot.state != State.RELEASING) {
            State previous = slot.state;
            int previousProgress = slot.progress;
            slot.state = State.RELEASING;
            slot.progress = 0;
            setDirty();
            try {
                checkpoint(level);
            } catch (IllegalStateException failure) {
                slot.state = previous;
                slot.progress = previousProgress;
                throw failure;
            }
            builds.remove(slot);
            closingEncounters.remove(slot);
            // The released instance keeps its cell until cleanup ends, but no longer its portal:
            // a portal reactivated at the same anchor is a new instance with its own cell.
            portals.remove(slot.reservation.portal(), slot);
            slot.placement = null;
            slot.cursor = 0;
            cleanups.addLast(slot);
        }
        return true;
    }

    private void finishCleanup(ServerLevel level, Slot slot) {
        // Flush both terrain and the separate entity storage before making the cell reusable.
        level.save(null, true, false);
        slot.state = State.FREE;
        setDirty();
        try {
            checkpoint(level);
        } catch (IllegalStateException failure) {
            slot.state = State.RELEASING;
            throw failure;
        }
        if (slot.encounter != null) {
            bosses.remove(slot.encounter.bossId());
        }
        slot.clear();
    }

    /** Advances pending placements and cleanup on the arena dimension's server thread. */
    public void tick(ServerLevel level) {
        if (!readable) {
            return;
        }
        int budget = BUILD_BLOCKS_PER_TICK;
        while (budget > 0 && !builds.isEmpty()) {
            Slot slot = builds.getFirst();
            ArenaPlacement placement = slot.placement();
            budget -= Math.max(1, placement.prepareChunk(level, slot.cursor));
            if (slot.cursor + 1 == placement.chunkCount()) {
                // A saved READY state must never outrun asynchronous chunk writes.
                level.getChunkSource().save(true);
                slot.state = State.READY;
                slot.placement = null;
            }
            slot.progress = Math.max(slot.progress, ++slot.cursor);
            builds.removeFirst();
            if (slot.state == State.BUILDING) {
                builds.addLast(slot);
            }
            setDirty();
        }
        if (!cleanups.isEmpty()) {
            tickCleanup(level);
        }
        tickClosingEncounters(level);
        tickPreRounds(level);
        tickEntries(level);
        tickStorms(level);
    }

    private static boolean touchesBarrier(ServerLevel level, ServerPlayer player) {
        var body = player.getBoundingBox();
        for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(body.minX), Mth.floor(body.minY), Mth.floor(body.minZ),
                Mth.floor(body.maxX), Mth.floor(body.maxY), Mth.floor(body.maxZ))) {
            if (level.getBlockState(pos).is(ModBlocks.ARENA_BARRIER.get())) {
                return true;
            }
        }
        return false;
    }

    /** Lets the storm stage strike outside the playable area of each lightning arena that players are in. */
    private void tickStorms(ServerLevel level) {
        for (Slot slot : slots.values()) {
            // Only arenas with players: the placement is already restored for them, and nobody else sees the strikes.
            if (slot.state == State.READY && slot.weather == LightningArenaWeather.STORM
                    && level.players().stream().anyMatch(player -> slot.reservation.covers(player.blockPosition()))) {
                LightningArenaStrikes.tick(level, slot.placement());
            }
        }
    }

    private void tickCleanup(ServerLevel level) {
        Slot slot = cleanups.getFirst();
        if (slot.cleanup == null) {
            slot.cleanup = new ArenaCleanup(slot.reservation.footprint());
        }
        ArenaCleanup cleanup = slot.cleanup;
        if (cleanup.hasPlayers(level)) {
            // Recheck earlier chunks after the players leave the area.
            cleanup.restartPass();
            cleanups.addLast(cleanups.removeFirst());
            return;
        }
        boolean complete = cleanup.advance(level, CHUNKS_PER_TICK);
        if (cleanup.progress() > slot.progress) {
            slot.progress = cleanup.progress();
            setDirty();
        }
        if (complete) {
            finishCleanup(level, slot);
            cleanups.removeFirst();
        }
    }

    private Optional<Slot> current(Reservation reservation) {
        requireReadable();
        Slot slot = slots.get(reservation.slotId());
        return slot != null && slot.reservation != null && reservation.id().equals(slot.reservation.id())
                ? Optional.of(slot) : Optional.empty();
    }

    private static ArenaPlacement place(ArenaTemplate template, ArenaGrid.Cell cell) {
        BlockPos center = template.center();
        return new ArenaPlacement(template, new BlockPos(cell.x() - center.getX(), PLACEMENT_Y,
                cell.z() - center.getZ()));
    }

    private void requireReadable() {
        if (!readable) {
            throw new IllegalStateException("Arena slot data could not be loaded");
        }
    }

    private void checkpoint(ServerLevel level) {
        level.getDataStorage().save();
        if (isDirty()) {
            throw new IllegalStateException("Could not save arena slot data");
        }
    }

    static ArenaSlots load(CompoundTag tag) {
        ArenaSlots data = new ArenaSlots();
        try {
            if (tag.getInt("Format") != FORMAT) {
                throw new IllegalArgumentException("Unsupported arena slot data format");
            }
            data.portalStructures.load(tag.getList("OverworldPortals", Tag.TAG_COMPOUND));
            for (Tag entry : tag.getList("Slots", Tag.TAG_COMPOUND)) {
                Slot slot = Slot.load((CompoundTag) entry);
                if (data.slots.putIfAbsent(slot.id, slot) != null
                        || data.slots.values().stream().anyMatch(other -> other != slot && slot.cell.overlaps(other.cell))
                        || (slot.reservation != null && slot.state != State.RELEASING
                                && data.portals.putIfAbsent(slot.reservation.portal(), slot) != null)) {
                    throw new IllegalArgumentException("Conflicting saved arena slots");
                }
                data.nextSlotId = Math.max(data.nextSlotId, slot.id + 1);
                if (slot.encounter != null) {
                    if (data.bosses.putIfAbsent(slot.encounter.bossId(), slot) != null) {
                        throw new IllegalArgumentException("Conflicting saved arena bosses");
                    }
                    if (slot.state == State.READY && slot.encounter.phase() != ArenaEncounter.Phase.ACTIVE) {
                        data.closingEncounters.add(slot);
                    }
                }
                if (slot.state == State.BUILDING) {
                    // Recheck the chunk markers from the beginning. An autosave may have only
                    // persisted some of the chunks counted in the previous process.
                    data.builds.addLast(slot);
                } else if (slot.state == State.RELEASING) {
                    // Scan from the beginning. Saved progress does not guarantee that terrain
                    // and entity files had both flushed before an interruption.
                    data.cleanups.addLast(slot);
                }
            }
        } catch (IllegalArgumentException failure) {
            data.readable = false;
            SheeperMod.LOGGER.error("Could not load arena reservations", failure);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag entries = new ListTag();
        slots.values().forEach(slot -> entries.add(slot.save()));
        tag.putInt("Format", FORMAT);
        tag.put("Slots", entries);
        tag.put("OverworldPortals", portalStructures.save());
        return tag;
    }

    @Override
    public void save(File file) {
        if (!isDirty() || !readable) {
            return;
        }
        CompoundTag root = new CompoundTag();
        root.put("data", save(new CompoundTag()));
        root.putInt("DataVersion", SharedConstants.getCurrentVersion().getDataVersion().getVersion());
        Path target = file.toPath();
        try {
            Path temporary = Files.createTempFile(target.getParent(), FILE_NAME, ".tmp");
            try {
                NbtIo.writeCompressed(root, temporary.toFile());
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                setDirty(false);
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException failure) {
            SheeperMod.LOGGER.error("Could not save arena reservations to {}", file, failure);
        }
    }

    private static final class Slot {
        private final long id;
        private final ArenaGrid.Cell cell;
        private Reservation reservation;
        private ArenaPlacement placement;
        private ArenaCleanup cleanup;
        private ArenaEncounter encounter;
        // The entry rules of a running encounter; null without one and after victory.
        private ArenaEntry entry;
        // The round of regular mobs before the first boss; null before the first player and once a boss came.
        private ArenaPreRound preRound;
        private State state = State.FREE;
        private LightningArenaWeather weather = LightningArenaWeather.SUNNY;
        private int progress;
        private int cursor;

        Slot(long id, ArenaGrid.Cell cell) {
            this.id = id;
            this.cell = cell;
        }

        void clear() {
            state = State.FREE;
            weather = LightningArenaWeather.SUNNY;
            reservation = null;
            placement = null;
            cleanup = null;
            encounter = null;
            entry = null;
            preRound = null;
            progress = 0;
            cursor = 0;
        }

        ArenaPlacement placement() {
            if (placement == null) {
                ArenaTemplate template = reservation.settings().template(reservation.targetArea(), reservation.seed());
                ArenaPlacement restored = new ArenaPlacement(template, reservation.origin());
                if (template.area() != reservation.actualArea()
                        || !restored.footprint().equals(reservation.footprint())) {
                    throw new IllegalStateException("Arena template no longer matches reservation " + reservation.id());
                }
                placement = restored;
            }
            return placement;
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putLong("Slot", id);
            tag.putInt("CellX", cell.x());
            tag.putInt("CellZ", cell.z());
            tag.putInt("CellHalfSize", cell.halfSize());
            tag.putString("State", state.name());
            if (state != State.FREE) {
                tag.putUUID("Instance", reservation.id());
                tag.putString("Element", reservation.element().toString());
                tag.putString("Template", reservation.template().toString());
                tag.putLong("Origin", reservation.origin().asLong());
                tag.putLong("Min", reservation.min().asLong());
                tag.putLong("Max", reservation.max().asLong());
                tag.putLong("Portal", reservation.portal().asLong());
                tag.putLong("Seed", reservation.seed());
                tag.putInt("TargetArea", reservation.targetArea());
                reservation.settings().save(tag);
                tag.putInt("ActualArea", reservation.actualArea());
                tag.putString("Code", reservation.code());
                tag.putInt("Progress", progress);
                tag.putString("Weather", weather.serializedName());
                if (encounter != null) {
                    tag.put("Encounter", encounter.save());
                }
                if (entry != null) {
                    tag.put("Entry", entry.save());
                }
                if (preRound != null) {
                    tag.put("PreRound", preRound.save());
                }
            }
            return tag;
        }

        static Slot load(CompoundTag tag) {
            Slot slot = new Slot(tag.getLong("Slot"),
                    new ArenaGrid.Cell(tag.getInt("CellX"), tag.getInt("CellZ"), tag.getInt("CellHalfSize")));
            slot.state = State.valueOf(tag.getString("State"));
            if (slot.id < 0 || slot.cell.halfSize() <= ArenaGrid.BUFFER
                    || slot.cell.x() < slot.cell.halfSize() || slot.cell.z() < slot.cell.halfSize()) {
                throw new IllegalArgumentException("Invalid saved arena cell");
            }
            if (slot.state != State.FREE) {
                ArenaSettings settings = ArenaSettings.load(ResourceLocation.tryParse(tag.getString("Element")),
                        ResourceLocation.tryParse(tag.getString("Template")), tag);
                slot.reservation = new Reservation(slot.id, tag.getUUID("Instance"), settings,
                        BlockPos.of(tag.getLong("Origin")), BlockPos.of(tag.getLong("Min")), BlockPos.of(tag.getLong("Max")),
                        BlockPos.of(tag.getLong("Portal")), tag.getLong("Seed"), tag.getInt("TargetArea"),
                        tag.getInt("ActualArea"), tag.getString("Code"));
                if (!slot.cell.contains(slot.reservation.footprint())) {
                    throw new IllegalArgumentException("Invalid saved arena reservation");
                }
                slot.progress = tag.getInt("Progress");
                if (tag.contains("Weather", Tag.TAG_STRING)) {
                    slot.weather = LightningArenaWeather.byName(tag.getString("Weather"));
                    if (slot.weather == null) {
                        throw new IllegalArgumentException("Invalid saved arena weather");
                    }
                }
                if (tag.contains("PreRound", Tag.TAG_COMPOUND)) {
                    if (slot.state == State.BUILDING || tag.contains("Encounter", Tag.TAG_COMPOUND)) {
                        throw new IllegalArgumentException("Round of regular mobs in an unfinished arena or beside a boss");
                    }
                    slot.preRound = ArenaPreRound.load(tag.getCompound("PreRound"));
                }
                if (tag.contains("Encounter", Tag.TAG_COMPOUND)) {
                    if (slot.state == State.BUILDING) {
                        throw new IllegalArgumentException("Encounter in an unfinished arena");
                    }
                    slot.encounter = ArenaEncounter.load(tag.getCompound("Encounter"));
                    if (slot.encounter.phase() == ArenaEncounter.Phase.ACTIVE) {
                        // An encounter saved before its entry rules existed waits for its next fight.
                        slot.entry = tag.contains("Entry", Tag.TAG_COMPOUND)
                                ? ArenaEntry.load(tag.getCompound("Entry")) : ArenaEntry.waiting();
                    }
                }
            }
            return slot;
        }
    }
}
