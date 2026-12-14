package de.codemorra.sheeper.event;

import de.codemorra.sheeper.SheeperMod;
import de.codemorra.sheeper.block.QuicksandBlock;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Quicksand rules that its block cannot apply itself: no jumping in it, and air running out while the eyes are in
 * it, as under water. Both run on both sides, like vanilla's, so the client's air bar and movement match the
 * server's.
 */
@Mod.EventBusSubscriber(modid = SheeperMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class QuicksandEvents {
    /** Vanilla's air regain per tick outside water, which {@code LivingEntity.baseTick} adds after this event. */
    private static final int AIR_REGAIN = 4;
    /** Vanilla's air level at which drowning hurts and the air restarts at 0. */
    private static final int DROWNING_AIR = -20;
    private static final float DROWNING_DAMAGE = 2.0F;

    private QuicksandEvents() {
    }

    @SubscribeEvent
    public static void onLivingJump(LivingEvent.LivingJumpEvent event) {
        LivingEntity living = event.getEntity();
        if (QuicksandBlock.contains(living.level, living.position())) {
            living.setDeltaMovement(living.getDeltaMovement().x, 0, living.getDeltaMovement().z);
        }
    }

    /**
     * Uses one tick of air while the eyes are in quicksand, for those that would drown in water, with vanilla's
     * drowning damage once it is gone. The event fires before {@code baseTick}, which sees no fluid at the eyes
     * and gives back {@link #AIR_REGAIN}; this takes that much more, so the net loss matches vanilla's one per
     * tick under water.
     */
    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity living = event.getEntity();
        if (!living.isAlive() || !QuicksandBlock.contains(living.level, living.getEyePosition())) {
            return;
        }
        if (!living.canDrownInFluidType(ForgeMod.WATER_TYPE.get()) || MobEffectUtil.hasWaterBreathing(living)
                || living instanceof Player player && player.getAbilities().invulnerable) {
            return;
        }
        int air = living.getAirSupply();
        int respiration = EnchantmentHelper.getRespiration(living);
        if (respiration <= 0 || living.getRandom().nextInt(respiration + 1) == 0) {
            air--;
        }
        if (air <= DROWNING_AIR) {
            air = 0;
            if (!living.level.isClientSide) {
                living.hurt(QuicksandBlock.DAMAGE, DROWNING_DAMAGE);
            }
        }
        living.setAirSupply(Math.min(air, living.getMaxAirSupply()) - AIR_REGAIN);
    }
}
