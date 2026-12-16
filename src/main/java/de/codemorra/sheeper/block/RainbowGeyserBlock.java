package de.codemorra.sheeper.block;

import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * The rainbow layout's geyser: a vent like {@link GeyserBlock} that looks like a slab of arena wool in its colour and
 * steams in random colours. A block of its own, so the basalt geyser's states stay as they are.
 */
public final class RainbowGeyserBlock extends GeyserBlock {
    /** The wool's colour. */
    public static final EnumProperty<DyeColor> COLOR = EnumProperty.create("color", DyeColor.class);

    public RainbowGeyserBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(COLOR, DyeColor.WHITE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(COLOR);
    }
}
