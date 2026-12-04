package de.codemorra.sheeper.event;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.SolidBucketItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Preserves the lava arena terrain and keeps player item teleports inside its shell. */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LavaArenaProtectionEvents {
    private LavaArenaProtectionEvents() {
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (isProtected(event.getLevel(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        var level = event.getLevel();
        if (isProtected(level, player.blockPosition()) || isProtected(level, event.getPos())
                || (event instanceof BlockEvent.EntityMultiPlaceEvent multiPlace
                        && multiPlace.getReplacedBlockSnapshots().stream()
                                .anyMatch(snapshot -> isProtected(level, snapshot.getPos())))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBucketUse(FillBucketEvent event) {
        // Forge posts this for both filling and emptying a fluid bucket.
        if (event.getTarget() instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && targetsArena(event.getLevel(), hit)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onSolidBucketUse(PlayerInteractEvent.RightClickBlock event) {
        // Powder snow swaps the held bucket before Forge can roll back the placement.
        if (event.getItemStack().getItem() instanceof SolidBucketItem && targetsArena(event.getLevel(), event.getHitVec())) {
            event.setUseItem(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level && isArenaLevel(level)) {
            var arena = SheeperArenas.existingLava(level);
            if (arena != null) {
                event.getAffectedBlocks().removeIf(arena::contains);
            }
        }
    }

    @SubscribeEvent
    public static void onPearlTeleport(EntityTeleportEvent.EnderPearl event) {
        // Vanilla moves the player to the impact point before applying the event's target.
        if (leavesArena(event.getPlayer(), event.getPearlEntity().position())
                || leavesArena(event.getPlayer(), event.getTarget())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onChorusTeleport(EntityTeleportEvent.ChorusFruit event) {
        if (event.getEntity() instanceof Player player && leavesArena(player, event.getTarget())) {
            event.setCanceled(true);
        }
    }

    private static boolean leavesArena(Player player, Vec3 target) {
        if (!(player.getLevel() instanceof ServerLevel level) || !isArenaLevel(level)) {
            return false;
        }
        var arena = SheeperArenas.existingLava(level);
        return arena != null && arena.contains(player.blockPosition())
                && !arena.containsInterior(player.getBoundingBox().move(target.subtract(player.position())));
    }

    private static boolean targetsArena(Level level, BlockHitResult hit) {
        return isProtected(level, hit.getBlockPos())
                || isProtected(level, hit.getBlockPos().relative(hit.getDirection()));
    }

    private static boolean isProtected(LevelAccessor level, BlockPos pos) {
        return level instanceof Level world && isArenaLevel(world) && SheeperArenas.protectsLavaPosition(world, pos);
    }

    private static boolean isArenaLevel(LevelAccessor level) {
        return level instanceof Level world && SheeperArenas.DIMENSION.equals(world.dimension());
    }
}
