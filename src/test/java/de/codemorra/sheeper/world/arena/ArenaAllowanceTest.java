package de.codemorra.sheeper.world.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import de.codemorra.sheeper.block.ArenaPortalBlock;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

class ArenaAllowanceTest {
    private static final ArenaCodes.Bounds AREAS = new ArenaCodes.Bounds(2500, 20000);
    private static final ArenaCodes.Bounds DEPTHS = new ArenaCodes.Bounds(20, 32);
    private static final ArenaCode LAVA = new ArenaCode(ArenaPortalBlock.Type.LAVA, "Vulkan", 11000,
            Optional.of("island"), new ArenaCode.LavaValues(15, 5, true, true, true, 40));

    private static ArenaAllowance allowance(boolean rivers, boolean geysers) {
        return new ArenaAllowance(List.of("mountains", "island"), AREAS, DEPTHS, true, rivers, true, geysers);
    }

    private static String key(Optional<Component> refusal) {
        assertTrue(refusal.isPresent(), "Expected a refusal");
        return ((TranslatableContents) refusal.get().getContents()).getKey();
    }

    @Test
    void refusesEveryForbiddenExtraAndAcceptsTheRest() {
        assertTrue(allowance(true, true).refusal(LAVA).isEmpty());
        assertEquals("portal.sheeper.activation.lava_form_disabled", key(allowance(false, true).refusal(LAVA)));
        assertEquals("portal.sheeper.activation.geysers_disabled", key(allowance(true, false).refusal(LAVA)));
        ArenaCode withoutGeysers = new ArenaCode(LAVA.element(), "Vulkan", 11000, LAVA.layout(),
                new ArenaCode.LavaValues(15, 5, true, true, true, 0));
        assertTrue(allowance(true, false).refusal(withoutGeysers).isEmpty(),
                "Without geysers the core needs no geyser allowance");
        assertEquals("portal.sheeper.activation.layout_disabled",
                key(allowance(true, true).refusal(LAVA.withLayout(Optional.of("void")))));
    }

    @Test
    void removesOnlyTheForbiddenExtras() {
        assertSame(LAVA, allowance(true, true).withoutForbiddenExtras(LAVA), "An allowed code stays the same");
        ArenaCode removed = allowance(false, false).withoutForbiddenExtras(LAVA);
        assertEquals(new ArenaCode(LAVA.element(), "Vulkan", 11000, LAVA.layout(),
                new ArenaCode.LavaValues(15, 5, true, false, true, 0)), removed);
        assertTrue(allowance(false, false).refusal(removed).isEmpty(), "The removal must make the code allowed");
    }
}
