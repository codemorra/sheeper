package de.codemorra.sheeper.event;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.block.SheeperWoolBlock;
import de.codemorra.sheeper.world.arena.ArenaPortals;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.entity.living.LivingDestroyBlockEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Makes the frame of an active portal take a fixed time to mine, keeps mobs from destroying active
 * portals, and tells players why a portal in use cannot be deactivated.
 */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PortalProtectionEvents {
    /** Seconds every frame block takes to mine, whatever the tool; Creative mining is instant. */
    private static final int FRAME_MINING_SECONDS = 10;
    private static final int FRAME_MINING_TICKS = FRAME_MINING_SECONDS * 20;

    private PortalProtectionEvents() {
    }

    /**
     * Sets the mining speed so that a frame block breaks after exactly {@link #FRAME_MINING_SECONDS}.
     * The client only knows a frame block by the portal surface next to it, which matches every block
     * of a real frame; the server decides what actually breaks.
     */
    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        var position = event.getPosition();
        Player player = event.getEntity();
        if (position.isEmpty() || !isFrameBlock(player, position.get())) {
            return;
        }
        BlockState state = event.getState();
        // Minecraft divides the speed by the block's hardness and by 30 (100 without the right tool).
        float divisor = ForgeHooks.isCorrectToolForDrops(state, player) ? 30.0F : 100.0F;
        event.setNewSpeed(state.getDestroySpeed(player.getLevel(), position.get()) * divisor / FRAME_MINING_TICKS);
    }

    /** Stops mining a locked portal before it starts and says why. */
    @SubscribeEvent
    public static void onStartMining(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !ArenaPortals.protects(level, event.getPos())) {
            return;
        }
        event.setCanceled(true);
        warnLocked(event.getEntity(), event.getPos());
    }

    /** Keeps wither, ender dragon and similar mobs from destroying an active portal. */
    @SubscribeEvent
    public static void onMobDestroy(LivingDestroyBlockEvent event) {
        if (ArenaPortals.isPortalBlock(event.getEntity().getLevel(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    /**
     * Tells a player who tries to deactivate a portal in use that this is not possible now. Surface
     * blocks only get the hint in Creative mode, where mining them would deactivate the portal. Other
     * protected blocks, such as arena terrain, get no hint.
     */
    public static void warnLocked(Player player, BlockPos pos) {
        if (player instanceof ServerPlayer serverPlayer && ArenaPortals.isPortalBlock(player.getLevel(), pos)
                && (player.getAbilities().instabuild || ArenaPortals.isFrameBlock(player.getLevel(), pos))) {
            serverPlayer.displayClientMessage(Component.translatable("portal.sheeper.protection.locked"), true);
        }
    }

    private static boolean isFrameBlock(Player player, BlockPos pos) {
        BlockGetter level = player.getLevel();
        if (!(level.getBlockState(pos).getBlock() instanceof SheeperWoolBlock)) {
            return false;
        }
        return player.getLevel().isClientSide ? touchesPortalSurface(level, pos)
                : ArenaPortals.isFrameBlock(level, pos);
    }

    private static boolean touchesPortalSurface(BlockGetter level, BlockPos pos) {
        return BlockPos.betweenClosedStream(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))
                .anyMatch(neighbor -> level.getBlockState(neighbor).getBlock() instanceof ArenaPortalBlock);
    }
}
