package de.codemorra.sheeper.gametest;

import javax.annotation.Nullable;

import de.codemorra.sheeper.world.arena.PortalActivation;
import de.codemorra.sheeper.world.arena.PortalFrame;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * Builds Survival portals for tests: a frame of Sheeper wool, activated like a player would with a
 * Lava Core. The activation reserves the arena, so the test belongs to the {@code portal} group.
 */
final class TestPortals {
    private TestPortals() {
    }

    /**
     * Builds a frame along the X axis with its lowest corner one block above the scene floor and activates it.
     * The portal's arena uses the configured target area, so set it before.
     *
     * @param x the corner's scene coordinate; the frame is 4 blocks wide
     * @param z the corner's scene coordinate; the frame is 1 block deep
     * @param code the arena code of the core, null for a core without one
     * @return the activated frame; its {@link PortalFrame#anchor() anchor} identifies the portal
     */
    static PortalFrame activate(GameTestContext context, int x, int z, @Nullable String code) {
        return activateWith(context, x, z, LavaPortalActivationGameTests.core(1, code));
    }

    /** Builds a frame along X at the given scene column and activates it with the given core. */
    static PortalFrame activateWith(GameTestContext context, int x, int z, ItemStack core) {
        PortalFrame frame = LavaPortalActivationGameTests.frame(context, Direction.Axis.X, x, z);
        activateWith(context, frame, core);
        return frame;
    }

    /** Activates a frame that exists already, for example after an earlier portal on it was deactivated. */
    static void activate(GameTestContext context, PortalFrame frame, @Nullable String code) {
        activateWith(context, frame, LavaPortalActivationGameTests.core(1, code));
    }

    private static void activateWith(GameTestContext context, PortalFrame frame, ItemStack core) {
        // A Creative player does not use up the core.
        TestPlayer activator = context.player(context.level, Vec3.atBottomCenterOf(frame.origin().south(4)));
        activator.setGameMode(GameType.CREATIVE);
        var status = PortalActivation.activate(activator, frame.ringBlocks().get(1), Direction.NORTH, core).status();
        context.expect(status == PortalActivation.Status.ACTIVATED, "The test portal must activate, got " + status);
    }

    /** The point on the floor of the opening where a player touches the portal surface. */
    static Vec3 opening(PortalFrame frame) {
        return Vec3.atBottomCenterOf(frame.anchor());
    }
}
