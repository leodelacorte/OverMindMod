package com.modtek.core.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Luz de verdade no mundo dos multiblocos (lista nova, area 4): o controlador ilumina a sala na intensidade em que a
 * maquina trabalha. Mesmo cuidado do MachineLight: a luz so e recalculada no cliente (pedir no servidor a partir do
 * tick travou o desligamento).
 */
public interface LitMultiblock {
    /** Nivel de luz 0..15 que o controlador emite agora. */
    int shellLight();

    Map<BlockEntity, Integer> LAST = new WeakHashMap<>();

    /** Lido pelo getLightEmission do bloco controlador. */
    static int of(BlockGetter level, BlockPos pos, int base) {
        return level.getExistingBlockEntity(pos) instanceof LitMultiblock m ? Math.max(base, m.shellLight()) : base;
    }

    /** Chamar no tick do cliente: pede a atualizacao da luz so quando o nivel muda. */
    static void update(BlockEntity be) {
        if (!(be instanceof LitMultiblock m) || be.getLevel() == null || !be.getLevel().isClientSide) return;
        int now = m.shellLight();
        Integer was = LAST.put(be, now);
        if (was == null || was != now) be.getLevel().getLightEngine().checkBlock(be.getBlockPos());
    }
}
