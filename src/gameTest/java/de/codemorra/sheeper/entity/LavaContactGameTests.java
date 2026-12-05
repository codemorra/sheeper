package de.codemorra.sheeper.entity;

import java.util.List;

import de.codemorra.sheeper.config.LavaSheeperConfig;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import de.codemorra.sheeper.gametest.TestPlayer;
import de.codemorra.sheeper.registry.ModEntities;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Covers ignition by physical body contact with a Lava Sheeper. */
public final class LavaContactGameTests {
    private LavaContactGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("lava_contact_ignition", LavaContactGameTests::contactIgnition));
        tests.add(new SheeperGameTests.Scenario("lava_contact_cooldown_and_limits", LavaContactGameTests::cooldownAndLimits));
    }

    private static void contactIgnition(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.rule(GameRules.RULE_MOBGRIEFING, false);
        context.set(LavaSheeperConfig.MOB_IGNITE_SECONDS, 3.0D);
        var lava = idleLava(context);

        TestPlayer touching = context.player(8, 1, 8);
        touching.standAt(beside(lava, 0.6D));
        TestPlayer close = context.player(8, 1, 12);
        close.standAt(lava.position().add(0.0D, 0.0D, 1.0D));
        TestPlayer protectedPlayer = context.player(8, 1, 16);
        protectedPlayer.standAt(beside(lava, -0.6D));
        protectedPlayer.setItemSlot(EquipmentSlot.FEET, fireProtectionBoots());
        TestPlayer creative = context.player(8, 1, 20);
        creative.setGameMode(GameType.CREATIVE);
        creative.standAt(lava.position().add(0.0D, 0.0D, -0.6D));
        TestPlayer spectator = context.player(8, 1, 24);
        spectator.setGameMode(GameType.SPECTATOR);
        spectator.standAt(lava.position().add(0.0D, 0.0D, -0.6D));

        context.expect(touching.getBoundingBox().intersects(lava.getBoundingBox()), "The test player must touch the mob");
        context.expect(!close.getBoundingBox().inflate(0.05D).intersects(lava.getBoundingBox().inflate(0.05D)),
                "The nearby test player must stay clear of the mob");
        lava.igniteTouchingPlayers();

        context.expect(touching.getRemainingFireTicks() == 60, "Body contact must ignite for the configured time");
        context.near(touching.getHealth(), touching.getMaxHealth(), "Contact must deal no direct damage");
        context.expect(close.getRemainingFireTicks() <= 0, "Standing near the mob without touching must not ignite");
        int reduced = protectedPlayer.getRemainingFireTicks();
        context.expect(reduced > 0 && reduced < 60, "Fire Protection must shorten the contact ignition");
        context.expect(creative.getRemainingFireTicks() <= 0 && spectator.getRemainingFireTicks() <= 0,
                "Creative and spectator players must be ignored");
        context.pass();
    }

    private static void cooldownAndLimits(GameTestContext context) {
        context.difficulty(Difficulty.NORMAL);
        context.set(LavaSheeperConfig.MOB_IGNITE_SECONDS, 1.0D);
        var lava = idleLava(context);
        TestPlayer player = context.player(8, 1, 8);
        player.standAt(beside(lava, 0.6D));

        lava.igniteTouchingPlayers();
        context.expect(player.getRemainingFireTicks() == 20, "The first contact must ignite");
        player.setRemainingFireTicks(5);
        for (int tick = 0; tick < LavaSheeperEntity.CONTACT_COOLDOWN_TICKS; tick++) {
            lava.igniteTouchingPlayers();
        }
        context.expect(player.getRemainingFireTicks() == 5, "Ignition must not be reapplied during the cooldown");
        lava.igniteTouchingPlayers();
        context.expect(player.getRemainingFireTicks() == 20, "Continued contact must reignite after the cooldown");

        context.set(LavaSheeperConfig.MOB_IGNITE_SECONDS, 0.0D);
        player.setRemainingFireTicks(0);
        for (int tick = 0; tick <= LavaSheeperEntity.CONTACT_COOLDOWN_TICKS; tick++) {
            lava.igniteTouchingPlayers();
        }
        context.expect(player.getRemainingFireTicks() <= 0, "Zero ignition seconds must disable contact ignition");
        context.pass();
    }

    private static LavaSheeperEntity idleLava(GameTestContext context) {
        var lava = context.spawn(ModEntities.LAVA_SHEEPER.get(), 8, 1, 2);
        lava.setNoAi(true);
        return lava;
    }

    /** A position whose body overlaps the mob's side by a small amount. */
    private static Vec3 beside(LavaSheeperEntity lava, double distance) {
        return lava.position().add(distance, 0.0D, 0.0D);
    }

    private static ItemStack fireProtectionBoots() {
        ItemStack boots = new ItemStack(Items.DIAMOND_BOOTS);
        boots.enchant(Enchantments.FIRE_PROTECTION, 4);
        return boots;
    }
}
