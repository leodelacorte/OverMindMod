package com.modtek.machines.crystallizer;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Nucleo Termico Injetor (centro do teto): bicos de latao/cobre; LIT = choque termico ativo (bicos azul-gelo). */
public class ThermalCoreBlock extends Block {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public ThermalCoreBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }
}
