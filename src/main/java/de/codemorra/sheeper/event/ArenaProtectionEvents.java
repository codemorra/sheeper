package de.codemorra.sheeper.event;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.world.arena.ArenaProtection;
import de.codemorra.sheeper.world.arena.ArenaPortals;
import de.codemorra.sheeper.world.arena.SheeperArenas;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.level.PistonEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Rejects game interactions affecting protected arena terrain or fixtures. */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ArenaProtectionEvents {
    private ArenaProtectionEvents() {
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (protectsBlock(event.getLevel(), event.getPos())) {
            event.setCanceled(true);
            PortalProtectionEvents.warnLocked(event.getPlayer(), event.getPos());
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
    public static void onBlockUse(PlayerInteractEvent.RightClickBlock event) {
        if (targetsArena(event.getLevel(), event.getHitVec())) {
            // Items such as bows and food must still be usable while aiming at terrain.
            event.setCancellationResult(event.getItemStack().getItem() instanceof BlockItem
                    ? InteractionResult.FAIL : InteractionResult.PASS);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onItemUse(PlayerInteractEvent.RightClickItem event) {
        var item = event.getItemStack().getItem();
        if ((item instanceof BoatItem || item instanceof SpawnEggItem)
                && isProtected(event.getLevel(), event.getEntity().blockPosition())) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onFixtureUse(PlayerInteractEvent.EntityInteract event) {
        if (isProtected(event.getLevel(), event.getTarget().blockPosition())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onFixtureUseAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (isProtected(event.getLevel(), event.getTarget().blockPosition())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onFixtureAttack(AttackEntityEvent event) {
        var target = event.getTarget();
        if ((target instanceof ArmorStand || target instanceof HangingEntity)
                && isProtected(event.getEntity().getLevel(), target.blockPosition())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onTrample(BlockEvent.FarmlandTrampleEvent event) {
        if (isProtected(event.getLevel(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPiston(PistonEvent.Pre event) {
        var level = event.getLevel();
        if (!(level instanceof ServerLevel world)
                || (!isArenaLevel(world) && !Level.OVERWORLD.equals(world.dimension()))) {
            return;
        }
        if (shieldsBlock(level, event.getPos()) || shieldsBlock(level, event.getFaceOffsetPos())) {
            event.setCanceled(true);
            return;
        }
        var structure = event.getStructureHelper();
        if (structure != null && structure.resolve()
                && (structure.getToDestroy().stream().anyMatch(pos -> shieldsBlock(level, pos))
                        || structure.getToPush().stream().anyMatch(pos -> shieldsBlock(level, pos)
                                || shieldsBlock(level, pos.relative(structure.getPushDirection()))))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) {
            event.getAffectedBlocks().removeIf(pos -> shieldsBlock(level, pos));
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
        var arena = ArenaProtection.placementAt(level, player.blockPosition());
        return arena != null
                && !arena.containsInterior(player.getBoundingBox().move(target.subtract(player.position())));
    }

    private static boolean targetsArena(Level level, BlockHitResult hit) {
        return isProtected(level, hit.getBlockPos())
                || isProtected(level, hit.getBlockPos().relative(hit.getDirection()));
    }

    private static boolean isProtected(LevelAccessor level, BlockPos pos) {
        return level instanceof Level world && ArenaProtection.protects(world, pos);
    }

    private static boolean protectsBlock(LevelAccessor level, BlockPos pos) {
        if (level instanceof ServerLevel world && Level.OVERWORLD.equals(world.dimension())) {
            return ArenaPortals.protects(world, pos);
        }
        return isProtected(level, pos);
    }

    /** Environmental damage spares an active portal even when nobody is inside. */
    private static boolean shieldsBlock(LevelAccessor level, BlockPos pos) {
        return protectsBlock(level, pos) || ArenaPortals.isPortalBlock(level, pos);
    }

    private static boolean isArenaLevel(LevelAccessor level) {
        return level instanceof Level world && SheeperArenas.DIMENSION.equals(world.dimension());
    }
}
