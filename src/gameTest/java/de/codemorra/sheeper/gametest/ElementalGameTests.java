package de.codemorra.sheeper.gametest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import de.codemorra.sheeper.config.LightningSheeperConfig;
import de.codemorra.sheeper.entity.ElementalSheeperEntity;
import de.codemorra.sheeper.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;

/**
 * Shared elemental boss behaviour, checked on the lightning boss because it may still stand outside an arena: live
 * configuration, persistence and outbound boss bars. The Abyss Sheeper's share lies in {@code AbyssArenaGameTests}.
 */
final class ElementalGameTests {
    private ElementalGameTests() {
    }

    static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("elemental_boss_configuration", ElementalGameTests::configuration));
        tests.add(new SheeperGameTests.Scenario("elemental_boss_bars", ElementalGameTests::bossBars));
        tests.add(new SheeperGameTests.Scenario("elemental_boss_size_and_health_survive_loading",
                ElementalGameTests::persistence));
    }

    private static void persistence(GameTestContext context) {
        context.set(LightningSheeperConfig.LIGHTNING_SIZE, 2.0D);
        context.set(LightningSheeperConfig.LIGHTNING_MAX_HEALTH, 120.0D);
        ElementalSheeperEntity boss = lightning(context);
        boss.setHealth(boss.getMaxHealth() * 0.75F);
        CompoundTag saved = boss.saveWithoutId(new CompoundTag());
        ElementalSheeperEntity loaded = (ElementalSheeperEntity) boss.getType().create(context.level);
        loaded.load(saved);
        checkSize(context, loaded, boss.getSizeMultiplier());
        checkHealth(context, loaded, boss.getMaxHealth(), boss.getHealth());
        context.pass();
    }

    private static ElementalSheeperEntity lightning(GameTestContext context) {
        context.set(LightningSheeperConfig.LIGHTNING_PREPARATION_DURATION, 0.0D);
        ElementalSheeperEntity lightning = context.spawn(ModEntities.LIGHTNING_SHEEPER.get(), 15, 1, 8);
        lightning.tick();
        return lightning;
    }

    private static void configuration(GameTestContext context) {
        context.set(LightningSheeperConfig.LIGHTNING_SIZE, 2.0D);
        context.set(LightningSheeperConfig.LIGHTNING_MAX_HEALTH, 120.0D);
        ElementalSheeperEntity boss = lightning(context);
        checkSize(context, boss, 2.0F);
        checkHealth(context, boss, 120.0F, 120.0F);
        // Seed partial health directly because this scene does not start combat.
        boss.setHealth(90.0F);
        context.set(LightningSheeperConfig.LIGHTNING_SIZE, 1.5D);
        context.set(LightningSheeperConfig.LIGHTNING_MAX_HEALTH, 240.0D);
        context.at(3, () -> {
            checkSize(context, boss, 1.5F);
            checkHealth(context, boss, 240.0F, 180.0F);
            // A shrinking maximum keeps the health fraction too.
            context.set(LightningSheeperConfig.LIGHTNING_MAX_HEALTH, 80.0D);
            context.at(5, () -> {
                checkHealth(context, boss, 80.0F, 60.0F);
                context.pass();
            });
        });
    }

    private static void checkSize(GameTestContext context, ElementalSheeperEntity boss, float size) {
        float width = EntityType.SHEEP.getWidth() * size;
        float height = EntityType.SHEEP.getHeight() * size;
        context.expect(Math.abs(boss.getSizeMultiplier() - size) < 0.001F
                && Math.abs(boss.getBbWidth() - width) < 0.001F
                && Math.abs(boss.getBbHeight() - height) < 0.001F
                && Math.abs(boss.getBoundingBox().getXsize() - width) < 0.001D
                && Math.abs(boss.getBoundingBox().getYsize() - height) < 0.001D
                && Math.abs(boss.getEyeHeight() - height * 0.95F) < 0.001F,
                "Render scale, physical bounds, and eye height must match size " + size);
    }

    private static void checkHealth(GameTestContext context, ElementalSheeperEntity boss, float maximum, float health) {
        context.expect(Math.abs(boss.getMaxHealth() - maximum) < 0.001F
                && Math.abs(boss.getHealth() - health) < 0.001F,
                "Expected boss health " + health + "/" + maximum + ", got "
                        + boss.getHealth() + "/" + boss.getMaxHealth());
    }

    private static void bossBars(GameTestContext context) {
        TestPlayer player = context.player(3, 1, 3);
        player.bossPackets.clear();
        ElementalSheeperEntity lightning = lightning(context);
        BossBarView view = new BossBarView();
        drainBossPackets(player, view);
        Bar bar = view.named(lightning.getDisplayName().getString());
        context.expect(view.bars.size() == 1 && bar != null && bar.color() == BossEvent.BossBarColor.YELLOW
                && bar.progress() == 1.0F, "The boss must add one full bar with its element's color and name");
        lightning.setCustomName(Component.literal("Renamed elemental boss"));
        lightning.setHealth(lightning.getMaxHealth() * 0.75F);
        context.at(3, () -> {
            drainBossPackets(player, view);
            Bar renamed = view.named("Renamed elemental boss");
            context.expect(renamed != null && Math.abs(renamed.progress() - 0.75F) < 0.001F,
                    "Boss packets must update the displayed name and health fraction");
            lightning.discard();
            drainBossPackets(player, view);
            context.expect(view.bars.isEmpty(), "Removing the boss must clear its bar");
            context.pass();
        });
    }

    private static void drainBossPackets(TestPlayer player, BossBarView view) {
        player.bossPackets.forEach(packet -> packet.dispatch(view));
        player.bossPackets.clear();
    }

    private record Bar(Component name, float progress, BossEvent.BossBarColor color) {
    }

    /** Reads the outbound protocol rather than inspecting private server fields. */
    private static final class BossBarView implements ClientboundBossEventPacket.Handler {
        private final Map<UUID, Bar> bars = new HashMap<>();

        private Bar named(String name) {
            return bars.values().stream().filter(bar -> bar.name().getString().equals(name)).findFirst().orElse(null);
        }

        @Override
        public void add(UUID id, Component name, float progress, BossEvent.BossBarColor color,
                BossEvent.BossBarOverlay overlay, boolean darken, boolean music, boolean fog) {
            bars.put(id, new Bar(name, progress, color));
        }

        @Override
        public void remove(UUID id) {
            bars.remove(id);
        }

        @Override
        public void updateProgress(UUID id, float progress) {
            bars.computeIfPresent(id, (key, bar) -> new Bar(bar.name(), progress, bar.color()));
        }

        @Override
        public void updateName(UUID id, Component name) {
            bars.computeIfPresent(id, (key, bar) -> new Bar(name, bar.progress(), bar.color()));
        }
    }
}
