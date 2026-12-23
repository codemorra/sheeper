package de.codemorra.sheeper.entity;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import de.codemorra.sheeper.entity.ElementalBoss.Element;
import de.codemorra.sheeper.world.ArenaLimits;
import de.codemorra.sheeper.world.arena.ArenaLook;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * The state and rules every elemental boss shares, whatever its body: its element, configured size and health, health
 * beyond Minecraft's limit, and its boss bar with the bar's audience. The boss's entity owns one and forwards its
 * lifecycle to it; the entity defines the synced size itself, because synced data is defined per entity class.
 */
public final class ElementalBossCore {
    /**
     * The bosses loaded in the server's levels. Their bars are updated every level tick, also while a boss's chunk no
     * longer ticks entities, so a player who left its arena loses its bar at once. Server thread only.
     */
    private static final Set<ElementalBossCore> LOADED = new HashSet<>();

    private final Mob mob;
    private final ElementalBoss boss;
    private final Element element;
    private final EntityDataAccessor<Float> size;
    private final ServerBossEvent bossEvent;

    /**
     * Makes the boss persistent; call {@link #initialize()} once the entity holds this core.
     *
     * @param boss the boss's entity
     * @param element the element fixed by the boss's entity type
     * @param size the entity's synced size multiplier
     */
    <B extends Mob & ElementalBoss> ElementalBossCore(B boss, Element element, EntityDataAccessor<Float> size) {
        this.mob = boss;
        this.boss = boss;
        this.element = element;
        this.size = size;
        bossEvent = new ServerBossEvent(boss.getDisplayName(), element.barColor, BossEvent.BossBarOverlay.PROGRESS);
        boss.setPersistenceRequired();
    }

    /** Applies the configured size and the full configured health on the server. */
    void initialize() {
        if (!mob.level.isClientSide) {
            mob.getEntityData().set(size, element.configuredSize());
            refreshConfiguredHealth();
            mob.setHealth(mob.getMaxHealth());
        }
    }

    Element element() {
        return element;
    }

    /**
     * Keeps the current health fraction when the server's configured maximum
     * changes.
     */
    void refreshConfiguredHealth() {
        // Minecraft's health stops at its limit; healthScale() covers the rest.
        double maximum = Math.min(boss.getConfiguredMaxHealth(), ArenaLimits.MAX_BOSS_HEALTH);
        AttributeInstance attribute = mob.getAttribute(Attributes.MAX_HEALTH);
        if (attribute.getBaseValue() != maximum) {
            float fraction = mob.getHealth() / mob.getMaxHealth();
            attribute.setBaseValue(maximum);
            mob.setHealth(fraction * mob.getMaxHealth());
        }
    }

    /**
     * Returns how many health points one point of the boss's real health stands for: above Minecraft's limit the
     * real health stays at the limit, and damage and healing shrink by this factor, so the health percentage moves
     * as if the boss had its full maximum. 1 within the limit and on the client.
     */
    float healthScale() {
        return mob.level.isClientSide ? 1.0F
                : (float) Math.max(1.0D, boss.getConfiguredMaxHealth() / ArenaLimits.MAX_BOSS_HEALTH);
    }

    /** Synchronizes the configured size and health and the bar; call on the server after the entity's tick. */
    void tickServer() {
        mob.getEntityData().set(size, element.configuredSize());
        if (mob.isAlive()) {
            refreshConfiguredHealth();
        }
        bossEvent.setName(mob.getDisplayName());
        bossEvent.setProgress(Mth.clamp(mob.getHealth() / mob.getMaxHealth(), 0.0F, 1.0F));
        if (mob.isAlive()) {
            boss.updateBossBarViewers();
        }
        bossEvent.setVisible(mob.isAlive());
    }

    /** Registers the boss for bar updates once it is part of a server level. */
    void addedToWorld() {
        // A refused chunk entity gets this call too, but is already removed.
        if (!mob.level.isClientSide && !mob.isRemoved()) {
            LOADED.add(this);
        }
    }

    void removedFromWorld() {
        LOADED.remove(this);
    }

    /** Cleans up the bar for every removal path, including chunk unloading. */
    void removed() {
        bossEvent.removeAllPlayers();
    }

    /**
     * Updates who sees the bars of a level's loaded bosses, whether or not they tick.
     *
     * @param level the server level whose bosses are updated
     */
    public static void updateBossBars(ServerLevel level) {
        for (ElementalBossCore core : List.copyOf(LOADED)) {
            if (core.mob.level == level && core.mob.isAlive()) {
                core.boss.updateBossBarViewers();
            }
        }
    }

    /**
     * Updates the bar's color and its audience, using the shortest distance to the captured arena cylinder. The color
     * comes first, so a player never sees another one.
     */
    void updateArenaBossBarViewers(BlockPos center, double radius, double minimumY, double maximumY,
            double displayDistance) {
        if (!(mob.level instanceof ServerLevel server)) {
            return;
        }
        bossEvent.setColor(switch (ArenaLook.at(server, mob.blockPosition())) {
            case NORMAL -> element.barColor;
            case VOID -> BossEvent.BossBarColor.PURPLE;
            case RAINBOW -> BossEvent.BossBarColor.PINK;
        });
        Vec3 origin = Vec3.atBottomCenterOf(center);
        double distanceSquared = displayDistance * displayDistance;
        for (ServerPlayer viewer : List.copyOf(bossEvent.getPlayers())) {
            if (viewer.level != server || viewer.isRemoved()
                    || distanceToArenaSquared(viewer, origin, radius, minimumY, maximumY) > distanceSquared) {
                bossEvent.removePlayer(viewer);
            }
        }
        for (ServerPlayer player : server.players()) {
            if (!player.isRemoved() && !bossEvent.getPlayers().contains(player)
                    && distanceToArenaSquared(player, origin, radius, minimumY, maximumY) <= distanceSquared) {
                bossEvent.addPlayer(player);
            }
        }
    }

    private static double distanceToArenaSquared(ServerPlayer player, Vec3 origin, double radius,
            double minimumY, double maximumY) {
        double radial = Math.max(0, Math.hypot(player.getX() - origin.x, player.getZ() - origin.z) - radius);
        double vertical = Math.max(0, Math.max(minimumY - player.getY(), player.getY() - maximumY));
        return radial * radial + vertical * vertical;
    }
}
