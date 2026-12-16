package de.codemorra.sheeper.world.arena;

import java.util.List;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.config.ArenaConfig;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import de.codemorra.sheeper.gametest.TestPlayer;
import net.minecraft.advancements.Advancement;

/** Covers the per-player layout unlocks and their switch. */
public final class ArenaLayoutUnlockGameTests {
    private ArenaLayoutUnlockGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("arena_layout_unlocks_follow_their_advancements_and_switch",
                ArenaLayoutUnlockGameTests::followTheirAdvancementsAndSwitch));
    }

    /**
     * Every layout has a hidden unlock advancement under the shown tab; a layout counts as unlocked once its
     * advancement is done, and every layout does while unlocks are not required.
     */
    private static void followTheirAdvancementsAndSwitch(GameTestContext context) {
        var advancements = context.level.getServer().getAdvancements();
        Advancement root = advancements.getAdvancement(ArenaLayoutUnlocks.ROOT);
        context.expect(root != null && root.getDisplay() != null && !root.getDisplay().isHidden(),
                "The Arena Layouts tab must exist and show once granted: " + root);
        for (ArenaPortalBlock.Type element : ArenaPortalBlock.Type.values()) {
            for (String layout : ArenaCodes.layoutTokens(element)) {
                Advancement unlock = advancements.getAdvancement(ArenaLayoutUnlocks.advancement(element, layout));
                context.expect(unlock != null && unlock.getParent() == root && unlock.getDisplay() != null
                        && unlock.getDisplay().isHidden(),
                        "The " + element + " layout " + layout + " must have a hidden unlock under the tab: " + unlock);
            }
        }

        TestPlayer player = context.player(4, 1, 4);
        context.expect(!ArenaLayoutUnlocks.isUnlocked(player, ArenaPortalBlock.Type.WATER, "hall"),
                "A new player must not have unlocked a layout");
        player.getAdvancements().award(advancements.getAdvancement(
                ArenaLayoutUnlocks.advancement(ArenaPortalBlock.Type.WATER, "hall")), ArenaLayoutUnlocks.CRITERION);
        context.expect(ArenaLayoutUnlocks.isUnlocked(player, ArenaPortalBlock.Type.WATER, "hall")
                && !ArenaLayoutUnlocks.isUnlocked(player, ArenaPortalBlock.Type.WATER, "grotto"),
                "Granting the advancement must unlock exactly its layout");
        context.set(ArenaConfig.UNLOCK_REQUIRED, false);
        context.expect(ArenaLayoutUnlocks.isUnlocked(player, ArenaPortalBlock.Type.WATER, "grotto"),
                "Without required unlocks every layout must count as unlocked");
        context.pass();
    }
}
