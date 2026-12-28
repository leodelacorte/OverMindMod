package com.modtek.core.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;

/**
 * Luz de verdade no mundo das maquinas utilitarias: trabalhando ilumina o chao em volta, parada fica so com o
 * brilho fraco do painel. Lida pelo getLightEmission do bloco; o UtilityMachine pede a atualizacao da luz quando
 * o estado muda (servidor e cliente).
 */
public final class MachineLight {
    public static final int WORKING = 11, IDLE_MAX = 3;

    private MachineLight() {}

    public static int of(BlockGetter level, BlockPos pos, int base) {
        if (level.getExistingBlockEntity(pos) instanceof UtilityMachine m) {
            return m.mood() == UtilityMachine.Mood.WORKING ? Math.max(base, WORKING) : Math.min(base, IDLE_MAX);
        }
        return Math.min(base, IDLE_MAX);
    }
}
