package com.modtek.core.energy;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Bloco de maquina sem BlockEntity proprio (parte de cima de maquina alta, etc.) que repassa a energia para o bloco
 * mestre. O Cabo de Energia liga nele como se fosse o mestre.
 */
public interface EnergyProxyBlock {
    /** Posicao do bloco que guarda a energia, ou null se nao tiver. */
    @Nullable
    BlockPos energyHost(BlockState state, BlockPos pos);
}
