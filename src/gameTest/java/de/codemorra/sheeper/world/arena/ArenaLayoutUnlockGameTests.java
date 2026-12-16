package de.codemorra.sheeper.world.arena;

import java.util.List;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import de.codemorra.sheeper.config.ArenaConfig;
import de.codemorra.sheeper.gametest.GameTestContext;
import de.codemorra.sheeper.gametest.SheeperGameTests;
import de.codemorra.sheeper.gametest.TestPlayer;
import net.minecraft.advancements.Advancement;
import net.minecraft.commands.CommandSourceStack;

/** Covers the per-player layout unlocks and their switch. */
public final class ArenaLayoutUnlockGameTests {
    private ArenaLayoutUnlockGameTests() {
    }

    public static void add(List<SheeperGameTests.Scenario> tests) {
        tests.add(new SheeperGameTests.Scenario("arena_layout_unlocks_follow_their_advancements_and_switch",
                ArenaLayoutUnlockGameTests::followTheirAdvancementsAndSwitch));
        tests.add(new SheeperGameTests.Scenario("arena_layout_command_unlocks_locks_and_lists",
                ArenaLayoutUnlockGameTests::commandUnlocksLocksAndLists));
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

    /**
     * The operator command unlocks and locks one layout or all of an element, refuses unknown layouts and lists
     * the unlocked layouts.
     */
    private static void commandUnlocksLocksAndLists(GameTestContext context) {
        TestPlayer player = context.player(4, 1, 4);
        CommandSourceStack operator = player.createCommandSourceStack().withPermission(2);
        ArenaPortalBlock.Type lava = ArenaPortalBlock.Type.LAVA;
        context.expect(run(operator, "sheeper layouts unlock @s lava island") == 1
                && ArenaLayoutUnlocks.hasEntered(player, lava, "island")
                && !ArenaLayoutUnlocks.hasEntered(player, lava, "void"),
                "Unlocking one layout must unlock exactly it");
        context.expect(run(operator, "sheeper layouts list @s") == 1, "The list must count the one unlock");
        int locked = run(operator, "sheeper layouts lock @s lava island");
        context.expect(locked == 1 && !ArenaLayoutUnlocks.hasEntered(player, lava, "island"),
                "Locking must take the layout again, changed " + locked);

        int unlocked = run(operator, "sheeper layouts unlock @s water all");
        context.expect(unlocked == ArenaCodes.layoutTokens(ArenaPortalBlock.Type.WATER).size()
                && ArenaCodes.layoutTokens(ArenaPortalBlock.Type.WATER).stream()
                        .allMatch(layout -> ArenaLayoutUnlocks.hasEntered(player, ArenaPortalBlock.Type.WATER,
                                layout)), "Unlocking all must unlock every water layout, changed " + unlocked);
        context.expect(run(operator, "sheeper layouts unlock @s water all") == 0,
                "Unlocking unlocked layouts again must change nothing");

        context.expect(run(operator, "sheeper layouts unlock @s water island") == 0
                && !ArenaLayoutUnlocks.hasEntered(player, ArenaPortalBlock.Type.WATER, "island"),
                "A layout of another element must be refused");
        context.expect(run(player.createCommandSourceStack(), "sheeper layouts unlock @s lava void") == 0
                && !ArenaLayoutUnlocks.hasEntered(player, lava, "void"),
                "A player without operator rights must not use the command");
        context.pass();
    }

    private static int run(CommandSourceStack source, String command) {
        return source.getServer().getCommands().performPrefixedCommand(source, command);
    }
}
